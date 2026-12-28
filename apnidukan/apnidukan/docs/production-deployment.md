# Apni Dukan backend: production verification and deployment

This is a deployment template, not evidence that a production environment has been provisioned. The current workspace has no production credentials, public DNS/TLS endpoint, Cloudflare account credentials, or Docker daemon. Do not mark the service production-ready until the gated checks below pass in the target environment.

## What was verified here

* Java 21 Maven test suite: **115 tests, 0 failures, 0 errors, 4 skipped**. The four skipped tests are MySQL/Testcontainers integration tests because Docker is unavailable.
* Maven package: succeeds with Java 21.
* Local MySQL 8 Windows service is running, but no DB credentials are configured in this environment, so no database connection or migration was attempted.
* No live API smoke tests, R2 upload/download test, SMTP delivery test, TLS/DNS, Nginx validation, backup restore, or production load test has been performed.

`DatabaseArchitectureIntegrationTests` starts a clean MySQL 8.4 Testcontainer, runs Flyway and Hibernate validation, checks the latest schema/migration version (V19), foreign keys/constraints, and concurrent inventory and order-reservation behavior. Run it on a Docker-enabled runner before release. It is not a substitute for testing the target MySQL 8 server.

## Environment checklist

Store secrets in a root-owned secret manager or `/etc/apnidukan/apnidukan.env` with mode `0600`; never commit the file or place values in the unit file, logs, or command-line arguments.

| Variable | Required | Notes |
|---|---:|---|
| `DB_URL` | Yes | JDBC URL for a dedicated MySQL 8 database, TLS enabled for remote DB, `serverTimezone=UTC`; include the server's verified SSL options. |
| `DB_USERNAME`, `DB_PASSWORD` | Yes | Dedicated least-privilege application account. Restrict DDL privileges after migrations if your release process runs Flyway separately. |
| `JWT_SECRET` | Yes | Cryptographically random, at least 256 bits; stable across rolling restarts and stored in a secret manager. Rotation invalidates outstanding tokens. |
| `SPRING_PROFILES_ACTIVE` | Set by systemd | `prod`. |
| `DB_POOL_MAX_SIZE`, `DB_POOL_MIN_IDLE` | Optional | Hikari defaults are 20 and 5; size for DB connection limits and replica count. |
| `R2_ENABLED` | Optional | `false` unless the target bucket is provisioned and tested. If true, set all four R2 credential/bucket variables below. |
| `R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET` | Conditional | R2 S3-compatible credentials; backend only, scoped to the intended bucket. |
| `R2_PUBLIC_BASE_URL` | Optional | Set only when the custom domain/CDN and bucket policy are intentionally public; otherwise leave unset for presigned downloads. |
| `CASHFREE_ENABLED` | Optional | `false` until production merchant account, webhook, and any split-settlement capability are approved and tested. |
| `CASHFREE_CLIENT_ID`, `CASHFREE_CLIENT_SECRET`, `CASHFREE_WEBHOOK_SECRET` | Conditional | Production credentials only when Cashfree is enabled. Never use sandbox keys in production. |
| `CASHFREE_BASE_URL`, `CASHFREE_API_VERSION` | Optional | Set to the provider's current production endpoint and supported API version after provider verification. |
| `CASHFREE_EASY_SPLIT_ENABLED`, `CASHFREE_EASY_SPLIT_APPROVAL_REFERENCE` | Conditional | Leave split disabled absent explicit provider enablement and recorded approval reference. |
| `CASH_ON_DELIVERY_ENABLED` | Optional | Choose according to operations policy. |
| `API_DOCS_ENABLED` | Optional | Defaults false in `prod`; enable only temporarily or behind an authenticated network boundary. |
| `SERVER_PORT`, `MANAGEMENT_PORT` | Optional | Defaults 8080 and 8081; management endpoint binds to loopback. |
| `SUBSCRIPTIONS_EXPIRY_CRON`, `SUBSCRIPTIONS_REMINDER_CRON` | Optional | Set an agreed server timezone and schedule. Multiple replicas may duplicate scheduled sends unless jobs are externally coordinated. |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | Required for email | Gmail SMTP account/app password; keep outside source and verify delivery/retry behavior with a controlled mailbox. |

`application-prod.properties` requires the DB URL, username/password, and JWT secret. R2/Cashfree are feature-gated. Production errors omit messages, binding details, stack traces, and exception class names. Hibernate remains `validate`; Flyway clean is disabled.

Admin bootstrap is disabled by default. For a one-time setup, set `ADMIN_BOOTSTRAP_ENABLED=true`, `ADMIN_BOOTSTRAP_EMAIL`, and `ADMIN_BOOTSTRAP_PASSWORD` in the application process environment (optionally set `ADMIN_BOOTSTRAP_NAME`), then start the backend. It creates or updates that account as active, email-verified, and assigned the `ADMIN` role, storing only a BCrypt password hash. While enabled, it resets that account's password at every startup, so disable it immediately after the initial run and never leave it enabled for normal production operation.

## Clean-database release gate

Use an isolated disposable MySQL 8 database or the Docker-enabled integration suite. Do not point the clean-schema test at a production or shared database.

1. Provision an empty database and a temporary migration-capable test principal.
2. Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and a throwaway `JWT_SECRET` in the test process environment.
3. Run `mvnw.cmd test` on Windows or `./mvnw test` on Linux. Ensure the Testcontainers suite is not skipped; fail the release if integration tests are disabled.
4. Start the application with `SPRING_PROFILES_ACTIVE=prod` against the disposable schema. Verify Flyway reaches V19, Hibernate `ddl-auto=validate` completes, and `/actuator/health` reports `UP`.
5. Test all endpoints with role-separated customer, shopkeeper, and admin accounts; check 401/403/ownership boundaries and sensitive response fields. Test nearby queries, cart shop restriction, order transitions, payment duplicate/invalid signatures, stock concurrency, subscription expiry, mail, and R2 upload/delete/presigned URL behavior.
6. Record API smoke-test results and verify that no request/response logs contain credentials, OTPs, authorization headers, payment secrets, or signed URLs.

