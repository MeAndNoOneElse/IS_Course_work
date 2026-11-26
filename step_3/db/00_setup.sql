-- ============================================================================
-- Full clean setup for step 3 (psql only).
-- ----------------------------------------------------------------------------
-- Usage:
--   set DB_SCHEMA=s467742        (Windows cmd)
--   $env:DB_SCHEMA="s467742"     (PowerShell)
--   psql "$DB_URL" -v ON_ERROR_STOP=1 -f step_3/db/00_setup.sql
--
-- This script is intended for an empty schema. If step-2 objects already
-- exist, run 99_reset.sql first (destructive) or apply only
-- 01_migration.sql + 02_seed.sql.
--
-- \ir resolves paths relative to this file, so the script can be started
-- from any working directory.
-- ============================================================================

\set ON_ERROR_STOP on

\getenv db_schema DB_SCHEMA
\if :{?db_schema}
    SET search_path TO :"db_schema";
\else
    \echo 'DB_SCHEMA is not set; using the current search_path.'
\endif

\ir ../../step_2/ddl.sql
\ir ../../step_2/triggers.sql
\ir ../../step_2/function_1.sql
\ir ../../step_2/function_2.sql
\ir ../../step_2/function_3.sql
\ir ../../step_2/function_4.sql
\ir ../../step_2/function_5.sql
\ir ../../step_2/index.sql
\ir ../../step_2/dml.sql

\ir 01_migration.sql
\ir 02_seed.sql

\echo 'Step 3 database is ready.'
