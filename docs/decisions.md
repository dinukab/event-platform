# Decisions

- Docker PostgreSQL is published on host port 5433: port 5432 is taken by a native PostgreSQL install on the dev machine.
- Seed migrations take the next free version number (no V100): Flyway rejects lower versions applied after a higher one.
- documents and audit_log move to Phase 3: quotations reference documents, and Phase 3 approvals must be audited.
- Refresh token is kept in localStorage, access token in memory: simple with a separate API origin, but readable by injected scripts (XSS). Revisit httpOnly cookies before production.
- Logout is client-side and refresh tokens cannot be revoked (stateless): a stolen one works until it expires (7 days) unless the user is disabled.
- No default JWT secret: without JWT_SECRET a random key is used, so it must be set in staging.
- Dev admin is created by a `dev`-profile seeder from ADMIN_PASSWORD, so no password or hash is committed.
- On Windows, if Maven fails with PKIX errors, set MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=Windows-ROOT.
- Google sign-in verifies the ID token on the backend and then issues our own JWTs. It is not linked to an existing password account with the same email, because password sign-up does not verify email addresses. Linking can be added once logged-in users can request it.
- Same Windows certificate issue for the running backend (needed to fetch Google's keys): set JAVA_TOOL_OPTIONS=-Djavax.net.ssl.trustStoreType=Windows-ROOT before `mvnw spring-boot:run`.
