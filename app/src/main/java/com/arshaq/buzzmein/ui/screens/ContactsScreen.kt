package com.arshaq.buzzmein.ui.screens

import android.app.Activity
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.arshaq.buzzmein.CallActions
import com.arshaq.buzzmein.data.ContactEntry
import com.arshaq.buzzmein.data.ContactsRepository
import com.arshaq.buzzmein.ui.Avatar

/** Contacts from ContactsContract (new in the modern UI). Tap to call. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(refreshKey: Int = 0) {
    val context = LocalContext.current
    val activity = context as? Activity
    var contacts by remember { mutableStateOf<List<ContactEntry>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(refreshKey) {
        contacts = ContactsRepository.all(context)
    }

    val filtered = contacts.filter {
        query.isBlank() ||
            it.name.contains(query, ignoreCase = true) ||
            it.number.contains(query)
    }
    val favorites = filtered.filter { it.starred }
    val grouped = filtered.groupBy { it.name.firstOrNull()?.uppercase() ?: "#" }

    Column(Modifier.fillMaxSize()) {
        Text(
            "Contacts",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 20.dp, top = 20.dp, bottom = 12.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search contacts") },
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
                "No contacts found. Grant contacts permission and they'll appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (favorites.isNotEmpty()) {
                item { SectionHeader("Favorites") }
                items(favorites, key = { "fav-${it.id}-${it.number}" }) { contact ->
                    ContactRow(contact) {
                        activity?.let { CallActions.placeCall(it, contact.number) }
                    }
                }
            }
            grouped.forEach { (letter, group) ->
                item(key = "header-$letter") { SectionHeader(letter) }
                items(group, key = { "${it.id}-${it.number}" }) { contact ->
                    ContactRow(contact) {
                        activity?.let { CallActions.placeCall(it, contact.number) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ContactRow(contact: ContactEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(contact.name)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                contact.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                contact.number,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (contact.starred) {
            Icon(
                Icons.Filled.Star,
                contentDescription = "Favorite",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
