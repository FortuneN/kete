#!/bin/sh
# PostgreSQL LISTEN Subscriber Script
# Listens on a channel and prints EVENT-RECEIVED when a notification arrives
# The connection comes from PGHOST, PGPORT, PGDATABASE, PGUSER and PGPASSWORD

CHANNEL="${POSTGRESQL_CHANNEL:-keycloak-events}"

echo "=================================================="
echo "PostgreSQL LISTEN Subscriber Starting"
echo "  PostgreSQL: $PGHOST:${PGPORT:-5432}"
echo "  Channel: $CHANNEL"
echo "=================================================="

# psql shows the notifications it has received after each statement, so send an empty one every second
{
    echo "LISTEN \"$CHANNEL\";"
    while sleep 1; do
        echo "SELECT;"
    done
} | psql -qAt | while read -r line; do
    case "$line" in
        "Asynchronous notification"*)
            echo "=================================================="
            echo "$line"
            echo "=================================================="
            echo "EVENT-RECEIVED"
            ;;
    esac
done
