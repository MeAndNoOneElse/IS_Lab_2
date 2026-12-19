-- Runs only for a NEW Docker volume. No connection to the host PostgreSQL.
CREATE SCHEMA s465029 AUTHORIZATION lab2;
ALTER ROLE lab2 IN DATABASE is_labs SET search_path TO s465029, public;
