package com.aether.vpn.service

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.aether.vpn.core.LiveStats
import com.aether.vpn.core.TunnelProfile
import com.aether.vpn.core.TunnelState
import com.wireguard.android.backend.Backend
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Statistics
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import com.wireguard.config.InetEndpoint
import com.wireguard.config.InetNetwork
import com.wireguard.config.Interface
import com.wireguard.config.Peer
import com.wireguard.crypto.Key
import com.wireguard.crypto.KeyPair
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.InetAddress

/**
 * Owns the real WireGuard tunnel.
 *
 * The tunnel is the WireGuard project's Go userspace implementation running inside
 * Android's VpnService (GoBackend). Nothing here is simulated: when [connect] returns
 * normally the device's traffic is routed through the peer.
 *
 * Encryption is WireGuard's own: Curve25519 key agreement, ChaCha20-Poly1305 data
 * channel, BLAKE2s hashing, a fresh ephemeral keypair per handshake, 2-minute rekey.
 */
object TunnelController {

    private const val TUNNEL_NAME = "aether0"

    private val _state = MutableStateFlow(TunnelState.DISCONNECTED)
    val state: StateFlow<TunnelState> = _state.asStateFlow()

    private val _stats = MutableStateFlow(LiveStats())
    val stats: StateFlow<LiveStats> = _stats.asStateFlow()

    private val _activeProfile = MutableStateFlow<TunnelProfile?>(null)
    val activeProfile: StateFlow<TunnelProfile?> = _activeProfile.asStateFlow()

    private var backend: Backend? = null
    private var tunnel: Tunnel? = null
    private var connectedAt: Long = 0L
    private var lastPollAt: Long = 0L
    private var peakDown: Long = 0L
    private var peakUp: Long = 0L

    fun connectedSince(): Long = connectedAt

    /** The VpnService consent intent, or null when the user has already granted it. */
    fun prepare(context: Context): Intent? = VpnService.prepare(context)

    private fun backendFor(context: Context): Backend =
        backend ?: GoBackend(context.applicationContext).also { backend = it }

    private fun tunnelInstance(): Tunnel = tunnel ?: object : Tunnel {
        override fun getName(): String = TUNNEL_NAME
        override fun onStateChange(newState: Tunnel.State) {
            _state.value = when (newState) {
                Tunnel.State.UP -> TunnelState.CONNECTED
                Tunnel.State.DOWN -> TunnelState.DISCONNECTED
                else -> _state.value
            }
        }
    }.also { tunnel = it }

    /**
     * Builds the WireGuard Config from our profile.
     *
     * Two details that decide whether the tunnel actually carries traffic:
     *  - the v6 address is only added when ::/0 is routed, because an address without a
     *    route makes Android prefer IPv6 for DNS and then blackhole it;
     *  - a DNS server that cannot be parsed is skipped rather than throwing, so one bad
     *    preset cannot stop the tunnel from coming up.
     */
    private fun buildConfig(profile: TunnelProfile): Config {
        val keyPair = KeyPair(Key.fromBase64(profile.privateKey))

        val ifaceBuilder = Interface.Builder()
            .setKeyPair(keyPair)
            .addAddress(InetNetwork.parse(profile.addressV4))
            .setMtu(profile.mtu)

        val routesV6 = profile.allowedIps.any { it.contains(":") }
        if (routesV6) {
            profile.addressV6?.let { runCatching { ifaceBuilder.addAddress(InetNetwork.parse(it)) } }
        }

        var dnsAdded = 0
        profile.dns.forEach { server ->
            runCatching {
                ifaceBuilder.addDnsServer(InetAddress.getByName(server))
                dnsAdded++
            }
        }
        // A tunnel with no DNS at all resolves nothing, which looks exactly like a dead
        // tunnel. Fall back to Cloudflare's resolver rather than shipping zero servers.
        if (dnsAdded == 0) {
            runCatching { ifaceBuilder.addDnsServer(InetAddress.getByName("1.1.1.1")) }
            runCatching { ifaceBuilder.addDnsServer(InetAddress.getByName("1.0.0.1")) }
        }
        val iface = ifaceBuilder.build()

        val peerBuilder = Peer.Builder()
            .setPublicKey(Key.fromBase64(profile.peerPublicKey))
            .setEndpoint(InetEndpoint.parse("${profile.endpointHost}:${profile.endpointPort}"))
            .setPersistentKeepalive(profile.persistentKeepalive)
        profile.allowedIps.forEach { peerBuilder.addAllowedIp(InetNetwork.parse(it)) }
        // WARP's client id. Without these three bytes the edge drops every handshake
        // and the tunnel carries nothing, which is exactly the "connected but no
        // internet" symptom this build fixes.
        if (profile.reserved.size == 3) {
            peerBuilder.setReserved(profile.reserved.map { it.toByte() }.toByteArray())
        }
        val peer = peerBuilder.build()

        return Config.Builder()
            .setInterface(iface)
            .addPeer(peer)
            .build()
    }

