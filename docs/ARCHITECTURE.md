# Smart Internet Bridge V2 Architecture

Host Android
    |
    v
Host TCP/UDP Gateway
    |
    v
Secure Cloud WebSocket Relay
    |
    v
Receiver SOCKS5 / HEV
    |
    v
Android VPN TUN
    |
    v
Receiver Applications

The cloud relay connects Host and Receiver.
The Host performs outbound internet connections.
The Receiver receives the responses through the tunnel.
