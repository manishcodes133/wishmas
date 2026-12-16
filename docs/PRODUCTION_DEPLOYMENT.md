# Production deployment

This guide deploys Wishmas on one Linux host with Docker Compose. It has been checked against the
repository files; it has not yet been run on a real server (see §9).

## 1. Architecture

```
Internet ──443/80──▶ web (Caddy)
                      ├─ /            → static SPA (frontend build)
                      ├─ /api/*, /ws  → backend:8081
                      └─ /actuator/health → backend:8082 (status only)
                     backend (Spring Boot, non-root) ──▶ postgres:5432, redis:6379, SMTP (outbound)
```

| Service | Image | Why it exists | Data |
|---|---|---|---|
| `web` | `frontend/Dockerfile` (Caddy 2) | HTTPS (automatic Let's Encrypt), security headers, SPA hosting, reverse proxy. One component instead of a separate proxy and web server. | `caddy-data` (certificates) |
| `backend` | `backend/Dockerfile` (Temurin 21 JRE) | The API, WebSocket and all scheduled jobs. | `uploads` (wall photos) |
| `postgres` | `postgres:17-alpine` | System of record. | `postgres-data` |
| `redis` | `redis:7.4-alpine` | Rate-limit counters shared across instances. No persistence, memory capped at 128 MB. | none |

**Networks:**
- Only `web` publishes ports (80, 443 TCP and 443 UDP for HTTP/3).
- `postgres` and `redis` are on an `internal` network with no internet route.
- The backend is on that network and on an `egress` network, for SMTP.

**Not included, and why:**
- **Object storage:** wall photos are on a volume. That's fine for one host; see §8 for more.
- **A message broker:** STOMP uses the in-memory broker, so run a single backend instance.
- **Kubernetes:** not needed at this scale.

## 2. Server prerequisites

- **Server:** a Linux VM with at least 2 vCPU, 4 GB RAM and 20 GB disk, Docker Engine 24 or later and
  the Compose plugin.
- **DNS:** an `A` (and `AAAA`, if you have IPv6) record for your domain pointing at the server. The
  record must resolve before the first start, or the certificate can't be issued.
- **Firewall:** inbound 22 (restricted to admin addresses), 80 and 443. Nothing else.
- **SMTP account:** with SPF and DKIM set up for the `MAIL_FROM` domain.
- **Off-server backup storage:** see [BACKUP_AND_RESTORE.md](BACKUP_AND_RESTORE.md).

## 3. First deployment

```bash
git clone <repository> wishmas && cd wishmas
cp infrastructure/production.env.example infrastructure/.env.production
chmod 600 infrastructure/.env.production
# Fill in every value. Generate secrets on the server:
openssl rand -base64 48                      # JWT_SECRET
openssl rand -base64 32 | tr -d '/+='        # each password (run once per password)

docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production up -d --build
docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production ps
```

What happens on the first start:
1. PostgreSQL initializes the volume and runs `infrastructure/postgres/init/01-roles.sh`. This
   creates `wishmas_owner` (schema owner) and `wishmas_app` (data access only).
2. The backend starts. Flyway applies V1 onward as `wishmas_owner`, Hibernate validates the schema,
   and the app connects as `wishmas_app`. The readiness probe turns healthy once the database and
   Redis are reachable.
3. Caddy starts after the backend is healthy and obtains the certificate.

## 4. Verifying the deployment

1. `curl -sS https://<domain>/actuator/health` returns `{"status":"UP"}`, with no details.
2. `curl -sSI https://<domain>/` shows `Strict-Transport-Security`, `Content-Security-Policy`,
   `X-Content-Type-Options` and `X-Frame-Options`.
3. `curl -s -o /dev/null -w '%{http_code}' https://<domain>/actuator/metrics` returns `404`, and so
   does `/swagger-ui.html`.
4. `curl -sSI http://<domain>/` redirects to HTTPS.
5. Follow the manual checks in [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).

## 5. The first platform admin

No API grants the first admin, by design. Register normally, verify the e-mail address, then run:

```bash
# pgadmin / wishmas are the defaults of POSTGRES_ADMIN_USER / POSTGRES_DB; adjust if you changed them.
docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production exec postgres \
  psql -U pgadmin -d wishmas -c "update users set platform_role = 'PLATFORM_ADMIN' where email = 'you@example.org'"
```

Then sign out and in again. Further staff roles can be granted in the admin area.

## 6. Upgrades

1. Back up first: `./scripts/backup.sh`.
2. `git pull`, and read the release notes for new environment variables. (With automatic deployment, section 10, these steps run on every push to `master`.)
3. Rebuild and restart:
   `docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production up -d --build`
4. Pending migrations run at backend start, in order. A failed migration stops the start and leaves
   the previous container serving nothing. Restore from the backup taken in step 1 if needed.
   Migrations are never edited after release, and nothing drops data automatically.

To use images built by CI instead of building on the server, set `BACKEND_IMAGE` and `WEB_IMAGE`, and
use `up -d` without `--build`.

## 7. Domain, HTTPS and URLs

All of these derive from `WISHMAS_DOMAIN`; no domain is hard-coded.

| Concern | Setting |
|---|---|
| TLS certificates | Caddy obtains them via ACME HTTP-01 or TLS-ALPN, renews them automatically and stores them in `caddy-data`. Keep that volume; issuing again too often hits Let's Encrypt rate limits. |
| HTTPS only | Caddy redirects HTTP to HTTPS. HSTS is one year with `includeSubDomains`. Only enable that once every subdomain serves HTTPS. |
| Cookies | The refresh cookie is `HttpOnly`, `Secure` (`AUTH_COOKIE_SECURE=true`), `SameSite=Strict` and path-scoped to the auth endpoints. |
| CORS | `CORS_ALLOWED_ORIGINS=https://<domain>`. The browser calls the same origin, so CORS only matters if you split origins. |
| Frontend API URL | Empty `VITE_API_BASE_URL`, so the API is reached on the same origin. |
| WebSocket URL | `wss://<domain>/ws`, derived from the page origin and allowed by the CSP `connect-src`. |
| E-mail links | `FRONTEND_BASE_URL=https://<domain>`, used for verification, password reset, invitations and notifications. |
| Proxy headers | The backend uses `X-Forwarded-*` (`forward-headers-strategy: framework`) for the client IP (rate limits) and the scheme (HSTS, redirects). Caddy overwrites client-supplied values. Never expose port 8081 directly, and if you add a load balancer in front of Caddy, configure Caddy's `trusted_proxies`. |

## 8. Scaling notes

The stack is sized for one backend instance. Before running more than one:
- **STOMP:** replace the in-memory broker with a broker relay, or users on different instances won't
  receive each other's chat pushes.
- **Wall photos:** move them to shared storage by implementing `ObjectStorage` for an S3-compatible
  store. Keep objects private, as they are today.

Scheduled jobs and rate limits are already safe across instances: jobs use database leases or
`SKIP LOCKED` and idempotent updates, and limits are shared in Redis.

## 9. What has and hasn't been verified

**Checked locally:**
- Backend compile and packaging; all 15 migrations are in the jar.
- The role split: in a throwaway PostgreSQL 17, all migrations applied as the owner, and the app role
  could use data but not change the schema.
- A dump/restore round trip.
- Management-port behaviour.
- `docker compose config` on this file.

**Not yet done:** building the images, starting this stack, issuing a certificate, or sending
production mail. Those require the server. Use [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).

## 10. Automatic deployment (GitHub Actions -> EC2)

Every push (or merged pull request) to `master` deploys itself:

```
push to master -> CI workflow (build gate) -> Deploy workflow:
   build: backend + web images -> ghcr.io/<owner>/wishmas-{backend,web}:<commit-sha>
   deploy: SSH to EC2 -> copy infrastructure/ + scripts/ -> backup -> pull -> up --wait -> health check
```

The server never builds anything and never needs the source code: it only holds the compose file,
the Caddyfile, the ops scripts and `infrastructure/.env.production`, which GitHub never sees.
Files: [.github/workflows/deploy.yml](../.github/workflows/deploy.yml),
[scripts/deploy-remote.sh](../scripts/deploy-remote.sh), [scripts/ec2-bootstrap.sh](../scripts/ec2-bootstrap.sh).

### One-time setup

**1. EC2 instance.** Ubuntu 24.04 (or Amazon Linux 2023), at least `t3.medium` (2 vCPU, 4 GB).
Attach an Elastic IP so the address survives restarts and point your domain's `A` record at it.
Security group: inbound 80 and 443 from anywhere, 22 from your IP **and** from GitHub Actions (see
"SSH access" below).

**2. Prepare the server** (as the default user, `ubuntu` on Ubuntu, `ec2-user` on Amazon Linux):

```bash
# copy scripts/ec2-bootstrap.sh to the server, then:
bash ec2-bootstrap.sh          # installs Docker + Compose, creates /opt/wishmas
exit                           # log in again so the docker group applies
```

Then create the production environment file:

```bash
mkdir -p /opt/wishmas/infrastructure && cd /opt/wishmas/infrastructure
nano .env.production           # paste infrastructure/production.env.example and fill in every value
chmod 600 .env.production
```

**3. Deploy key.** On your own machine, create a key used only by GitHub Actions:

```bash
ssh-keygen -t ed25519 -N "" -C "github-deploy" -f wishmas_deploy
ssh-copy-id -i wishmas_deploy.pub ubuntu@<server>     # or append the .pub to ~/.ssh/authorized_keys
ssh-keyscan -H <server>                               # output = EC2_SSH_KNOWN_HOSTS below
```

**4. GitHub settings** (repository -> Settings -> Environments -> New environment `production`):

| Kind | Name | Value |
|---|---|---|
| Secret | `EC2_HOST` | Elastic IP or DNS name of the server |
| Secret | `EC2_USER` | `ubuntu` (default) or `ec2-user` |
| Secret | `EC2_SSH_KEY` | Full contents of the private key file `wishmas_deploy` |
| Secret | `EC2_SSH_KNOWN_HOSTS` | Output of `ssh-keyscan -H <server>` (recommended; pins the host key) |
| Variable | `DEPLOY_PATH` | Optional, default `/opt/wishmas` |
| Variable | `PUBLIC_URL` | Optional, e.g. `https://wishmas.example.com` (shown as the deployment link) |

Delete the local private key once it is stored in GitHub.

**5. Push to `master`.** Watch it under the repository's **Actions** tab. The first run creates the
database; then follow sections 4 and 5 above (verify, first admin).

### SSH access from GitHub

GitHub-hosted runners have changing IPs. Pick one:
- Simplest: allow port 22 from `0.0.0.0/0` but only with key authentication (the default on EC2 AMIs:
  `PasswordAuthentication no`). The deploy key is the only way in for automation.
- Stricter: a self-hosted runner inside the VPC, or a workflow step that adds the runner's IP to the
  security group with the AWS CLI and removes it afterwards (needs AWS credentials in GitHub).

### Images and registry

Images go to GitHub Container Registry under your account. The workflow logs the server in with the
job's short-lived token for each pull, then logs out, so the packages can stay private.
The images are built for `linux/amd64`. For a Graviton instance (`t4g`, `m7g`), change both
`platforms:` lines in `deploy.yml` to `linux/arm64`.

### Rollback

Actions tab -> **Deploy** -> **Run workflow**, and enter the commit SHA of the last good release.
Or on the server:

```bash
cd /opt/wishmas
BACKEND_IMAGE=ghcr.io/<owner>/wishmas-backend:<sha> WEB_IMAGE=ghcr.io/<owner>/wishmas-web:<sha> \
  bash scripts/deploy-remote.sh < /dev/null
```

A rollback does not undo database migrations. If a migration was the problem, restore the backup the
deployment took right before it (`/opt/wishmas/backups/`, see [BACKUP_AND_RESTORE.md](BACKUP_AND_RESTORE.md)).
Backups older than 14 days are pruned on each deploy (`BACKUP_KEEP_DAYS`); copy them off the server.

### Optional approval gate

To require a click before production deploys, add yourself as a **required reviewer** on the
`production` environment. Deploys then wait in the Actions tab until approved.
