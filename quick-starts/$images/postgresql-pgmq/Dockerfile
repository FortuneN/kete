# PostgreSQL with the PGMQ extension and a queue named keycloak-events
FROM ghcr.io/pgmq/pg18-pgmq:v1.13.2

COPY create-queue.sql /docker-entrypoint-initdb.d/create-queue.sql
