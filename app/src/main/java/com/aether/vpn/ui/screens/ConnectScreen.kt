package com.aether.vpn.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aether.vpn.core.TunnelState
import com.aether.vpn.ui.AppState
import com.aether.vpn.ui.components.ConnectButton
import com.aether.vpn.ui.components.GlassCard
import com.aether.vpn.ui.components.GradientBorderCard
import com.aether.vpn.ui.components.HairlineDivider
import com.aether.vpn.ui.components.Pill
import com.aether.vpn.ui.components.SectionLabel
import com.aether.vpn.ui.components.SpeedGraph
import com.aether.vpn.ui.components.clickableNoRipple
import com.aether.vpn.ui.components.formatBytes
import com.aether.vpn.ui.components.formatDuration
import com.aether.vpn.ui.components.formatRateParts
import com.aether.vpn.ui.theme.Amber
import com.aether.vpn.ui.theme.Aurora
import com.aether.vpn.ui.theme.Emerald
import com.aether.vpn.ui.theme.Rose
import com.aether.vpn.ui.theme.Sky
import com.aether.vpn.ui.theme.TextFaint
import com.aether.vpn.ui.theme.TextPrimary
import com.aether.vpn.ui.theme.TextSecondary
import com.aether.vpn.ui.theme.TextTertiary
import kotlinx.coroutines.delay

