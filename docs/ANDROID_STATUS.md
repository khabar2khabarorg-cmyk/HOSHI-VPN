# Android Prototype Status

## Current milestone

The repository now contains the initial Android Gradle project structure and a minimal truthful launch screen.

## Not implemented yet

- No VPN tunnel is started.
- No sing-box/libbox engine is bundled or invoked yet.
- No public configuration harvesting is performed.
- No server is selected automatically.
- This project does not produce a usable VPN connection at this stage.

## Next engineering tasks

1. Confirm the Android build in CI and fix any build issues.
2. Pin and review the selected libbox release and its license/notices.
3. Implement the Android VpnService lifecycle and the libbox platform interface.
4. Add safe user profile import and validation.
5. Add connect/disconnect, state handling, DNS and routing tests.
6. Test on a physical Android device, including the Samsung Galaxy A20s target.

A successful APK build alone does not prove that VPN traffic is routed correctly. Tunnel, DNS, IPv4/IPv6, reconnect and leak tests are required before calling the app functional.
