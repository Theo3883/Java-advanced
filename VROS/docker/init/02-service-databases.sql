-- One database per service. Local development keeps them in one PostgreSQL instance;
-- there are still no cross-database foreign keys and each service owns its schema.
SELECT 'CREATE DATABASE vros_identity'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'vros_identity')\gexec
SELECT 'CREATE DATABASE vros_customer'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'vros_customer')\gexec
SELECT 'CREATE DATABASE vros_fleet'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'vros_fleet')\gexec
SELECT 'CREATE DATABASE vros_delivery'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'vros_delivery')\gexec
SELECT 'CREATE DATABASE vros_scenario'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'vros_scenario')\gexec
SELECT 'CREATE DATABASE vros_optimization'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'vros_optimization')\gexec
