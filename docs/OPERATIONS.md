# Operations

Day-to-day running of a Wishmas production stack. Every command below uses:

```bash
C="docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production"
```

## 1. Health and readiness

| Endpoint | Where | Meaning |
|---|---|---|
| `GET https://<domain>/actuator/health` | Public, through Caddy | `UP` or `DOWN` only, with no details. Use it for an external uptime monitor. |
| `GET :8082/actuator/health/liveness` | Private, inside the backend container | The process is alive. The image `HEALTHCHECK` uses it. |
| `GET :8082/actuator/health/readiness` | Private | Ready to serve: checks the database and Redis. The compose healthcheck uses it, and Caddy waits for it on start. |
| `GET :8082/actuator/health` | Private | Overall status. |

To query them from the host:

```bash
$C exec backend curl -s localhost:8082/actuator/health/readiness
```

Mail health is deliberately excluded from readiness: an SMTP outage queues mail instead of taking the
site down.

## 2. Logs

| Service | Format | Command |
|---|---|---|
| backend | ECS JSON on stdout (`prod`), one object per line with `requestId` (MDC) | `$C logs -f backend` |
| postgres | Statements slower than 1 s, without parameters | `$C logs -f postgres` |
| web (Caddy) | Errors only. Access logs are off because URLs carry tokens. | `$C logs -f web` |

- Every API error body carries the `requestId`, which is also in the `X-Request-Id` response header.
  Ask users for it, then `grep` the backend logs.
- Configure Docker log rotation on the host, for example in `/etc/docker/daemon.json`:
  `{"log-driver":"local","log-opts":{"max-size":"20m","max-file":"5"}}`.
- **Error tracking integration point:** the ECS JSON logs can be shipped as they are to any
  collector (Loki, Elastic, Datadog, CloudWatch) with a Docker logging driver or an agent. To use an
  exception tracker such as Sentry, add its Logback appender for `ERROR` events. No code change is
  needed elsewhere, but scrub request bodies, because they may contain personal data.

## 3. Metrics

On the private port 8082:
- `/actuator/metrics`: JVM, HTTP server, Hikari pool, and the scheduled-task timers
  (`tasks.scheduled.execution`, tagged with the method and outcome).
- `/actuator/scheduledtasks`: each job, its schedule and its last execution.

```bash
$C exec backend curl -s localhost:8082/actuator/metrics/hikaricp.connections.active
$C exec backend curl -s localhost:8082/actuator/scheduledtasks
```

To scrape with Prometheus, add `micrometer-registry-prometheus` to the backend, expose `prometheus`
on the management port, and scrape from inside the private network. That isn't included now.

## 4. Scheduled jobs

| Job | Schedule | Multi-instance safety | A failure shows up as |
|---|---|---|---|
| `EventScheduler`: opens and closes registration | every 60 s | Row locks, idempotent transitions | ERROR log (`Event schedule run failed`) |
| `EmailDeliveryWorker`: e-mail outbox | every 15 s | `FOR UPDATE SKIP LOCKED` with a lease | `notification_deliveries.status = 'FAILED'` with `last_error`; retried at 1 min, 5 min, 30 min and 2 h, up to 5 attempts |
| `ReminderEngine`: reminders | every 60 s | `SKIP LOCKED` leases; dedupe key per reminder | WARN on a retried reminder, ERROR when one fails permanently or a run fails |
| `CardDeliveryJob`: scheduled greeting cards | every 60 s | Lease and idempotent delivery | WARN log |
| `RevealScheduler`: reveals, closing guesses, archiving | every 60 s | Event row lock; reveal is idempotent | WARN log per event; retried on the next run |
| `AuthCleanupJob` | daily 03:30 | Idempotent delete | ERROR log from Spring's scheduler (`Unexpected error occurred in scheduled task`) |
| `InvitationCleanupJob` | hourly at :10 | Idempotent update | ERROR log |
| `NotificationRetentionJob` | daily 04:15 | Idempotent batched delete | ERROR log |

- All schedules are stored in the database, not in memory, so they continue after a restart.
- Event times are stored in UTC and interpreted in each event's time zone.
- Cron jobs run on the container clock, which is UTC.

**What to alert on:**
- Any `ERROR` log line.
- `WARN` from `com.wishmas.*Scheduler` or `*Job` more than a few times an hour.
- Failed e-mail deliveries:

```sql
select count(*), max(updated_at) from notification_deliveries
 where status = 'FAILED' and updated_at > now() - interval '1 day';
```

## 5. Routine tasks

| Task | How |
|---|---|
| Back up | `./scripts/backup.sh` (daily via cron; see [BACKUP_AND_RESTORE.md](BACKUP_AND_RESTORE.md)) |
| Upgrade | See [PRODUCTION_DEPLOYMENT.md](PRODUCTION_DEPLOYMENT.md) §6 |
| Restart the backend | `$C restart backend`. Graceful shutdown gives in-flight requests and jobs up to 20 s. |
| Connect to the database read-only | `$C exec postgres psql -U pgadmin -d wishmas`, then `SET default_transaction_read_only = on;` |
| Apply OS and Docker updates | Monthly. Pull base images with `$C build --pull`, then `up -d`. |
| Check disk | `docker system df`, and watch the volume sizes of `postgres-data` and `uploads`. |
| Certificate renewal | Automatic (Caddy). Check `$C logs web` if browsers warn. |
| Grant platform staff | In the admin area, under Users. The first admin is granted by SQL (see deployment §5). |

## 6. Common problems

| Symptom | Check |
|---|---|
| Backend restarting | `$C logs backend`. A missing variable names itself. An invalid `JWT_SECRET` says so. A Flyway error means a migration problem: restore from the latest backup. |
| `502` from Caddy | Is the backend healthy? `$C ps`. |
| No e-mails | `notification_deliveries.last_error`, SMTP credentials, and the provider's sending limits. Verification and reset e-mails are sent once; users can ask for another. |
| Users signed out repeatedly | Clock drift on the host (tokens are time-based), or `AUTH_COOKIE_SECURE=true` without HTTPS. |
| Chat not updating live | Does the WebSocket `/ws` reach the backend? The CSP `connect-src` must include `wss://<domain>`. |
| Rate-limit warnings in the logs | Redis is down or unreachable. Limits are not enforced until it's back. |
