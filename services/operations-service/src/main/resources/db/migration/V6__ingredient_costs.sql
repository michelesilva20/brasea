-- BRASEA-ENG-018 — Costing: custo de referência dos ingredientes da organização. Cada linha
-- diz "este valor em BRL comprou esta quantidade". Livro imutável e numerado por ingrediente;
-- o maior número é o custo vigente. O custo da ficha técnica é calculado na leitura e não é
-- gravado. Sem fator de perda, compra, fornecedor, custo indireto ou eventos. V1–V5 intactas.
-- Sem FK para o Identity.

create table operations.ingredient_costs (
  organization_id uuid not null,
  ingredient_id uuid not null,
  number integer not null,
  amount numeric(8, 2) not null,
  currency char(3) not null,
  quantity numeric(18, 6) not null,
  quantity_unit varchar(8) not null,
  canonical_quantity numeric(21, 6) not null,
  recorded_at timestamptz not null,
  recorded_by uuid not null,
  correlation_id varchar(64),
  primary key (organization_id, ingredient_id, number),
  constraint ingredient_costs_ingredient_fk foreign key (ingredient_id, organization_id)
    references operations.ingredients (id, organization_id),
  constraint ingredient_costs_number_check check (number >= 1),
  -- Zero é permitido (água, por exemplo); negativo não.
  constraint ingredient_costs_amount_check check (amount >= 0),
  constraint ingredient_costs_currency_check check (currency = 'BRL'),
  constraint ingredient_costs_unit_check check (quantity_unit in ('MG', 'G', 'KG', 'ML', 'L', 'UNIT')),
  constraint ingredient_costs_quantity_check check (quantity > 0),
  constraint ingredient_costs_count_check check (quantity_unit <> 'UNIT' or quantity = trunc(quantity)),
  -- A conversão para a unidade canônica é exata e repetida no banco.
  constraint ingredient_costs_canonical_check check (canonical_quantity = quantity * (case quantity_unit
    when 'KG' then 1000 when 'L' then 1000 when 'MG' then 0.001 else 1 end)),
  constraint ingredient_costs_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create table operations.costing_idempotency (
  organization_id uuid not null,
  actor_profile_id uuid not null,
  operation varchar(40) not null,
  idempotency_key varchar(80) not null,
  request_hash char(64) not null,
  resource_id uuid,
  resource_number integer,
  response_status integer,
  created_at timestamptz not null,
  primary key (organization_id, actor_profile_id, operation, idempotency_key),
  constraint costing_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{16,80}$'),
  constraint costing_idempotency_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint costing_idempotency_operation_check check (operation in ('RECORD_INGREDIENT_COST')),
  constraint costing_idempotency_status_check check (response_status is null or response_status between 200 and 299)
);

-- Custo novo só para ingrediente ativo e em unidade da dimensão dele. Roda como invocador e
-- respeita RLS. Sem FOR SHARE, pelo mesmo motivo da V5: bloquear a linha exigiria
-- ingredients.manage.
create function operations.ingredient_cost_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
declare
  ingredient_status varchar(16);
  ingredient_dimension varchar(16);
begin
  select i.status, i.measurement_dimension into ingredient_status, ingredient_dimension
    from operations.ingredients i
   where i.id = new.ingredient_id and i.organization_id = new.organization_id;
  if ingredient_status is null then
    raise exception using errcode = 'P0001', message = 'INGREDIENT_NOT_FOUND';
  end if;
  if ingredient_status <> 'ACTIVE' then
    raise exception using errcode = 'P0001', message = 'INGREDIENT_ARCHIVED';
  end if;
  if not ((ingredient_dimension = 'MASS' and new.quantity_unit in ('MG', 'G', 'KG'))
       or (ingredient_dimension = 'VOLUME' and new.quantity_unit in ('ML', 'L'))
       or (ingredient_dimension = 'COUNT' and new.quantity_unit = 'UNIT')) then
    raise exception using errcode = 'P0001', message = 'INCOMPATIBLE_UNIT';
  end if;
  return new;
end;
$$;

create trigger ingredient_costs_guard
  before insert on operations.ingredient_costs
  for each row execute function operations.ingredient_cost_guard();

revoke all on function operations.ingredient_cost_guard() from public;
grant execute on function operations.ingredient_cost_guard() to operations_app;

-- Privilégios mínimos. O livro é só inserção: sem UPDATE e sem DELETE.
revoke all on table operations.ingredient_costs from public;
revoke all on table operations.costing_idempotency from public;
revoke all on table operations.ingredient_costs from operations_app;
revoke all on table operations.costing_idempotency from operations_app;

grant select, insert on table operations.ingredient_costs to operations_app;
grant select, insert on table operations.costing_idempotency to operations_app;
grant update (resource_id, resource_number, response_status) on table operations.costing_idempotency to operations_app;

-- RLS real. Custo é dado sensível: a leitura também exige permissão de custo no contexto,
-- então nem uma consulta feita com recipes.read ou ingredients.read o enxerga.
alter table operations.ingredient_costs enable row level security;
alter table operations.ingredient_costs force row level security;
alter table operations.costing_idempotency enable row level security;
alter table operations.costing_idempotency force row level security;

create policy ingredient_costs_read on operations.ingredient_costs
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('costs.read', 'costs.manage'));
create policy ingredient_costs_insert on operations.ingredient_costs
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and recorded_by = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'costs.manage');

create policy costing_idempotency_read on operations.costing_idempotency
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);
create policy costing_idempotency_insert on operations.costing_idempotency
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'costs.manage');
create policy costing_idempotency_update on operations.costing_idempotency
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'costs.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table operations.ingredient_costs is
  'Custos informados por ingrediente: valor em BRL por quantidade. Imutável; o maior número é o vigente.';
