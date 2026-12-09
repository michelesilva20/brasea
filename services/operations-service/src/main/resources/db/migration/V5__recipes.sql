-- BRASEA-ENG-017 — Recipes: fichas técnicas da organização (P1), com vínculo opcional a um
-- produto do catálogo (no máximo uma ficha ativa por produto, P2), rascunho editável e versões
-- publicadas imutáveis numeradas (P3). Rendimento em porções inteiras ou numa unidade de
-- medida (P4). Itens em decimal exato, na unidade informada e na canônica (G, ML, UNIT).
-- Sem custo, fator de perda (P5), sub-receita (P6), reserva ou eventos. Recipes, Catalog e
-- Ingredients dividem o limite transacional do operations-service; nenhuma tabela de outro
-- módulo é alterada além da chave composta abaixo. Sem FK para o Identity.

-- Chave composta para que a ficha nunca aponte para produto de outra organização.
alter table operations.products
  add constraint products_id_organization unique (id, organization_id);

create table operations.recipes (
  id uuid primary key,
  organization_id uuid not null,
  name varchar(120) not null,
  name_key varchar(120) not null,
  description varchar(500),
  product_id uuid,
  status varchar(16) not null,
  -- Versão publicada corrente; nula antes da primeira publicação.
  current_version integer,
  published_at timestamptz,
  -- Rascunho: rendimento e observações aqui; itens e passos em tabelas próprias.
  draft_yield_quantity numeric(18, 6),
  draft_yield_unit varchar(8),
  draft_notes varchar(2000),
  draft_dirty boolean not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint recipes_id_organization unique (id, organization_id),
  constraint recipes_name_unique unique (organization_id, name_key),
  constraint recipes_product_fk foreign key (product_id, organization_id)
    references operations.products (id, organization_id),
  constraint recipes_status_check check (status in ('ACTIVE', 'ARCHIVED')),
  constraint recipes_name_check check (char_length(name) between 2 and 120 and name = btrim(name)),
  constraint recipes_name_key_check check (char_length(name_key) between 2 and 120),
  constraint recipes_description_check check (description is null or char_length(description) between 1 and 500),
  constraint recipes_current_version_check check (
    (current_version is null and published_at is null) or (current_version >= 1 and published_at is not null)),
  constraint recipes_draft_yield_check check (
    (draft_yield_quantity is null and draft_yield_unit is null)
    or (draft_yield_quantity > 0 and draft_yield_unit in ('PORTION', 'G', 'KG', 'ML', 'L', 'UNIT')
        and (draft_yield_unit not in ('PORTION', 'UNIT') or draft_yield_quantity = trunc(draft_yield_quantity)))),
  constraint recipes_draft_notes_check check (draft_notes is null or char_length(draft_notes) between 1 and 2000),
  constraint recipes_version_check check (version >= 0),
  constraint recipes_dates_check check (updated_at >= created_at)
);

-- P2: no máximo uma ficha ATIVA por produto. Ficha arquivada libera o produto.
create unique index recipes_product_active_unique
  on operations.recipes (organization_id, product_id)
  where status = 'ACTIVE' and product_id is not null;
create index recipes_status_name_idx on operations.recipes (organization_id, status, name_key, id);
create index recipes_status_updated_idx on operations.recipes (organization_id, status, updated_at desc, id);

-- Itens do rascunho. Substituídos por inteiro a cada gravação (DELETE + INSERT do rascunho).
create table operations.recipe_draft_items (
  organization_id uuid not null,
  recipe_id uuid not null,
  position smallint not null,
  ingredient_id uuid not null,
  quantity numeric(18, 6) not null,
  quantity_unit varchar(8) not null,
  canonical_quantity numeric(21, 6) not null,
  primary key (recipe_id, position),
  constraint recipe_draft_items_ingredient_unique unique (recipe_id, ingredient_id),
  constraint recipe_draft_items_recipe_fk foreign key (recipe_id, organization_id)
    references operations.recipes (id, organization_id),
  constraint recipe_draft_items_ingredient_fk foreign key (ingredient_id, organization_id)
    references operations.ingredients (id, organization_id),
  constraint recipe_draft_items_position_check check (position between 0 and 99),
  constraint recipe_draft_items_unit_check check (quantity_unit in ('MG', 'G', 'KG', 'ML', 'L', 'UNIT')),
  constraint recipe_draft_items_quantity_check check (quantity > 0 and canonical_quantity > 0),
  constraint recipe_draft_items_count_check check (quantity_unit <> 'UNIT' or quantity = trunc(quantity))
);

