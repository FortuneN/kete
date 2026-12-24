# run-quick-starts.ps1

Tests quick-start Docker Compose stacks by starting containers, triggering a Keycloak login event, and verifying event delivery through metrics and per-quickstart reception checks.

## Usage

```powershell
# Test all quick-starts
.\run-quick-starts.ps1

# Test only quick-starts matching a pattern
.\run-quick-starts.ps1 -Filter "kafka-*"

# Custom timeout for event reception check
.\run-quick-starts.ps1 -TimeoutSeconds 120

# Test the rest after a failure instead of stopping
.\run-quick-starts.ps1 -KeepGoing
```

## Where It Runs

The `Quick Starts` workflow (`.github/workflows/quick-starts.yml`) runs this script every Monday at 03:00 UTC and on manual dispatch (with an optional `filter` input) against the images published by the last release. It uses `-KeepGoing`, so one broken stack does not hide the others. It is a smoke test of the quick-start stacks themselves, not part of the per-push pipeline.

## Parameters

| Parameter | Default | Description |
|-----------|---------|-------------|
| `-Filter` | `*` | Wildcard filter for quickstart folder names |
| `-TimeoutSeconds` | `60` | Timeout in seconds for event reception verification |
| `-KeepGoing` | off | Test the remaining quickstarts after a failure instead of stopping at the first one |

## What It Does (Per Quick-Start)

1. **Start containers** — `docker compose up -d`
2. **Wait for healthy** — polls `docker compose ps --all` until all services report healthy (60s timeout); a container that exited with an error counts as unhealthy
3. **Wait for Keycloak** — polls `http://localhost:8080/realms/master` until 200 (180s timeout)
4. **Trigger login** — sends OAuth `password` grant to `admin-cli` as `admin/admin`
5. **Verify sent** — checks `http://localhost:9000/metrics` for `kete_events_forwarded_total` increase (15s timeout with 2s polling)
6. **Verify received** — if a `check-event-reception.ps1` script exists in the quickstart folder, runs it in a retry loop until it returns `$true` or timeout
7. **Show the failure** — if any step failed, prints each container's status and last log lines
8. **Cleanup** — `docker compose down -v --remove-orphans`

## Quickstart Selection

The script discovers quickstarts from `quick-starts/` by:

- Listing all subdirectories except `$images` and any named `quick-start-*`
- Excluding folders containing a `dont-run-this-quickstart` marker file
- Applying the `-Filter` wildcard pattern
- Sorting alphabetically

## Reception Check Scripts

Each quickstart can include a `check-event-reception.ps1` that returns:

- `$true` — event was received
- `$false` — not yet received (script will retry)
- `$null` — skip reception check (used for pub/sub or cloud-only destinations where reading back is not possible)

## Output

The script displays a branded KETE banner, per-quickstart test progress with spinner animations, and a final summary:

```
  Passed:  60
  Failed:  0
  Skipped: 0
  Total Duration: 45:12
```

## Exit Code

- `0` — all tested quick-starts passed
- `1` — at least one quick-start failed (execution stops on first failure unless `-KeepGoing` is given)

## Prerequisites

- Docker Desktop
- PowerShell 7 or later
- Ports 8080 and 9000 available (Keycloak)
- Access to `ghcr.io/fortunen/kete/quick-start-*` images (pulled by Docker Compose; or build them locally from `quick-starts/$images/` with the same tags)
