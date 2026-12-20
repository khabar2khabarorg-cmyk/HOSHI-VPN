# HOSHI VPN

**A privacy-conscious, adaptive VPN client for Android and Windows.**

HOSHI is an independent open-source project intended to make secure connectivity easier to manage. The first milestone is a small, testable Android prototype; Windows support will follow on a shared core.

> **Status: early planning / repository bootstrap.** This repository is not yet a working VPN client. No APK or Windows installer is available.

## Project goals

- One-tap connection and clear connection status.
- Import and manage user-provided VPN profiles.
- Measure latency, reachability and observed stability before recommending a route.
- Optional discovery of public configuration sources, with source attribution and validation.
- Adaptive server selection based on locally stored test results.
- Android system-wide VPN through Android's supported VPN service APIs, with explicit user consent.
- A Windows client sharing the platform-independent selection and profile logic.
- Privacy by design: do not inspect or store traffic contents; minimize diagnostics and keep learning data local by default.

## Initial technical direction

- **Connection engine:** evaluate a pinned, stable sing-box release for the first prototype.
- **Android integration:** use the supported Android VPN service model and the upstream Android integration as a reference.
- **Windows:** evaluate the supported sing-box Windows integration after the Android proof of concept.
- **Adaptive logic:** begin with transparent, deterministic scoring (reachability, latency, recent success and stability). Do not claim machine learning until it is implemented and measured.

The engine version, integration approach and licenses must be verified against upstream documentation before implementation or release. HOSHI is independent and is not an official product of the sing-box, Hiddify, Xray or Nova projects.

## Milestones

1. Repository, architecture and security baseline.
2. Minimal Android connection prototype using a test profile supplied by the user.
3. Repeatable connectivity, resource-use and failure-recovery tests.
4. Profile validation and adaptive route selection.
5. Windows prototype and shared logic.
6. Release packaging, documentation and license compliance review.

## Important limitations

The application can be free and open source; that does not make VPN servers or public configurations free, trustworthy, fast or continuously available. A server operator may be able to observe connection metadata and unencrypted traffic. HOSHI must not promise anonymity or guaranteed access.

## Contributing

The architecture and security decisions are being documented before implementation. Please report reproducible bugs with device/OS details and logs that have been scrubbed of credentials, profile links and personal data.

## License

**License selection is pending.** The project will document its own license and all third-party notices after the selected engine and dependencies have been reviewed. Do not assume that every dependency uses the same license.
