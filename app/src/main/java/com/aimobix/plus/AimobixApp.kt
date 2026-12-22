package com.aimobix.plus

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.aimobix.plus.data.LogRepository

class AimobixApp : Application() {

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            "aimobix_vpn_channel",
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
        LogRepository.get(this).status("App started")
    }
}
