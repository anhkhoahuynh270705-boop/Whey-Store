#!/bin/sh
# Run through migrate-branches.ps1 before starting branch-service.
set -eu
export PGUSER="${POSTGRES_USER:-postgres}"
export PGDATABASE=postgres
export BRANCH_DB_PASSWORD="${BRANCH_DB_PASSWORD:-${INVENTORY_DB_PASSWORD:?Missing database password}}"
psql -X -v ON_ERROR_STOP=1 <<'SQL'
\getenv branch_password BRANCH_DB_PASSWORD
SELECT format('CREATE ROLE branch_user LOGIN PASSWORD %L', :'branch_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'branch_user') \gexec
SELECT 'CREATE DATABASE branch_db OWNER branch_user'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'branch_db') \gexec
SQL
source_exists=$(psql -X -d inventory_db -Atc "SELECT to_regclass('public.branches') IS NOT NULL")
target_exists=$(psql -X -d branch_db -Atc "SELECT to_regclass('public.branches') IS NOT NULL")
if [ "$target_exists" = t ]; then
  echo 'Target branches table already exists; left unchanged. No rows overwritten.'
elif [ "$source_exists" = t ]; then
  dump=$(mktemp)
  trap 'rm -f "$dump"' EXIT
  pg_dump -d inventory_db --table=public.branches --no-owner --no-acl > "$dump"
  PGOPTIONS='-c role=branch_user' psql -X -d branch_db -v ON_ERROR_STOP=1 --single-transaction -f "$dump"
  echo 'Copied branches, IDs and sequence. Original inventory table retained.'
else
  echo 'No legacy branches table; Flyway will create the new schema on startup.'
fi
