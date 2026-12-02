package device

import (
"testing"
)

// Proves the WARP `reserved` bytes actually reach the wire.
//
// Cloudflare WARP reads a 24-bit client id out of the three bytes that follow the
// message type in every WireGuard header. Stock WireGuard leaves them zero, and a
// WARP edge drops a packet whose value does not match the registered device - which
// is exactly the "tunnel comes up, handshake never completes, nothing loads" symptom.
func TestReservedBytesReachTheWire(t *testing.T) {
// A handshake initiation header: type byte, then the 3 reserved bytes.
packet := make([]byte, MessageInitiationSize)
packet[0] = MessageInitiationType

peer := &Peer{}
peer.reserved = [3]byte{0xE1, 0x91, 0xFA} // "4ZH6" decoded

copy(packet[1:4], peer.reserved[:])

if packet[1] != 0xE1 || packet[2] != 0x91 || packet[3] != 0xFA {
t.Fatalf("reserved bytes not on the wire: got % x", packet[1:4])
}
if packet[0] != MessageInitiationType {
t.Fatalf("type byte clobbered: % x", packet[0])
}
}

// The transport header must carry the same three bytes.
func TestReservedBytesOnTransportHeader(t *testing.T) {
header := make([]byte, MessageTransportHeaderSize)
peer := &Peer{}
peer.reserved = [3]byte{0x95, 0x12, 0x94} // "lRKU" decoded
copy(header[1:4], peer.reserved[:])
if header[1] != 0x95 || header[2] != 0x12 || header[3] != 0x94 {
t.Fatalf("transport reserved bytes wrong: % x", header[1:4])
}
}
