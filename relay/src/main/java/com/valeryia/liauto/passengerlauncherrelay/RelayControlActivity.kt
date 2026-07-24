package com.valeryia.liauto.passengerlauncherrelay

import android.app.Activity
import android.os.Bundle

class RelayControlActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PassengerRelayService.start(this)
        finish()
    }
}
