# APK string-level findings

The DEX contains protocol names and validation messages indicating support paths for:
- SSH (including SSH trust store and JSch classes)
- VMess, VLESS and Trojan Xray links/outbounds
- VLESS REALITY and XTLS Vision flow validation
- WebSocket / HTTPUpgrade and TLS/SNI
- SlowDNS resolver and record-type configuration
- SOCKS5 tunnel and proxy settings
- Load Balance profiles with two legs
- Secure/password-locked config import/export
- Android VpnService

These are static code/string findings. They do not prove every mode works in every build or that all server-side dependencies are available.
