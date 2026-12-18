# Production configuration validation

The backend runs `ProductionConfigurationValidator` only when the Spring `prod` profile is active. Validation executes during application startup and aborts startup when a required security or connection setting is missing or unsafe.

## Enforced checks

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` and `CORS_ALLOWED_ORIGIN` must be present.
- `DB_URL` must use the PostgreSQL JDBC scheme, include a host, and must not target localhost, loopback or a wildcard address.
- `JWT_SECRET` must be Base64 and decode to at least 32 bytes (256 bits); backend access tokens are signed with HS256 only.
- `JWT_AUDIENCE` defaults to `ems-api` and is required in every signed access token. Missing or unexpected audiences are rejected.
- `CORS_ALLOWED_ORIGIN` must be one exact HTTPS origin. Wildcards, paths with query strings and fragments are not accepted.
- `SWAGGER_ENABLED=true` is rejected in production. It may be omitted or set to false.

The validator reports property names and validation reasons only. It does not include configured values or secret material in exceptions.

## Deployment notes

Supply all credentials through the deployment platform's secret/environment configuration. The standalone gateway must use the same `JWT_SECRET`, `JWT_AUDIENCE` and `employee-management-system` issuer contract; do not configure a separate Keycloak issuer/JWKS contract unless the backend is migrated in the same reviewed release. Do not copy development-profile credentials into a shared environment. Configure the production profile explicitly with `SPRING_PROFILES_ACTIVE=prod`, use a managed PostgreSQL endpoint and an HTTPS frontend origin.

This startup validation is a guardrail, not a complete deployment audit. It does not prove database reachability, backup/restore readiness, gateway private networking, HTTPS termination, browser workflow parity or capacity. Those remain staging/release gates documented in [RELEASE_READINESS_73_83_85.md](RELEASE_READINESS_73_83_85.md).


## Shared login throttling

The backend stores authentication failure state in PostgreSQL so lockouts are consistent across replicas and survive restarts. Defaults are five failed attempts per normalized account and 25 failed attempts per client address within a 15-minute window, with a 15-minute lockout. Expired rows are removed during authentication lock checks and failed-login processing. A successful login clears only the account bucket; client-address history is retained until expiry so one successful user cannot erase abuse from other users behind shared NAT.

- The database stores HMAC-SHA-256 fingerprints, not raw usernames or client addresses. Set `LOGIN_ATTEMPT_HASH_SECRET` to a dedicated high-entropy secret; if omitted, the application derives fingerprints using `JWT_SECRET`.
- The throttle store is fail-closed: if PostgreSQL cannot be queried or updated, authentication is denied rather than silently bypassing the control.
- Metrics are emitted as `ems.auth.login_attempts` and `ems.auth.login_throttled`, tagged only by throttle dimension (ACCOUNT or CLIENT), never by username or IP address.
- Forwarded headers are ignored by default. Set `EMS_TRUSTED_PROXY_CIDRS` to a comma-separated list of exact proxy IPs/CIDRs only when the backend is reachable through those trusted proxies. The custom forwarded-header filter captures the transport peer before any rewriting and applies Spring forwarded-header semantics only when that peer is trusted; the same captured peer and original `X-Forwarded-For` chain drive login throttling. The backend walks the chain from the trusted edge and selects the first untrusted address. Untrusted peers cannot spoof the request address or scheme with forwarded headers.
- Keep gateway-level IP throttling enabled as a complementary edge control. Do not trust arbitrary `X-Forwarded-For` values or expose the backend directly when relying on a proxy-provided client address.

The PostgreSQL throttle table is created additively by Liquibase changeset 013. Do not create or edit the table manually. The lockout counters are operational security state, not employee records; tests must use disposable PostgreSQL databases.
