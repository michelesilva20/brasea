revoke update on table identity.user_profiles from identity_app;
grant update (
  display_name,
  email,
  email_verified,
  status,
  updated_at,
  version
) on table identity.user_profiles to identity_app;

comment on column identity.user_profiles.external_issuer is
  'Par de autenticação. A role de runtime não recebe UPDATE nesta coluna.';
comment on column identity.user_profiles.external_subject is
  'Par de autenticação. A role de runtime não recebe UPDATE nesta coluna.';
