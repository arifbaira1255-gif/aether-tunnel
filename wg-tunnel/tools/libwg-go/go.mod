module golang.zx2c4.com/wireguard/android

go 1.23.1

require (
	golang.org/x/sys v0.33.0
	golang.zx2c4.com/wireguard v0.0.0-20250521234502-f333402bd9cb
)

require (
	golang.org/x/crypto v0.38.0 // indirect
	golang.org/x/net v0.40.0 // indirect
	golang.zx2c4.com/wintun v0.0.0-20230126152724-0fa3db229ce2 // indirect
)

// The vendored copy carries the WARP `reserved` patch: the 3 header bytes that stock
// WireGuard leaves at zero are Cloudflare's 24-bit client id, and a WARP edge drops
// any packet whose value does not match the registered device.
replace golang.zx2c4.com/wireguard => ./wireguard-go
