-- BRASEA-ENG-014 — Catalog: categorias e produtos comercializáveis da organização.
-- O catálogo pertence à organização (tenant). Não há business_unit_id: o catálogo é
-- compartilhado pelas unidades e a decisão de leitura por unidade fica no Identity.
-- Sem FK para o Identity (outro serviço, outro banco).

create table operations.product_categories (
  id uuid primary key,
  organization_id uuid not null,
  name varchar(80) not null,
  name_key varchar(80) not null,
  description varchar(500),
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint product_categories_id_organization unique (id, organization_id),
  constraint product_categories_name_unique unique (organization_id, name_key),
  constraint product_categories_status_check check (status in ('ACTIVE', 'ARCHIVED')),
  constraint product_categories_name_check check (char_length(name) between 2 and 80 and name = btrim(name)),
  constraint product_categories_name_key_check check (char_length(name_key) between 2 and 80),
  constraint product_categories_description_check check (description is null or char_length(description) between 1 and 500),
  constraint product_categories_version_check check (version >= 0),
  constraint product_categories_dates_check check (updated_at >= created_at)
);

create index product_categories_status_idx on operations.product_categories (organization_id, status, name_key);

create table operations.products (
  id uuid primary key,
  organization_id uuid not null,
  category_id uuid not null,
  name varchar(120) not null,
  description varchar(500),
  sku varchar(32) not null,
  base_price_amount numeric(8, 2) not null,
  base_price_currency char(3) not null,
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  -- A FK composta impede associar categoria de outra organização.
  constraint products_category_fk foreign key (category_id, organization_id)
    references operations.product_categories (id, organization_id),
  constraint products_sku_unique unique (organization_id, sku),
  constraint products_sku_check check (sku ~ '^[A-Z0-9]([A-Z0-9._-]{0,30}[A-Z0-9])?$'),
  constraint products_name_check check (char_length(name) between 2 and 120 and name = btrim(name)),
  constraint products_description_check check (description is null or char_length(description) between 1 and 500),
  constraint products_price_check check (base_price_amount >= 0.01 and base_price_amount <= 999999.99),
  constraint products_currency_check check (base_price_currency in ('BRL')),
  constraint products_status_check check (status in ('ACTIVE', 'ARCHIVED')),
  constraint products_version_check check (version >= 0),
  constraint products_dates_check check (updated_at >= created_at)
);

create index products_name_idx on operations.products (organization_id, lower(name));
create index products_category_status_idx on operations.products (organization_id, category_id, status);
create index products_status_updated_idx on operations.products (organization_id, status, updated_at desc, id);

