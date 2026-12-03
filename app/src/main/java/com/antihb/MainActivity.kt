package com.antihb

import android.os.Bundle
import android.content.Context
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import com.antihb.ui.navigation.AppNavigation
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val configuration = Configuration(newBase.resources.configuration)
        configuration.setLocale(Locale.UK)
        super.attachBaseContext(newBase.createConfigurationContext(configuration))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            (application as AntiHBApplication).container
        } catch (error: java.io.IOException) {
            android.app.AlertDialog.Builder(this)
                .setTitle("Cannot open private storage")
                .setMessage("Free some storage space and reopen AntiHB. ${error.message}")
                .setPositiveButton("Close") { _, _ -> finish() }
                .setOnCancelListener { finish() }
                .show()
            return
        }
        setContent {
            MaterialTheme { AppNavigation() }
        }
    }
}
