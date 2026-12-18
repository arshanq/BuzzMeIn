package com.arshaq.buzzmein

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.widget.Toast

/** Small UI-side helpers shared by the Compose screens. Engine behavior lives
 *  in CallService / AutoAnswerer and is untouched by the UI modernization. */
object CallActions {

    fun isDefaultDialer(context: Context): Boolean {
        val rm = context.getSystemService(RoleManager::class.java) ?: return false
        return rm.isRoleHeld(RoleManager.ROLE_DIALER)
    }

    /** Places an outgoing call through Telecom, exactly as the old dialer did. */
    fun placeCall(activity: Activity, number: String) {
        if (activity.checkSelfPermission(Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(activity, "Grant the Phone permission first", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            activity.getSystemService(TelecomManager::class.java)
                ?.placeCall(Uri.fromParts("tel", number, null), Bundle())
        } catch (e: SecurityException) {
            Toast.makeText(activity, "Could not place call: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /** The rule (if any) whose number matches [number], regardless of window/armed. */
    fun ruleForNumber(context: Context, number: String): Rule? =
        Store.rules(context).firstOrNull { Rule.samePhoneNumber(it.number, number) }
}
