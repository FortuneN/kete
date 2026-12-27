# Amazon RDS for SQL Server (Service Broker) Quick Start

This quick start demonstrates forwarding Keycloak events to **Amazon RDS for SQL Server** using Service Broker for persistent message queues.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- An AWS account
- [AWS CLI](https://aws.amazon.com/cli/) (`aws`)
- [`sqlcmd`](https://learn.microsoft.com/en-us/sql/tools/sqlcmd/sqlcmd-utility), the SQL Server client

## AWS Setup

### 1. Create a SQL Server Instance

```bash
aws rds create-db-instance \
  --db-instance-identifier keycloak-events \
  --engine sqlserver-se \
  --license-model license-included \
  --db-instance-class db.t3.xlarge \
  --allocated-storage 20 \
  --no-multi-az \
  --master-username keycloak \
  --master-user-password <your-password> \
  --publicly-accessible

aws rds wait db-instance-available --db-instance-identifier keycloak-events
```

> **Note**: This creates the Standard edition, because Microsoft lists Service Broker in the Express and Web editions as ["client only"](https://learn.microsoft.com/en-us/sql/linux/sql-server-linux-editions-and-components-2022). Its licence is part of the price of the instance, so delete the instance when you are done.

### 2. Get the Endpoint

```bash
aws rds describe-db-instances \
  --db-instance-identifier keycloak-events \
  --query "DBInstances[0].Endpoint.Address" \
  --output text
```

### 3. Configure Security Group

Ensure the instance's security group allows inbound traffic on port 1433 from your Docker host.

### 4. Download the CA Certificates

RDS uses its own certificate authorities. Put their certificates into the `certs` folder of this quick start:

```bash
mkdir -p certs
curl -o certs/ca.pem https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem
```

### 5. Create the Services

[create-services.sql](create-services.sql) creates a database named `events` with a service that KETE sends from and one that receives the events:

```bash
sqlcmd -N -C -S <endpoint>,1433 -U keycloak -b -i create-services.sql
```

> **Note**: Multi-AZ instances need [extra steps](https://repost.aws/knowledge-center/rds-sql-server-enable-service-broker) to turn on Service Broker for a database.

## Configuration

### Option 1: Edit docker-compose.yml directly

Edit [docker-compose.yml](docker-compose.yml) and replace the placeholders:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<YOUR-INSTANCE>` | Endpoint of the instance without `.rds.amazonaws.com` | `keycloak-events.abc123.us-east-1` |
| `<YOUR-PASSWORD>` | Password of the master user | `your-password` |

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
sqlcmd -N -C -S <endpoint>,1433 -U keycloak
```

```sql
SELECT message_type_name, CAST(message_body AS varchar(max)) AS event FROM events.dbo.[keycloak-events] ORDER BY queuing_order;
```

`SELECT` leaves the events in the queue. Consumers use `RECEIVE`, see [Receiving Events](https://fortunen.github.io/kete/user-guide/destinations/sqlserver-service-broker/#receiving-events).

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Ensure the security group allows port 1433 and the instance is publicly accessible, or that you are in the same VPC |
| `unable to find valid certification path` | Ensure `certs/ca.pem` exists and is the RDS bundle |
| `The broker is disabled in the sender's database.` | Turn it on with `ALTER DATABASE events SET ENABLE_BROKER` |
| `The target service name could not be found` | Create the services; their names are case-sensitive |

## Cleanup

```bash
docker compose down

# Remove AWS resources (optional)
aws rds delete-db-instance --db-instance-identifier keycloak-events --skip-final-snapshot
```
