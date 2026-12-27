# Supabase (PGMQ) Quick Start

This quick start demonstrates forwarding Keycloak events to **Supabase** using PGMQ for persistent message queues.

## Prerequisites

- [Docker](https://docs.docker.com/get-docker/) and Docker Compose
- A Supabase account ([sign up free](https://supabase.com/))
- `psql`, the PostgreSQL client

## Supabase Setup

### 1. Create a Project

1. Log in to the [Supabase Dashboard](https://supabase.com/dashboard)
2. Click **New project**
3. Choose a name, a database password and a region
4. Click **Create new project**

### 2. Get Connection Details

Click **Connect** in your project, choose **Session pooler**, and find:

| Field | Description | Example |
|-------|-------------|---------|
| **Host** | Host of the session pooler | `aws-0-us-east-1.pooler.supabase.com` |
| **User** | `postgres.` followed by the project reference | `postgres.abcdefghijklmnopqrst` |

The session pooler can be reached over IPv4. The direct connection (`db.<project-ref>.supabase.co`) needs IPv6 or the IPv4 add-on.

### 3. Download the CA Certificate

Supabase uses its own certificate authority. Open **Database Settings** → **SSL Configuration**, download the certificate, and save it as `certs/ca.pem` in the folder of this quick start.

### 4. Create the Queue

1. Open **Integrations** → **Queues** in the dashboard and enable the `pgmq` extension
2. Run this in the **SQL Editor**:

```sql
SELECT extversion FROM pg_extension WHERE extname = 'pgmq';
SELECT pgmq.create('keycloak-events');
```

> **Note**: KETE needs PGMQ 1.5 or later. Older projects can still have 1.4.4, and then every event fails.

## Configuration

### Option 1: Edit docker-compose.yml directly

Edit [docker-compose.yml](docker-compose.yml) and replace the placeholders:

| Placeholder | Description | Example |
|-------------|-------------|---------|
| `<YOUR-POOLER-HOST>` | Host of the session pooler (without `.pooler.supabase.com`) | `aws-0-us-east-1` |
| `<YOUR-PROJECT-REF>` | Project reference, the part after `postgres.` in the user name | `abcdefghijklmnopqrst` |
| `<YOUR-PASSWORD>` | Database password of the project | `your-password` |

### Option 2: Use environment variables

Create a `.env` file:

```env
SUPABASE_HOST=aws-0-us-east-1.pooler.supabase.com
SUPABASE_USERNAME=postgres.abcdefghijklmnopqrst
SUPABASE_PASSWORD=your-password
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
psql "host=<pooler-host> dbname=postgres user=postgres.<project-ref> sslmode=verify-full sslrootcert=certs/ca.pem"
```

```sql
SELECT msg_id, message, headers FROM pgmq.read('keycloak-events', 0, 10);
```

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Verify the host of the session pooler |
| Authentication failed | Verify the project reference in the user name and the database password |
| `unable to find valid certification path` | Ensure `certs/ca.pem` is the certificate from the dashboard |
| `relation "pgmq.q_…" does not exist` | Create the queue |

## Cleanup

```bash
docker compose down
```

1. Log in to the [Supabase Dashboard](https://supabase.com/dashboard)
2. Open **Project Settings** → **General**
3. Click **Delete project**
