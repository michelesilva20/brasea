create schema if not exists operations;

revoke all on schema operations from public;
grant usage on schema operations to operations_app;

alter default privileges in schema operations
  grant select, insert, update, delete on tables to operations_app;
alter default privileges in schema operations
  grant usage, select on sequences to operations_app;

comment on schema operations is
  'Fundação de persistência do operations-service. Tabelas de negócio entram com o módulo correspondente.';
