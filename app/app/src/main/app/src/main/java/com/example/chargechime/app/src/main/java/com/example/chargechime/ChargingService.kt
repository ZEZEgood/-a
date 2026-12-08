package com.example.chargechime

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder

class ChargingService : Service() {
    private var player: MediaPlayer? = null

    // 这个接收器专门用来“听”系统广播
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> playPref(KEY_CHARGE)
                Intent.ACTION_POWER_DISCONNECTED -> playPref(KEY_UNPLUG)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIF_ID, buildNotification())

        // 告诉系统：我要监听插电和拔电这两个动作
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        try { unregisterReceiver(receiver) } catch (_: Exception) {}
        player?.release()
        player = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // 播放音乐的具体逻辑
    private fun playPref(key: String) {
        val uriStr = getSharedPreferences(PREFS, MODE_PRIVATE).getString(key, null) ?: return
        val uri = Uri.parse(uriStr)
        player?.release()
        player = null
        try {
            val mp = MediaPlayer()
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.setOnCompletionListener {
                it.release()
                if (player === it) player = null
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (_: Exception) {
            player?.release()
            player = null
        }
    }

    private fun createChannel() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "充电提示音", NotificationManager.IMPORTANCE_LOW)
        )
    }

    private fun buildNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("充电提示音已开启")
            .setContentText("插拔充电器时播放你选择的音频")
            .setContentIntent(pi)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val PREFS = "charge_chime_prefs"
        const val KEY_CHARGE = "charge_uri"
        const val KEY_UNPLUG = "unplug_uri"
        private const val CHANNEL_ID = "charge_chime"
        private const val NOTIF_ID = 1
    }
}
