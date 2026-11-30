create table identity.user_profiles (
  id uuid primary key,
  external_issuer varchar(255) not null,
  external_subject varchar(255) not null,
  display_name varchar(80) not null,
  email varchar(254),
  email_verified boolean not null,
  status varchar(16) not null,
  created_at timestamptz not null,
  updated_at timestamptz not null,
  version bigint not null,
  constraint user_profiles_external_identity_key unique (external_issuer, external_subject),
  constraint user_profiles_status_check check (status in ('ACTIVE', 'SUSPENDED')),
  constraint user_profiles_version_check check (version >= 0),
  constraint user_profiles_display_name_check check (char_length(btrim(display_name)) between 2 and 80),
  constraint user_profiles_subject_check check (char_length(external_subject) between 1 and 255),
  constraint user_profiles_issuer_check check (char_length(external_issuer) between 8 and 255),
  constraint user_profiles_time_check check (updated_at >= created_at)
);

create table identity.profile_audit (
  id uuid primary key,
  profile_id uuid not null,
  event_type varchar(32) not null,
  actor_issuer varchar(255) not null,
  actor_subject varchar(255) not null,
  correlation_id varchar(64) not null,
  changed_fields varchar(120) not null,
  occurred_at timestamptz not null,
  constraint profile_audit_event_check check (event_type in ('PROFILE_PROVISIONED', 'PROFILE_UPDATED')),
  constraint profile_audit_profile_fk foreign key (profile_id) references identity.user_profiles (id)
);

create index profile_audit_profile_idx on identity.profile_audit (profile_id, occurred_at);

revoke all on table identity.user_profiles from public;
revoke all on table identity.profile_audit from public;
grant select, insert, update on table identity.user_profiles to identity_app;
grant select, insert on table identity.profile_audit to identity_app;

comment on table identity.user_profiles is
  'Perfil de negócio da pessoa. Sem senha, token, organização ou permissão.';
