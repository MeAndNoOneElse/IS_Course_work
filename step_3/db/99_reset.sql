-- ============================================================================
-- DESTRUCTIVE reset: drop all step-2 and step-3 database objects.
-- ----------------------------------------------------------------------------
-- Usage:
--   psql "$DB_URL" -v ON_ERROR_STOP=1 -f step_3/db/99_reset.sql
--
-- All tables are dropped, so step-3 columns/indexes are removed together with
-- their tables. Run 00_setup.sql afterwards to recreate everything.
-- ============================================================================

\set ON_ERROR_STOP on

\getenv db_schema DB_SCHEMA
\if :{?db_schema}
    SET search_path TO :"db_schema";
\else
    \echo 'DB_SCHEMA is not set; using the current search_path.'
\endif

\echo 'WARNING: dropping all RentalSpot/Client/Inventory/... tables in the current schema.'
\ir ../../step_2/delite.sql
\echo 'Reset complete. Run 00_setup.sql to recreate the schema.'
