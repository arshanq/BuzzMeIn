package com.arshaq.buzzmein.data

import android.content.Context
import android.provider.CallLog
import android.telephony.TelephonyManager
import com.arshaq.buzzmein.Rule
import com.arshaq.buzzmein.ui.formatCallTime
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.geocoding.PhoneNumberOfflineGeocoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Offline caller ID: where a number is from (bundled libphonenumber geocoder
 * data; nothing leaves the phone) and how often it has called before (from
 * the call log). Display-only; the auto-answer engine never uses this.
 */
object CallerInfo {

    data class Info(
        /** e.g. "Vancouver, BC", or "France" for a foreign number. Null if unknown. */
        val location: String?,
        /** e.g. "Called 3 times · last Yesterday", or "First call from this number". */
        val history: String?,
    )

    suspend fun lookup(context: Context, number: String): Info = withContext(Dispatchers.IO) {
        Info(location(context, number), history(context, number))
    }

    /** The phone's country, so local numbers parse without a +country code. */
    private fun homeRegion(context: Context): String {
        val tm = context.getSystemService(TelephonyManager::class.java)
        val iso = tm?.networkCountryIso?.takeIf { it.isNotBlank() }
            ?: tm?.simCountryIso?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().country
        return iso.uppercase(Locale.ROOT)
    }

    fun location(context: Context, number: String): String? = runCatching {
        val region = homeRegion(context)
        val util = PhoneNumberUtil.getInstance()
        val parsed = util.parse(number, region)
        if (!util.isValidNumber(parsed)) return null
        // Passing the home region drops the country name for domestic numbers.
        PhoneNumberOfflineGeocoder.getInstance()
            .getDescriptionForNumber(parsed, Locale.getDefault(), region)
            .takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun history(context: Context, number: String): String? {
        if (Rule.digitsOnly(number).length < 3) return null
        var count = 0
        var last = 0L
        runCatching {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.DATE),
                null, null,
                "${CallLog.Calls.DATE} DESC",
            )?.use { c ->
                val numI = c.getColumnIndexOrThrow(CallLog.Calls.NUMBER)
                val dateI = c.getColumnIndexOrThrow(CallLog.Calls.DATE)
                var scanned = 0
                while (c.moveToNext() && scanned++ < 2000) {
                    if (Rule.samePhoneNumber(c.getString(numI) ?: continue, number)) {
                        if (count == 0) last = c.getLong(dateI)
                        count++
                    }
                }
            }
        }.onFailure { return null } // no call-log access: say nothing
        return when (count) {
            0 -> "First call from this number"
            1 -> "Called once · ${formatCallTime(last)}"
            else -> "Called $count times · last ${formatCallTime(last)}"
        }
    }
}
