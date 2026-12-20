# libbox 1.14.10 Android API inventory

This inventory was extracted from the exact Gradle artifact
`com.github.singbox-android:libbox:1.14.10` in GitHub Actions on 2026-12-20.
It is intentionally based on `javap` output from the resolved AAR, not on a
different SFA branch or an unpinned upstream source snapshot.

## Verified entry points

- `Libbox.setup(SetupOptions)`
- `Libbox.version()`
- `Libbox.newCommandServer(CommandServerHandler, PlatformInterface)`
- `CommandServer.start()`
- `CommandServer.startOrReloadService(String, OverrideOptions)`
- `CommandServer.closeService()`
- `CommandServer.close()`
- `CommandServer.pause()`, `wake()`, `resetNetwork()`

## PlatformInterface methods

The artifact's Java interface requires all of the following methods:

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

The checked Java signatures use gomobile iterator interfaces; do not assume Kotlin
collection return types from other libbox/SFA versions.

## Other callback contracts

### CommandServerHandler

- `connectSSHAgent(): int`
- `getSystemProxyStatus(): SystemProxyStatus`
- `serviceReload()`
- `serviceStop()`
- `setSystemProxyEnabled(boolean)`
- `triggerNativeCrash()`
- `writeDebugMessage(String)`

### InterfaceUpdateListener

- `updateDefaultInterface(String, int, boolean, boolean)`
- `updateNetworkPath(String)`

### NetworkInterfaceIterator

- `hasNext(): boolean`
- `next(): NetworkInterface`

### TunOptions

Getter contract includes `autoRoute`, `dnsMode`, DNS server iterator, include/exclude
package iterators, HTTP proxy settings, IPv4/IPv6 address and route iterators,
`mtu`, and `strictRoute`.

## Android integration plan

1. Implement a minimal `VpnService` that owns the `ParcelFileDescriptor` returned by
   `VpnService.Builder.establish()`, returns its FD from `openTun`, and closes the
   descriptor on every stop/revoke/error path.
2. Implement the exact `PlatformInterface` callbacks against Android connectivity,
   socket protection, and notification APIs. Unsupported optional capabilities must
   fail explicitly or return safe empty values; never silently fake functionality.
3. Start and own `CommandServer` in a foreground service, then pass only a validated
   sing-box JSON profile to `startOrReloadService`.
4. Request VPN consent via `VpnService.prepare()` before starting; do not claim a
   connection until the engine reports a started state.
5. Add instrumentation/manual tests for Android 10, DNS, IPv4/IPv6, revoke, process
   death, descriptor cleanup, and traffic-leak behavior.

## Compatibility warning

The current SFA `dev` sources are useful architectural references but are not proof
of binary/API compatibility with this pinned AAR. In particular, generated Java
iterator types and Kotlin collection adapters differ across versions. Before copying
any upstream implementation, match it to the exact libbox 1.14.10 source/API.
