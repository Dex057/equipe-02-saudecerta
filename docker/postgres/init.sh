#!/bin/sh
# Roda uma vez, quando o volume do PostgreSQL é criado. Cria o papel da aplicação (ADR-006: o Flyway
# usa o dono das tabelas; a aplicação, o papel restrito) e o banco do agenda-service, com dono próprio (ADR-007).
set -e
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<SQL
CREATE ROLE saudecerta_app LOGIN PASSWORD '$SAUDECERTA_DB_APP_SENHA';
CREATE ROLE agenda_app LOGIN PASSWORD '$AGENDA_DB_SENHA';
CREATE DATABASE agenda OWNER agenda_app;
SQL
