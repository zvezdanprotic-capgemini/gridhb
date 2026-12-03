package com.antihb.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

class TimeChangeMonitor(private val context: Context) {
    val changes = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { trySend(Unit) }
        }
        context.registerReceiver(receiver, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        })
        val timer = launch {
            while (true) {
                trySend(Unit)
                delay(60000 - System.currentTimeMillis() % 60000)
            }
        }
        awaitClose {
            timer.cancel()
            context.unregisterReceiver(receiver)
        }
    }
}
