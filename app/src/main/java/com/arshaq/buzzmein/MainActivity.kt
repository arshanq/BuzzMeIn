package com.arshaq.buzzmein

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.arshaq.buzzmein.ui.screens.BuzzerScreen
import com.arshaq.buzzmein.ui.screens.ContactsScreen
import com.arshaq.buzzmein.ui.screens.KeypadScreen
import com.arshaq.buzzmein.ui.screens.RecentsScreen
import com.arshaq.buzzmein.ui.theme.BuzzMeInTheme

/**
 * Main activity: bottom-nav phone app (Recents / Contacts / Buzzer / Keypad).
 * The Buzzer tab carries the setup checklist, rules, and activity log that
 * the old configuration screen had. Engine behavior is untouched.
 */
class MainActivity : ComponentActivity() {

    private var tab by mutableStateOf(Tab.Buzzer)
    private var refreshKey by mutableIntStateOf(0)
    private var pendingRule by mutableStateOf<Rule?>(null)
    private var pickFromRecents by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifications.createChannels(this)
        setContent {
            BuzzMeInTheme {
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refreshKey++ }
                BuzzMeInRoot(
                    tab = tab,
                    onTab = { tab = it; pickFromRecents = false },
                    refreshKey = refreshKey,
                    pickFromRecents = pickFromRecents,
                    pendingRule = pendingRule,
                    onPendingRuleConsumed = { pendingRule = null },
                    onAddFromCallLog = {
                        pickFromRecents = true
                        tab = Tab.Recents
                    },
                    onPickBuzzer = { number, name ->
                        pendingRule = newRule(number, name)
                        pickFromRecents = false
                        tab = Tab.Buzzer
                    },
                    onUseAsBuzzer = { number, name ->
                        pendingRule = newRule(number, name)
                        tab = Tab.Buzzer
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        refreshKey++
    }

    private fun newRule(number: String, name: String?): Rule {
        val r = Rule()
        r.number = number
        if (!name.isNullOrEmpty()) r.label = name
        return r
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Recents("Recents", Icons.Filled.History),
    Contacts("Contacts", Icons.Filled.Contacts),
    Buzzer("Buzzer", Icons.Filled.Doorbell),
    Keypad("Keypad", Icons.Filled.Dialpad),
}

@Composable
private fun BuzzMeInRoot(
    tab: Tab,
    onTab: (Tab) -> Unit,
    refreshKey: Int,
    pickFromRecents: Boolean,
    pendingRule: Rule?,
    onPendingRuleConsumed: () -> Unit,
    onAddFromCallLog: () -> Unit,
    onPickBuzzer: (String, String?) -> Unit,
    onUseAsBuzzer: (String, String?) -> Unit,
) {
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.values().forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { onTab(t) },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        }
    ) { padding ->
        androidx.compose.foundation.layout.Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.Recents -> RecentsScreen(
                    pickMode = pickFromRecents,
                    refreshKey = refreshKey,
                    onPick = onPickBuzzer,
                    onUseAsBuzzer = onUseAsBuzzer,
                )
                Tab.Contacts -> ContactsScreen(refreshKey = refreshKey)
                Tab.Buzzer -> BuzzerScreen(
                    refreshKey = refreshKey,
                    onAddFromCallLog = onAddFromCallLog,
                    pendingRule = pendingRule,
                    onPendingRuleConsumed = onPendingRuleConsumed,
                )
                Tab.Keypad -> KeypadScreen()
            }
        }
    }
}
