package com.valeryia.liauto.secondaryhomebridge

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.Socket

class SecondaryHomeActivity : Activity() {

    companion object {
        private const val TAG = "LiAutoHomeBridge"
        private const val RELAY_HOST = "127.0.0.1"
        private const val RELAY_PORT = 37291
        private const val RELAY_TOKEN = "liauto-relay-v1-53ae12b7-8da1-4ed7-a0c3"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        notifyPassengerRelay()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notifyPassengerRelay()
    }

    private fun notifyPassengerRelay() {
        Thread {
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(RELAY_HOST, RELAY_PORT), 750)
                    DataOutputStream(socket.getOutputStream()).use { output ->
                        output.writeUTF(RELAY_TOKEN)
                        output.flush()
                    }
                }
                Log.i(TAG, "Passenger relay was notified")
            } catch (error: RuntimeException) {
                Log.e(TAG, "Could not notify passenger relay", error)
            } catch (error: java.io.IOException) {
                Log.e(TAG, "Passenger relay is unavailable", error)
            }
        }.start()

        // Keep this transparent Activity alive as the display's Home root.
        // Finishing it makes WindowManager repeatedly try to resolve Home.
    }
}
