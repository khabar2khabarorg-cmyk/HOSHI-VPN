# Android Prototype Status

## Current milestone

The Android project uses the pinned sing-box Android binding:

- Maven coordinate: `com.github.singbox-android:libbox:1.14.10`
- Repository: JitPack (configured in `settings.gradle.kts`)
- Dependency license: GPL-3.0; review `THIRD_PARTY_NOTICES.md` before redistribution.
- Minimum Android API: 24; Android 10 on the Samsung Galaxy A20s is within the declared OS range.

## Implemented

- Android application module and launch screen.
- GitHub Actions debug-build workflow and temporary artifact upload.
- Pinned libbox dependency.
- Process-wide `Libbox.setup(SetupOptions)` initialization using the exact pinned artifact API.
- Exact public API inventory from the resolved libbox 1.14.10 AAR in `docs/LIBBOX_API_1.14.10.md`.
- Android `VpnService` manifest registration and service class.
- User-triggered Android VPN consent flow using `VpnService.prepare()`.
- Explicit UI state that distinguishes granted VPN permission from an active tunnel.
- `ProfileStore`: validates sing-box JSON with the pinned native `Libbox.checkConfig` parser and stores one active profile atomically in app-private internal storage. Reads are revalidated; profiles are never logged or written to shared storage.
- A 1 MiB profile-size limit to bound accidental oversized imports.

## Build status

GitHub Actions run 23 passed for commit `1abd1cf75c6a9a8671f14d3f6229a9eedb30cb8f`. This validates the documented API inventory and the then-current Android project compilation.

Every subsequent code change must be validated by its own CI run before it is treated as build-safe.

## Not implemented or verified yet

- Full `PlatformInterface` adapter for Android connectivity, notifications, and socket protection.
- `CommandServer` creation and lifecycle integration.
- TUN establishment from libbox `TunOptions` and safe file-descriptor ownership/cleanup.
- Foreground notification lifecycle for an active VPN.
- User-facing profile import UI and profile selection/management.
- Automated tests for malformed, oversized, and valid profile inputs.
- Actual proxy connection, DNS/IPv4/IPv6 routing, reconnect, or leak testing.
- Physical-device test or release-signed APK.

## Next engineering tasks

1. Implement every required callback from the pinned `PlatformInterface` contract using Android APIs and explicit safe behavior for unsupported capabilities.
2. Connect `openTun(TunOptions)` to `VpnService.Builder.establish()`, preserving descriptor ownership and cleanup on stop, revoke, and failure.
3. Add user-facing profile import and selection around `ProfileStore`; start only validated user-supplied profiles.
4. Own `CommandServer` in the VPN service and start only validated profiles.
4. Add foreground-service notification and truthful engine-state reporting.
6. Test DNS, IPv4/IPv6 routing, reconnect, process death, revoke, and traffic leaks on Android 10 hardware.

**Important:** granting Android VPN permission is not a VPN connection. The current service registration is a scaffold only; it deliberately does not establish a tunnel or claim that traffic is protected. A successful APK build alone does not prove VPN functionality.
