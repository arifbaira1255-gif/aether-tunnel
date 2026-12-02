package com.aether.vpn.net

import com.aether.vpn.core.Endpoint
import com.aether.vpn.core.TransportCatalog
import com.aether.vpn.core.TransportConfig
import com.aether.vpn.core.TunnelProfile
import com.wireguard.crypto.KeyPair
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Registers a free Cloudflare WARP device and turns the response into a real WireGuard
 * profile. The device talks straight to Cloudflare's edge: no reseller, no API key.
 *
 * THE ONE THING THAT DECIDES WHETHER THE TUNNEL CARRIES TRAFFIC
 * ------------------------------------------------------------
 * A registration that comes back with `warp_enabled: false` produces a device whose
 * keypair is valid and whose peer answers a handshake - and then drops every packet,
 * because the account is not enabled for routing. That is the classic "it says connected
 * but nothing loads".
 *
 * The fix is to ask for it in the registration itself: `"warp_enabled": true` in the
 * POST body. Cloudflare honours it and the response comes back with `warp_enabled: true`
 * immediately, so no second call is needed. A PATCH is still attempted as a fallback for
 * a device that registered before this change, but it is no longer the primary path.
 */
object WarpApi {

    private const val CLIENT_VERSION = "a-6.30-2158"

    private const val REG_BASE = "https://api.cloudflareclient.com/v0a2158/reg"

    private val REG_URLS = listOf(
        REG_BASE,
        "https://api.cloudflareclient.com/v0i1909051800/reg",
        "https://zero-trust-client.cloudflareclient.com/v0a2158/reg"
    )

    data class Registration(
        val privateKey: String,
        val publicKey: String,
        val peerPublicKey: String,
        val addressV4: String,
        val addressV6: String?,
        val clientId: String,
        val accountId: String,
        val deviceId: String = "",
        val token: String = "",
        /** True when Cloudflare has WARP routing switched on for this device. */
        val warpEnabled: Boolean = false,
        /** The endpoint host Cloudflare handed us, e.g. engage.cloudflareclient.com. */
        val peerHost: String = "",
        /** The ports Cloudflare says this peer listens on. */
        val peerPorts: List<Int> = emptyList()
    )

    /**
     * Registers a new WARP device with routing already enabled.
     * Blocking - call from a background dispatcher.
     */
    fun register(): Registration {
        val keyPair = KeyPair()
        val publicKey = keyPair.publicKey.toBase64()

        val body = JSONObject().apply {
            put("key", publicKey)
            put("install_id", "")
            put("fcm_token", "")
            put("tos", isoNow())
            put("model", "PC")
            put("locale", "en_US")
            // Ask for routing in the same request. Without this the device is created
            // disabled and every packet is dropped.
            put("warp_enabled", true)
        }.toString()

        var lastError: Throwable? = null
        for (url in REG_URLS) {
            // Three attempts per host with a short backoff: a mobile network drops the
            // first request after a radio wake-up often enough that a single try is a
            // coin flip.
            repeat(3) { attempt ->
                val result = runCatching { post(url, body, keyPair, publicKey) }
                val reg = result.getOrNull()
                if (reg != null) {
                    return if (reg.warpEnabled) reg else enable(reg)
                }
                lastError = result.exceptionOrNull()
                if (attempt < 2) runCatching { Thread.sleep(600L * (attempt + 1)) }
            }
        }
        throw IllegalStateException(
            "WARP registration failed on every host: ${lastError?.message ?: "unknown"}",
            lastError
        )
    }

