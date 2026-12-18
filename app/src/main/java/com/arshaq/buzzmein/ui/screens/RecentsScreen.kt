package com.arshaq.buzzmein.ui.screens

import android.app.Activity
import android.provider.CallLog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arshaq.buzzmein.CallActions
import com.arshaq.buzzmein.Rule
import com.arshaq.buzzmein.Store
import com.arshaq.buzzmein.data.CallLogEntry
import com.arshaq.buzzmein.data.CallLogRepository
import com.arshaq.buzzmein.ui.Avatar
import com.arshaq.buzzmein.ui.BuzzerBadge
import com.arshaq.buzzmein.ui.formatCallTime

/**
 * Recent calls from the system call log. Buzzer numbers are badged; an
 * answered incoming buzzer call reads "Buzzed in". Tap calls back (or picks
 * the entry, in pick mode); long-press offers call-back / use-as-buzzer,
 * matching the old RecentsActivity behavior.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    pickMode: Boolean = false,
    refreshKey: Int = 0,
    onPick: (number: String, name: String?) -> Unit = { _, _ -> },
    onUseAsBuzzer: (number: String, name: String?) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var entries by remember { mutableStateOf<List<CallLogEntry>>(emptyList()) }
    var rules by remember { mutableStateOf<List<Rule>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf<CallLogEntry?>(null) }

    LaunchedEffect(refreshKey) {
        entries = CallLogRepository.recent(context)
        rules = Store.rules(context)
    }

    val filtered = entries.filter {
        query.isBlank() ||
            (it.cachedName?.contains(query, ignoreCase = true) == true) ||
            it.number.contains(query)
    }

    Column(Modifier.fillMaxSize()) {
        Text(
            if (pickMode) "Pick the buzzer call" else "Recents",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 12.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search calls") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )
        Spacer(Modifier.size(8.dp))
        if (filtered.isEmpty()) {
            Text(
                "No calls yet. When Buzz Me In is your default phone app, " +
                    "your history shows up here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(filtered, key = { it.id }) { entry ->
                val rule = rules.firstOrNull { Rule.samePhoneNumber(it.number, entry.number) }
                RecentsRow(
                    entry = entry,
                    buzzerLabel = when {
                        rule == null -> null
                        entry.type == CallLog.Calls.INCOMING_TYPE && entry.durationSec > 0 ->
                            "Buzzed in"
                        else -> "Buzzer"
                    },
                    onClick = {
                        if (pickMode) onPick(entry.number, entry.cachedName)
                        else activity?.let { CallActions.placeCall(it, entry.number) }
                    },
                    onLongClick = { if (!pickMode) menuFor = entry },
                )
            }
        }
    }

    menuFor?.let { entry ->
        AlertDialog(
            onDismissRequest = { menuFor = null },
            title = { Text(entry.cachedName?.takeIf { it.isNotBlank() } ?: entry.number) },
            text = { Text(entry.number) },
            confirmButton = {
                TextButton(onClick = {
                    menuFor = null
                    activity?.let { CallActions.placeCall(it, entry.number) }
                }) { Text("Call back") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        menuFor = null
                        onUseAsBuzzer(entry.number, entry.cachedName)
                    }) { Text("Use as buzzer") }
                    TextButton(onClick = { menuFor = null }) { Text("Cancel") }
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentsRow(
    entry: CallLogEntry,
    buzzerLabel: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val missed = entry.type == CallLog.Calls.MISSED_TYPE ||
        entry.type == CallLog.Calls.REJECTED_TYPE
    val name = entry.cachedName?.takeIf { it.isNotBlank() } ?: entry.number
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(name)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (missed) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
                )
                if (buzzerLabel != null) {
                    Spacer(Modifier.width(8.dp))
                    BuzzerBadge(buzzerLabel)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val (icon, tint) = when (entry.type) {
                    CallLog.Calls.OUTGOING_TYPE ->
                        Icons.AutoMirrored.Filled.CallMade to
                            MaterialTheme.colorScheme.onSurfaceVariant
                    CallLog.Calls.MISSED_TYPE, CallLog.Calls.REJECTED_TYPE ->
                        Icons.AutoMirrored.Filled.CallMissed to
                            MaterialTheme.colorScheme.error
                    else ->
                        Icons.AutoMirrored.Filled.CallReceived to
                            Color(0xFF7FB069)
                }
                Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = tint)
                Spacer(Modifier.width(5.dp))
                Text(
                    buildString {
                        append(formatCallTime(entry.dateMillis))
                        if (entry.durationSec > 0) {
                            append(" · ${entry.durationSec / 60}:${"%02d".format(entry.durationSec % 60)}")
                        }
                        if (!entry.cachedName.isNullOrBlank()) append(" · ${entry.number}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
