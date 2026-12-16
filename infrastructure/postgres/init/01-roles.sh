#!/bin/sh
# Runs once, when the PostgreSQL data volume is first initialized (docker-entrypoint-initdb.d).
# Creates two login roles so the running application cannot change the schema:
#   wishmas_owner  owns the schema; used only by Flyway migrations (FLYWAY_USER).
#   wishmas_app    data access only (SELECT/INSERT/UPDATE/DELETE); used by the application (DB_USERNAME).
# POSTGRES_USER stays the superuser for operations (backups, restores) and is never given to the app.
set -eu
: "${WISHMAS_OWNER_PASSWORD:?WISHMAS_OWNER_PASSWORD is required}"
: "${WISHMAS_APP_PASSWORD:?WISHMAS_APP_PASSWORD is required}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
     -v owner_pw="$WISHMAS_OWNER_PASSWORD" -v app_pw="$WISHMAS_APP_PASSWORD" -v db="$POSTGRES_DB" <<'SQL'
CREATE ROLE wishmas_owner LOGIN PASSWORD :'owner_pw';
CREATE ROLE wishmas_app LOGIN PASSWORD :'app_pw';

REVOKE ALL ON DATABASE :"db" FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE :"db" TO wishmas_owner, wishmas_app;

ALTER SCHEMA public OWNER TO wishmas_owner;
REVOKE ALL ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO wishmas_app;

-- Every table, sequence and function Flyway creates later is usable (not alterable) by the app.
ALTER DEFAULT PRIVILEGES FOR ROLE wishmas_owner IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO wishmas_app;
ALTER DEFAULT PRIVILEGES FOR ROLE wishmas_owner IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO wishmas_app;
ALTER DEFAULT PRIVILEGES FOR ROLE wishmas_owner IN SCHEMA public
    GRANT EXECUTE ON FUNCTIONS TO wishmas_app;
SQL
