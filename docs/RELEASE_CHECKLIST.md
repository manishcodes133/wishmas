# Release checklist

Work through this for every production release. Tick each item only after doing it on the real
deployment; a passing build is not a release.

## A. Before the release

- [ ] CI is green on the release commit: frontend type check, lint and build; backend package and
      migration checks; both Docker images; compose and Caddyfile validation.
- [ ] Test suites pass locally: `./scripts/verify.sh` (Docker required).
- [ ] New migrations are additive. No applied migration was edited (CI fails on gaps or duplicates,
      not on edits; review `git diff` on `db/migration`).
- [ ] New environment variables are documented in [ENVIRONMENT_VARIABLES.md](ENVIRONMENT_VARIABLES.md)
      and set in `infrastructure/.env.production`.
- [ ] No secret is in the diff (`git diff --stat`, and review any `.env*`, `*.yml` or `*.properties`).
- [ ] A fresh backup has been taken, copied off the server, and its checksum checked.

## B. Deploy

- [ ] `git pull`, then `docker compose -f infrastructure/compose.prod.yml --env-file infrastructure/.env.production up -d --build`.
- [ ] `ps` shows `backend` as healthy and `web` as running.
- [ ] The backend log shows `Successfully applied N migrations` or `Schema ... is up to date`, and no
      `ERROR` lines.

## C. Smoke tests (manual, on the production domain)

**Platform and security**
- [ ] `https://<domain>` loads over HTTPS with a valid certificate; `http://` redirects.
- [ ] Response headers on `/` include HSTS, CSP, `X-Frame-Options: DENY` and `nosniff`. The browser
      console shows no CSP violations while you use the app.
- [ ] `/actuator/health` returns `{"status":"UP"}` only. `/actuator/metrics`, `/swagger-ui.html` and
      `/v3/api-docs` return 404.

**Accounts**
- [ ] Register → a verification e-mail arrives from `MAIL_FROM`, the link opens `https://<domain>/verify-email`
      and works → sign in.
- [ ] Forgot password → the reset e-mail arrives → reset works → old sessions are signed out.
- [ ] Sign out, then press Back: the protected pages don't show data.

**Organizations and events**
- [ ] Create an organization → invite a second account by e-mail → accept the invitation from the
      e-mail.
- [ ] Create an event → both accounts register and complete their wishlists → run matching → each
      sees only their own recipient.
- [ ] Anonymous chat works live in both directions; WebSocket messages arrive without a reload.
- [ ] Gift tracking, a wall post with a photo, a greeting card and one game all work.
- [ ] Guess, then reveal (manually) → each person sees only their own Santa.

**Administration**
- [ ] Platform admin: overview counts are plausible; the audit log shows the actions above.
- [ ] Suspend the test account → its next request signs it out → reinstate it.

**Operations**
- [ ] Run `./scripts/backup.sh` → the files exist and the checksum verifies.

## D. After the release

- [ ] Watch the logs for 30 minutes for `ERROR`, and for `WARN` from schedulers.
- [ ] No growth in `FAILED` e-mail deliveries (query in [OPERATIONS.md](OPERATIONS.md) §4).
- [ ] Remove the test accounts and data created during the smoke tests, or keep them in a clearly
      named test organization.
- [ ] Record the release: version or commit, date, the operator, and the migrations applied.

## E. Rollback

- **Application only** (no new migrations): check out the previous commit, or set the previous
  `BACKEND_IMAGE` and `WEB_IMAGE`, then `up -d`.
- **With new migrations:** migrations aren't reversible automatically. Restore the backup from step A
  into a fresh volume ([BACKUP_AND_RESTORE.md](BACKUP_AND_RESTORE.md) §3), then deploy the previous
  version. Data written after the backup is lost, so decide before restoring.
