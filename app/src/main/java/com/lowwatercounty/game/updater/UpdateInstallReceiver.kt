package com.lowwatercounty.game.updater

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_INTENT)
        }

        InstallCallbackRegistry.dispatch(
            InstallStatusEvent(
                status = status,
                message = statusMessage,
                confirmIntent = confirmIntent
            )
        )
    }
}

data class InstallStatusEvent(
    val status: Int,
    val message: String?,
    val confirmIntent: Intent?
)

object InstallCallbackRegistry {
    @Volatile
    private var listener: ((InstallStatusEvent) -> Unit)? = null

    @Volatile
    private var pendingEvent: InstallStatusEvent? = null

    fun setListener(cb: ((InstallStatusEvent) -> Unit)?) {
        listener = cb
        if (cb != null) {
            val pending = pendingEvent
            if (pending != null) {
                pendingEvent = null
                cb(pending)
            }
        }
    }

    fun dispatch(event: InstallStatusEvent) {
        val cb = listener
        if (cb != null) {
            cb(event)
        } else {
            pendingEvent = event
        }
    }
}
