# Amazon RDS for PostgreSQL (PGMQ) Quick Start

This quick start demonstrates forwarding Keycloak events to **Amazon RDS for PostgreSQL** using PGMQ for persistent message queues.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- An AWS account
- [AWS CLI](https://aws.amazon.com/cli/) (`aws`)
- `psql`, the PostgreSQL client

## AWS Setup

### 1. Create a PostgreSQL Instance

```bash
aws rds create-db-instance \
  --db-instance-identifier keycloak-events \
  --engine postgres \
  --db-instance-class db.t4g.micro \
  --allocated-storage 20 \
  --db-name events \
  --master-username keycloak \
  --master-user-password <your-password> \
  --publicly-accessible

aws rds wait db-instance-available --db-instance-identifier keycloak-events
```

### 2. Get the Endpoint

```bash
aws rds describe-db-instances \
  --db-instance-identifier keycloak-events \
  --query "DBInstances[0].Endpoint.Address" \
  --output text
```

### 3. Configure Security Group

Ensure the instance's security group allows inbound traffic on port 5432 from your Docker host.

### 4. Download the CA Certificates

RDS uses its own certificate authorities. Put their certificates into the `certs` folder of this quick start:

```bash
mkdir -p certs
curl -o certs/ca.pem https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem
```

> **Note**: For Amazon Aurora PostgreSQL, use the cluster (writer) endpoint. Events cannot be sent through a reader.

### 5. Install PGMQ and Create the Queue

PGMQ is not among the extensions of Amazon RDS, so install it as plain SQL:

```bash
curl -o pgmq.sql https://raw.githubusercontent.com/pgmq/pgmq/v1.13.2/pgmq-extension/sql/pgmq.sql

psql "host=<endpoint> dbname=events user=keycloak sslmode=verify-full sslrootcert=certs/ca.pem" \
  -f pgmq.sql \
  -c "SELECT pgmq.create('keycloak-events');"
```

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
4. Connect to your database and read the queue:

```bash
psql "host=<endpoint> dbname=events user=keycloak sslmode=verify-full sslrootcert=certs/ca.pem"
```

```sql
SELECT msg_id, message, headers FROM pgmq.read('keycloak-events', 0, 10);
```

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Ensure the security group allows port 5432 and the instance is publicly accessible, or that you are in the same VPC |
| `no pg_hba.conf entry … no encryption` | Ensure `tls.enabled=true` |
| `unable to find valid certification path` | Ensure `certs/ca.pem` exists and is the RDS bundle |
| `relation "pgmq.q_…" does not exist` | Create the queue |

## Cleanup

```bash
docker compose down

# Remove AWS resources (optional)
aws rds delete-db-instance --db-instance-identifier keycloak-events --skip-final-snapshot
```
