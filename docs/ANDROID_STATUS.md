# Android Prototype Status

## Current milestone

The Android Gradle project declares the pinned sing-box Android binding:

- Maven coordinate: `com.github.singbox-android:libbox:1.14.10`
- Repository: JitPack (configured in `settings.gradle.kts`)
- Dependency license: GPL-3.0; review `THIRD_PARTY_NOTICES.md` before redistribution.
- Minimum Android API: 24; compatible at the OS level with the Samsung Galaxy A20s target running Android 10.

## Implemented

- Initial Android application module and launch screen.
- GitHub Actions workflow for debug APK compilation and temporary artifact upload.
- Pinned libbox dependency declaration.
- Internet permission for remote proxy connections.
- Minimal Android Application entry point.

## Build status

The latest attempted build (run 16) failed during Kotlin compilation. The attempted `HoshiApplication` initialization copied the upstream SFA setup call, but the pinned `com.github.singbox-android:libbox:1.14.10` artifact does not expose that API in the same form. That call has been removed to restore a clean baseline. The next CI run must be checked before considering the baseline build healthy.

## Not implemented or verified yet

- Exact generated API mapping for the pinned libbox artifact.
- libbox engine initialization and Android PlatformInterface adapter.
- Android `VpnService` tunnel and foreground-service lifecycle.
- Profile parser/import flow.
- Automatic server selection.
- Verified VPN connection or physical-device test.
- Release-signed APK.

## Next engineering tasks

1. Confirm the clean baseline compiles in CI.
2. Inspect the generated API shipped in the exact pinned libbox 1.14.10 artifact, rather than assuming it matches SFA's current source tree.
3. Implement a minimal `PlatformInterface` adapter and foreground `VpnService` using the matching API.
4. Add explicit VPN consent, safe start/stop lifecycle, notification, and descriptor cleanup.
5. Add strict profile parsing and validation before passing configuration to the engine.
6. Test DNS, IPv4/IPv6 routing, reconnect, and traffic leaks on Android 10 hardware.

A successful APK build alone does not prove that VPN traffic is routed correctly. Tunnel, DNS, IPv4/IPv6, reconnect and leak tests are required before calling the app functional.
