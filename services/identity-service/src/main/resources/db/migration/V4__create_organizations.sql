create table identity.organizations (
  id uuid primary key,
  display_name varchar(80) not null,
  business_type varchar(32) not null,
  status varchar(16) not null,
  country_code char(2) not null,
  default_currency char(3) not null,
  created_by_profile_id uuid not null references identity.user_profiles (id),
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint organizations_status_check check (status in ('ACTIVE', 'SUSPENDED')),
  constraint organizations_type_check check (business_type in (
    'RESTAURANT', 'BURGER_SHOP', 'PIZZERIA', 'CAFE', 'BAKERY', 'BAR', 'FOOD_TRUCK', 'DELIVERY_ONLY', 'OTHER')),
  constraint organizations_country_check check (country_code ~ '^[A-Z]{2}$'),
  constraint organizations_currency_check check (default_currency ~ '^[A-Z]{3}$'),
  constraint organizations_name_check check (char_length(btrim(display_name)) between 2 and 80),
  constraint organizations_version_check check (version >= 0),
  constraint organizations_time_check check (updated_at >= created_at)
);

create table identity.memberships (
  id uuid primary key,
  organization_id uuid not null references identity.organizations (id),
  user_profile_id uuid not null references identity.user_profiles (id),
  role varchar(16) not null,
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  constraint memberships_role_check check (role = 'OWNER'),
  constraint memberships_status_check check (status in ('ACTIVE', 'INACTIVE')),
  constraint memberships_profile_organization_key unique (organization_id, user_profile_id),
  constraint memberships_time_check check (updated_at >= created_at)
);

create index memberships_profile_idx on identity.memberships (user_profile_id);

create table identity.business_units (
  id uuid primary key,
  organization_id uuid not null references identity.organizations (id),
  display_name varchar(80) not null,
  city varchar(80),
  time_zone varchar(64) not null,
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint business_units_status_check check (status in ('ACTIVE', 'SUSPENDED')),
  constraint business_units_name_check check (char_length(btrim(display_name)) between 2 and 80),
  constraint business_units_city_check check (city is null or char_length(btrim(city)) between 2 and 80),
  constraint business_units_version_check check (version >= 0),
  constraint business_units_time_check check (updated_at >= created_at)
);

create index business_units_organization_idx on identity.business_units (organization_id);

create table identity.organization_audit (
  id uuid primary key,
  organization_id uuid not null references identity.organizations (id),
  unit_id uuid references identity.business_units (id),
  event_type varchar(40) not null,
  actor_profile_id uuid not null references identity.user_profiles (id),
  correlation_id varchar(64) not null,
  changed_fields varchar(160) not null,
  occurred_at timestamptz not null,
  constraint organization_audit_event_check check (event_type in (
    'ORGANIZATION_CREATED', 'ORGANIZATION_UPDATED', 'BUSINESS_UNIT_CREATED', 'BUSINESS_UNIT_UPDATED', 'OWNER_MEMBERSHIP_CREATED'))
);

create index organization_audit_organization_idx on identity.organization_audit (organization_id, occurred_at);

create table identity.idempotency_records (
  id uuid primary key,
  profile_id uuid not null references identity.user_profiles (id),
  operation varchar(64) not null,
  idempotency_key varchar(80) not null,
  request_hash char(64) not null,
  http_status integer not null,
  response_body text not null,
  created_at timestamptz not null,
  constraint idempotency_records_key unique (profile_id, operation, idempotency_key),
  constraint idempotency_records_hash_check check (request_hash ~ '^[0-9a-f]{64}$'),
  constraint idempotency_records_status_check check (http_status between 200 and 299)
);

revoke all on table identity.organizations from public;
revoke all on table identity.memberships from public;
revoke all on table identity.business_units from public;
revoke all on table identity.organization_audit from public;
revoke all on table identity.idempotency_records from public;

grant select, insert on table identity.organizations to identity_app;
grant update (
  display_name, business_type, status, country_code, default_currency, updated_at, version
) on table identity.organizations to identity_app;
grant select, insert on table identity.memberships to identity_app;
grant select, insert, update on table identity.business_units to identity_app;
grant select, insert on table identity.organization_audit to identity_app;
grant select, insert on table identity.idempotency_records to identity_app;

alter table identity.organizations enable row level security;
alter table identity.organizations force row level security;
alter table identity.memberships enable row level security;
alter table identity.memberships force row level security;
alter table identity.business_units enable row level security;
alter table identity.business_units force row level security;
alter table identity.organization_audit enable row level security;
alter table identity.organization_audit force row level security;
alter table identity.idempotency_records enable row level security;
alter table identity.idempotency_records force row level security;

create policy organizations_select on identity.organizations
  for select to identity_app
  using (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = organizations.id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.status = 'ACTIVE'
    )
    or (
      current_setting('brasea.bootstrap', true) = 'organization'
      and created_by_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    )
  );

create policy organizations_insert on identity.organizations
  for insert to identity_app
  with check (
    created_by_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and current_setting('brasea.bootstrap', true) = 'organization'
  );

create policy organizations_update on identity.organizations
  for update to identity_app
  using (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = organizations.id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.role = 'OWNER'
        and member.status = 'ACTIVE'
    )
  )
  with check (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = organizations.id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.role = 'OWNER'
        and member.status = 'ACTIVE'
    )
  );

create policy memberships_select on identity.memberships
  for select to identity_app
  using (user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

create policy memberships_insert on identity.memberships
  for insert to identity_app
  with check (
    user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and role = 'OWNER'
    and status = 'ACTIVE'
    and current_setting('brasea.bootstrap', true) = 'organization'
    and exists (
      select 1 from identity.organizations organization
      where organization.id = memberships.organization_id
        and organization.created_by_profile_id = user_profile_id
    )
  );

create policy business_units_select on identity.business_units
  for select to identity_app
  using (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = business_units.organization_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.status = 'ACTIVE'
    )
  );

create policy business_units_insert on identity.business_units
  for insert to identity_app
  with check (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = business_units.organization_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.role = 'OWNER'
        and member.status = 'ACTIVE'
    )
  );

create policy business_units_update on identity.business_units
  for update to identity_app
  using (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = business_units.organization_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.role = 'OWNER'
        and member.status = 'ACTIVE'
    )
  )
  with check (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = business_units.organization_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.role = 'OWNER'
        and member.status = 'ACTIVE'
    )
  );

create policy organization_audit_select on identity.organization_audit
  for select to identity_app
  using (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = organization_audit.organization_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.status = 'ACTIVE'
    )
  );

create policy organization_audit_insert on identity.organization_audit
  for insert to identity_app
  with check (
    actor_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    and exists (
      select 1 from identity.memberships member
      where member.organization_id = organization_audit.organization_id
        and member.user_profile_id = actor_profile_id
        and member.status = 'ACTIVE'
    )
  );

create policy idempotency_select on identity.idempotency_records
  for select to identity_app
  using (profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

create policy idempotency_insert on identity.idempotency_records
  for insert to identity_app
  with check (profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid);

comment on table identity.organizations is
  'Limite empresarial do tenant. Sem documento fiscal, plano ou cobrança.';
comment on table identity.memberships is
  'Vínculo entre o perfil global e uma organização. Nesta etapa somente OWNER.';
