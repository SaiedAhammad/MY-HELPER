# Security Specification — My Helper Firestore Rules

## 1. Data Invariants
- Every document under `/users/{userId}` and its subcollections belongs exclusively to the authenticated user whose `request.auth.uid == userId`.
- All writes require an authenticated user (`request.auth != null`) with `request.auth.token.email_verified == true`.
- Document IDs (`userId`, `downloadId`, `appId`, `serviceId`, `aiId`, `noteId`) must satisfy `^[a-zA-Z0-9_\-]+$` and `size() <= 128`.
- PII (`email`, `displayName`, `photoURL`) on `/users/{userId}` is readable strictly by the owner (`isOwner(userId)`), never by other authenticated users.
- `uid` / `ownerId` and `createdAt` are immutable after creation; `createdAt` and `updatedAt` are strictly validated against `request.time`.
- Shadow/ghost fields are rejected via `keys().hasOnly(...)` on create and `diff().affectedKeys().hasOnly(...)` on update.

## 2. Dirty Dozen Attack Payloads (All Must Return `PERMISSION_DENIED`)
1. Unauthenticated read of `/users/alice`
2. Authenticated user `bob` reading `/users/alice` (PII leak attempt)
3. Authenticated user `bob` creating `/users/alice/webapps/app1`
4. Creating `/users/alice` with `email_verified: false` (spoofed email token)
5. Creating `/users/alice` with extra shadow field `{ isAdmin: true }`
6. Creating `/users/alice/downloads/d1` with `ownerId: "bob"` instead of `request.auth.uid`
7. Updating `/users/alice/downloads/d1` to mutate `ownerId` or `createdAt`
8. Updating `/users/alice/downloads/d1` with `quality: "100k"` (invalid enum)
9. Creating `/users/alice/webapps/app1` with a 5KB `name` string (resource poisoning)
10. Creating `/users/alice/webapps/bad$id` with invalid path characters
11. Creating `/users/alice/aihub/unknown` with `serviceId: "evil"`
12. Querying `list` on `/users/alice/downloads` as user `bob`
