-- BRASEA-ENG-015 — Ingredients: ingredientes, categorias de ingredientes e unidades de medida.
-- Pertencem à organização (tenant); as unidades os compartilham. Sem saldo, custo, fornecedor
-- ou receita (ENG-016/017/018). Independente das tabelas do catálogo: nenhuma FK, gatilho ou
-- política cruza os dois módulos. Sem FK para o Identity (outro serviço, outro banco).

create table operations.ingredient_categories (
  id uuid primary key,
  organization_id uuid not null,
  name varchar(80) not null,
  name_key varchar(80) not null,
  description varchar(500),
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint ingredient_categories_id_organization unique (id, organization_id),
  constraint ingredient_categories_name_unique unique (organization_id, name_key),
  constraint ingredient_categories_status_check check (status in ('ACTIVE', 'ARCHIVED')),
  constraint ingredient_categories_name_check check (char_length(name) between 2 and 80 and name = btrim(name)),
  constraint ingredient_categories_name_key_check check (char_length(name_key) between 2 and 80),
  constraint ingredient_categories_description_check check (description is null or char_length(description) between 1 and 500),
  constraint ingredient_categories_version_check check (version >= 0),
  constraint ingredient_categories_dates_check check (updated_at >= created_at)
);

create index ingredient_categories_status_idx on operations.ingredient_categories (organization_id, status, name_key);

create table operations.ingredients (
  id uuid primary key,
  organization_id uuid not null,
  category_id uuid,
  name varchar(120) not null,
  name_key varchar(120) not null,
  description varchar(500),
  code varchar(32),
  measurement_dimension varchar(16) not null,
  base_unit varchar(8) not null,
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  -- FK composta: categoria de outra organização é impossível. Categoria é opcional
  -- (MATCH SIMPLE ignora a FK quando category_id é nulo).
  constraint ingredients_category_fk foreign key (category_id, organization_id)
    references operations.ingredient_categories (id, organization_id),
  constraint ingredients_name_unique unique (organization_id, name_key),
  -- Código opcional; NULLs não colidem entre si.
  constraint ingredients_code_unique unique (organization_id, code),
  constraint ingredients_code_check check (code is null or code ~ '^[A-Z0-9]([A-Z0-9._-]{0,30}[A-Z0-9])?$'),
  constraint ingredients_name_check check (char_length(name) between 2 and 120 and name = btrim(name)),
  constraint ingredients_name_key_check check (char_length(name_key) between 2 and 120),
  constraint ingredients_description_check check (description is null or char_length(description) between 1 and 500),
  constraint ingredients_dimension_check check (measurement_dimension in ('MASS', 'VOLUME', 'COUNT')),
  -- A unidade base precisa pertencer à dimensão (mesma regra do domínio, repetida no banco).
  constraint ingredients_base_unit_check check (
    (measurement_dimension = 'MASS' and base_unit in ('MG', 'G', 'KG'))
    or (measurement_dimension = 'VOLUME' and base_unit in ('ML', 'L'))
    or (measurement_dimension = 'COUNT' and base_unit = 'UNIT')),
  constraint ingredients_status_check check (status in ('ACTIVE', 'ARCHIVED')),
  constraint ingredients_version_check check (version >= 0),
  constraint ingredients_dates_check check (updated_at >= created_at)
);

create index ingredients_category_status_idx on operations.ingredients (organization_id, category_id, status);
create index ingredients_dimension_status_idx on operations.ingredients (organization_id, status, measurement_dimension, base_unit);
create index ingredients_status_updated_idx on operations.ingredients (organization_id, status, updated_at desc, id);

