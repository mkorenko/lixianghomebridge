package com.valeryia.liauto.passengerlauncherrelay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.i("LiAutoPassengerRelay", "Boot completed; starting passenger relay")
        PassengerRelayService.start(
            context = context,
            launchLauncherAfterStart = intent.action == Intent.ACTION_BOOT_COMPLETED
        )
    }
}
