# Production configuration validation

The backend runs `ProductionConfigurationValidator` only when the Spring `prod` profile is active. Validation executes during application startup and aborts startup when a required security or connection setting is missing or unsafe.

## Enforced checks

- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` and `CORS_ALLOWED_ORIGIN` must be present.
- `DB_URL` must use the PostgreSQL JDBC scheme, include a host, and must not target localhost, loopback or a wildcard address.
- `JWT_SECRET` must be Base64 and decode to at least 32 bytes (256 bits).
- `CORS_ALLOWED_ORIGIN` must be one exact HTTPS origin. Wildcards, paths with query strings and fragments are not accepted.
- `SWAGGER_ENABLED=true` is rejected in production. It may be omitted or set to false.

The validator reports property names and validation reasons only. It does not include configured values or secret material in exceptions.

## Deployment notes

Supply all credentials through the deployment platform's secret/environment configuration. Do not copy development-profile credentials into a shared environment. Configure the production profile explicitly with `SPRING_PROFILES_ACTIVE=prod`, use a managed PostgreSQL endpoint and an HTTPS frontend origin.

This startup validation is a guardrail, not a complete deployment audit. It does not prove database reachability, backup/restore readiness, gateway private networking, HTTPS termination, browser workflow parity or capacity. Those remain staging/release gates documented in [RELEASE_READINESS_73_83_85.md](RELEASE_READINESS_73_83_85.md).
