# Google Cloud SQL for SQL Server (Service Broker) Quick Start

This quick start demonstrates forwarding Keycloak events to **Google Cloud SQL for SQL Server** using Service Broker for persistent message queues.

> **Note**: Google [does not support](https://docs.cloud.google.com/sql/docs/sqlserver/features) Service Broker *endpoints*, which connect one server to another. The consumer therefore has to use the same instance.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- A Google Cloud account with a project
- [Google Cloud CLI](https://cloud.google.com/sdk/docs/install) (`gcloud`)
- [`sqlcmd`](https://learn.microsoft.com/en-us/sql/tools/sqlcmd/sqlcmd-utility), the SQL Server client

## GCP Setup

### 1. Enable the Cloud SQL Admin API

```bash
gcloud services enable sqladmin.googleapis.com
```

### 2. Create a SQL Server Instance

```bash
gcloud sql instances create keycloak-events \
  --database-version=SQLSERVER_2022_STANDARD \
  --edition=enterprise \
  --cpu=2 \
  --memory=7680MB \
  --region=us-central1 \
  --root-password=<your-password> \
  --authorized-networks=<your-ip-address>/32
```

> **Note**: The licence of the Standard edition is part of the price of the instance, so delete the instance when you are done.

### 3. Get the Instance IP and the CA Certificate

```bash
# Get the instance IP
gcloud sql instances describe keycloak-events \
  --format="value(ipAddresses[0].ipAddress)"

# Put the CA certificate of the instance into the certs folder of this quick start
mkdir -p certs
gcloud sql instances describe keycloak-events \
  --format="value(serverCaCert.cert)" > certs/ca.pem
```

> **Note**: `tls.verify-hostname` stays off, because the certificate is not issued for the IP address. The connection is encrypted, but KETE accepts every certificate from an authority it trusts, and that includes the public ones in Java. In production, connect over a private IP address or through the [Cloud SQL Auth Proxy](https://docs.cloud.google.com/sql/docs/sqlserver/sql-proxy).

### 4. Create the Services

[create-services.sql](create-services.sql) creates a database named `events` with a service that KETE sends from and one that receives the events:

```bash
sqlcmd -N -C -S <instance-ip>,1433 -U sqlserver -b -i create-services.sql
```

## Configuration

### Option 1: Edit docker-compose.yml directly

Edit [docker-compose.yml](docker-compose.yml) and replace the placeholders:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<YOUR-INSTANCE-IP>` | IP address of the instance | `203.0.113.10` |
| `<YOUR-PASSWORD>` | Password of the user `sqlserver` | `your-password` |

### Option 2: Use environment variables

Create a `.env` file from the example:

```bash
cp .env.example .env
```

Edit `.env` and fill in your values.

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
sqlcmd -N -C -S <instance-ip>,1433 -U sqlserver
```

```sql
SELECT message_type_name, CAST(message_body AS varchar(max)) AS event FROM events.dbo.[keycloak-events] ORDER BY queuing_order;
```

`SELECT` leaves the events in the queue. Consumers use `RECEIVE`, see [Receiving Events](https://fortunen.github.io/kete/user-guide/destinations/sqlserver-service-broker/#receiving-events).

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Add your IP address to the authorized networks of the instance |
| `Login failed for user 'sqlserver'` | Verify the password of the user `sqlserver` |
| `unable to find valid certification path` | Ensure `certs/ca.pem` is the certificate of this instance |
| `The broker is disabled in the sender's database.` | Turn it on with `ALTER DATABASE events SET ENABLE_BROKER` |
| `The target service name could not be found` | Create the services; their names are case-sensitive |

## Cleanup

```bash
docker compose down

# Remove GCP resources (optional)
gcloud sql instances delete keycloak-events
```
