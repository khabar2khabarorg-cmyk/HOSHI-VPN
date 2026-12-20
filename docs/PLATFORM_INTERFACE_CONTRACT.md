# Android PlatformInterface integration contract

## Pinned artifact

The Android app resolves `com.github.singbox-android:libbox:1.14.10`.
The required Java interface below was inspected from that exact resolved AAR
in GitHub Actions job `156267378420` (run #43). Do not copy Kotlin adapters
from a different generated binding without compiling against this artifact.

## Required callbacks

`PlatformInterface` requires all of these methods:

- `autoDetectInterfaceControl(int)`
- `cancelNotification(String, int)`
- `checkPlatformShell()`
- `clearDNSCache()`
- `closeDefaultInterfaceMonitor(InterfaceUpdateListener)`
- `closeNeighborMonitor(NeighborUpdateListener)`
- `createBridge(BridgeOptions): BridgeSession`
- `findConnectionOwner(int, String, int, String, int): ConnectionOwner`
- `getInterfaces(): NetworkInterfaceIterator`
- `includeAllNetworks(): boolean`
- `localDNSTransport(): LocalDNSTransport`
- `lookupSFTPServer(): String`
- `lookupUser(String): PlatformUser`
- `openShellSession(PlatformUser, String, StringIterator, String, int, int): ShellSession`
- `openTun(TunOptions): int`
- `readSystemSSHHostKey(): String`
- `readWIFIState(): WIFIState`
- `registerMyInterface(String)`
- `sendNotification(Notification)`
- `startDefaultInterfaceMonitor(InterfaceUpdateListener)`
- `startNeighborMonitor(NeighborUpdateListener)`
- `tailscaleHostname(): String`
- `underAppStore(): boolean`
- `underNetworkExtension(): boolean`
- `usePlatformAutoDetectInterfaceControl(): boolean`
- `usePlatformBridge(): boolean`
- `usePlatformShell(): boolean`

The gomobile iterator contracts are interfaces, not Kotlin collections:
`NetworkInterfaceIterator.hasNext()/next()`,
`StringIterator.hasNext()/len()/next()`, and
`RoutePrefixIterator.hasNext()/next()`.

## Android 10 requirements

1. `openTun` must delegate to the active `VpnService` and return the
   established descriptor's FD only after VPN consent is confirmed.
2. The Android service must retain the `ParcelFileDescriptor` until the
   sing-box service has stopped. The native wrapper duplicates the descriptor
   for its own TUN instance; this ownership boundary must be verified against
   the pinned implementation before changing close timing.
3. `autoDetectInterfaceControl(fd)` must call `VpnService.protect(fd)`
   and fail if protection fails. Returning normally without protecting the
   socket can create a routing loop.
4. `getInterfaces` must enumerate real Android interfaces and exclude the
   HOSHI TUN interface after `registerMyInterface`.
5. `findConnectionOwner` can use
   `ConnectivityManager.getConnectionOwnerUid` on API 29+, but must report
   unsupported/unknown ownership on older Android versions rather than
   fabricate a UID.
6. Default-network callbacks must be registered and unregistered with matching
   listener identity. Wi-Fi SSID/BSSID must not be fabricated when Android
   privacy permissions or location state make them unavailable.

## Capabilities intentionally deferred

The first Android VPN milestone does not require root shell, SFTP, bridge,
Tailscale, neighbor-table monitoring, or a custom local DNS transport.
These callbacks must not claim support. The adapter should advertise optional
capabilities as disabled and fail explicitly if an unsupported callback is
invoked. A no-op implementation must not be mistaken for a working feature.

## Current repository state

- `HoshiTunBuilder` maps the current TUN options to Android's builder.
- `HoshiVpnService` owns the established descriptor and cleans it up on
  revoke/destruction.
- No `PlatformInterface` implementation is connected yet.
- No `CommandServer` is started by the service yet.
- Therefore the app does not yet establish a working sing-box VPN tunnel.

## Next implementation order

1. Implement the Android `PlatformInterface` against the pinned API:
   socket protection, TUN delegation, real interface enumeration,
   connection-owner lookup, and lifecycle-safe default-network monitoring.
2. Add explicit disabled/error behavior for unsupported optional callbacks.
3. Implement `CommandServerHandler` and foreground-service lifecycle.
4. Start only a user-imported, validated profile; close the command server
   before releasing the TUN descriptor.
5. Verify on Android 10 hardware, including DNS, IPv4/IPv6, revoke, process
   death, network changes, and traffic-leak behavior.

A successful CI build proves compilation and JVM tests only. It does not prove
that a VPN tunnel connects or that traffic is leak-free.