The local run in this workspace cannot satisfy gates 1–5: Docker is absent, application DB credentials were not supplied, and provider credentials are not available. The integration suite currently uses MySQL 8.4.0 Testcontainers; explicitly verify compatibility with the production MySQL 8 minor version.

## Build and systemd deployment

Use a pinned Java 21 runtime and build artifact in CI:

```bash
./mvnw clean verify
./mvnw -DskipTests package
```

The first command must run with Docker available so integration tests execute instead of being skipped. Publish the exact tested JAR with a checksum and keep the previous release artifact.

On a Linux host:

1. Create a non-login `apnidukan` user; install the JAR under `/opt/apnidukan/releases/<release-id>/apnidukan.jar`; point `/opt/apnidukan/current` at the selected release.
2. Create `/etc/apnidukan/apnidukan.env`, owned by root and readable only by root/the deployment service as appropriate (`chmod 0600`); populate the checklist above.
3. Install `deploy/apni-dukan-api.service` to `/etc/systemd/system/`, create required directories with restrictive ownership, then run `systemctl daemon-reload`, `systemctl enable --now apni-dukan-api`, and inspect `systemctl status` and `journalctl -u apni-dukan-api`.
4. Install `deploy/nginx/apnidukan.conf` after replacing the example hostname and certificate paths. Obtain/renew certificates using the organization's ACME process. Run `nginx -t`, reload Nginx, and verify HTTP redirects to HTTPS and the certificate chain/expiry.
5. The supplied Nginx file is an API reverse-proxy template, not an SPA server. For a frontend, serve its built static files from a separate same-origin Nginx location/domain and proxy `/api/` to the backend; do not expose port 8080/8081 publicly. Same-origin hosting avoids permissive CORS.
6. Probe `http://127.0.0.1:8081/actuator/health` locally from the host. Nginx denies public `/actuator/`. Configure external monitoring to check through a private network/agent, not by opening the management port to the internet.
7. Configure host firewall rules, MySQL TLS/network allowlists, log forwarding/retention, disk alerts, certificate-expiry monitoring, and an external uptime alert before enabling customer traffic.

Logs go to stdout/stderr for systemd journal collection. Configure journald retention/forwarding and access controls at the OS level; do not log request bodies, auth headers, OTP values, payment credentials, or presigned URLs.

## Nginx/API behavior and caching

The API uses stateless bearer tokens. Only HTTPS should be public; terminate TLS at Nginx and forward `X-Forwarded-Proto`. The sample config sets upload limits and long-lived caching only on `/assets/`; do not apply immutable caching to API or dynamic presigned URLs. R2 objects are immutable random keys: the backend sets cache headers, using private short cache-control without a public CDN and year-long immutable caching with a configured public CDN.

The backend allows `http://localhost:5173` by default for local development. Production should prefer the same-origin proxy setup above. If the frontend must use a distinct origin, set `CORS_ALLOWED_ORIGINS` to its exact origin(s) in the backend environment; comma-separate multiple origins. The production profile requires this setting. The backend allows only the configured origins, common API methods, and the `Authorization`, `Content-Type`, and `Accept` headers. Never use wildcard origins with credentials. Verify browser preflight and bearer Authorization requests against the configured origin.

## Backups, restore, rollback

Back up MySQL using encrypted storage, least-privilege credentials, off-host replication, and tested retention. Example logical backup:

```bash
umask 077
mysqldump --defaults-extra-file=/etc/apnidukan/backup-client.cnf \
  --single-transaction --routines --triggers --events \
  --databases apni_dukan_db | gzip > /secure-backups/apni-dukan-$(date -u +%Y%m%dT%H%M%SZ).sql.gz
```

Protect and rotate the client option file; do not pass passwords in command arguments. Encrypt and copy backups to a separate failure domain. Validate backup integrity and restore into a new isolated database on a regular schedule:

```bash
gzip -t /secure-backups/<backup-file>.sql.gz
gunzip -c /secure-backups/<backup-file>.sql.gz | mysql \
  --defaults-extra-file=/etc/apnidukan/restore-client.cnf apni_dukan_restore_test
```

Never restore over the live database as a routine rollback. Point-in-time recovery/binlogs and data-loss approval are required for an incident restore. Flyway migrations are forward-only; do not run `flyway clean` in production. For an application rollback, retain the previous immutable release and switch `/opt/apnidukan/current` back, then restart and verify health. If the new release has applied a migration incompatible with the prior binary, deploy a forward-fix or restore a pre-migration DB snapshot in a planned maintenance window; do not assume binary rollback reverses schema changes.

## API reference and known limitations

When enabled outside `prod`, Springdoc exposes `/v3/api-docs` and `/swagger-ui/index.html`; in production both are disabled by default using `API_DOCS_ENABLED=false`. The API controllers are the authoritative contract; validate request/response DTOs and status codes against the OpenAPI document generated by the deployed build before frontend integration.

Remaining release blockers: MySQL 8 integration/migration/schema-validation suite has not executed in this environment; real Cashfree webhook and settlement approval, Gmail SMTP, Cloudflare R2, HTTPS/Nginx, backups/restores, production authorization smoke tests, load/concurrency characterization, frontend deployment, and monitoring/alerting require deployment credentials/infrastructure and independent verification. This backend is **not certified production-ready** by the checks run here.