    /**
     * Brings the tunnel up. Blocking - call from a background dispatcher.
     * The caller must already hold VpnService consent (see [prepare]).
     */
    fun connect(context: Context, profile: TunnelProfile) {
        _state.value = TunnelState.CONNECTING
        try {
            val cfg = buildConfig(profile)
            backendFor(context).setState(tunnelInstance(), Tunnel.State.UP, cfg)
            _activeProfile.value = profile
            connectedAt = System.currentTimeMillis()
            lastPollAt = connectedAt
            peakDown = 0L
            peakUp = 0L
            _stats.value = LiveStats()
            _state.value = TunnelState.CONNECTED
        } catch (t: Throwable) {
            _state.value = TunnelState.ERROR
            throw t
        }
    }

    /** Tears the tunnel down. Blocking - call from a background dispatcher. */
    fun disconnect(context: Context) {
        _state.value = TunnelState.DISCONNECTING
        try {
            backendFor(context).setState(tunnelInstance(), Tunnel.State.DOWN, null)
        } catch (_: Throwable) {
            // Already down is fine.
        } finally {
            _activeProfile.value = null
            connectedAt = 0L
            lastPollAt = 0L
            peakDown = 0L
            peakUp = 0L
            _stats.value = LiveStats()
            _state.value = TunnelState.DISCONNECTED
        }
    }

    /** Raw counters straight from the backend, or null when they cannot be read. */
    private fun readCounters(context: Context): Triple<Long, Long, Long>? = runCatching {
        val s: Statistics = backendFor(context).getStatistics(tunnelInstance())
        val rx = s.totalRx()
        val tx = s.totalTx()
        // peers() can be empty while the backend's statistics are still stale (it
        // refreshes on a timer). An empty peer list is NOT proof that no handshake
        // happened, so report -1 and let the caller decide.
        val handshake = s.peers().firstOrNull()?.let { key ->
            s.peer(key)?.latestHandshakeEpochMillis() ?: -1L
        } ?: -1L
        Triple(rx, tx, handshake)
    }.getOrNull()

    /**
     * Reads live counters from the running tunnel. Safe to call on a timer.
     *
     * The rate is computed against the real elapsed time between polls, not against an
     * assumed one second, so a slow frame does not inflate the number.
     */
    fun pollStats(context: Context) {
        if (_state.value != TunnelState.CONNECTED) return
        val counters = readCounters(context) ?: return
        val (rx, tx, handshakeEpoch) = counters
        val prev = _stats.value
        val now = System.currentTimeMillis()
        val elapsedMs = if (lastPollAt > 0) (now - lastPollAt).coerceAtLeast(1) else 1000L
        lastPollAt = now

        val dRx = (rx - prev.rxBytes).coerceAtLeast(0)
        val dTx = (tx - prev.txBytes).coerceAtLeast(0)
        val downBps = dRx * 1000L / elapsedMs
        val upBps = dTx * 1000L / elapsedMs
        if (downBps > peakDown) peakDown = downBps
        if (upBps > peakUp) peakUp = upBps

        val handshakeAge = if (handshakeEpoch > 0) now - handshakeEpoch else -1L

        _stats.value = LiveStats(
            rxBytes = rx,
            txBytes = tx,
            downBps = downBps,
            upBps = upBps,
            handshakeAgeMs = handshakeAge,
            peakDownBps = peakDown,
            peakUpBps = peakUp
        )
    }

    /**
     * Waits until the peer has completed a handshake, or the timeout expires.
     *
     * Accepts EITHER signal, because the backend's statistics refresh on a timer and
     * `peers()` can be empty for a second or two after a perfectly good handshake:
     *   - a handshake timestamp within the last 20 seconds, or
     *   - any byte moving in either direction (a peer that has not handshaked cannot
     *     send or receive a single byte, so movement is proof the handshake completed).
     */
    fun awaitHandshake(context: Context, timeoutMs: Long = 3000): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        var firstRx = -1L
        var firstTx = -1L
        while (System.currentTimeMillis() < deadline) {
            val c = readCounters(context)
            if (c != null) {
                val (rx, tx, handshakeEpoch) = c
                if (handshakeEpoch > 0) {
                    val age = System.currentTimeMillis() - handshakeEpoch
                    if (age in 0..20_000) return true
                }
                if (firstRx < 0) {
                    firstRx = rx
                    firstTx = tx
                } else if (rx > firstRx || tx > firstTx) {
                    return true
                }
            }
            Thread.sleep(120)
        }
        return false
    }

    /**
     * True when the tunnel claims to be up but is not actually carrying traffic.
     *
     * handshakeAgeMs is -1 when the backend has not reported a peer yet. That is
     * "unknown", not "stale" - treating it as stale would tear down a perfectly good
     * tunnel on the first poll after connect.
     */
    fun looksStalled(
        idleMs: Long = 45_000,
        staleHandshakeMs: Long = 180_000
    ): Boolean {
        if (_state.value != TunnelState.CONNECTED) return false
        val s = _stats.value
        val upFor = if (connectedAt > 0) System.currentTimeMillis() - connectedAt else 0L
        if (s.handshakeAgeMs >= 0 && s.handshakeAgeMs > staleHandshakeMs) return true
        if (s.rxBytes + s.txBytes == 0L && upFor > idleMs) return true
        return false
    }

    /** A one-line snapshot of the backend, for the diagnostics screen. */
    fun backendVersion(context: Context): String =
        runCatching { backendFor(context).version }.getOrElse { "unavailable" }
}