create table operations.recipe_draft_steps (
  organization_id uuid not null,
  recipe_id uuid not null,
  position smallint not null,
  instruction varchar(1000) not null,
  primary key (recipe_id, position),
  constraint recipe_draft_steps_recipe_fk foreign key (recipe_id, organization_id)
    references operations.recipes (id, organization_id),
  constraint recipe_draft_steps_position_check check (position between 0 and 49),
  constraint recipe_draft_steps_instruction_check check (char_length(instruction) between 1 and 1000)
);

-- Versões publicadas: imutáveis. A role de runtime só tem SELECT e INSERT (ver grants).
create table operations.recipe_versions (
  organization_id uuid not null,
  recipe_id uuid not null,
  number integer not null,
  yield_quantity numeric(18, 6) not null,
  yield_unit varchar(8) not null,
  notes varchar(2000),
  published_at timestamptz not null,
  published_by uuid not null,
  correlation_id varchar(64),
  primary key (recipe_id, number),
  constraint recipe_versions_scope unique (recipe_id, number, organization_id),
  constraint recipe_versions_recipe_fk foreign key (recipe_id, organization_id)
    references operations.recipes (id, organization_id),
  constraint recipe_versions_number_check check (number >= 1),
  constraint recipe_versions_yield_check check (
    yield_quantity > 0 and yield_unit in ('PORTION', 'G', 'KG', 'ML', 'L', 'UNIT')
    and (yield_unit not in ('PORTION', 'UNIT') or yield_quantity = trunc(yield_quantity))),
  constraint recipe_versions_notes_check check (notes is null or char_length(notes) between 1 and 2000),
  constraint recipe_versions_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create index recipe_versions_recipe_idx on operations.recipe_versions (organization_id, recipe_id, number desc);

create table operations.recipe_version_items (
  organization_id uuid not null,
  recipe_id uuid not null,
  version_number integer not null,
  position smallint not null,
  ingredient_id uuid not null,
  quantity numeric(18, 6) not null,
  quantity_unit varchar(8) not null,
  canonical_quantity numeric(21, 6) not null,
  primary key (recipe_id, version_number, position),
  constraint recipe_version_items_ingredient_unique unique (recipe_id, version_number, ingredient_id),
  constraint recipe_version_items_version_fk foreign key (recipe_id, version_number, organization_id)
    references operations.recipe_versions (recipe_id, number, organization_id),
  constraint recipe_version_items_ingredient_fk foreign key (ingredient_id, organization_id)
    references operations.ingredients (id, organization_id),
  constraint recipe_version_items_position_check check (position between 0 and 99),
  constraint recipe_version_items_unit_check check (quantity_unit in ('MG', 'G', 'KG', 'ML', 'L', 'UNIT')),
  constraint recipe_version_items_quantity_check check (quantity > 0 and canonical_quantity > 0),
  constraint recipe_version_items_count_check check (quantity_unit <> 'UNIT' or quantity = trunc(quantity))
);

create table operations.recipe_version_steps (
  organization_id uuid not null,
  recipe_id uuid not null,
  version_number integer not null,
  position smallint not null,
  instruction varchar(1000) not null,
  primary key (recipe_id, version_number, position),
  constraint recipe_version_steps_version_fk foreign key (recipe_id, version_number, organization_id)
    references operations.recipe_versions (recipe_id, number, organization_id),
  constraint recipe_version_steps_position_check check (position between 0 and 49),
  constraint recipe_version_steps_instruction_check check (char_length(instruction) between 1 and 1000)
);

-- Auditoria local e transacional. Sem tokens e sem payload completo.
create table operations.recipe_audit (
  id uuid primary key,
  organization_id uuid not null,
  actor_profile_id uuid not null,
  entity_type varchar(24) not null,
  entity_id uuid not null,
  action varchar(40) not null,
  changed_fields text[] not null,
  version_number integer,
  correlation_id varchar(64),
  occurred_at timestamptz not null,
  constraint recipe_audit_entity_check check (entity_type in ('RECIPE')),
  constraint recipe_audit_action_check check (action in (
    'RECIPE_CREATED', 'RECIPE_UPDATED', 'RECIPE_ARCHIVED', 'RECIPE_RESTORED', 'RECIPE_DRAFT_SAVED',
    'RECIPE_VERSION_PUBLISHED')),
  constraint recipe_audit_correlation_check check (correlation_id is null or correlation_id ~ '^[A-Za-z0-9-]{1,64}$')
);

create index recipe_audit_entity_idx on operations.recipe_audit (organization_id, entity_id, occurred_at);

-- Idempotência própria do módulo. resource_number guarda o número da versão publicada.
create table operations.recipe_idempotency (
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
  constraint recipe_idempotency_key_check check (idempotency_key ~ '^[A-Za-z0-9_-]{16,80}$'),
  constraint recipe_idempotency_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint recipe_idempotency_operation_check check (operation in ('CREATE_RECIPE', 'PUBLISH_RECIPE_VERSION')),
  constraint recipe_idempotency_status_check check (response_status is null or response_status between 200 and 299)
);

-- Invariantes entre módulos, protegidas também no banco. Os gatilhos rodam como invocador
-- e respeitam RLS (produtos e ingredientes são legíveis na própria organização). Sem FOR
-- SHARE: com RLS, bloquear a linha exigiria a política de UPDATE do outro módulo
-- (catalog.manage, ingredients.manage), que recipes.manage não concede. Uma corrida entre
-- arquivar o produto/ingrediente e salvar a ficha não é bloqueada aqui; a próxima gravação
-- ou publicação recusa o item arquivado.

-- Produto vinculado a ficha ativa precisa estar ativo.
create function operations.recipe_product_guard() returns trigger
language plpgsql
set search_path = pg_catalog, operations
as $$
declare
  product_status varchar(16);
begin
  if new.status = 'ACTIVE' and new.product_id is not null
     and (tg_op = 'INSERT' or new.product_id is distinct from old.product_id or old.status <> 'ACTIVE') then
    select p.status into product_status
      from operations.products p
     where p.id = new.product_id and p.organization_id = new.organization_id;
    if product_status is null then
      raise exception using errcode = 'P0001', message = 'PRODUCT_NOT_FOUND';
    end if;
    if product_status <> 'ACTIVE' then
      raise exception using errcode = 'P0001', message = 'PRODUCT_ARCHIVED';
    end if;
  end if;
  return new;
end;
$$;

-- Item novo (rascunho ou versão) usa ingrediente ativo e unidade da dimensão dele (P7).
create function operations.recipe_item_guard() returns trigger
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

create trigger recipes_product_guard
  before insert or update on operations.recipes
  for each row execute function operations.recipe_product_guard();

create trigger recipe_draft_items_guard
  before insert on operations.recipe_draft_items
  for each row execute function operations.recipe_item_guard();

create trigger recipe_version_items_guard
  before insert on operations.recipe_version_items
  for each row execute function operations.recipe_item_guard();

revoke all on function operations.recipe_product_guard() from public;
revoke all on function operations.recipe_item_guard() from public;
grant execute on function operations.recipe_product_guard() to operations_app;
grant execute on function operations.recipe_item_guard() to operations_app;

-- Privilégios mínimos. Sem DELETE em fichas, versões, auditoria e idempotência. O rascunho
-- (itens e passos) aceita DELETE porque é substituído por inteiro. Versões publicadas, itens
-- e passos publicados: só SELECT e INSERT, nunca UPDATE ou DELETE (imutáveis, P3).
revoke all on table operations.recipes from public;
revoke all on table operations.recipe_draft_items from public;
revoke all on table operations.recipe_draft_steps from public;
revoke all on table operations.recipe_versions from public;
revoke all on table operations.recipe_version_items from public;
revoke all on table operations.recipe_version_steps from public;
revoke all on table operations.recipe_audit from public;
revoke all on table operations.recipe_idempotency from public;
revoke all on table operations.recipes from operations_app;
revoke all on table operations.recipe_draft_items from operations_app;
revoke all on table operations.recipe_draft_steps from operations_app;
revoke all on table operations.recipe_versions from operations_app;
revoke all on table operations.recipe_version_items from operations_app;
revoke all on table operations.recipe_version_steps from operations_app;
revoke all on table operations.recipe_audit from operations_app;
revoke all on table operations.recipe_idempotency from operations_app;

grant select, insert on table operations.recipes to operations_app;
grant update (name, name_key, description, product_id, status, current_version, published_at, draft_yield_quantity,
              draft_yield_unit, draft_notes, draft_dirty, updated_at, version)
  on table operations.recipes to operations_app;
grant select, insert, delete on table operations.recipe_draft_items to operations_app;
grant select, insert, delete on table operations.recipe_draft_steps to operations_app;
grant select, insert on table operations.recipe_versions to operations_app;
grant select, insert on table operations.recipe_version_items to operations_app;
grant select, insert on table operations.recipe_version_steps to operations_app;
grant select, insert on table operations.recipe_audit to operations_app;
grant select, insert on table operations.recipe_idempotency to operations_app;
grant update (resource_id, resource_number, response_status) on table operations.recipe_idempotency to operations_app;

-- RLS real. Leitura por organização (qualquer permissão já decidida pelo Identity para a
-- organização); escrita só com recipes.manage. Sem contexto, nada é visível ou gravável.
alter table operations.recipes enable row level security;
alter table operations.recipes force row level security;
alter table operations.recipe_draft_items enable row level security;
alter table operations.recipe_draft_items force row level security;
alter table operations.recipe_draft_steps enable row level security;
alter table operations.recipe_draft_steps force row level security;
alter table operations.recipe_versions enable row level security;
alter table operations.recipe_versions force row level security;
alter table operations.recipe_version_items enable row level security;
alter table operations.recipe_version_items force row level security;
alter table operations.recipe_version_steps enable row level security;
alter table operations.recipe_version_steps force row level security;
alter table operations.recipe_audit enable row level security;
alter table operations.recipe_audit force row level security;
alter table operations.recipe_idempotency enable row level security;
alter table operations.recipe_idempotency force row level security;

create policy recipes_read on operations.recipes
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipes_insert on operations.recipes
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');
create policy recipes_update on operations.recipes
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_draft_items_read on operations.recipe_draft_items
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipe_draft_items_insert on operations.recipe_draft_items
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');
create policy recipe_draft_items_delete on operations.recipe_draft_items
  for delete to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_draft_steps_read on operations.recipe_draft_steps
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipe_draft_steps_insert on operations.recipe_draft_steps
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');
create policy recipe_draft_steps_delete on operations.recipe_draft_steps
  for delete to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_versions_read on operations.recipe_versions
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipe_versions_insert on operations.recipe_versions
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and published_by = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_version_items_read on operations.recipe_version_items
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipe_version_items_insert on operations.recipe_version_items
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_version_steps_read on operations.recipe_version_steps
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipe_version_steps_insert on operations.recipe_version_steps
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_audit_read on operations.recipe_audit
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid);
create policy recipe_audit_insert on operations.recipe_audit
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');

create policy recipe_idempotency_read on operations.recipe_idempotency
  for select to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);
create policy recipe_idempotency_insert on operations.recipe_idempotency
  for insert to operations_app
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage');
create policy recipe_idempotency_update on operations.recipe_idempotency
  for update to operations_app
  using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.permission', true) = 'recipes.manage')
  with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid
    and actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table operations.recipes is
  'Fichas técnicas da organização: cabeçalho, produto opcional (uma ficha ativa por produto) e rascunho. Sem custo.';
comment on table operations.recipe_versions is
  'Versões publicadas e imutáveis das fichas técnicas (só SELECT e INSERT para a role de runtime).';
comment on column operations.recipe_version_items.canonical_quantity is
  'Quantidade na unidade canônica da dimensão do ingrediente (G, ML, UNIT), convertida por fator exato.';
