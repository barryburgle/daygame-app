package com.barryburgle.gameapp.service.radio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Handles the play/pause action of the Daygame Radio notification widget. */
class RadioNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_TOGGLE_RADIO -> RadioService.toggleFromNotification(context)
            ACTION_STOP_RADIO -> RadioService.stopListening()
        }
    }

    companion object {
        const val ACTION_TOGGLE_RADIO = "com.barryburgle.gameapp.radio.ACTION_TOGGLE"
        const val ACTION_STOP_RADIO = "com.barryburgle.gameapp.radio.ACTION_STOP"
    }
}
