# NOVA LINK — Backend contracts (derived from `backend/src/server.js`; the code is authoritative)

All bodies are JSON. Errors: `{ "success": false, "error": "<message>" }` with 400/401/403/404/429/500/503. Authenticated routes need `Authorization: Bearer <accessToken>`.
Status: these contracts match the source by reading it; the live API suite that checks them has **not been run yet**.

## Auth
- `GET /health` → `{ok, service, db:"postgres"|"sqlite", ts}`
- `POST /v1/auth/register` `{email, password(8–200), username(3–32), deviceId?}` → 201 `{success, account:{novaId, username, email, displayName, emailVerified}, session:{accessToken, refreshToken, expiresIn, deviceId}}`; 400 on invalid/duplicate.
- `POST /v1/auth/login` `{email|username, password, deviceId?}` → 200 same shape (account also has `bio`, `avatarUrl`); 401 invalid credentials.
- `POST /v1/auth/refresh` (own rate limit: 300 per 15 min per IP, separate from login/register at 40) `{refreshToken, deviceId?}` → `{success, session:{accessToken, refreshToken, expiresIn}}`. Old token is revoked (rotation). Presenting a revoked token revokes all of that user's active refresh tokens.
- `POST /v1/auth/logout` (auth) `{refreshToken?}` → `{success:true}`
- `GET /v1/me` (auth) → `{novaId, username, email, displayName, bio, avatarUrl, emailVerified}` (note: no `success` wrapper)

## Users
- `GET /v1/users/search?q=` (auth, q ≥ 2 chars, excludes caller, max 20) → `[{id, username, displayName, avatarUrl, online}]`

## Conversations & messages
- `GET /v1/conversations` → `[{id, title, isGroup, lastMessagePreview, lastMessageAt, participantIds[], participants[{id, username, displayName}], unreadCount(always 0)}]`
- `POST /v1/conversations` `{participantIds:[userId…], title?}` → 201 conversation, or 200 with the existing one for a 1:1. 400 for empty/unknown participants.
- `GET /v1/conversations/{id}/messages?limit≤100&before=<ts>` (members only, else 403) → array oldest→newest of `{id, conversationId, senderId, text, ts, clientMsgId, status}`
- `POST /v1/conversations/{id}/messages` `{text≤4000, clientMsgId≤100}` (members only) → 201 message; 200 with the original message if `clientMsgId` repeats (duplicate prevention).
- `POST /v1/messages/{id}/ack` `{delivered?:bool, read?:bool}` (members only, not the sender) → `{success:true}`. Status moves `sent → delivered → read`, never backwards. Sender receives WS frame `{type:"ack", payload:{messageId, conversationId, userId, status, at}}`.

## WebSocket `/v1/realtime`
1. Client sends `{type:"auth", token:<accessToken>}` within 10 s. Success → `{type:"auth_ok", userId}`. Failure → `{type:"auth_error"}` then close code 4401.
2. Server pushes `{type:"message", payload:<message>}` to other members; `{type:"typing", conversationId, userId, typing}`; `{type:"ack", payload:{…}}`.
3. Client may send `{type:"typing", conversationId, typing}` (members only). Call relay frames `offer|answer|ice|hangup|reject` with `to` are forwarded with `from`; this is signalling only, not a calling system.
Android 0.9.2 handles `message`, `typing`, `ack` and `auth_ok`/`auth_error` frames. Reconnects use a fresh access token.

## Other
- `POST /v1/ai/chat` (auth) → 503 unless `AI_API_KEY` is set. `GET /v1/admin/users` (role `admin` only).

## NOT IMPLEMENTED on the server
OTP verify, password forgot/reset, `PATCH/DELETE /v1/me`, `/v1/devices/push`, REST call endpoints, media upload, groups management (roles/permissions), contacts, blocking, status updates, push notifications.
