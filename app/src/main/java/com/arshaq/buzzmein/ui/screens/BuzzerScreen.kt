package com.arshaq.buzzmein.ui.screens

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshaq.buzzmein.CallActions
import com.arshaq.buzzmein.Rule
import com.arshaq.buzzmein.Store

/**
 * Buzzer dashboard + settings, wired to the existing [Store]/[Rule] model:
 * master armed switch, buzzer rules (number, DTMF keys, active window,
 * delays), setup checklist, and the activity log. This replaces the old
 * MainActivity configuration screen; engine behavior is unchanged.
 */
@Composable
fun BuzzerScreen(
    refreshKey: Int,
    onAddFromCallLog: () -> Unit,
    pendingRule: Rule?,
    onPendingRuleConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var localRefresh by remember { mutableIntStateOf(0) }
    val refresh = refreshKey + localRefresh
    var editing by remember { mutableStateOf<Rule?>(null) }
    var showRoleHelp by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(pendingRule) {
        if (pendingRule != null) {
            editing = pendingRule
            onPendingRuleConsumed()
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (!CallActions.isDefaultDialer(context)) showRoleHelp = true
        localRefresh++
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { localRefresh++ }

    // Read fresh on every refresh tick (resume / edits / grants).
    val isDialer = remember(refresh) { CallActions.isDefaultDialer(context) }
    val missing = remember(refresh) { missingPermissions(context as Activity) }
    val canFsi = remember(refresh) {
        Build.VERSION.SDK_INT < 34 ||
            context.getSystemService(NotificationManager::class.java)
                ?.canUseFullScreenIntent() == true
    }
    var armed by remember(refresh) { mutableStateOf(Store.isArmed(context)) }
    val rules = remember(refresh) { Store.rules(context) }
    val log = remember(refresh) { Store.logEntries(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Text(
            "Buzzer",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 20.dp, bottom = 12.dp),
        )

        // Hero: master switch.
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (armed) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Doorbell,
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = if (armed) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (armed) "AUTO-ANSWER · ON" else "AUTO-ANSWER · OFF",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                    Text(
                        when {
                            !armed -> "Buzzer calls will ring like normal calls"
                            rules.isEmpty() -> "Add a buzzer number below to cover the door"
                            else -> "Door is covered"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(
                    checked = armed,
                    onCheckedChange = {
                        armed = it
                        Store.setArmed(context, it)
                    },
                )
            }
        }

        // Setup checklist (preserved from the old MainActivity).
        if (!isDialer || missing.isNotEmpty() || !canFsi) {
            SectionTitle("Setup")
            if (!isDialer) {
                StatusRow(false, "Must be the default Phone app to answer calls and press keys")
                Button(
                    onClick = {
                        val rm = context.getSystemService(RoleManager::class.java)
                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                            roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER))
                        } else {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                            )
                        }
                    },
                    modifier = Modifier.padding(top = 6.dp),
                ) { Text("Make default Phone app") }
            } else {
                StatusRow(true, "Buzz Me In is your default Phone app")
            }
            if (missing.isNotEmpty()) {
                StatusRow(false, "Permissions needed: call log, contacts, phone, notifications")
                Button(
                    onClick = { permissionLauncher.launch(missing.toTypedArray()) },
                    modifier = Modifier.padding(top = 6.dp),
                ) { Text("Grant permissions") }
            }
            if (!canFsi) {
                StatusRow(
                    false,
                    "Allow full-screen notifications so other calls can ring on the lock screen",
                )
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                                Uri.parse("package:" + context.packageName),
                            )
                        )
                    },
                    modifier = Modifier.padding(top = 6.dp),
                ) { Text("Allow full-screen notifications") }
            }
        }

        // Rules.
        SectionTitle("Buzzer numbers")
        if (rules.isEmpty()) {
            Text(
                "None yet. Have the buzzer call you once, then pick it from the call log.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        rules.forEach { rule ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clickable { editing = rule },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            rule.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (!rule.enabled) {
                            Text(
                                "off",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Text(
                        "${rule.number}  →  press ${rule.digits}  ·  ${rule.describeWindow()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Tap to edit",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = onAddFromCallLog) { Text("Add from call log") }
            Button(onClick = { editing = Rule() }) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add manually")
            }
        }

        // Activity log.
        SectionTitle("Activity")
        if (log.isEmpty()) {
            Text(
                "Nothing yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        log.take(20).forEach { entry ->
            Text(
                entry,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(vertical = 2.dp),
            )
        }
        if (log.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    Store.clearLog(context)
                    localRefresh++
                },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Clear activity") }
        }
        Spacer(Modifier.height(28.dp))
    }

    editing?.let { rule ->
        RuleEditorDialog(
            rule = rule,
            isExisting = rules.any { it.id == rule.id },
            onDismiss = { editing = null },
            onSaved = {
                editing = null
                localRefresh++
            },
            onDeleted = {
                editing = null
                localRefresh++
            },
        )
    }

    if (showRoleHelp) {
        // Android 15+ blocks sideloaded apps from becoming the Phone app until
        // "Allow restricted settings" is enabled in App info.
        AlertDialog(
            onDismissRequest = { showRoleHelp = false },
            title = { Text("Couldn't become the Phone app") },
            text = {
                Text(
                    "If Android said \"App was denied access\" or \"Restricted setting\":\n" +
                        "1. Tap Open App info.\n" +
                        "2. Tap the ⋮ menu (top right) → Allow restricted settings, and confirm.\n" +
                        "3. Come back and tap Make default Phone app again.\n\n" +
                        "If no prompt appeared at all, tap Default apps and choose Buzz Me In " +
                        "under Phone app."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRoleHelp = false
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + context.packageName),
                        )
                    )
                }) { Text("Open App info") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showRoleHelp = false
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                        )
                    }) { Text("Default apps") }
                    TextButton(onClick = { showRoleHelp = false }) { Text("Close") }
                }
            },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun StatusRow(ok: Boolean, text: String) {
    Row(
        Modifier.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (ok) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = if (ok) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun missingPermissions(activity: Activity?): List<String> {
    if (activity == null) return emptyList()
    val wanted = mutableListOf(
        Manifest.permission.READ_CALL_LOG,
        Manifest.permission.READ_CONTACTS,
        Manifest.permission.CALL_PHONE,
        Manifest.permission.READ_PHONE_STATE,
    )
    if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS)
    return wanted.filter {
        activity.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
    }
}

/**
 * Add / edit a buzzer rule — the Compose replacement for the old RuleDialog,
 * with identical fields, validation, and Store.upsert/delete persistence.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorDialog(
    rule: Rule,
    isExisting: Boolean,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onDeleted: () -> Unit,
) {
    val context = LocalContext.current
    var label by remember(rule.id) { mutableStateOf(rule.label) }
    var number by remember(rule.id) { mutableStateOf(rule.number) }
    var digits by remember(rule.id) { mutableStateOf(rule.digits) }
    val allDay = rule.windowStart == rule.windowEnd
    var from by remember(rule.id) {
        mutableStateOf(if (allDay) "" else Rule.formatTime(rule.windowStart))
    }
    var until by remember(rule.id) {
        mutableStateOf(if (allDay) "" else Rule.formatTime(rule.windowEnd))
    }
    var answerDelay by remember(rule.id) { mutableStateOf(rule.answerDelayMs.toString()) }
    var dtmfDelay by remember(rule.id) { mutableStateOf(rule.dtmfDelayMs.toString()) }
    var hangupDelay by remember(rule.id) { mutableStateOf(rule.hangupDelayMs.toString()) }
    var enabled by remember(rule.id) { mutableStateOf(rule.enabled) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun parseMs(s: String, fallback: Int): Int =
        s.trim().toIntOrNull()?.coerceIn(0, 30_000) ?: fallback

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExisting) "Edit buzzer" else "New buzzer") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EditorField("Name", label, { label = it })
                EditorField(
                    "Buzzer phone number (as shown in call log)", number, { number = it },
                    KeyboardType.Phone,
                )
                EditorField(
                    "Keys to press to open the door (e.g. 9). Use , for a 1s pause",
                    digits, { digits = it }, KeyboardType.Phone,
                )
                EditorField(
                    "Only between… start (HH:MM, blank = all day)", from, { from = it },
                )
                EditorField("…and end (HH:MM)", until, { until = it })
                EditorField("Answer after (ms)", answerDelay, { answerDelay = it }, KeyboardType.Number)
                EditorField(
                    "Wait after answering before pressing keys (ms)",
                    dtmfDelay, { dtmfDelay = it }, KeyboardType.Number,
                )
                EditorField(
                    "Hang up after keys (ms)", hangupDelay, { hangupDelay = it },
                    KeyboardType.Number,
                )
                Row(
                    Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enabled", Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (isExisting) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Delete buzzer", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = number.trim()
                val keys = digits.replace(Regex("[^0-9*#,]"), "")
                when {
                    Rule.digitsOnly(n).length < 3 ->
                        error = "Enter the buzzer's phone number"
                    keys.replace(",", "").isEmpty() ->
                        error = "Enter at least one key (0-9, * or #)"
                    else -> {
                        val start: Int
                        val end: Int
                        if (from.isBlank() && until.isBlank()) {
                            start = 0; end = 0
                        } else {
                            start = Rule.parseTime(from)
                            end = Rule.parseTime(until)
                            if (start < 0 || end < 0) {
                                error = "Times must look like 05:30 (or leave both blank)"
                                return@TextButton
                            }
                        }
                        rule.label = label.trim().ifEmpty { "Building buzzer" }
                        rule.number = n
                        rule.digits = keys
                        rule.windowStart = start
                        rule.windowEnd = end
                        rule.answerDelayMs = parseMs(answerDelay, rule.answerDelayMs)
                        rule.dtmfDelayMs = parseMs(dtmfDelay, rule.dtmfDelayMs)
                        rule.hangupDelayMs = parseMs(hangupDelay, rule.hangupDelayMs)
                        rule.enabled = enabled
                        Store.upsert(context, rule)
                        onSaved()
                    }
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${rule.label}?") },
            confirmButton = {
                TextButton(onClick = {
                    Store.delete(context, rule.id)
                    confirmDelete = false
                    onDeleted()
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    )
}
