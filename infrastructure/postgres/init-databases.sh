# Sourced by the postgres image entrypoint (/docker-entrypoint-initdb.d) on an empty data volume.
# Passes per-service passwords from the environment to init-databases.sql as psql variables.
# Written to be safe when sourced: no `set`, no `exit`; a psql failure aborts the entrypoint.

: "${ORCHESTRATOR_DB_PASSWORD:?ORCHESTRATOR_DB_PASSWORD is required}"
: "${ORDER_DB_PASSWORD:?ORDER_DB_PASSWORD is required}"
: "${INVENTORY_DB_PASSWORD:?INVENTORY_DB_PASSWORD is required}"
: "${PAYMENT_DB_PASSWORD:?PAYMENT_DB_PASSWORD is required}"

psql --username "$POSTGRES_USER" --dbname postgres \
    -v ON_ERROR_STOP=1 \
    -v orchestrator_pw="$ORCHESTRATOR_DB_PASSWORD" \
    -v order_pw="$ORDER_DB_PASSWORD" \
    -v inventory_pw="$INVENTORY_DB_PASSWORD" \
    -v payment_pw="$PAYMENT_DB_PASSWORD" \
    -f /opt/adaptivesaga/init-databases.sql
