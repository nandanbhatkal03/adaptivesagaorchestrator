-- One PostgreSQL server, one database + one login role per service (blueprint §8.2, §11.2).
-- Each role owns only its database, and CONNECT is revoked from PUBLIC, so a service cannot open
-- another service's database even by mistake.
--
-- Run by init-databases.sh on first start of an empty data volume; passwords arrive as psql variables
-- from environment variables (never committed). Re-run requires a fresh volume (stop-local.sh --purge).

\set ON_ERROR_STOP on

CREATE ROLE orchestrator_svc LOGIN PASSWORD :'orchestrator_pw';
CREATE DATABASE orchestrator_db OWNER orchestrator_svc;
REVOKE ALL ON DATABASE orchestrator_db FROM PUBLIC;

CREATE ROLE order_svc LOGIN PASSWORD :'order_pw';
CREATE DATABASE order_db OWNER order_svc;
REVOKE ALL ON DATABASE order_db FROM PUBLIC;

CREATE ROLE inventory_svc LOGIN PASSWORD :'inventory_pw';
CREATE DATABASE inventory_db OWNER inventory_svc;
REVOKE ALL ON DATABASE inventory_db FROM PUBLIC;

CREATE ROLE payment_svc LOGIN PASSWORD :'payment_pw';
CREATE DATABASE payment_db OWNER payment_svc;
REVOKE ALL ON DATABASE payment_db FROM PUBLIC;
