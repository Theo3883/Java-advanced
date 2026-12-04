#!/usr/bin/env bash
set -euo pipefail

# One-time migration from the old monolith database (`vros`) to the service databases.
# Run this after the service databases exist. The target tables are created by Hibernate
# when each service starts, so start the stack once before running this script.

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

DB_CONTAINER="${DB_CONTAINER:-vros-postgres}"
OLD_DB="${OLD_DB:-vros}"

psql_old() {
  docker exec -i "$DB_CONTAINER" psql -U postgres -d "$OLD_DB" "$@"
}

psql_target() {
  local database="$1"
  shift
  docker exec -i "$DB_CONTAINER" psql -U postgres -d "$database" "$@"
}

table_exists() {
  local table="$1"
  local value
  value=$(psql_old -tAc "SELECT to_regclass('public.${table}')")
  [ -n "$value" ] && [ "$value" != "" ]
}

copy_table() {
  local table="$1"
  local database="$2"
  if ! table_exists "$table"; then
    echo "skip ${table}: not present in ${OLD_DB}"
    return
  fi
  local count
  count=$(psql_target "$database" -tAc "SELECT count(*) FROM ${table}" 2>/dev/null || echo "missing")
  if [ "$count" != "0" ]; then
    echo "skip ${table}: target ${database}.${table} already has data (${count})"
    return
  fi
  echo "copy ${table} -> ${database}"
  docker exec -i "$DB_CONTAINER" pg_dump -U postgres -d "$OLD_DB" \
    --data-only --column-inserts --table="public.${table}" \
    | docker exec -i "$DB_CONTAINER" psql -U postgres -d "$database" >/dev/null
}

copy_table users vros_identity
copy_table customers vros_customer
copy_table depots vros_fleet
copy_table drivers vros_fleet
copy_table vehicles vros_fleet
copy_table deliveries vros_delivery
copy_table scenarios vros_scenario
copy_table scenario_vehicles vros_scenario
copy_table scenario_deliveries vros_scenario
copy_table optimization_jobs vros_optimization
copy_table optimization_solutions vros_optimization

# Keep identity sequences aligned with the copied rows.
for spec in \
  "vros_identity users id" \
  "vros_customer customers id" \
  "vros_fleet depots id" \
  "vros_fleet drivers id" \
  "vros_fleet vehicles id" \
  "vros_delivery deliveries id" \
  "vros_delivery delivery_requests id" \
  "vros_scenario scenarios id"; do
  set -- $spec
  database="$1"; table="$2"; column="$3"
  psql_target "$database" -c \
    "SELECT setval(pg_get_serial_sequence('${table}', '${column}'), COALESCE((SELECT MAX(${column}) FROM ${table}), 1));" >/dev/null 2>&1 || true
done

echo "Migration complete. Verify counts in each service database before retiring ${OLD_DB}."