-- Auditoria local e transacional. Sem tokens e sem payload completo.
create table operations.ingredient_audit (
  id uuid primary key,
  organization_id uuid not null,
  actor_profile_id uuid not null,
  entity_type varchar(24) not null,
  entity_id uuid not null,
  action varchar(40) not null,
  changed_fields text[] not null,
  correlation_id varchar(64),
  occurred_at timestamptz not null,
  constraint ingredient_audit_entity_check check (entity_type in ('INGREDIENT', 'INGREDIENT_CATEGORY')),
  constraint ingredient_audit_action_check check (action in (
    'INGREDIENT_CREATED', 'INGREDIENT_UPDATED', 'INGREDIENT_ARCHIVED', 'INGREDIENT_REACTIVATED',
    'INGREDIENT_CATEGORY_CREATED', 'INGREDIENT_CATEGORY_UPDATED', 'INGREDIENT_CATEGORY_ARCHIVED',
    'INGREDIENT_CATEGORY_REACTIVATED')),
  constraint ingredient_audit_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create index ingredient_audit_entity_idx on operations.ingredient_audit (organization_id, entity_id, occurred_at);

-- Idempotência durável, separada da do catálogo para não acoplar os módulos (a política de
-- escrita depende da permissão de cada um). Escopo: organização + ator + operação + chave.
create table operations.ingredient_idempotency (
  organization_id uuid not null,
  actor_profile_id uuid not null,
  operation varchar(40) not null,
  idempotency_key varchar(80) not null,
  request_hash char(64) not null,
  resource_id uuid,
  response_status integer,
  created_at timestamptz not null,
  primary key (organization_id, actor_profile_id, operation, idempotency_key),
  constraint ingredient_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{16,80}$'),
  constraint ingredient_idempotency_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint ingredient_idempotency_operation_check check (operation in ('CREATE_INGREDIENT', 'CREATE_INGREDIENT_CATEGORY')),
  constraint ingredient_idempotency_status_check check (response_status is null or response_status between 200 and 299)
);

-- Invariantes entre agregados, protegidas também no banco (corrida entre arquivar a
-- categoria e associar ingrediente). Os gatilhos rodam como invocador e respeitam RLS.
create function operations.ingredient_category_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
declare
  category_status varchar(16);
begin
  if new.status = 'ACTIVE' and new.category_id is not null
     and (tg_op = 'INSERT' or new.category_id is distinct from old.category_id or old.status <> 'ACTIVE') then
    select c.status into category_status
      from operations.ingredient_categories c
     where c.id = new.category_id and c.organization_id = new.organization_id
       for share;
    if category_status is null then
      raise exception using errcode = 'P0001', message = 'INGREDIENT_CATEGORY_NOT_FOUND';
    end if;
    if category_status <> 'ACTIVE' then
      raise exception using errcode = 'P0001', message = 'INGREDIENT_CATEGORY_ARCHIVED';
    end if;
  end if;
  return new;
end;
$$;

create function operations.ingredient_category_archive_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
begin
  if new.status = 'ARCHIVED' and old.status <> 'ARCHIVED' then
    if exists (
      select 1 from operations.ingredients i
       where i.category_id = new.id and i.organization_id = new.organization_id and i.status = 'ACTIVE') then
      raise exception using errcode = 'P0001', message = 'INGREDIENT_CATEGORY_IN_USE';
    end if;
  end if;
  return new;
end;
$$;

-- Dimensão imutável (defesa adicional ao grant por coluna abaixo).
create function operations.ingredient_dimension_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
begin
  if new.measurement_dimension is distinct from old.measurement_dimension then
    raise exception using errcode = 'P0001', message = 'MEASUREMENT_DIMENSION_IMMUTABLE';
  end if;
  return new;
end;
$$;

create trigger ingredients_category_guard
  before insert or update on operations.ingredients
  for each row execute function operations.ingredient_category_guard();

create trigger ingredients_dimension_guard
  before update on operations.ingredients
  for each row execute function operations.ingredient_dimension_guard();

create trigger ingredient_categories_archive_guard
  before update on operations.ingredient_categories
  for each row execute function operations.ingredient_category_archive_guard();

revoke all on function operations.ingredient_category_guard() from public;
revoke all on function operations.ingredient_category_archive_guard() from public;
revoke all on function operations.ingredient_dimension_guard() from public;
grant execute on function operations.ingredient_category_guard() to operations_app;
grant execute on function operations.ingredient_category_archive_guard() to operations_app;
grant execute on function operations.ingredient_dimension_guard() to operations_app;

-- Privilégios mínimos. Sem DELETE. UPDATE só nas colunas mutáveis: id, organization_id,
-- created_at e measurement_dimension não podem ser alterados pela role de runtime.
revoke all on table operations.ingredient_categories from public;
revoke all on table operations.ingredients from public;
revoke all on table operations.ingredient_audit from public;
revoke all on table operations.ingredient_idempotency from public;
revoke all on table operations.ingredient_categories from operations_app;
revoke all on table operations.ingredients from operations_app;
revoke all on table operations.ingredient_audit from operations_app;
revoke all on table operations.ingredient_idempotency from operations_app;

grant select, insert on table operations.ingredient_categories to operations_app;
grant update (name, name_key, description, status, updated_at, version)
  on table operations.ingredient_categories to operations_app;
grant select, insert on table operations.ingredients to operations_app;
grant update (category_id, name, name_key, description, code, base_unit, status, updated_at, version)
  on table operations.ingredients to operations_app;
grant select, insert on table operations.ingredient_audit to operations_app;
grant select, insert on table operations.ingredient_idempotency to operations_app;
grant update (resource_id, response_status) on table operations.ingredient_idempotency to operations_app;

-- RLS real. GUCs transaction-local definidos pela aplicação somente depois da decisão do
-- Identity. Não são autenticação. Sem contexto, nenhuma linha é visível ou gravável.
-- Escrita exige ingredients.manage: catalog.manage não grava ingredientes.
alter table operations.ingredient_categories enable row level security;
alter table operations.ingredient_categories force row level security;
alter table operations.ingredients enable row level security;
alter table operations.ingredients force row level security;
alter table operations.ingredient_audit enable row level security;
alter table operations.ingredient_audit force row level security;
alter table operations.ingredient_idempotency enable row level security;
alter table operations.ingredient_idempotency force row level security;

create policy ingredient_categories_read on operations.ingredient_categories
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy ingredient_categories_insert on operations.ingredient_categories
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage');
create policy ingredient_categories_update on operations.ingredient_categories
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage');

create policy ingredients_read on operations.ingredients
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy ingredients_insert on operations.ingredients
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage');
create policy ingredients_update on operations.ingredients
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage');

create policy ingredient_audit_read on operations.ingredient_audit
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy ingredient_audit_insert on operations.ingredient_audit
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage');

create policy ingredient_idempotency_read on operations.ingredient_idempotency
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);
create policy ingredient_idempotency_insert on operations.ingredient_idempotency
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage');
create policy ingredient_idempotency_update on operations.ingredient_idempotency
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'ingredients.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table operations.ingredients is
  'Ingredientes e insumos da organização. Dimensão de medida imutável e unidade base; sem saldo, custo, fornecedor ou receita.';
comment on table operations.ingredient_categories is
  'Categorias de ingredientes da organização, independentes das categorias de produtos. Sem hierarquia.';
comment on column operations.ingredients.base_unit is
  'MASS: MG, G, KG (canônica G). VOLUME: ML, L (canônica ML). COUNT: UNIT. Fatores exatos no domínio.';
