# Azure Database for PostgreSQL (PGMQ) Quick Start

This quick start demonstrates forwarding Keycloak events to **Azure Database for PostgreSQL** using PGMQ for persistent message queues.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- An Azure subscription
- [Azure CLI](https://learn.microsoft.com/en-us/cli/azure/install-azure-cli) (`az`)
- `psql`, the PostgreSQL client

## Azure Setup

### 1. Create a PostgreSQL Server

```bash
# Create a resource group (if needed)
az group create --name keycloak-events-rg --location eastus

# Create a flexible server that your IP address may connect to
az postgres flexible-server create \
  --name <your-server-name> \
  --resource-group keycloak-events-rg \
  --location eastus \
  --tier Burstable \
  --sku-name Standard_B1ms \
  --admin-user keycloak \
  --admin-password <your-password> \
  --public-access <your-ip-address>
```

### 2. Get the Host Name

```bash
az postgres flexible-server show \
  --name <your-server-name> \
  --resource-group keycloak-events-rg \
  --query fullyQualifiedDomainName -o tsv
```

The hostname will be: `<your-server-name>.postgres.database.azure.com`

> **Note**: Azure uses public certificate authorities, which Keycloak's Java already trusts. No CA certificate is needed.

### 3. Install PGMQ and Create the Queue

PGMQ is not among the extensions of Azure Database for PostgreSQL, so install it as plain SQL:

```bash
curl -o pgmq.sql https://raw.githubusercontent.com/pgmq/pgmq/v1.13.2/pgmq-extension/sql/pgmq.sql

psql "host=<your-server-name>.postgres.database.azure.com dbname=postgres user=keycloak sslmode=require" \
  -f pgmq.sql \
  -c "SELECT pgmq.create('keycloak-events');"
```

## Configuration

### Option 1: Edit docker-compose.yml directly

Edit [docker-compose.yml](docker-compose.yml) and replace the placeholders:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<YOUR-SERVER-NAME>` | Name of the server | `my-keycloak-events` |
| `<YOUR-PASSWORD>` | Password of the administrator | `your-password` |

### Option 2: Use environment variables

Create a `.env` file:

```env
AZURE_POSTGRESQL_HOST=my-keycloak-events.postgres.database.azure.com
AZURE_POSTGRESQL_PASSWORD=your-password
```

## Running

```bash
docker compose up -d --pull always
```

## Testing

1. Open Keycloak at http://localhost:8080
2. Log in with `admin` / `admin`
3. Perform actions (create users, login, etc.)
4. Connect to your database and read the queue:

```bash
psql "host=<your-server-name>.postgres.database.azure.com dbname=postgres user=keycloak sslmode=require"
```

```sql
SELECT msg_id, message, headers FROM pgmq.read('keycloak-events', 0, 10);
```

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Add your IP address to the firewall rules of the server |
| `no pg_hba.conf entry … no encryption` | Ensure `tls.enabled=true` |
| Authentication failed | Verify the user name and the password |
| `relation "pgmq.q_…" does not exist` | Create the queue |

## Cleanup

```bash
docker compose down

# Delete the server
az postgres flexible-server delete \
  --name <your-server-name> \
  --resource-group keycloak-events-rg

# Or delete the entire resource group
az group delete --name keycloak-events-rg
```
