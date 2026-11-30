alter table identity.memberships
  add column version bigint not null default 0;

alter table identity.memberships
  add constraint memberships_version_check check (version >= 0);

alter table identity.memberships drop constraint memberships_role_check;
alter table identity.memberships
  add constraint memberships_role_check check (role in ('OWNER', 'MANAGER', 'CASHIER', 'KITCHEN'));

alter table identity.memberships drop constraint memberships_status_check;
alter table identity.memberships
  add constraint memberships_status_check check (status in ('ACTIVE', 'INACTIVE', 'SUSPENDED'));

alter table identity.memberships
  add constraint memberships_organization_id_key unique (organization_id, id);

alter table identity.business_units
  add constraint business_units_organization_id_key unique (organization_id, id);

alter table identity.organization_audit
  add column membership_id uuid;

alter table identity.organization_audit drop constraint organization_audit_event_check;
alter table identity.organization_audit
  add constraint organization_audit_event_check check (event_type in (
    'ORGANIZATION_CREATED',
    'ORGANIZATION_UPDATED',
    'BUSINESS_UNIT_CREATED',
    'BUSINESS_UNIT_UPDATED',
    'OWNER_MEMBERSHIP_CREATED',
    'MEMBERSHIP_CREATED',
    'MEMBERSHIP_ROLE_CHANGED',
    'MEMBERSHIP_SUSPENDED',
    'MEMBERSHIP_REACTIVATED',
    'UNIT_ASSIGNMENTS_CHANGED'));

create table identity.unit_assignments (
  membership_id uuid not null,
  organization_id uuid not null,
  business_unit_id uuid not null,
  created_at timestamptz not null,
  primary key (membership_id, business_unit_id),
  constraint unit_assignments_member_fkey
    foreign key (organization_id, membership_id) references identity.memberships (organization_id, id),
  constraint unit_assignments_unit_fkey
    foreign key (organization_id, business_unit_id) references identity.business_units (organization_id, id)
);

create index unit_assignments_organization_idx on identity.unit_assignments (organization_id);

revoke all on table identity.unit_assignments from public;
grant select, insert, delete on table identity.unit_assignments to identity_app;
grant update (role, status, updated_at, version) on table identity.memberships to identity_app;

alter table identity.unit_assignments enable row level security;
alter table identity.unit_assignments force row level security;

drop policy memberships_select on identity.memberships;
create policy memberships_select on identity.memberships
  for select to identity_app
  using (
    user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    or current_setting('brasea.member_admin', true) = organization_id::text
    or current_setting('brasea.member_read', true) = organization_id::text
  );

create policy memberships_insert_subordinate on identity.memberships
  for insert to identity_app
  with check (
    current_setting('brasea.member_admin', true) = organization_id::text
    and current_setting('brasea.bootstrap', true) is distinct from 'organization'
    and role in ('MANAGER', 'CASHIER', 'KITCHEN')
    and status = 'ACTIVE'
    and user_profile_id <> nullif(current_setting('brasea.profile_id', true), '')::uuid
  );

create policy memberships_update on identity.memberships
  for update to identity_app
  using (
    current_setting('brasea.member_admin', true) = organization_id::text
    and role <> 'OWNER'
  )
  with check (
    current_setting('brasea.member_admin', true) = organization_id::text
    and role in ('MANAGER', 'CASHIER', 'KITCHEN')
  );

create policy unit_assignments_select on identity.unit_assignments
  for select to identity_app
  using (
    current_setting('brasea.member_admin', true) = organization_id::text
    or current_setting('brasea.member_read', true) = organization_id::text
    or exists (
      select 1 from identity.memberships member
      where member.id = unit_assignments.membership_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
    )
  );

create policy unit_assignments_insert on identity.unit_assignments
  for insert to identity_app
  with check (current_setting('brasea.member_admin', true) = organization_id::text);

create policy unit_assignments_delete on identity.unit_assignments
  for delete to identity_app
  using (current_setting('brasea.member_admin', true) = organization_id::text);

drop policy business_units_select on identity.business_units;
create policy business_units_select on identity.business_units
  for select to identity_app
  using (
    exists (
      select 1 from identity.memberships member
      where member.organization_id = business_units.organization_id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.role = 'OWNER'
        and member.status = 'ACTIVE'
    )
    or exists (
      select 1 from identity.unit_assignments assignment
      join identity.memberships member on member.id = assignment.membership_id
      where assignment.business_unit_id = business_units.id
        and member.user_profile_id = nullif(current_setting('brasea.profile_id', true), '')::uuid
        and member.status = 'ACTIVE'
        and member.role <> 'OWNER'
    )
  );

comment on table identity.memberships is
  'Vínculo contextual. OWNER tem escopo da organização. Os demais papéis só alcançam unidades atribuídas.';
comment on table identity.unit_assignments is
  'Escopo explícito de um vínculo subordinado. Ausência de linha não concede acesso.';
