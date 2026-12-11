-- BRASEA-ENG-019 — Menu: cardápio por unidade de negócio. Um cardápio por unidade (P1), criado
-- vazio na primeira escrita. Seções = categorias do catálogo (P2), com ordem da unidade. Item =
-- produto do catálogo na unidade, no máximo um ativo por produto. Preço da unidade opcional (P3):
-- nulo vale o preço base do catálogo, calculado na leitura. Disponibilidade manual (P5), sem
-- estoque. Produto ou categoria arquivados somem na leitura e a configuração fica guardada (P9).
-- Sem pedido, reserva, eventos ou canais. V1–V6 intactas. Sem FK para o Identity: a unidade é
-- validada pela decisão vigente do Identity e repetida no RLS pelo GUC brasea.unit_id.

-- Versão da estrutura do cardápio da unidade (inclusão, remoção e ordem): ETag de PUT …/order.
create table operations.menus (
  organization_id uuid not null,
  unit_id uuid not null,
  version bigint not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  primary key (organization_id, unit_id),
  constraint menus_version_check check (version >= 0),
  constraint menus_dates_check check (updated_at >= created_at)
);

create table operations.menu_sections (
  organization_id uuid not null,
  unit_id uuid not null,
  category_id uuid not null,
  position integer not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  primary key (organization_id, unit_id, category_id),
  constraint menu_sections_menu_fk foreign key (organization_id, unit_id)
    references operations.menus (organization_id, unit_id),
  constraint menu_sections_category_fk foreign key (category_id, organization_id)
    references operations.product_categories (id, organization_id),
  constraint menu_sections_position_check check (position >= 0),
  constraint menu_sections_dates_check check (updated_at >= created_at)
);

create table operations.menu_items (
  id uuid primary key,
  organization_id uuid not null,
  unit_id uuid not null,
  product_id uuid not null,
  position integer not null,
  unit_price_amount numeric(8, 2),
  unit_price_currency char(3),
  availability varchar(16) not null,
  pause_reason varchar(120),
  removed boolean not null default false,
  removed_at timestamptz,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint menu_items_scope unique (id, organization_id, unit_id),
  constraint menu_items_menu_fk foreign key (organization_id, unit_id)
    references operations.menus (organization_id, unit_id),
  constraint menu_items_product_fk foreign key (product_id, organization_id)
    references operations.products (id, organization_id),
  constraint menu_items_position_check check (position >= 0),
  -- Mesma faixa e moeda do preço base do catálogo (V2). Nunca arredondado.
  constraint menu_items_price_check check (
    (unit_price_amount is null and unit_price_currency is null)
    or (unit_price_amount >= 0.01 and unit_price_amount <= 999999.99 and unit_price_currency = 'BRL')),
  constraint menu_items_availability_check check (availability in ('AVAILABLE', 'PAUSED')),
  constraint menu_items_reason_check check (
    pause_reason is null
    or (availability = 'PAUSED' and char_length(pause_reason) between 1 and 120 and pause_reason = btrim(pause_reason))),
  constraint menu_items_removed_check check (removed = (removed_at is not null)),
  constraint menu_items_version_check check (version >= 0),
  constraint menu_items_dates_check check (updated_at >= created_at)
);

-- No máximo um item não removido por produto e unidade.
create unique index menu_items_product_unique
  on operations.menu_items (organization_id, unit_id, product_id)
  where not removed;
create index menu_items_unit_idx on operations.menu_items (organization_id, unit_id, removed, position);
create index menu_items_product_idx on operations.menu_items (organization_id, product_id) where not removed;

