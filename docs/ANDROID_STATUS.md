# Android Prototype Status

## Current milestone

The Android Gradle project declares the pinned sing-box Android binding:

- Maven coordinate: `com.github.singbox-android:libbox:1.14.10`
- Repository: JitPack (configured in `settings.gradle.kts`)
- Dependency license: GPL-3.0; review `THIRD_PARTY_NOTICES.md` before redistribution.
- Minimum Android API: 24; compatible at the OS level with the Samsung Galaxy A20s target running Android 10.

## Implemented

- Initial Android application module and launch screen.
- GitHub Actions workflow that builds the debug APK.
- Workflow configured to upload the generated debug APK as a short-lived Actions artifact.
- Pinned libbox dependency declaration.
- Internet permission for remote proxy connections.
- A minimal `Application` subclass; libbox initialization is deliberately deferred until its exact API is verified.

## Build status

The latest verified build before APK-artifact upload was GitHub Actions run 13, and its `debug-build` job completed successfully. That run did not publish an APK artifact because the workflow had no upload step. The workflow now includes an artifact-upload step; its next run must be checked to verify that the APK is actually available.

## Not implemented or verified yet

- No libbox engine initialization or platform adapter.
- No Android `VpnService` tunnel.
- No profile parser/import flow.
- No automatic server selection.
- No verified VPN connection or device test.
- No release-signed APK.

## Next engineering tasks

1. Verify the next CI run and download/check its debug APK artifact.
2. Inspect the exact API exposed by the pinned libbox dependency and its upstream Android integration.
3. Implement a foreground Android `VpnService` with explicit user consent and safe start/stop lifecycle.
4. Add strict profile parsing and validation before passing configuration to the engine.
5. Add connection state, notification, DNS/routing, reconnect and leak tests.
6. Test on physical devices, including the Samsung Galaxy A20s target.

A successful APK build alone does not prove that VPN traffic is routed correctly. Tunnel, DNS, IPv4/IPv6, reconnect and leak tests are required before calling the app functional.