    /**
     * Turns WARP routing on for an already-registered device.
     *
     * Only used when the registration came back disabled (an older cached device, or a
     * server that ignored the body flag). Idempotent, so calling it again is harmless.
     */
    fun enable(reg: Registration): Registration {
        if (reg.deviceId.isBlank() || reg.token.isBlank()) return reg
        val attempt = runCatching {
            val conn = (URL("$REG_BASE/${reg.deviceId}").openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("CF-Client-Version", CLIENT_VERSION)
                setRequestProperty("User-Agent", "okhttp/3.12.1")
                setRequestProperty("Authorization", "Bearer ${reg.token}")
            }
            try {
                conn.outputStream.use { it.write("{\"warp_enabled\":true}".toByteArray()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = stream?.let {
                    BufferedReader(InputStreamReader(it)).use { r -> r.readText() }
                } ?: ""
                if (code !in 200..299) {
                    throw IllegalStateException("WARP enable failed (HTTP $code): ${text.take(160)}")
                }
                val root = JSONObject(text)
                reg.copy(warpEnabled = root.optBoolean("warp_enabled", false))
            } finally {
                conn.disconnect()
            }
        }
        return attempt.getOrElse { reg }
    }

    private fun post(
        url: String,
        body: String,
        keyPair: KeyPair,
        publicKey: String
    ): Registration {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 20_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("CF-Client-Version", CLIENT_VERSION)
            setRequestProperty("User-Agent", "okhttp/3.12.1")
        }

        try {
            conn.outputStream.use { it.write(body.toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let {
                BufferedReader(InputStreamReader(it)).use { r -> r.readText() }
            } ?: ""
            if (code !in 200..299) {
                throw IllegalStateException("WARP registration failed (HTTP $code): ${text.take(200)}")
            }

            val root = JSONObject(text)
            val config = root.getJSONObject("config")
            val peer = config.getJSONArray("peers").getJSONObject(0)
            val iface = config.getJSONObject("interface")
            val addresses = iface.getJSONObject("addresses")

            // The peer block carries the endpoint host and the ports it listens on.
            // Reading them means the app dials what Cloudflare actually published
            // instead of a hard-coded guess.
            val endpointObj = peer.optJSONObject("endpoint")
            val hostRaw = endpointObj?.optString("host").orEmpty()
            val peerHost = hostRaw.substringBefore(":").ifBlank { "engage.cloudflareclient.com" }
            val ports = ArrayList<Int>()
            endpointObj?.optJSONArray("ports")?.let { arr ->
                for (i in 0 until arr.length()) ports.add(arr.optInt(i))
            }

            return Registration(
                privateKey = keyPair.privateKey.toBase64(),
                publicKey = publicKey,
                peerPublicKey = peer.getString("public_key"),
                addressV4 = addresses.getString("v4"),
                addressV6 = addresses.optString("v6").takeIf { it.isNotBlank() },
                clientId = config.optString("client_id"),
                accountId = root.optJSONObject("account")?.optString("id").orEmpty(),
                deviceId = root.optString("id"),
                token = root.optString("token"),
                warpEnabled = root.optBoolean("warp_enabled", false),
                peerHost = peerHost,
                peerPorts = ports
            )
        } finally {
            conn.disconnect()
        }
    }

    /** True when a cached registration is complete enough to attempt a tunnel. */
    fun isValid(reg: Registration?): Boolean {
        if (reg == null) return false
        if (reg.privateKey.isBlank()) return false
        if (reg.peerPublicKey.isBlank()) return false
        if (reg.addressV4.isBlank()) return false
        if (reg.privateKey.length != 44) return false
        if (reg.peerPublicKey.length != 44) return false
        return true
    }

    /**
     * Builds the profile the tunnel will use.
     *
     * @param mtu the MTU for this attempt; the failover engine walks the ladder.
     * @param routeIpv6 whether to route ::/0. Only true when the device really has IPv6,
     *        because routing v6 over a broken v6 path is the #1 cause of
     *        "connected but nothing loads".
     */
    fun profileFrom(
        reg: Registration,
        endpoint: Endpoint = TransportCatalog.endpoints.first(),
        transport: TransportConfig = TransportConfig(),
        mtu: Int = 1280,
        routeIpv6: Boolean = false
    ): TunnelProfile {
        val sni = transport.effectiveSni
        val payload = TransportCatalog.renderPayload(
            template = transport.effectivePayloadTemplate,
            host = sni,
            port = 443,
            sni = sni
        ).ifBlank { null }
        val dns = TransportCatalog.dnsById(transport.dnsId)?.servers
            ?: listOf("1.1.1.1", "1.0.0.1")
        return TunnelProfile(
            id = "warp-auto",
            name = "Aether Auto",
            country = "Global",
            city = "Anycast edge",
            flag = "\uD83C\uDF10",
            endpointHost = endpoint.host,
            endpointPort = endpoint.port,
            peerPublicKey = reg.peerPublicKey,
            privateKey = reg.privateKey,
            addressV4 = "${reg.addressV4}/32",
            addressV6 = reg.addressV6?.let { "$it/128" },
            dns = dns,
            mtu = mtu,
            allowedIps = if (routeIpv6) listOf("0.0.0.0/0", "::/0") else listOf("0.0.0.0/0"),
            persistentKeepalive = 25,
            tier = TunnelProfile.Tier.FREE,
            sni = sni,
            hostHeader = sni,
            payload = payload,
            sniId = transport.sniId,
            payloadId = transport.payloadId,
            reserved = decodeReserved(reg.clientId)
        )
    }

    /**
     * Turns WARP's `client_id` into the three header bytes the tunnel must send.
     *
     * `client_id` is a 4-character base64 string (e.g. "qswf") that decodes to exactly
     * three bytes. Anything unexpected yields an empty list, which makes the peer send
     * zeroes - the old, broken behaviour - rather than throwing and blocking connect.
     */
    fun decodeReserved(clientId: String): List<Int> {
        if (clientId.isBlank()) return emptyList()
        return runCatching {
            val padded = clientId + "=".repeat((4 - clientId.length % 4) % 4)
            val bytes = android.util.Base64.decode(padded, android.util.Base64.DEFAULT)
            if (bytes.size == 3) bytes.map { it.toInt() and 0xFF } else emptyList()
        }.getOrDefault(emptyList())
    }

    private fun isoNow(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date())
    }
}