-- Auditoria local e transacional. Sem tokens e sem payload completo.
create table operations.menu_audit (
  id uuid primary key,
  organization_id uuid not null,
  unit_id uuid not null,
  actor_profile_id uuid not null,
  entity_type varchar(16) not null,
  entity_id uuid not null,
  action varchar(32) not null,
  changed_fields text[] not null,
  correlation_id varchar(64),
  occurred_at timestamptz not null,
  constraint menu_audit_entity_check check (entity_type in ('MENU', 'MENU_ITEM')),
  constraint menu_audit_action_check check (action in (
    'MENU_ITEM_ADDED', 'MENU_ITEM_PRICE_CHANGED', 'MENU_ITEM_PAUSED', 'MENU_ITEM_RESUMED',
    'MENU_ITEM_REMOVED', 'MENU_REORDERED')),
  constraint menu_audit_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create index menu_audit_entity_idx on operations.menu_audit (organization_id, unit_id, entity_id, occurred_at);

-- Idempotência própria do módulo. Escopo: organização + ator + operação + chave. A unidade e o
-- item entram no hash da requisição.
create table operations.menu_idempotency (
  organization_id uuid not null,
  actor_profile_id uuid not null,
  operation varchar(40) not null,
  idempotency_key varchar(80) not null,
  request_hash char(64) not null,
  resource_id uuid,
  response_status integer,
  created_at timestamptz not null,
  primary key (organization_id, actor_profile_id, operation, idempotency_key),
  constraint menu_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{16,80}$'),
  constraint menu_idempotency_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint menu_idempotency_operation_check check (operation in (
    'ADD_MENU_ITEMS', 'PAUSE_MENU_ITEM', 'RESUME_MENU_ITEM', 'REMOVE_MENU_ITEM')),
  constraint menu_idempotency_status_check check (response_status is null or response_status between 200 and 299)
);

-- Item novo só de produto ativo em categoria ativa (corrida "arquivar produto × incluir", como na
-- V2). Roda como invocador e respeita RLS. Sem FOR SHARE, pelo mesmo motivo da V5: bloquear a
-- linha exigiria catalog.manage. A leitura esconde o item se o arquivamento vencer a corrida.
create function operations.menu_item_product_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
declare
  product_status varchar(16);
  category_status varchar(16);
begin
  select p.status, c.status into product_status, category_status
    from operations.products p
    join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
   where p.id = new.product_id and p.organization_id = new.organization_id;
  if product_status is null then
    raise exception using errcode = 'P0001', message = 'PRODUCT_NOT_FOUND';
  end if;
  if product_status <> 'ACTIVE' then
    raise exception using errcode = 'P0001', message = 'PRODUCT_ARCHIVED';
  end if;
  if category_status <> 'ACTIVE' then
    raise exception using errcode = 'P0001', message = 'CATEGORY_ARCHIVED';
  end if;
  return new;
end;
$$;

-- menu.availability só muda disponibilidade e motivo (P8). As outras colunas exigem menu.manage.
-- Item removido não volta: incluir de novo cria outro item.
create function operations.menu_item_update_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
begin
  if old.removed then
    raise exception using errcode = 'P0001', message = 'MENU_ITEM_NOT_FOUND';
  end if;
  if current_setting('brasea.permission', true) = 'menu.availability'
     and (new.position is distinct from old.position
       or new.unit_price_amount is distinct from old.unit_price_amount
       or new.unit_price_currency is distinct from old.unit_price_currency
       or new.removed is distinct from old.removed
       or new.removed_at is distinct from old.removed_at) then
    raise exception using errcode = '42501', message = 'MENU_AVAILABILITY_SCOPE';
  end if;
  return new;
end;
$$;

create trigger menu_items_product_guard
  before insert on operations.menu_items
  for each row execute function operations.menu_item_product_guard();

create trigger menu_items_update_guard
  before update on operations.menu_items
  for each row execute function operations.menu_item_update_guard();

revoke all on function operations.menu_item_product_guard() from public;
revoke all on function operations.menu_item_update_guard() from public;
grant execute on function operations.menu_item_product_guard() to operations_app;
grant execute on function operations.menu_item_update_guard() to operations_app;

-- Privilégios mínimos. Sem DELETE. UPDATE só nas colunas mutáveis.
revoke all on table operations.menus from public;
revoke all on table operations.menu_sections from public;
revoke all on table operations.menu_items from public;
revoke all on table operations.menu_audit from public;
revoke all on table operations.menu_idempotency from public;
revoke all on table operations.menus from operations_app;
revoke all on table operations.menu_sections from operations_app;
revoke all on table operations.menu_items from operations_app;
revoke all on table operations.menu_audit from operations_app;
revoke all on table operations.menu_idempotency from operations_app;

grant select, insert on table operations.menus to operations_app;
grant update (version, updated_at) on table operations.menus to operations_app;
grant select, insert on table operations.menu_sections to operations_app;
grant update (position, updated_at) on table operations.menu_sections to operations_app;
grant select, insert on table operations.menu_items to operations_app;
grant update (position, unit_price_amount, unit_price_currency, availability, pause_reason, removed, removed_at,
  updated_at, version) on table operations.menu_items to operations_app;
grant select, insert on table operations.menu_audit to operations_app;
grant select, insert on table operations.menu_idempotency to operations_app;
grant update (resource_id, response_status) on table operations.menu_idempotency to operations_app;

-- RLS real, por organização E unidade. Sem contexto, nenhuma linha é visível ou gravável.
-- Leitura sem unidade só com menu.read: o Identity só concede esse escopo ao OWNER (presença
-- do produto nas unidades). menu.manage grava estrutura e preço; menu.availability, só a
-- disponibilidade (o gatilho acima restringe as colunas).
alter table operations.menus enable row level security;
alter table operations.menus force row level security;
alter table operations.menu_sections enable row level security;
alter table operations.menu_sections force row level security;
alter table operations.menu_items enable row level security;
alter table operations.menu_items force row level security;
alter table operations.menu_audit enable row level security;
alter table operations.menu_audit force row level security;
alter table operations.menu_idempotency enable row level security;
alter table operations.menu_idempotency force row level security;

create policy menus_read on operations.menus
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid);
create policy menus_insert on operations.menus
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage');
create policy menus_update on operations.menus
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage');

create policy menu_sections_read on operations.menu_sections
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid);
create policy menu_sections_insert on operations.menu_sections
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage');
create policy menu_sections_update on operations.menu_sections
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage');

create policy menu_items_read on operations.menu_items
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and (unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
      or (nullif(current_setting('brasea.unit_id', true), '') is null
        and current_setting('brasea.permission', true) = 'menu.read')));
create policy menu_items_insert on operations.menu_items
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'menu.manage');
create policy menu_items_update on operations.menu_items
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('menu.manage', 'menu.availability'))
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('menu.manage', 'menu.availability'));

create policy menu_audit_read on operations.menu_audit
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid);
create policy menu_audit_insert on operations.menu_audit
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and unit_id = nullif(current_setting('brasea.unit_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('menu.manage', 'menu.availability'));

create policy menu_idempotency_read on operations.menu_idempotency
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);
create policy menu_idempotency_insert on operations.menu_idempotency
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('menu.manage', 'menu.availability'));
create policy menu_idempotency_update on operations.menu_idempotency
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) in ('menu.manage', 'menu.availability'))
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table operations.menus is
  'Cardápio de uma unidade de negócio. version conta as mudanças de estrutura (inclusão, remoção e ordem).';
comment on table operations.menu_sections is
  'Ordem das categorias do catálogo no cardápio da unidade.';
comment on table operations.menu_items is
  'Produtos do catálogo no cardápio da unidade. Preço da unidade nulo = preço base do catálogo. Remoção lógica.';
