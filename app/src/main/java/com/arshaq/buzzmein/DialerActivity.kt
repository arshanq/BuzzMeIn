package com.arshaq.buzzmein

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.arshaq.buzzmein.ui.screens.KeypadScreen
import com.arshaq.buzzmein.ui.theme.BuzzMeInTheme

/**
 * Dial pad. Needed because the default Phone app must handle DIAL intents;
 * a tel: number in the intent pre-fills the keypad.
 */
class DialerActivity : ComponentActivity() {
    private var initialNumber by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initialNumber = numberFromIntent(intent)
        if (checkSelfPermission(Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQ_CALL)
        }
        setContent {
            BuzzMeInTheme {
                KeypadScreen(initialNumber = initialNumber)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        initialNumber = numberFromIntent(intent)
    }

    private fun numberFromIntent(intent: Intent?): String {
        val data = intent?.data ?: return ""
        return if (data.scheme == "tel") data.schemeSpecificPart ?: "" else ""
    }

    private companion object {
        const val REQ_CALL = 1
    }
}
