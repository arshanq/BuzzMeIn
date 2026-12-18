package com.arshaq.buzzmein.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Doorbell
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tonal avatar palette — muted, warm-leaning, no generic blue. */
private val AvatarColors = listOf(
    Color(0xFF6B4E16), Color(0xFF3E5C48), Color(0xFF5C3A4D),
    Color(0xFF44586B), Color(0xFF6B3A2E), Color(0xFF4A4E6B),
    Color(0xFF2E5C5C), Color(0xFF5C522E),
)

@Composable
fun Avatar(name: String, size: Dp = 48.dp) {
    val initials = name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }
    val color = AvatarColors[(name.hashCode() and Int.MAX_VALUE) % AvatarColors.size]
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = Color(0xFFF2EDE3),
            fontSize = (size.value * 0.36f).sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Amber pill marking a call/number as a configured buzzer. */
@Composable
fun BuzzerBadge(text: String = "Buzzer") {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(
            Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Doorbell,
                contentDescription = null,
                modifier = Modifier.size(13.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

fun formatCallTime(millis: Long): String {
    val now = java.time.LocalDateTime.now()
    val then = java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
    val timeFmt = java.time.format.DateTimeFormatter.ofPattern("h:mm a")
    return when {
        then.toLocalDate() == now.toLocalDate() -> then.format(timeFmt)
        then.toLocalDate() == now.toLocalDate().minusDays(1) -> "Yesterday"
        then.year == now.year -> then.format(
            java.time.format.DateTimeFormatter.ofPattern("MMM d")
        )
        else -> then.format(java.time.format.DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }
}
