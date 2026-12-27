# Google Cloud SQL for PostgreSQL (LISTEN/NOTIFY) Quick Start

This quick start demonstrates forwarding Keycloak events to **Google Cloud SQL for PostgreSQL** using `LISTEN` and `NOTIFY`.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- A Google Cloud account with a project
- [Google Cloud CLI](https://cloud.google.com/sdk/docs/install) (`gcloud`)
- `psql`, the PostgreSQL client

## GCP Setup

### 1. Enable the Cloud SQL Admin API

```bash
gcloud services enable sqladmin.googleapis.com
```

### 2. Create a PostgreSQL Instance

```bash
gcloud sql instances create keycloak-events \
  --database-version=POSTGRES_17 \
  --edition=enterprise \
  --tier=db-f1-micro \
  --region=us-central1 \
  --authorized-networks=<your-ip-address>/32

gcloud sql databases create events --instance=keycloak-events

gcloud sql users set-password postgres \
  --instance=keycloak-events \
  --password=<your-password>
```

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

> **Note**: `tls.verify-hostname` stays off, because the certificate is not issued for the IP address. The connection is encrypted, but KETE accepts every certificate from an authority it trusts, and that includes the public ones in Java. In production, connect over a private IP address or through the [Cloud SQL Auth Proxy](https://cloud.google.com/sql/docs/postgres/sql-proxy).

## Configuration

### Option 1: Edit docker-compose.yml directly

Edit [docker-compose.yml](docker-compose.yml) and replace the placeholders:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<YOUR-INSTANCE-IP>` | IP address of the instance | `203.0.113.10` |
| `<YOUR-PASSWORD>` | Password of the user `postgres` | `your-password` |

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
3. Connect to your database and listen as shown below, and leave it running. PostgreSQL does not keep notifications for a client that listens later
4. Perform actions (create users, login, etc.)

```bash
psql "host=<instance-ip> dbname=events user=postgres sslmode=verify-ca sslrootcert=certs/ca.pem"
```

```sql
LISTEN "keycloak-events";
```

`psql` shows notifications after the next statement, so run `SELECT 1;` to see the events that have arrived.

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Add your IP address to the authorized networks of the instance |
| Authentication failed | Verify the password of the user `postgres` |
| `unable to find valid certification path` | Ensure `certs/ca.pem` is the certificate of this instance |
| `payload string too long` | The event is larger than 8,000 bytes; use PGMQ instead |

## Cleanup

```bash
docker compose down

# Remove GCP resources (optional)
gcloud sql instances delete keycloak-events
```
