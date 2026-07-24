package com.valeryia.liauto.passengerlauncherrelay

import android.app.ActivityOptions
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import java.io.DataInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

class PassengerRelayService : Service() {
    companion object {
        private const val TAG = "LiAutoPassengerRelay"
        private const val CHANNEL_ID = "passenger_relay"
        private const val NOTIFICATION_ID = 37291
        private const val RELAY_PORT = 37291
        private const val RELAY_TOKEN = "liauto-relay-v1-53ae12b7-8da1-4ed7-a0c3"
        private const val TARGET_PACKAGE = "com.digitalworld.lixianglauncher"
        private const val TARGET_ACTIVITY = "com.digitalworld.lixianglauncher.MainActivity"
        private const val PASSENGER_DISPLAY_ID = 1
        private const val EXTRA_LAUNCH_AFTER_START = "launch_after_start"
        private const val BOOT_LAUNCH_DELAY_MS = 2_000L

        fun start(context: Context, launchLauncherAfterStart: Boolean = false) {
            val intent = Intent(context, PassengerRelayService::class.java).apply {
                putExtra(EXTRA_LAUNCH_AFTER_START, launchLauncherAfterStart)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
            else context.startService(intent)
        }
    }

    @Volatile private var serverSocket: ServerSocket? = null
    private var listenerThread: Thread? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val notification = android.app.Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_send)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.notification_text))
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else startForeground(NOTIFICATION_ID, notification)
        startListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(EXTRA_LAUNCH_AFTER_START, false) == true) {
            Log.i(TAG, "Scheduling passenger Smart Launcher after boot")
            Handler(Looper.getMainLooper()).postDelayed(
                { launchPassengerLauncher("boot") },
                BOOT_LAUNCH_DELAY_MS
            )
        }
        return START_STICKY
    }
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serverSocket?.close()
        listenerThread?.interrupt()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun startListener() {
        listenerThread = Thread({
            try {
                ServerSocket().use { socket ->
                    serverSocket = socket
                    socket.bind(InetSocketAddress(InetAddress.getByName("127.0.0.1"), RELAY_PORT))
                    Log.i(TAG, "Listening for bridge signal on 127.0.0.1:$RELAY_PORT")
                    while (!Thread.currentThread().isInterrupted) socket.accept().use(::handleConnection)
                }
            } catch (error: IOException) {
                if (!Thread.currentThread().isInterrupted) Log.e(TAG, "Passenger relay listener stopped", error)
            }
        }, "LiAutoPassengerRelay").apply { start() }
    }

    private fun handleConnection(socket: Socket) {
        val token = DataInputStream(socket.getInputStream()).use { it.readUTF() }
        if (token != RELAY_TOKEN) {
            Log.w(TAG, "Rejected bridge signal with an invalid token")
            return
        }
        Log.i(TAG, "Received valid bridge signal")
        launchPassengerLauncher("Home button")
    }

    private fun launchPassengerLauncher(source: String) {
        if (!Settings.canDrawOverlays(this)) {
            Log.e(TAG, "Overlay permission is missing")
            return
        }
        try {
            val targetIntent = Intent(Intent.ACTION_MAIN).apply {
                component = ComponentName(TARGET_PACKAGE, TARGET_ACTIVITY)
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            val options = ActivityOptions.makeBasic().apply {
                setLaunchDisplayId(PASSENGER_DISPLAY_ID)
            }
            startActivity(targetIntent, options.toBundle())
            Log.i(TAG, "Launching passenger Smart Launcher ($source)")
        } catch (error: ActivityNotFoundException) {
            Log.e(TAG, "Passenger Smart Launcher Activity was not found", error)
        } catch (error: SecurityException) {
            Log.e(TAG, "Passenger Smart Launcher Activity cannot be started", error)
        }
    }
}