@Composable
fun ConnectScreen(
    app: AppState,
    onOpenServers: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onTroubleshoot: () -> Unit
) {
    val connected = app.state == TunnelState.CONNECTED
    val connecting = app.state == TunnelState.CONNECTING

    var elapsed by remember { mutableStateOf(0L) }
    LaunchedEffect(app.connectedAt, connected) {
        while (connected) {
            elapsed = System.currentTimeMillis() - app.connectedAt
            delay(1000)
        }
        if (!connected) elapsed = 0L
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(14.dp))

        // ---- Brand bar -----------------------------------------------------
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Brush.linearGradient(listOf(Aurora, Emerald))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Shield, null,
                        tint = Color(0xFF04060A),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(11.dp))
                Column {
                    Text(
                        "AETHER",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextPrimary,
                        letterSpacing = 3.0.sp
                    )
                    Text(
                        "SECURE TUNNEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextFaint,
                        letterSpacing = 1.6.sp,
                        fontSize = 7.5.sp
                    )
                }
            }
            Pill(
                text = when {
                    connected -> "Protected"
                    connecting -> "Securing"
                    app.state == TunnelState.ERROR -> "Offline"
                    else -> "Unprotected"
                },
                color = when {
                    connected -> Emerald
                    connecting -> Amber
                    app.state == TunnelState.ERROR -> Rose
                    else -> TextSecondary
                },
                filled = true
            )
        }

        Spacer(Modifier.height(26.dp))

        // ---- Hero status ---------------------------------------------------
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                when {
                    connected -> "You're protected"
                    connecting -> "Securing your link"
                    app.state == TunnelState.ERROR -> "Couldn't connect"
                    else -> "Your connection is open"
                },
                style = MaterialTheme.typography.headlineLarge,
                color = TextPrimary
            )
            Spacer(Modifier.height(7.dp))
            Text(
                when {
                    connected -> "Traffic is encrypted end to end"
                    connecting -> app.failoverNote ?: "Negotiating the tunnel\u2026"
                    app.state == TunnelState.ERROR -> "Tap to try again"
                    else -> "One tap to encrypt everything"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextTertiary
            )
        }

        Spacer(Modifier.height(22.dp))

        // ---- Signature connect button --------------------------------------
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ConnectButton(
                state = app.state,
                onClick = { if (connected) onDisconnect() else onConnect() }
            )
        }

        Spacer(Modifier.height(20.dp))

        // ---- Session timer -------------------------------------------------
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                formatDuration(elapsed),
                style = MaterialTheme.typography.displayLarge,
                color = if (connected) Emerald else TextPrimary
            )
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (connected && app.trafficVerified) {
                    Icon(Icons.Rounded.Verified, null, tint = Emerald, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "Traffic verified \u00b7 ${app.verifiedLatencyMs} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = Emerald.copy(alpha = 0.92f)
                    )
                } else {
                    Text(
                        when {
                            connected -> "Encrypted session"
                            connecting -> "Finding the best server\u2026"
                            else -> "Ready when you are"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextFaint
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // ---- Live throughput -----------------------------------------------
        GradientBorderCard(
            Modifier.fillMaxWidth(),
            colors = if (connected) listOf(Emerald, Aurora) else listOf(Aurora, Sky)
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel("Live speed", accent = if (connected) Emerald else Aurora)
                    Text(
                        if (connected) "1s samples" else "idle",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextFaint
                    )
                }

                Spacer(Modifier.height(16.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    RateReadout(
                        icon = { Icon(Icons.Rounded.Download, null, tint = Aurora, modifier = Modifier.size(15.dp)) },
                        label = "Download",
                        bps = app.stats.downBps,
                        total = formatBytes(app.stats.rxBytes),
                        color = Aurora
                    )
                    Box(
                        Modifier
                            .width(1.dp)
                            .height(56.dp)
                            .background(Color.White.copy(alpha = 0.06f))
                    )
                    RateReadout(
                        icon = { Icon(Icons.Rounded.Upload, null, tint = Sky, modifier = Modifier.size(15.dp)) },
                        label = "Upload",
                        bps = app.stats.upBps,
                        total = formatBytes(app.stats.txBytes),
                        color = Sky,
                        alignEnd = true
                    )
                }

                Spacer(Modifier.height(16.dp))

                SpeedGraph(
                    down = app.speed.downSeries(),
                    up = app.speed.upSeries(),
                    active = connected,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                )

                if (!connected) {
                    Spacer(Modifier.height(9.dp))
                    Text(
                        "The graph fills with real samples once the tunnel is up.",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextFaint
                    )
                } else {
                    Spacer(Modifier.height(11.dp))
                    HairlineDivider()
                    Spacer(Modifier.height(11.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        PeakStat("Peak down", app.stats.peakDownBps, Aurora)
                        PeakStat("Peak up", app.stats.peakUpBps, Sky)
                        PeakStat("Total", app.stats.rxBytes + app.stats.txBytes, Emerald, isBytes = true)
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- Current server -------------------------------------------------
        GlassCard(
            Modifier
                .fillMaxWidth()
                .clickableNoRipple(onOpenServers),
            accent = Aurora
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Brush.linearGradient(listOf(Aurora.copy(alpha = 0.20f), Emerald.copy(alpha = 0.14f))))
                        .border(1.dp, Aurora.copy(alpha = 0.22f), RoundedCornerShape(15.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Public, null, tint = Aurora, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Current server", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        app.activeServerTitle(),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Encrypted \u00b7 WireGuard",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextFaint
                    )
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = TextTertiary, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        // ---- Protection summary ---------------------------------------------
        GlassCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                SectionLabel("Your protection", accent = Emerald)
                Spacer(Modifier.height(13.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MiniStat("Encryption", "ChaCha20")
                    MiniStat("Protocol", "WireGuard")
                    MiniStat("Handshake", "Curve25519")
                }
                Spacer(Modifier.height(13.dp))
                HairlineDivider()
                Spacer(Modifier.height(13.dp))
                Text(
                    "The app keeps the tunnel in a working configuration for you \u2014 " +
                        "no setup required. Just pick a server and connect.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextFaint
                )
            }
        }

        // ---- Error / progress ------------------------------------------------
        if (app.state == TunnelState.ERROR && app.error != null) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth(), accent = Rose) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(Rose))
                        Spacer(Modifier.width(8.dp))
                        Text("Couldn't connect", style = MaterialTheme.typography.titleMedium, color = Rose)
                    }
                    Spacer(Modifier.height(9.dp))
                    // Plain language, no jargon: what happened, in one sentence.
                    Text(
                        app.error ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.White.copy(alpha = 0.05f))
                            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(13.dp))
                            .clickableNoRipple(onTroubleshoot)
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.BugReport, null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "Troubleshoot",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (connecting && app.attempts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth(), accent = Amber) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 1.6.dp,
                            color = Amber
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            "Optimising your connection",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    // Progress in the user's terms: never an address, never an MTU.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Checking the connection",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextTertiary
                        )
                        Text(
                            "${app.attempts.count { it.connected }}/${app.attempts.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextFaint
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun PeakStat(label: String, value: Long, color: Color, isBytes: Boolean = false) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextFaint)
        Spacer(Modifier.height(4.dp))
        Text(
            if (isBytes) formatBytes(value) else formatRateParts(value).let { "${it.first} ${it.second}" },
            style = MaterialTheme.typography.titleMedium,
            color = color,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column {
        Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextFaint)
        Spacer(Modifier.height(4.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RateReadout(
    icon: @Composable () -> Unit,
    label: String,
    bps: Long,
    total: String,
    color: Color,
    alignEnd: Boolean = false
) {
    val (value, unit) = formatRateParts(bps)
    Column(
        Modifier.width(136.dp),
        horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            icon()
            Spacer(Modifier.width(6.dp))
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                value,
                style = MaterialTheme.typography.displaySmall,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(4.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
        Spacer(Modifier.height(2.dp))
        Text(total, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
    }
}
