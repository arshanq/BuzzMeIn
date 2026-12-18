package com.arshaq.buzzmein

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.arshaq.buzzmein.ui.screens.RecentsScreen
import com.arshaq.buzzmein.ui.screens.RuleEditorDialog
import com.arshaq.buzzmein.ui.theme.BuzzMeInTheme

/**
 * Recent calls from the system call log. With [EXTRA_PICK], tapping an entry
 * returns its number instead of calling it (kept for compatibility; the main
 * UI now picks in-tab, but the entry point and result contract are unchanged).
 */
class RecentsActivity : ComponentActivity() {

    private var refreshKey by mutableIntStateOf(0)
    private var granted by mutableStateOf(false)
    private var editing by mutableStateOf<Rule?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pick = intent.getBooleanExtra(EXTRA_PICK, false)
        granted = checkSelfPermission(Manifest.permission.READ_CALL_LOG) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            requestPermissions(arrayOf(Manifest.permission.READ_CALL_LOG), REQ_LOG)
        }
        setContent {
            BuzzMeInTheme {
                if (!granted) {
                    Text(
                        "Call log permission is needed to show recent calls.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(40.dp),
                    )
                } else {
                    RecentsScreen(
                        pickMode = pick,
                        refreshKey = refreshKey,
                        onPick = { number, name ->
                            setResult(
                                RESULT_OK,
                                Intent()
                                    .putExtra(RESULT_NUMBER, number)
                                    .putExtra(RESULT_NAME, name),
                            )
                            finish()
                        },
                        onUseAsBuzzer = { number, name ->
                            val r = Rule()
                            r.number = number
                            if (!name.isNullOrEmpty()) r.label = name
                            editing = r
                        },
                    )
                }
                editing?.let { rule ->
                    RuleEditorDialog(
                        rule = rule,
                        isExisting = false,
                        onDismiss = { editing = null },
                        onSaved = {
                            editing = null
                            refreshKey++
                        },
                        onDeleted = { editing = null },
                    )
                }
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        granted = grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        refreshKey++
    }

    companion object {
        const val EXTRA_PICK = "pick"
        const val RESULT_NUMBER = "number"
        const val RESULT_NAME = "name"
        private const val REQ_LOG = 1
    }
}
