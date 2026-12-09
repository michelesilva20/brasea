-- BRASEA-ENG-016 — Inventory: saldo de ingredientes por unidade de negócio e livro de
-- movimentações imutável. Saldo = organização + unidade + ingrediente, na unidade canônica da
-- dimensão (G, ML, UNIT). Sem custo, lote, validade, estoque mínimo, transferência nem
-- consumo por pedido (ENG-020). Reserva só preparada: reserved = 0 nesta versão.
-- Sem FK para o Identity (outro serviço, outro banco): a unidade é validada pela decisão
-- vigente do Identity e repetida no RLS pelo GUC brasea.unit_id.

-- Chave composta para que saldo e movimentação nunca apontem para ingrediente de outra
-- organização. Ingredients e Inventory dividem o limite transacional do operations-service.
alter table operations.ingredients
  add constraint ingredients_id_organization unique (id, organization_id);

create table operations.stock_balances (
  organization_id uuid not null,
  unit_id uuid not null,
  ingredient_id uuid not null,
  on_hand numeric(21, 6) not null,
  reserved numeric(21, 6) not null default 0,
  last_movement_at timestamptz,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  primary key (organization_id, unit_id, ingredient_id),
  constraint stock_balances_ingredient_fk foreign key (ingredient_id, organization_id)
    references operations.ingredients (id, organization_id),
  -- Invariante central: o saldo nunca fica negativo.
  constraint stock_balances_on_hand_check check (on_hand >= 0),
  constraint stock_balances_reserved_check check (reserved >= 0 and reserved <= on_hand),
  constraint stock_balances_version_check check (version >= 0),
  constraint stock_balances_dates_check check (updated_at >= created_at)
);

