#!/bin/sh
# Seeds the Vault dev server with the secrets used by the advanced profile.
# Idempotent: safe to run more than once.
set -eu

export VAULT_ADDR="${VAULT_ADDR:-http://vault:8200}"
export VAULT_TOKEN="${VAULT_TOKEN:-root}"

echo "Waiting for Vault at ${VAULT_ADDR}..."
until vault status >/dev/null 2>&1; do
  sleep 1
done

# Vault dev mode already mounts secret/ as KV v2; ignore the error if it does.
vault secrets enable -path=secret kv-v2 >/dev/null 2>&1 || true

for path in vros vros/dev vros/cloud; do
  vault kv put "secret/${path}" \
    vros.db.username="${DB_USER:-postgres}" \
    vros.db.password="${DB_PASS:-postgres}" \
    vros.api.internal-token="${VROS_INTERNAL_TOKEN:-vros-internal-dev}" \
    vros.api.key="${VROS_API_KEY:-dev-api-key}"
done

echo "Seeded secret/vros, secret/vros/dev and secret/vros/cloud"
vault kv get secret/vros
