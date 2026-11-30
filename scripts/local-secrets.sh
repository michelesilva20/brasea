#!/bin/sh
set -eu

root=$(CDPATH= cd -- "$(dirname "$0")/.." && pwd)
env_file="$root/infra/compose/.env"

if [ -f "$env_file" ]; then
  echo "Credenciais locais já existem em infra/compose/.env. O arquivo não foi recriado."
  exit 0
fi

if ! command -v openssl >/dev/null 2>&1; then
  echo "openssl é necessário para gerar credenciais locais." >&2
  exit 1
fi

umask 077
{
  echo "# Gerado localmente para desenvolvimento. Não versionar."
  echo "BRASEA_KEYCLOAK_ADMIN_USERNAME=brasea-local"
  echo "BRASEA_BOOTSTRAP_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_IDENTITY_MIGRATOR_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_IDENTITY_APP_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_OPERATIONS_MIGRATOR_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_OPERATIONS_APP_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_PRODUCTION_MIGRATOR_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_PRODUCTION_APP_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_ANALYTICS_MIGRATOR_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_ANALYTICS_APP_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_BLOOM_MIGRATOR_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_BLOOM_APP_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_KEYCLOAK_DB_PASSWORD=$(openssl rand -hex 32)"
  echo "BRASEA_KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 32)"
} > "$env_file"

echo "Credenciais locais gravadas em infra/compose/.env. Valores não exibidos."
