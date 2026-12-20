# Android Prototype Status

## Current milestone

The Android Gradle project now declares the pinned sing-box Android binding dependency:

- Maven coordinate: `com.github.singbox-android:libbox:1.14.10`
- Repository: JitPack (configured in `settings.gradle.kts`)
- Dependency license: GPL-3.0; review `THIRD_PARTY_NOTICES.md` before redistribution.

## Implemented

- Initial Android application module and launch screen.
- Gradle build workflow for GitHub Actions.
- Pinned libbox dependency declaration.
- Added an application-level `libbox.setup(SetupOptions)` initializer using app-private directories.
- Minimum Android API raised to 24, matching libbox 1.14.10 and still compatible with the Samsung Galaxy A20s target (Android 10).
- Android internet permission required for remote proxy connections.

## Not implemented or verified yet

- The libbox API is not yet invoked by app code.
- No Android `VpnService` tunnel is implemented or started.
- No profile parser/import flow is implemented.
- No server is selected automatically.
- No usable VPN connection or APK has been verified.

## Next engineering tasks

1. Run the Android build in CI and resolve dependency or toolchain issues.
2. Inspect the exact pinned libbox API and implement its required platform callbacks.
3. Implement a foreground Android `VpnService` with explicit user consent and safe start/stop lifecycle.
4. Add strict profile parsing and validation before passing configuration to the engine.
5. Add connection state, notification, DNS/routing, reconnect and leak tests.
6. Test on physical devices, including the Samsung Galaxy A20s target.

A successful APK build alone does not prove that VPN traffic is routed correctly. Tunnel, DNS, IPv4/IPv6, reconnect and leak tests are required before calling the app functional.