-- Auditoria local e transacional. Sem tokens e sem payload completo.
create table operations.catalog_audit (
  id uuid primary key,
  organization_id uuid not null,
  actor_profile_id uuid not null,
  entity_type varchar(16) not null,
  entity_id uuid not null,
  action varchar(32) not null,
  changed_fields text[] not null,
  correlation_id varchar(64),
  occurred_at timestamptz not null,
  constraint catalog_audit_entity_check check (entity_type in ('PRODUCT', 'CATEGORY')),
  constraint catalog_audit_action_check check (action in (
    'PRODUCT_CREATED', 'PRODUCT_UPDATED', 'PRODUCT_ARCHIVED', 'PRODUCT_REACTIVATED',
    'CATEGORY_CREATED', 'CATEGORY_UPDATED', 'CATEGORY_ARCHIVED', 'CATEGORY_REACTIVATED')),
  constraint catalog_audit_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create index catalog_audit_entity_idx on operations.catalog_audit (organization_id, entity_id, occurred_at);

-- Idempotência durável. Escopo: organização + ator + operação + chave.
-- A linha é reivindicada no início da transação; se a criação falhar, o rollback a descarta.
create table operations.catalog_idempotency (
  organization_id uuid not null,
  actor_profile_id uuid not null,
  operation varchar(40) not null,
  idempotency_key varchar(80) not null,
  request_hash char(64) not null,
  resource_id uuid,
  response_status integer,
  created_at timestamptz not null,
  primary key (organization_id, actor_profile_id, operation, idempotency_key),
  constraint catalog_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{16,80}$'),
  constraint catalog_idempotency_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint catalog_idempotency_operation_check check (operation in ('CREATE_PRODUCT', 'CREATE_CATEGORY')),
  constraint catalog_idempotency_status_check check (response_status is null or response_status between 200 and 299)
);

-- Invariante entre agregados, protegida também no banco (corrida entre arquivar
-- a categoria e associar produto). Os gatilhos rodam como invocador e respeitam RLS.
create function operations.catalog_product_category_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
declare
  category_status varchar(16);
begin
  if new.status = 'ACTIVE'
     and (tg_op = 'INSERT' or new.category_id is distinct from old.category_id or old.status <> 'ACTIVE') then
    select c.status into category_status
      from operations.product_categories c
     where c.id = new.category_id and c.organization_id = new.organization_id
       for share;
    if category_status is null then
      raise exception using errcode = 'P0001', message = 'CATEGORY_NOT_FOUND';
    end if;
    if category_status <> 'ACTIVE' then
      raise exception using errcode = 'P0001', message = 'CATEGORY_ARCHIVED';
    end if;
  end if;
  return new;
end;
$$;

create function operations.catalog_category_archive_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
begin
  if new.status = 'ARCHIVED' and old.status <> 'ARCHIVED' then
    if exists (
      select 1 from operations.products p
       where p.category_id = new.id and p.organization_id = new.organization_id and p.status = 'ACTIVE') then
      raise exception using errcode = 'P0001', message = 'CATEGORY_IN_USE';
    end if;
  end if;
  return new;
end;
$$;

create trigger products_category_guard
  before insert or update on operations.products
  for each row execute function operations.catalog_product_category_guard();

create trigger product_categories_archive_guard
  before update on operations.product_categories
  for each row execute function operations.catalog_category_archive_guard();

revoke all on function operations.catalog_product_category_guard() from public;
revoke all on function operations.catalog_category_archive_guard() from public;
grant execute on function operations.catalog_product_category_guard() to operations_app;
grant execute on function operations.catalog_category_archive_guard() to operations_app;

-- Privilégios mínimos. Sem DELETE. UPDATE só nas colunas mutáveis: id, organization_id
-- e created_at não podem ser alterados pela role de runtime.
revoke all on table operations.product_categories from public;
revoke all on table operations.products from public;
revoke all on table operations.catalog_audit from public;
revoke all on table operations.catalog_idempotency from public;
revoke all on table operations.product_categories from operations_app;
revoke all on table operations.products from operations_app;
revoke all on table operations.catalog_audit from operations_app;
revoke all on table operations.catalog_idempotency from operations_app;

grant select, insert on table operations.product_categories to operations_app;
grant update (name, name_key, description, status, updated_at, version)
  on table operations.product_categories to operations_app;
grant select, insert on table operations.products to operations_app;
grant update (category_id, name, description, sku, base_price_amount, base_price_currency, status, updated_at, version)
  on table operations.products to operations_app;
grant select, insert on table operations.catalog_audit to operations_app;
grant select, insert on table operations.catalog_idempotency to operations_app;
grant update (resource_id, response_status) on table operations.catalog_idempotency to operations_app;

-- RLS real. GUCs transaction-local definidos pela aplicação somente depois da decisão
-- do Identity. Não são autenticação. Sem contexto, nenhuma linha é visível ou gravável.
alter table operations.product_categories enable row level security;
alter table operations.product_categories force row level security;
alter table operations.products enable row level security;
alter table operations.products force row level security;
alter table operations.catalog_audit enable row level security;
alter table operations.catalog_audit force row level security;
alter table operations.catalog_idempotency enable row level security;
alter table operations.catalog_idempotency force row level security;

create policy product_categories_read on operations.product_categories
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy product_categories_insert on operations.product_categories
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage');
create policy product_categories_update on operations.product_categories
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage');

create policy products_read on operations.products
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy products_insert on operations.products
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage');
create policy products_update on operations.products
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage');

create policy catalog_audit_read on operations.catalog_audit
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy catalog_audit_insert on operations.catalog_audit
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage');

create policy catalog_idempotency_read on operations.catalog_idempotency
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);
create policy catalog_idempotency_insert on operations.catalog_idempotency
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage');
create policy catalog_idempotency_update on operations.catalog_idempotency
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'catalog.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table operations.products is
  'Produtos comercializáveis da organização. Preço base de catálogo, sem custo, estoque ou receita.';
comment on table operations.product_categories is
  'Categorias de produtos comercializáveis da organização. Sem hierarquia.';
