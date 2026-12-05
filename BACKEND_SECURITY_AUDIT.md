# Backend security audit (static review of source; not a penetration test)

Fixed this pass (code changed, **not executed** — see BACKEND_TEST_RESULTS.md): import-time `db` null bug; membership checks on history, acks, typing; participant validation; 1:1 conversation reuse; email/username/password/text/clientMsgId validation; LIKE wildcard escaping; refresh-token reuse detection (revokes the user's active tokens); ack updates message status without downgrading `read`; WS bad token closes the socket with 4401; unauthenticated sockets time out after 10 s; async handlers wrapped so failures return 500.

Already adequate by inspection: JWT secret fails closed when `NODE_ENV=production` or `REQUIRE_SECRETS=1`; bcrypt cost 12; refresh tokens stored as SHA-256 hashes and rotated; parameterised SQL everywhere; auth rate limiting (40/15 min) and message limiting (120/min); production CORS defaults to deny.

Open issues:
- **Android stores access/refresh tokens in plain SharedPreferences.** Needs Keystore encryption. (High)
- Dev JWT secret is ephemeral when unset in development; fine for dev only.
- WebSocket frames and `/v1/ai/chat`, `/v1/conversations` list have no dedicated rate limit. `/v1/conversations` list does N+1 queries.
- Access tokens are not checked against revoked sessions until expiry (15 min).
- Logout requires a valid access token; an expired token cannot revoke its refresh token.
- No end-to-end encryption for internet messages: the server stores plaintext. TLS must be terminated by a proxy.
- WebRTC messages are relayed with no call state, auth of callee, TURN, or abuse limits.

## VIP Backend & Session pass (2026-12-04)

Additional hardening applied:
- Logout accepts refresh-token-only (expired access token no longer blocks revocation).
- Baseline security headers (nosniff, DENY frame, referrer-policy, Permissions-Policy, HSTS in production).
- Rate limit on conversation list endpoint.
- Android client now stores access/refresh tokens and account snapshot via SecureBox (AES-256-GCM / Android Keystore). Plain SharedPreferences path removed for secrets.

Still open:
- Online message bodies remain plaintext on the server (E2EE for internet path not finished).
- No global access-token blacklist before natural expiry.
- Email OTP / password-reset not implemented.
