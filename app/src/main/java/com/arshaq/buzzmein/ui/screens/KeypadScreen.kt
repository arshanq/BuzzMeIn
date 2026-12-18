package com.arshaq.buzzmein.ui.screens

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arshaq.buzzmein.CallActions
import com.arshaq.buzzmein.data.ContactEntry
import com.arshaq.buzzmein.data.ContactsRepository
import com.arshaq.buzzmein.ui.Avatar
import com.arshaq.buzzmein.ui.theme.AnswerGreen

private val Keys = listOf(
    listOf("1" to "", "2" to "ABC", "3" to "DEF"),
    listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
    listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
    listOf("*" to "", "0" to "+", "#" to ""),
)

/** Letter -> keypad digit, for T9-style name search. */
private val T9: Map<Char, Char> = buildMap {
    Keys.flatten().forEach { (digit, letters) ->
        letters.lowercase().forEach { put(it, digit[0]) }
    }
}

private fun digitsOf(s: String) = s.filter { it.isDigit() }

private fun t9(word: String) = buildString {
    word.lowercase().forEach { ch ->
        val d = T9[ch]
        if (d != null) append(d) else if (ch.isDigit()) append(ch)
    }
}

/**
 * Contacts matching what's typed: by number (digits contained anywhere, so
 * "5551234" finds "+1 555-123-4567") or by name on the keypad letters
 * (7-6-6 finds "Ron"; any word in the name may match). Best matches first.
 */
internal fun matchContacts(all: List<ContactEntry>, typed: String, limit: Int = 30): List<ContactEntry> {
    val q = digitsOf(typed)
    if (q.isEmpty()) return emptyList()
    return all.mapNotNull { c ->
        val num = digitsOf(c.number)
        val words = c.name.split(' ', '-', '.', ',').filter { it.isNotBlank() }
        val score = when {
            num == q || (num.length > q.length && num.endsWith(q) && q.length >= 7) -> 0
            num.startsWith(q) -> 1
            words.firstOrNull()?.let { t9(it).startsWith(q) } == true -> 2
            words.any { t9(it).startsWith(q) } -> 3
            num.contains(q) -> 4
            t9(c.name.filter { !it.isWhitespace() }).contains(q) && q.length >= 3 -> 5
            else -> return@mapNotNull null
        }
        Triple(c, score, c.starred)
    }
        .sortedWith(compareBy<Triple<ContactEntry, Int, Boolean>> { it.second }
            .thenBy { !it.third }
            .thenBy { it.first.name.lowercase() })
        .map { it.first }
        // Same contact can have several numbers that all match; keep each number once.
        .distinctBy { digitsOf(it.number) }
        .take(limit)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(initialNumber: String = "") {
    val context = LocalContext.current
    val activity = context as? Activity
    var number by remember(initialNumber) { mutableStateOf(initialNumber) }
    // Empty if READ_CONTACTS isn't granted; the keypad still works without it.
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    LaunchedEffect(Unit) { contacts = ContactsRepository.all(context) }
    val matches = remember(number, contacts) { matchContacts(contacts, number) }
    val exactName = remember(number, contacts) {
        val q = digitsOf(number)
        if (q.length < 3) null
        else contacts.firstOrNull { digitsOf(it.number) == q || (q.length >= 7 && digitsOf(it.number).endsWith(q)) }?.name
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.size(20.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = number.ifBlank { " " },
                fontSize = 38.sp,
                fontWeight = FontWeight.Light,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        Text(
            exactName ?: " ",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
        // Live contact matches; fills the space above the keypad and scrolls.
        LazyColumn(
            Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            items(matches, key = { "${it.id}|${it.number}" }) { c ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { number = c.number }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(c.name, size = 36.dp)
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            c.name,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            c.number,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.size(8.dp))
        Keys.forEach { row ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                row.forEach { (digit, letters) ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            // Compact pill keys leave room for the contact matches above.
                            .height(58.dp)
                            .combinedClickable(
                                onClick = { number += digit },
                                // Long-press 0 for '+', like stock dialers.
                                onLongClick = { if (digit == "0") number += "+" },
                            ),
                    ) {
                        Column(
                            Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(digit, fontSize = 26.sp, fontWeight = FontWeight.Light)
                            if (letters.isNotEmpty()) {
                                Text(
                                    letters,
                                    fontSize = 9.sp,
                                    letterSpacing = 2.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.size(12.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.weight(1f))
            FloatingActionButton(
                onClick = {
                    if (number.isNotBlank()) {
                        activity?.let { CallActions.placeCall(it, number) }
                    }
                },
                containerColor = AnswerGreen,
                contentColor = Color.White,
                modifier = Modifier.size(64.dp),
            ) {
                Icon(Icons.Filled.Call, contentDescription = "Call", modifier = Modifier.size(32.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (number.isNotEmpty()) {
                    IconButton(
                        onClick = { number = number.dropLast(1) },
                        modifier = Modifier.combinedClickable(
                            onClick = { number = number.dropLast(1) },
                            onLongClick = { number = "" },
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Backspace,
                            contentDescription = "Delete",
                        )
                    }
                }
            }
        }
        Spacer(Modifier.size(16.dp))
    }
}
