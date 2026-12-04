# PARY Universal Connect

## Product contract

A PARY account must work for a student at any university, even when that university has no supported integration. External connectivity is optional; the local academic workspace remains usable offline.

Distinguish:
- PARY identity — the student's PARY account and local profile.
- Institution — the university or college.
- Provider — Platonus, Moodle, Canvas, a university portal, calendar, file import, or manual entry.
- Capability — profile, schedule, grades, attendance, assignments, exams, or transcript.

An institution is not the same thing as a provider. One institution may expose several providers, and one student may connect more than one provider.

## Connection channels

1. Official/documented provider API or institution-approved OAuth integration.
2. Official login flow requiring user interaction (SSO, MFA, CAPTCHA, consent). Completing login does not itself grant permission to scrape the site; data access still requires an approved API/export.
3. Read-only calendar subscription or iCalendar import. The current Android implementation imports recurring weekly VEVENT entries from .ics files, handles time zones and biweekly parity, and deliberately skips one-off events rather than repeating them every week.
4. Structured file import (CSV/XLSX and supported PDF exports), with preview and user confirmation.
5. Manual entry, always available and never blocked by provider failures.

No password collection for a provider that cannot be verified. No CAPTCHA/MFA bypass, credential forwarding to third-party proxies, hidden WebView scraping, or brute-force endpoint discovery.

## Provider adapter contract

Each provider adapter declares its identity, provider kind, supported capabilities, URL matcher, interactive authentication requirements, and per-capability synchronization results. Adapters are independently versioned and tested. A failure in one capability must not discard successful data from another.

The AcademicProviderAdapter contract and normalized connection result types live in the Android data layer. The adapter boundary is provider-neutral so a new university does not require changes to the academic UI or calculation engine.

## Security rules

- Provider passwords are never sent to PARY's backend.
- Secrets are held in memory only for the shortest possible time and cleared after use.
- Persisted refresh/session credentials, if required, must be encrypted with Android Keystore-backed keys.
- Never log passwords, tokens, cookies, full authentication bodies, or student identifiers.
- HTTPS only; reject URLs containing user-info credentials.
- Redirects carrying credentials or session material must remain on the verified origin.
- A user must see and confirm the institution/provider domain before credentials are submitted.
- Remote adapter configuration must be signed, versioned, origin-bound, and revocable.

## Failure and fallback policy

- 401: authentication/session issue; ask for re-authentication, do not probe other routes.
- 403: access forbidden; stop direct API probing. Explain that this is not proof of a wrong password. Offer independent alternatives such as calendar/file import/manual mode.
- 404, 405, 501: the specific route or method may be unsupported; only these are eligible for controlled route discovery.
- 408, 425, 429, 5xx, transient network errors: retry with bounded exponential backoff and honor Retry-After.
- TLS/certificate errors: fail closed. Never disable certificate validation.
- Partial sync: retain successful modules, preserve last-known-good data for failed modules, and report module-level freshness.

## Data integrity

Every imported record must retain source identity, remote identifier when available, fetched timestamp, and a stable deduplication key. Manual edits must not be silently overwritten by a later import. Conflicting values are retained as competing observations until resolved; never guess which grade is correct. Deletions from a provider require explicit evidence and must not be inferred from an empty/partial response.

## Readiness gates before a provider is advertised as supported

- A documented or institution-approved access path exists.
- The provider owner/origin is verified.
- Authentication, MFA/CAPTCHA, token expiry, rate limits, and logout are tested.
- Contract tests cover representative response fixtures and malformed responses.
- Schedule, grades, attendance, assignments, and profile are tested independently.
- Partial failures preserve successful and previously imported data.
- No secrets appear in logs, crash reports, analytics, or exported backups.
- CI build, unit tests, static checks, and a real-device smoke test pass.

## Rollout strategy

1. Keep manual mode available from first launch.
2. Add calendar and structured file import as independent alternatives.
3. Stabilize the Platonus adapter against approved access and real university test accounts.
4. Add Moodle/Canvas/university portal adapters only where official APIs and permissions exist.
5. Expand the institution catalog based on verified configurations, not guessed URLs.
