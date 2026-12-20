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

## Verified value types and Android TUN mapping

The CI inspection for commit `f2bbca271712afd23766b1ff37e2d53c5b180024`
(run #39) also confirmed these exact public contracts:

- `RoutePrefix`: no-argument constructor; read-only `address()`,
  `mask()`, `prefix()`, and `string()`.
- `RoutePrefixIterator`: `hasNext()`, `next(): RoutePrefix`.
- `StringIterator`: `hasNext()`, `len()`, `next(): String`.
- `NetworkInterface`: mutable index, MTU, name, addresses, flags, type,
  DNS servers, gateways, and metered state; collection fields use
  `StringIterator`.
- `NetworkInterfaceIterator`: `hasNext()`, `next(): NetworkInterface`.
- `InterfaceUpdateListener`: `updateDefaultInterface(String, int, boolean, boolean)`
  and `updateNetworkPath(String)`.
- `NeighborUpdateListener`: `updateNeighborTable(NeighborEntryIterator)`.
- `NeighborEntryIterator`: `hasNext()`, `next(): NeighborEntry`.
- `NeighborEntry`: mutable address, MAC address, and hostname.
- `ExchangeContext`: `errnoCode(int)`, `errorCode(int)`,
  `onCancel(Func)`, `rawSuccess(byte[])`, and `success(String)`.
- `PlatformUser`: mutable username, uid, gid, home directory, shell, and
  groups; groups use `Int32Iterator`.
- `BridgeOptions`: mutable bridge name, MTU, IPv4/IPv6 ports, interface,
  rule index, and route table.
- `OverrideOptions`: mutable auto-redirect and include/exclude package
  iterators.
- `CommandServerHandler`: `connectSSHAgent()`, `getSystemProxyStatus()`,
  `serviceReload()`, `serviceStop()`, `setSystemProxyEnabled(boolean)`,
  `triggerNativeCrash()`, and `writeDebugMessage(String)`.

### Android 10 TUN requirements

For the target device (Android 10), the TUN adapter must:

1. Verify VPN consent before establishing the interface.
2. Build the Android `VpnService.Builder` from the exact `TunOptions`
   getters: MTU, IPv4/IPv6 addresses, DNS mode and DNS iterator, auto-route,
   route-range iterators, and include/exclude package iterators.
3. On Android versions before API 33, use the precomputed
   `inet4RouteRange` and `inet6RouteRange` iterators. Do not try to call
   the newer `IpPrefix` route/exclusion overloads on Android 10.
4. Retain the established `ParcelFileDescriptor` for the lifetime of the
   engine, return its file descriptor from `openTun`, and close it on
   engine stop, revoke, startup failure, and service destruction. Do not
   close it immediately after returning the integer descriptor.
5. Protect engine-created outbound sockets through the Android VPN service
   before they connect, so they do not loop back into the VPN.

These are implementation requirements, not a claim that the current service
already establishes a TUN. The current `HoshiVpnService` remains a registration
stub until the adapter and `CommandServer` lifecycle are implemented and
tested together.

## Kotlin adapter compatibility audit

The upstream SFA `dev` implementation is useful for Android behavior, but it is not a drop-in source for this app's pinned generated binding. Its Kotlin source uses collection-style extensions and newer generated reference wrappers (for example nullable listener refs and iterable `TunOptions` properties), while this project's resolved 1.14.10 Java surface exposes gomobile iterator interfaces directly (`StringIterator` and `RoutePrefixIterator`) and non-null listener parameters. The Android TUN implementation must explicitly consume those iterators and implement the exact Java interface signatures verified by CI. Do not copy SFA's collection loops or callback signatures without a compile-time adaptation against this artifact.

The SFA Android 10 behavior reference confirms the intended Builder mapping: configure MTU and addresses, add DNS only when DNS mode is enabled, use the precomputed route-range iterators below API 33, apply package allow/deny lists, establish the descriptor, and retain its ownership until engine shutdown. This is a behavioral reference only; the adapter still needs to be written against this repository's exact binding.
