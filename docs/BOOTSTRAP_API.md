# Bootstrap API (draft, Surf 0.1.6)
POST /api/v1/device/assignment over HTTPS port 443, no redirects.
Authorization: Bearer <bootstrap credential>. Never use Avito cookies.
Request JSON: {"account_id":"fixture","nonce":"<base64 32 random bytes>"}.
Server authenticates device, authorizes account and returns HTTP 200:
{"payload":"<exact signed JSON string>","signature":"<base64 RSA SHA256 signature>"}
Signed payload fields: schema_version (1), account_id, nonce (exact request value), assignment_version (positive monotonic integer), expires_at_ms (UTC epoch milliseconds, at most 24 hours ahead), endpoint (HTTPS /api/v1/events/batch, no query, fragment or userinfo).
Same version may renew expiry with a fresh nonce but must retain the exact endpoint. Increment version on migration. Server must enforce account and device scope independently of client.
Client stores version floor and endpoint in private preferences. This is not hardware-backed anti-rollback against device restore or privileged tampering.
Provision trusted endpoint in app assets sync-bootstrap.json with {"endpoint":"https://<trusted-host>/api/v1/device/assignment"} and RSA X.509 DER public key in sync-bootstrap.der. Never bundle private keys or bearer credentials. Provision separate bootstrap and data credentials in Android Keystore-backed store scoped to account and host. Credentials are independently scoped by purpose (BOOTSTRAP or DATA), account and host, including on the same host. Legacy unscoped credentials require reprovisioning.
Without trusted configuration, sync is disabled. No production endpoint or credentials are provisioned.
Coordinator refreshes every five minutes during a verified document session; worker checks outbox every minute. Session invalidation cancels requests best effort. Server may already have accepted a request; durable idempotency is mandatory.
