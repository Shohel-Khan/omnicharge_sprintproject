#!/bin/bash
# Auto-creates all 5 databases when PostgreSQL container starts
set -e

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" <<-EOSQL
    CREATE DATABASE user_db;
    CREATE DATABASE operator_db;
    CREATE DATABASE recharge_db;
    CREATE DATABASE payment_db;
    CREATE DATABASE notificationdb;
EOSQL

echo "All 5 OmniCharge databases created"
