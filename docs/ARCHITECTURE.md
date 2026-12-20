# HOSHI VPN — Architecture (Draft)

## Principles

1. Reuse a maintained upstream tunnel engine rather than writing cryptographic protocols.
2. Keep the UI, profile management, route scoring and platform adapters separate.
3. Make route selection explainable and testable; no opaque "AI speed" claims.
4. Require explicit consent for VPN activation and any optional source discovery.
5. Keep diagnostics local by default and never collect traffic contents.

## Proposed components

- **Client UI:** connection controls, profile/source management, status and diagnostics.
- **Platform adapter:** Android VPN service first; Windows adapter in a later milestone.
- **Engine adapter:** narrow interface around a pinned sing-box version; isolate upstream-specific APIs.
- **Profile pipeline:** parse, validate, deduplicate and label profiles. Never execute downloaded scripts.
- **Health checker:** bounded connection and latency tests with timeouts and rate limits.
- **Route scorer:** deterministic score using reachability, latency, recent success and stability; expose the reasons for each choice.
- **Local history:** minimal, user-clearable measurements; no traffic payloads or credentials in logs.

## First implementation milestone

Build only a minimal Android proof of concept with:
- a user-imported test profile,
- explicit Android VPN permission,
- connect/disconnect and truthful state reporting,
- basic diagnostics and safe redaction.

Do not add automatic public-source harvesting until the threat model, source allowlist policy, parser limits and privacy behavior are reviewed.

## Open decisions

- Exact sing-box release and Android integration artifact.
- Minimum Android version and supported CPU ABIs.
- Windows integration method.
- Project license after dependency/license review.
- Whether any remote source list is necessary; local/user-provided profiles are preferred for the first prototype.
