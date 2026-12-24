# 1FTunnel reconstruction — Phase 2

Clean-room reconstruction of 1FTunnel v0.7.26. Phase 2 wires a **real tunneling
stack** around the native libraries extracted from the original APK. This is
still not the original source code, but the app is now a functional VPN client
skeleton.

## What is wired now
- **Profile management UI** — add/edit/select SSH, VMess, VLESS, Trojan profiles
  (host, port, user, password, UUID, SNI, payload, WS path, TLS), stored locally.
- **SSH engine** — JSch session + minimal SOCKS5 (CONNECT) server built on
  `direct-tcpip` channels, as upstream for tun2socks.
- **Xray engine** — `libxray.so` (full Xray-core CLI binary) executed with a
  generated config (VMess/VLESS/Trojan, TLS, WebSocket), SOCKS5 inbound local.
- **tun2socks** — `libhev-socks5-tunnel.so` started through the JNI bridge
  **registered inside the library itself** (recovered by ELF relocation analysis:
  class `com.oneftunnel.app.nativebridge.HevSocks5Tunnel`, methods
  `TProxyStartService/TProxyStopService/TProxyIsRunning/TProxyGetStats/TProxyFlowWatch`).
- **VpnService lifecycle** — TUN via `establish()`, all-traffic routes (IPv4+IPv6),
  app-UID disallowed (no routing loop), foreground notification with live traffic,
  monitor thread with auto-stop on tunnel death.
- **DNS** — hev `mapdns` enabled (fake DNS answered over SOCKS5-TCP) so DNS works
  even with the TCP-only SSH SOCKS5.

## Still not complete
- **SlowDNS** — `libdnstt.so` is a Go executable; its CLI arguments in the
  original app were not recovered yet. Selecting a SlowDNS profile shows a clear
  error instead of pretending to work.
- Payload injection (SSH bug host/payload lines) is stored per profile but not
  applied by the SSH engine yet.
- Import/export of subscription links, load balance, and the original security
  (`liboneftunnel-security.so`) flows are not reimplemented.
- The native bridge may perform original-app integrity checks; if a device
  refuses to start, check the in-app log.

## Build
Open in Android Studio (JDK 17, SDK 36) or just push — GitHub Actions builds a
debug APK automatically on every push to `main` (see `.github/workflows/`).

## Source APK fingerprint
See `docs/APK_METADATA.txt`. Native libraries are copied unchanged from the
supplied APK and remain proprietary/third-party components.
