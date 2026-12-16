# Backup and restore

## 1. What has to be backed up

| Data | Where | How |
|---|---|---|
| Database: every account, organization, event, assignment, message, avatar and the audit log | `postgres-data` volume | `scripts/backup.sh` (`pg_dump`, custom format) |
| Christmas Wall photos | `uploads` volume | `scripts/backup.sh` (tar.gz) |
| TLS certificates and ACME account | `caddy-data` volume | Optional: Caddy can issue them again. Keep a copy to avoid rate limits after a rebuild. |
| Configuration and secrets | `infrastructure/.env.production` | Store it separately in a password manager or secret store, **never** alongside the backups. |

Redis needs no backup: it holds only rate-limit counters.

The database dump contains private data, including Secret Santa assignments and anonymous chat.
Treat every backup as confidential:
- encrypt it at rest off the server;
- restrict access to operators;
- delete it at the end of its retention period.

## 2. Taking a backup

From the repository root on the server:

```bash
./scripts/backup.sh
```

It writes three files to `./backups/` (git-ignored; the files are created with mode 600):
- `wishmas-db-<UTC stamp>.dump`
- `wishmas-uploads-<UTC stamp>.tar.gz`
- `wishmas-<UTC stamp>.sha256`

It checks that each archive is readable before finishing.

Optional settings:
- `ENV_FILE`: another env file.
- `BACKUP_KEEP_DAYS=N`: delete local backups older than N days. Off by default, so nothing is deleted
  unless you set it.

**Recommended schedule:**
- Run it daily from cron, then copy the files off the server.

  ```cron
  15 2 * * * cd /srv/wishmas && BACKUP_KEEP_DAYS=7 ./scripts/backup.sh >> /var/log/wishmas-backup.log 2>&1
  45 2 * * * rclone copy /srv/wishmas/backups remote:wishmas-backups --max-age 24h   # example off-site copy
  ```
- Keep 7 daily, 4 weekly and 6 monthly copies off-site, encrypted (for example an rclone `crypt`
  remote, or a bucket with server-side encryption and object lock).
- Always run it before an upgrade (see [PRODUCTION_DEPLOYMENT.md](PRODUCTION_DEPLOYMENT.md) §6).
- `pg_dump` is consistent and doesn't block normal use.

**Recovery point:** up to 24 hours with daily dumps. If that's too much, add PostgreSQL WAL archiving
(for example pgBackRest or WAL-G) for point-in-time recovery. That isn't configured here.

## 3. Restoring

`scripts/restore.sh` **never drops or overwrites data**. It refuses to run if the target database
already has tables. Restore into a fresh volume and keep the old one until the result is verified.

```bash
cd /srv/wishmas
C="docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production"

$C down                                   # stop everything; volumes are kept
docker volume ls | grep wishmas-prod      # note the current volume names

# Keep the old database volume: rename it by copying (Docker volumes cannot be renamed).
docker volume create wishmas-prod_postgres-data-old
docker run --rm -v wishmas-prod_postgres-data:/from -v wishmas-prod_postgres-data-old:/to \
  postgres:17-alpine sh -c 'cp -a /from/. /to/'
# Only after that copy succeeded, and only on purpose:
docker volume rm wishmas-prod_postgres-data

$C up -d postgres                         # empty volume; the init script creates the roles again
./scripts/restore.sh backups/wishmas-db-<stamp>.dump backups/wishmas-uploads-<stamp>.tar.gz
$C up -d                                  # backend validates the schema and applies newer migrations
```

What `restore.sh` does:
1. Checks the backup against its `.sha256` file, when the file is present.
2. Confirms the database is empty.
3. Runs `pg_restore --single-transaction --exit-on-error` as the admin user, so a restore either
   fully succeeds or leaves the database empty.
4. Prints the migration version and user count.
5. Extracts the uploads.

**On a new server:**
1. Copy the repository, `infrastructure/.env.production` and the backup files.
2. Use the **same** `WISHMAS_OWNER_PASSWORD`, `WISHMAS_APP_PASSWORD` and `JWT_SECRET`. A new
   `JWT_SECRET` only signs everyone out.
3. Run the last three commands above.

**After a restore:**
- Sign in as an admin and check a known event, its participants and a wall photo.
- Check `/actuator/health`.
- Then remove the `-old` volume when you're confident.

## 4. Testing restores

A backup that hasn't been restored isn't proven. Once a month, and before relying on a new backup
setup, restore the latest backup on a separate machine or a separate compose project:

```bash
COMPOSE_PROJECT_NAME=wishmas-restore-test ...
```

Do this with an env file whose `WISHMAS_DOMAIN` is not the production domain. Then check the counts
printed by `restore.sh`.

Checked during development: a `pg_dump -Fc` streamed out of the container restored with these exact
`pg_restore` options into a database prepared by the init script, with all tables and grants intact.

## 5. Data retention and clean-up

Automatic jobs, all idempotent:

| Data | Rule | Job |
|---|---|---|
| Email-verification and reset tokens, refresh tokens | Deleted 1 day after expiry | `AuthCleanupJob`, daily 03:30 |
| Pending invitations | Marked `EXPIRED` after their TTL (rows are kept for the organizers' history) | `InvitationCleanupJob`, hourly |
| Notifications | Read in-app notifications, and finished e-mail-only ones, are deleted after `NOTIFICATION_RETENTION_DAYS` (default 180). Unread ones are kept. | `NotificationRetentionJob`, daily 04:15 |
| Events | Archived after the post-reveal period (`RevealScheduler`). Archived events stay readable. | `RevealScheduler` |

**Kept indefinitely:**
- **Audit log:** append-only by design; a trigger forbids UPDATE and DELETE. Older rows can only be
  pruned by an operator as the schema owner, with the trigger knowingly disabled. Document and audit
  that action if you do it.
- **Events and their data:** assignments, chat and wall content stay until an organization or
  account is removed by an operator.
- **Local backup files:** kept unless `BACKUP_KEEP_DAYS` is set.

There is no automated account deletion. Handle data deletion requests manually and record them.
