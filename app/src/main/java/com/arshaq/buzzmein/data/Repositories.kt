package com.arshaq.buzzmein.data

import android.content.Context
import android.provider.CallLog
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CallLogEntry(
    val id: Long,
    val number: String,
    val cachedName: String?,
    val type: Int, // CallLog.Calls.INCOMING_TYPE etc.
    val dateMillis: Long,
    val durationSec: Long,
)

data class ContactEntry(
    val id: Long,
    val name: String,
    val number: String,
    val starred: Boolean,
)

/**
 * Thin readers over the system providers. As the default dialer we get
 * CallLog access; contacts still needs READ_CONTACTS granted.
 */
object CallLogRepository {

    suspend fun recent(context: Context, limit: Int = 200): List<CallLogEntry> =
        withContext(Dispatchers.IO) {
            val out = mutableListOf<CallLogEntry>()
            val projection = arrayOf(
                CallLog.Calls._ID,
                CallLog.Calls.NUMBER,
                CallLog.Calls.CACHED_NAME,
                CallLog.Calls.TYPE,
                CallLog.Calls.DATE,
                CallLog.Calls.DURATION,
            )
            runCatching {
                context.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    projection,
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC",
                )?.use { c ->
                    val idI = c.getColumnIndexOrThrow(CallLog.Calls._ID)
                    val numI = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                    val nameI = c.getColumnIndexOrThrow(CallLog.Calls.CACHED_NAME)
                    val typeI = c.getColumnIndexOrThrow(CallLog.Calls.TYPE)
                    val dateI = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
                    val durI = c.getColumnIndexOrThrow(CallLog.Calls.DURATION)
                    while (c.moveToNext() && out.size < limit) {
                        val number = c.getString(numI) ?: ""
                        if (number.isEmpty()) continue
                        out += CallLogEntry(
                            id = c.getLong(idI),
                            number = number,
                            cachedName = c.getString(nameI),
                            type = c.getInt(typeI),
                            dateMillis = c.getLong(dateI),
                            durationSec = c.getLong(durI),
                        )
                    }
                }
            }
            out
        }
}

object ContactsRepository {

    suspend fun all(context: Context): List<ContactEntry> = withContext(Dispatchers.IO) {
        val out = mutableListOf<ContactEntry>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.STARRED,
        )
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
            )?.use { c ->
                val idI = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val nameI = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numI = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val starI = c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)
                val seen = mutableSetOf<String>()
                while (c.moveToNext()) {
                    val name = c.getString(nameI) ?: continue
                    val number = c.getString(numI) ?: continue
                    // One row per (contact, number); providers can duplicate.
                    if (!seen.add("${c.getLong(idI)}|$number")) continue
                    out += ContactEntry(
                        id = c.getLong(idI),
                        name = name,
                        number = number,
                        starred = c.getInt(starI) == 1,
                    )
                }
            }
        }
        out
    }
}
