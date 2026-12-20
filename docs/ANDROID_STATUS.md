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
- Pinned libbox dependency and process-wide `Libbox.setup(SetupOptions)` initialization.
- Exact public API inventory from the resolved libbox 1.14.10 AAR in `docs/LIBBOX_API_1.14.10.md`.
- Android `VpnService` manifest registration and service scaffold.
- User-triggered Android VPN consent flow using `VpnService.prepare()`.
- Explicit UI state distinguishing granted VPN permission from an active tunnel.
- `ProfileStore`: validates configuration with `Libbox.checkConfig` and stores one active profile atomically in app-private internal storage. Reads are revalidated; profile content is never logged or written to shared storage.
- 1 MiB maximum profile size, enforced against UTF-8 bytes before invoking the native parser.
- Pure Kotlin `ProfileValidator` boundary and JVM unit tests for blank, oversized, accepted, parser-rejected, and multibyte UTF-8 inputs.
- GitHub Actions now runs `testDebugUnitTest` in addition to the debug build.
- User-facing profile editor with paste/import-from-file, validate-and-save, load, and delete actions.
- File imports use Android's Storage Access Framework and enforce the size limit while streaming; parser errors are presented without exposing raw configuration text.

## Build status

GitHub Actions runs 28 and 29 passed for the profile storage and documentation commits. The profile import UI and profile-validator test changes are being checked by CI; verify the latest run before treating them as build-safe.

## Not implemented or verified yet

- Full `PlatformInterface` adapter for Android connectivity, notifications, and socket protection.
- `CommandServer` creation and lifecycle integration.
- TUN establishment from libbox `TunOptions` and safe file-descriptor ownership/cleanup.
- Foreground notification lifecycle for an active VPN.
- Multiple named profiles or profile selection.
- Automated tests for malformed, oversized, and valid profile inputs.
- Actual proxy connection, DNS/IPv4/IPv6 routing, reconnect, or leak testing.
- Physical-device test or release-signed APK.

## Next engineering tasks

1. Add automated tests for profile import, validation, size limits, and storage behavior.
2. Implement the required callbacks from the pinned `PlatformInterface` contract using Android APIs and explicit safe behavior for unsupported capabilities.
3. Connect `openTun(TunOptions)` to `VpnService.Builder.establish()`, preserving descriptor ownership and cleanup on stop, revoke, and failure.
4. Own `CommandServer` in the VPN service and start only validated profiles.
5. Add foreground-service notification and truthful engine-state reporting.
6. Test DNS, IPv4/IPv6 routing, reconnect, process death, revoke, and traffic leaks on Android 10 hardware.

**Important:** granting Android VPN permission or saving a valid profile is not a VPN connection. The current service registration is a scaffold only; it deliberately does not establish a tunnel or claim that traffic is protected. A successful APK build alone does not prove VPN functionality.
