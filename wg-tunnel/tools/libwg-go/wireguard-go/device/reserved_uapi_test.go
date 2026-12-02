package device

import (
"encoding/hex"
"strings"
"testing"
)

// Proves the whole chain: a `reserved=` line in the UAPI config the Android layer
// sends is parsed and lands on the peer that writes the wire headers.
//
// This is the exact shape Peer.toWgUserspaceString() produces for a WARP peer.
func TestUapiReservedKeyIsParsed(t *testing.T) {
dev := randDevice(t)
defer dev.Close()

peerKey := make([]byte, 32)
peerKey[0] = 2

cfg := strings.Join([]string{
"public_key=" + hex.EncodeToString(peerKey),
"allowed_ip=0.0.0.0/0",
"reserved=aacc1f",
"protocol_version=1",
}, "\n")

if err := dev.IpcSet(cfg); err != nil {
t.Fatalf("IpcSet rejected the WARP config: %v", err)
}

var found *Peer
dev.peers.RLock()
for _, p := range dev.peers.keyMap {
found = p
}
dev.peers.RUnlock()

if found == nil {
t.Fatal("no peer was created")
}
want := [3]byte{0xAA, 0xCC, 0x1F}
if found.reserved != want {
t.Fatalf("reserved not parsed: got % x want % x", found.reserved, want)
}
}

// The decimal form must work too, and a malformed value must be refused rather than
// silently leaving zeroes on the wire.
func TestUapiReservedValidation(t *testing.T) {
dev := randDevice(t)
defer dev.Close()

peerKey := make([]byte, 32)
peerKey[0] = 3

ok := strings.Join([]string{
"public_key=" + hex.EncodeToString(peerKey),
"reserved=170,204,31",
}, "\n")
if err := dev.IpcSet(ok); err != nil {
t.Fatalf("decimal reserved rejected: %v", err)
}
dev.peers.RLock()
for _, p := range dev.peers.keyMap {
if p.reserved != [3]byte{170, 204, 31} {
dev.peers.RUnlock()
t.Fatalf("decimal reserved wrong: % x", p.reserved)
}
}
dev.peers.RUnlock()

bad := strings.Join([]string{
"public_key=" + hex.EncodeToString(peerKey),
"reserved=zzzzzz",
}, "\n")
if err := dev.IpcSet(bad); err == nil {
t.Fatal("a malformed reserved value was accepted")
}
}
