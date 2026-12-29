# NOVA security report

## Verified controls

- JWT secrets have no source-controlled fallback. Non-local startup requires a valid private signing key. Database account status, token version, revocation and current roles are checked. Rotation is documented in [docs/JWT_SECRET_ROTATION.md](docs/JWT_SECRET_ROTATION.md).
- Isolated tests cover refresh rotation, logout, expired and tampered tokens, role boundaries and resource ownership.
- CORS permits only the configured origin and its loopback alias. OPTIONS and wishlist PUT were checked in MockMvc and Chrome.
- REST errors use generic server-error details. Request IDs accept only a restricted character set and are returned in `X-Request-ID`.
- R2 validation tests cover invalid signatures, oversized uploads, missing private bucket configuration, storage errors, content-addressed deduplication and shared-image retention. SDK calls were mocked. No live bucket was accessed.
- AI endpoints have local per-client and global limits, with optional Redis counters. Local limits remain active if Redis is unavailable. Reverse-proxy address handling requires deployment configuration. AI prompts are untrusted input and provider responses must be validated against catalogue IDs. No paid provider calls were made.
- `.env`, runtime state, backups and common key formats are ignored. The initial workspace project files were untracked. No files were committed or pushed.

## Dependency checks

On 16 December 2026, npm audit initially reported 16 development-tool findings, including one critical and one high. Targeted transitive overrides patched the reported packages. The subsequent full npm audit reported zero findings. Production-only audit also reported zero before remediation. The production and development Angular builds and browser suite passed after the changes.

The Maven OSV batch check examined 206 unique dependency coordinates and returned no findings. This is a point-in-time advisory check and does not establish absence of vulnerabilities. CI repeats the scans. Review overrides when updating Angular or its toolchain.

## Remaining risks

- Live Supabase, R2, Upstash, hosted AI, production TLS, proxy headers and deployment configuration were not tested. The opt-in live Redis test was skipped.
- R2 upload and shared-object retention behavior were tested with mocks only. Direct live deletion, private access and orphan inventory remain unverified. A dedicated bucket or isolated prefix and explicit approval are needed for live lifecycle testing.
- No penetration test, multi-instance failover drill, third-party security review or production secret rotation was performed.
- Provider-level spending caps, alerts, key rotation and production access controls require operator configuration. Redis outages reduce shared quotas to per-process enforcement.
- Swagger is disabled by default outside the local profile. Enable it only where API documentation exposure is intended.
