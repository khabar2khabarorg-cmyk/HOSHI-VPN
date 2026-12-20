# Security and Privacy Baseline

This document is a starting checklist, not a security audit or a claim that the application is already secure.

## Non-negotiable rules

- Never request, store or commit VPN credentials, private keys, subscription URLs or personal tokens in the repository.
- Never log traffic contents, passwords, full configuration links or authentication material.
- Redact sensitive fields from diagnostics and crash reports.
- Treat public configuration feeds and imported profiles as untrusted input.
- Parse with strict size/time limits; reject malformed or unsupported profiles.
- Do not download or execute scripts/binaries from configuration sources.
- Use HTTPS for source retrieval and validate certificates normally.
- Explain that VPN providers can observe metadata and may see unencrypted traffic.
- Make source discovery optional and disclose the sources being queried.
- Keep connection history local by default and provide a clear-data control.

## Before every release

- Review dependency versions, provenance, licenses and known vulnerabilities.
- Pin engine and library versions; avoid floating dependencies.
- Build reproducibly where practical and publish checksums.
- Test DNS behavior, IPv4/IPv6 handling, reconnect behavior and failure states.
- Verify that traffic does not silently bypass the VPN when the user expects full-device routing.
- Review permissions and exported Android components.
- Remove secrets and personal data from logs, screenshots and test artifacts.

## Reporting

Do not publish exploitable vulnerabilities or private credentials in public issues. A private reporting channel must be configured before a public production release.
