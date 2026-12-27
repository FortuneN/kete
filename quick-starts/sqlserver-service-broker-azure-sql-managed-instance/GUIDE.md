# Azure SQL Managed Instance (Service Broker) Quick Start

This quick start demonstrates forwarding Keycloak events to **Azure SQL Managed Instance** using Service Broker for persistent message queues.

> **Note**: **Azure SQL Database** is a different service and [does not support](https://learn.microsoft.com/en-us/azure/azure-sql/database/features-comparison) Service Broker. In Azure, use a managed instance or SQL Server on a virtual machine.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- An Azure subscription
- [Azure CLI](https://learn.microsoft.com/en-us/cli/azure/install-azure-cli) (`az`)
- [`sqlcmd`](https://learn.microsoft.com/en-us/sql/tools/sqlcmd/sqlcmd-utility), the SQL Server client

## Azure Setup

### 1. Create a Managed Instance

A managed instance needs a virtual network with a subnet of its own. Follow [Microsoft's quickstart](https://learn.microsoft.com/en-us/azure/azure-sql/managed-instance/instance-create-quickstart), and use `keycloak` as the name of the administrator.

### 2. Allow Connections from Your Docker Host

Skip this step when Docker runs in the same virtual network. Otherwise turn on the public endpoint, and [allow port 3342](https://learn.microsoft.com/en-us/azure/azure-sql/managed-instance/public-endpoint-configure) from your IP address in the network security group of the subnet:

```bash
az sql mi update \
  --name <instance-name> \
  --resource-group <resource-group> \
  --public-data-endpoint-enabled true
```

### 3. Get the Host Name

```bash
az sql mi show \
  --name <instance-name> \
  --resource-group <resource-group> \
  --query fullyQualifiedDomainName -o tsv
```

This prints `<instance-name>.<dns-zone>.database.windows.net`. The public endpoint has `.public` after the name of the instance: `<instance-name>.public.<dns-zone>.database.windows.net`, with port 3342 instead of 1433.

> **Note**: Azure uses public certificate authorities, which Keycloak's Java already trusts. No CA certificate is needed.

### 4. Create the Services

[create-services.sql](create-services.sql) creates a database named `events` with a service that KETE sends from and one that receives the events:

```bash
sqlcmd -N -S <instance-name>.public.<dns-zone>.database.windows.net,3342 -U keycloak -b -i create-services.sql
```

## Configuration

### Option 1: Edit docker-compose.yml directly

Edit [docker-compose.yml](docker-compose.yml) and replace the placeholders:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<YOUR-INSTANCE-NAME>` | Name of the instance | `my-keycloak-events` |
| `<YOUR-DNS-ZONE>` | DNS zone of the instance | `a1b2c3d4e5f6` |
| `<YOUR-PASSWORD>` | Password of the administrator | `your-password` |

### Option 2: Use environment variables

Create a `.env` file:

```env
AZURE_SQL_MI_HOST=my-keycloak-events.public.a1b2c3d4e5f6.database.windows.net
AZURE_SQL_MI_PASSWORD=your-password
```

## Running

```bash
docker compose up -d --pull always
```

## Testing

1. Open Keycloak at http://localhost:8080
2. Log in with `admin` / `admin`
3. Perform actions (create users, login, etc.)
4. Connect to your instance and look into the queue:

```bash
sqlcmd -N -S <instance-name>.public.<dns-zone>.database.windows.net,3342 -U keycloak
```

```sql
SELECT message_type_name, CAST(message_body AS varchar(max)) AS event FROM events.dbo.[keycloak-events] ORDER BY queuing_order;
```

`SELECT` leaves the events in the queue. Consumers use `RECEIVE`, see [Receiving Events](https://fortunen.github.io/kete/user-guide/destinations/sqlserver-service-broker/#receiving-events).

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Allow port 3342 from your IP address in the network security group, and turn on the public endpoint |
| `Login failed for user 'keycloak'` | Verify the user name and the password |
| `The broker is disabled in the sender's database.` | The database was restored or migrated with the broker turned off, which a managed instance [cannot change](https://learn.microsoft.com/en-us/azure/azure-sql/managed-instance/transact-sql-tsql-differences-sql-server); use a new database |
| `The target service name could not be found` | Create the services; their names are case-sensitive |

## Cleanup

```bash
docker compose down

# Delete the instance
az sql mi delete \
  --name <instance-name> \
  --resource-group <resource-group>
```
