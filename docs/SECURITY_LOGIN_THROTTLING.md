# Authentication throttling policy

The backend enforces authentication throttling in PostgreSQL. It is independent
of gateway/IP rate limiting; both layers are expected to remain enabled.

## Policy

- Account bucket: five consecutive failed password attempts; the counter resets after 15 minutes without another failure.
- Client bucket: twenty consecutive failed attempts from the same socket peer address; the counter resets after 15 minutes without another failure.
- A bucket is locked for 15 minutes when its threshold is reached.
- Successful authentication clears the account bucket. It does not clear the
  client bucket because clients may be shared by multiple people behind NAT.
- Expired buckets are purged during subsequent authentication checks and failed-login writes. Rows have a
  bounded expiry and do not represent permanent account lock state.
- Unknown usernames and locked/disabled accounts return the same generic
  authentication response. No raw username, client address, password, or token
  is written to the throttling table.
- Account and client identifiers are normalized and HMAC-SHA-256 hashed using
  the configured JWT secret before persistence. Include the throttling state in
  key-rotation planning.
- Client identity uses the direct socket peer address. Forwarded headers are
  deliberately not trusted by the backend. Only enable forwarded client IPs
  after configuring an explicit trusted-proxy allowlist at the edge.

## Shared-store outage behavior

Authentication fails closed when PostgreSQL cannot read or update throttling
state. The login endpoint returns HTTP 503 rather than silently bypassing
protection. This preserves brute-force controls but means legitimate logins are
unavailable during a PostgreSQL outage. Monitor database availability and the
`ems.auth.login.failure` and `ems.auth.login.throttled` counters. Metrics use
only the fixed `scope` tag (`account` or `client`), never identifiers.

## Configuration

- `app.security.max-login-attempts` (default `5`)
- `app.security.max-client-login-attempts` (default `20`)
- `app.security.lockout-minutes` (default `15`)
- `app.security.login-attempt-window-minutes` (default `15`)

The gateway rate limiter remains complementary. Do not trust
`X-Forwarded-For` or similar headers unless only configured, trusted proxies
can supply them.
