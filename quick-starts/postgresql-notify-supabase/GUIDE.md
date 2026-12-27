# Supabase (LISTEN/NOTIFY) Quick Start

This quick start demonstrates forwarding Keycloak events to **Supabase** using `LISTEN` and `NOTIFY`.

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
3. Connect to your database and listen as shown below, and leave it running. PostgreSQL does not keep notifications for a client that listens later
4. Perform actions (create users, login, etc.)

```bash
psql "host=db.<project-ref>.supabase.co dbname=postgres user=postgres sslmode=verify-full sslrootcert=certs/ca.pem"
```

```sql
LISTEN "keycloak-events";
```

`psql` shows notifications after the next statement, so run `SELECT 1;` to see the events that have arrived.

> **Note**: This is the direct connection, which needs IPv6 or the IPv4 add-on. A listener needs a server connection of its own, so do not use the transaction pooler (port 6543).

## Troubleshooting

| Issue | Solution |
|-------|----------|
| Connection timed out | Verify the host of the session pooler |
| Authentication failed | Verify the project reference in the user name and the database password |
| `unable to find valid certification path` | Ensure `certs/ca.pem` is the certificate from the dashboard |
| `payload string too long` | The event is larger than 8,000 bytes; use PGMQ instead |

## Cleanup

```bash
docker compose down
```

1. Log in to the [Supabase Dashboard](https://supabase.com/dashboard)
2. Open **Project Settings** → **General**
3. Click **Delete project**
