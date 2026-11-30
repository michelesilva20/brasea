#!/bin/sh
# Executado apenas quando o volume do PostgreSQL está vazio.
set -eu

require() {
  eval "value=\${$1:-}"
  if [ -z "$value" ]; then
    echo "Variavel obrigatoria ausente: $1" >&2
    exit 1
  fi
}

require BRASEA_IDENTITY_MIGRATOR_PASSWORD
require BRASEA_IDENTITY_APP_PASSWORD
require BRASEA_OPERATIONS_MIGRATOR_PASSWORD
require BRASEA_OPERATIONS_APP_PASSWORD
require BRASEA_PRODUCTION_MIGRATOR_PASSWORD
require BRASEA_PRODUCTION_APP_PASSWORD
require BRASEA_ANALYTICS_MIGRATOR_PASSWORD
require BRASEA_ANALYTICS_APP_PASSWORD
require BRASEA_BLOOM_MIGRATOR_PASSWORD
require BRASEA_BLOOM_APP_PASSWORD
require BRASEA_KEYCLOAK_DB_PASSWORD

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
  -v identity_migrator_password="$BRASEA_IDENTITY_MIGRATOR_PASSWORD" \
  -v identity_app_password="$BRASEA_IDENTITY_APP_PASSWORD" \
  -v operations_migrator_password="$BRASEA_OPERATIONS_MIGRATOR_PASSWORD" \
  -v operations_app_password="$BRASEA_OPERATIONS_APP_PASSWORD" \
  -v production_migrator_password="$BRASEA_PRODUCTION_MIGRATOR_PASSWORD" \
  -v production_app_password="$BRASEA_PRODUCTION_APP_PASSWORD" \
  -v analytics_migrator_password="$BRASEA_ANALYTICS_MIGRATOR_PASSWORD" \
  -v analytics_app_password="$BRASEA_ANALYTICS_APP_PASSWORD" \
  -v bloom_migrator_password="$BRASEA_BLOOM_MIGRATOR_PASSWORD" \
  -v bloom_app_password="$BRASEA_BLOOM_APP_PASSWORD" \
  -v keycloak_db_password="$BRASEA_KEYCLOAK_DB_PASSWORD" <<'SQL'
create role identity_migrator login password :'identity_migrator_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create role identity_app login password :'identity_app_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create database brasea_identity owner identity_migrator;
revoke all on database brasea_identity from public;
grant connect on database brasea_identity to identity_app;

create role operations_migrator login password :'operations_migrator_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create role operations_app login password :'operations_app_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create database brasea_operations owner operations_migrator;
revoke all on database brasea_operations from public;
grant connect on database brasea_operations to operations_app;

create role production_migrator login password :'production_migrator_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create role production_app login password :'production_app_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create database brasea_production owner production_migrator;
revoke all on database brasea_production from public;
grant connect on database brasea_production to production_app;

create role analytics_migrator login password :'analytics_migrator_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create role analytics_app login password :'analytics_app_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create database brasea_analytics owner analytics_migrator;
revoke all on database brasea_analytics from public;
grant connect on database brasea_analytics to analytics_app;

create role bloom_migrator login password :'bloom_migrator_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create role bloom_app login password :'bloom_app_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create database brasea_bloom owner bloom_migrator;
revoke all on database brasea_bloom from public;
grant connect on database brasea_bloom to bloom_app;

create role keycloak login password :'keycloak_db_password' nosuperuser nobypassrls nocreatedb nocreaterole;
create database keycloak owner keycloak;
revoke all on database keycloak from public;
SQL
