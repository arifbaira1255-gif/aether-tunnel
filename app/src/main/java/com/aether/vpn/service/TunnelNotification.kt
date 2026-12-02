package com.aether.vpn.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.aether.vpn.MainActivity
import com.aether.vpn.R

/**
 * The ongoing notification shown while the tunnel is up.
 *
 * WHY THIS IS A SERVICE AND NOT JUST A notify() CALL
 * --------------------------------------------------
 * A plain notification posted from an Activity disappears the moment Android decides the
 * app is idle, and on Android 12+ a background app cannot post one at all. A foreground
 * service is the only way to keep a status notification alive for the whole session, and
 * it is also what stops the system from killing the process that owns the tunnel.
 *
 * The service does no networking: the tunnel itself is the WireGuard VpnService. This is
 * purely the status surface, and it is stopped the moment the tunnel goes down.
 */
class TunnelStatusService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val connected = intent?.getBooleanExtra(EXTRA_CONNECTED, false) ?: false
        val server = intent?.getStringExtra(EXTRA_SERVER) ?: "Automatic"
        val since = intent?.getLongExtra(EXTRA_SINCE, 0L) ?: 0L
        val down = intent?.getStringExtra(EXTRA_DOWN) ?: "0 KB/s"
        val up = intent?.getStringExtra(EXTRA_UP) ?: "0 KB/s"

        ensureChannel(this)
        val notification = build(this, connected, server, since, down, up)

        // startForeground must be called promptly after the service starts, or Android
        // kills the service. It is called on every update, which is also how the
        // notification's text is refreshed.
        startForeground(NOTIFICATION_ID, notification)
        return START_STICKY
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
    }

    companion object {
        const val CHANNEL_ID = "aether_tunnel_status"
        const val NOTIFICATION_ID = 4101

        const val ACTION_START = "com.aether.vpn.STATUS_START"
        const val ACTION_UPDATE = "com.aether.vpn.STATUS_UPDATE"
        const val ACTION_STOP = "com.aether.vpn.STATUS_STOP"

        private const val EXTRA_CONNECTED = "connected"
        private const val EXTRA_SERVER = "server"
        private const val EXTRA_SINCE = "since"
        private const val EXTRA_DOWN = "down"
        private const val EXTRA_UP = "up"

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Tunnel status",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows the live VPN session while the tunnel is connected."
                setShowBadge(false)
                enableVibration(false)
                setSound(null, null)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            manager.createNotificationChannel(channel)
        }

        /** Starts the status service with a "Connecting…" notification. */
        fun startConnecting(context: Context, server: String) {
            val intent = Intent(context, TunnelStatusService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_CONNECTED, false)
                putExtra(EXTRA_SERVER, server)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        /** Refreshes the notification with the live session numbers. */
        fun update(
            context: Context,
            connected: Boolean,
            server: String,
            since: Long,
            down: String,
            up: String
        ) {
            val intent = Intent(context, TunnelStatusService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_CONNECTED, connected)
                putExtra(EXTRA_SERVER, server)
                putExtra(EXTRA_SINCE, since)
                putExtra(EXTRA_DOWN, down)
                putExtra(EXTRA_UP, up)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        /** Stops the service and removes the notification. */
        fun stop(context: Context) {
            runCatching {
                context.startService(
                    Intent(context, TunnelStatusService::class.java).apply { action = ACTION_STOP }
                )
            }
            runCatching {
                context.stopService(Intent(context, TunnelStatusService::class.java))
            }
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            runCatching { manager.cancel(NOTIFICATION_ID) }
        }

        fun build(
            context: Context,
            connected: Boolean,
            server: String,
            since: Long,
            down: String,
            up: String
        ): Notification {
            ensureChannel(context)

            val open = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (connected) "Protected \u00b7 $server" else "Connecting\u2026"
            val body = if (connected) {
                "\u2193 $down    \u2191 $up"
            } else {
                "Negotiating a secure tunnel\u2026"
            }

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_tunnel)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

            // A chronometer is the honest way to show elapsed time: the system ticks it,
            // so it stays correct even when the app is not running a timer.
            if (connected && since > 0) {
                builder.setWhen(since)
                builder.setUsesChronometer(true)
                builder.setShowWhen(true)
            } else {
                builder.setShowWhen(false)
            }

            return builder.build()
        }
    }
}