create table operations.stock_movements (
  id uuid primary key,
  organization_id uuid not null,
  unit_id uuid not null,
  ingredient_id uuid not null,
  movement_type varchar(16) not null,
  -- Quantidade informada (valor contado em COUNT), na unidade informada.
  quantity numeric(18, 6) not null,
  quantity_unit varchar(8) not null,
  -- Efeito no saldo e saldo resultante, na unidade canônica.
  delta numeric(21, 6) not null,
  balance_after numeric(21, 6) not null,
  reason varchar(280),
  reverses_movement_id uuid,
  actor_profile_id uuid not null,
  correlation_id varchar(64),
  created_at timestamptz not null,
  constraint stock_movements_scope unique (id, organization_id, unit_id, ingredient_id),
  constraint stock_movements_ingredient_fk foreign key (ingredient_id, organization_id)
    references operations.ingredients (id, organization_id),
  -- O estorno aponta para movimentação da mesma organização, unidade e ingrediente.
  constraint stock_movements_reverses_fk foreign key (reverses_movement_id, organization_id, unit_id, ingredient_id)
    references operations.stock_movements (id, organization_id, unit_id, ingredient_id),
  -- Cada movimentação é estornada no máximo uma vez.
  constraint stock_movements_reversal_unique unique (reverses_movement_id),
  constraint stock_movements_type_check check (movement_type in (
    'RECEIPT', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT', 'LOSS', 'COUNT', 'REVERSAL')),
  constraint stock_movements_unit_check check (quantity_unit in ('MG', 'G', 'KG', 'ML', 'L', 'UNIT')),
  constraint stock_movements_quantity_check check (quantity >= 0),
  constraint stock_movements_balance_check check (balance_after >= 0),
  -- Sinal coerente com o tipo (mesma regra do domínio, repetida no banco).
  constraint stock_movements_delta_check check (
    (movement_type in ('RECEIPT', 'ADJUSTMENT_IN') and delta > 0 and quantity > 0)
    or (movement_type in ('ADJUSTMENT_OUT', 'LOSS') and delta < 0 and quantity > 0)
    or (movement_type = 'COUNT')
    or (movement_type = 'REVERSAL' and delta <> 0)),
  constraint stock_movements_reversal_check check ((movement_type = 'REVERSAL') = (reverses_movement_id is not null)),
  constraint stock_movements_reason_check check (reason is null or (char_length(reason) between 1 and 280 and reason = btrim(reason))),
  constraint stock_movements_reason_required_check check (
    movement_type not in ('ADJUSTMENT_IN', 'ADJUSTMENT_OUT', 'LOSS', 'REVERSAL') or reason is not null),
  constraint stock_movements_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create index stock_movements_unit_created_idx
  on operations.stock_movements (organization_id, unit_id, created_at desc, id desc);
create index stock_movements_ingredient_created_idx
  on operations.stock_movements (organization_id, unit_id, ingredient_id, created_at desc, id desc);

-- Idempotência própria do módulo. Escopo: organização + ator + operação + chave. A unidade
-- entra no hash da requisição.
create table operations.inventory_idempotency (
  organization_id uuid not null,
  actor_profile_id uuid not null,
  operation varchar(40) not null,
  idempotency_key varchar(80) not null,
  request_hash char(64) not null,
  resource_id uuid,
  response_status integer,
  created_at timestamptz not null,
  primary key (organization_id, actor_profile_id, operation, idempotency_key),
  constraint inventory_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{16,80}$'),
  constraint inventory_idempotency_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint inventory_idempotency_operation_check check (operation in ('RECORD_STOCK_MOVEMENT', 'REVERSE_STOCK_MOVEMENT')),
  constraint inventory_idempotency_status_check check (response_status is null or response_status between 200 and 299)
);

-- Privilégios mínimos. O livro é só inserção: sem UPDATE e sem DELETE. No saldo, UPDATE só
-- nas colunas que uma movimentação altera.
revoke all on table operations.stock_balances from public;
revoke all on table operations.stock_movements from public;
revoke all on table operations.inventory_idempotency from public;
revoke all on table operations.stock_balances from operations_app;
revoke all on table operations.stock_movements from operations_app;
revoke all on table operations.inventory_idempotency from operations_app;

grant select, insert on table operations.stock_balances to operations_app;
grant update (on_hand, last_movement_at, updated_at, version) on table operations.stock_balances to operations_app;
grant select, insert on table operations.stock_movements to operations_app;
grant select, insert on table operations.inventory_idempotency to operations_app;
grant update (resource_id, response_status) on table operations.inventory_idempotency to operations_app;

-- RLS real, por organização E unidade. Sem contexto, nenhuma linha é visível ou gravável.
-- inventory.manage grava entrada, ajustes e estorno; inventory.count grava só contagem e
-- perda. ingredients.* e catalog.* não gravam estoque.
alter table operations.stock_balances enable row level security;
alter table operations.stock_balances force row level security;
alter table operations.stock_movements enable row level security;
alter table operations.stock_movements force row level security;
alter table operations.inventory_idempotency enable row level security;
alter table operations.inventory_idempotency force row level security;

create policy stock_balances_read on operations.stock_balances
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid);
create policy stock_balances_insert on operations.stock_balances
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('inventory.manage', 'inventory.count'));
create policy stock_balances_update on operations.stock_balances
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('inventory.manage', 'inventory.count'))
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('inventory.manage', 'inventory.count'));

create policy stock_movements_read on operations.stock_movements
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid);
create policy stock_movements_insert on operations.stock_movements
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and ((current_setting('brasea.permission', true) = 'inventory.manage'
          and movement_type in ('RECEIPT', 'ADJUSTMENT_IN', 'ADJUSTMENT_OUT', 'REVERSAL'))
      or (current_setting('brasea.permission', true) = 'inventory.count'
          and movement_type in ('LOSS', 'COUNT'))));

create policy inventory_idempotency_read on operations.inventory_idempotency
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);
create policy inventory_idempotency_insert on operations.inventory_idempotency
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('inventory.manage', 'inventory.count'));
create policy inventory_idempotency_update on operations.inventory_idempotency
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('inventory.manage', 'inventory.count'))
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table operations.stock_balances is
  'Saldo de um ingrediente numa unidade de negócio, na unidade canônica (G, ML, UNIT). Nunca negativo. reserved = 0 até a ENG-020.';
comment on table operations.stock_movements is
  'Livro imutável de movimentações de estoque. Só inserção; correções por estorno (REVERSAL).';
