package com.example.callblocker

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import androidx.core.content.ContextCompat

class WildcardCallBlockerService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        val incomingNumber = callDetails.handle?.schemeSpecificPart ?: ""
        Log.d("CallBlocker", "Eingehender Anruf von: $incomingNumber")

        if (BlocklistManager.isContactsWhitelisted(this) && incomingNumber.isNotEmpty()) {
            if (isNumberInContacts(incomingNumber)) {
                Log.d("CallBlocker", "WHITELIST (Kontakt): $incomingNumber wird durchgelassen.")
                allowCall(callDetails)
                return
            }
        }

        val wildcardRules = BlocklistManager.getRules(this)
        val matchedRule = wildcardRules.firstOrNull { rule ->
            matchesWildcard(incomingNumber, rule)
        }

        if (matchedRule != null) {
            Log.d("CallBlocker", "BLOCKIERT: $incomingNumber (Regel: $matchedRule)")
            BlocklistManager.logBlockedCall(this, incomingNumber, matchedRule)

            val response = CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)
                .setSkipNotification(true)
                .build()
            respondToCall(callDetails, response)
        } else {
            allowCall(callDetails)
        }
    }

    private fun allowCall(callDetails: Call.Details) {
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .build()
        respondToCall(callDetails, response)
    }

    private fun isNumberInContacts(phoneNumber: String): Boolean {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        val projection = arrayOf(ContactsContract.PhoneLookup._ID)

        try {
            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    return true
                }
            }
        } catch (e: Exception) {
            Log.e("CallBlocker", "Fehler bei Kontaktsuche: ${e.message}")
        }
        return false
    }

    private fun matchesWildcard(number: String, pattern: String): Boolean {
        val cleanNumber = number.replace(" ", "").replace("-", "")
        val sb = StringBuilder("^")
        for (ch in pattern) {
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append(".")
                else -> sb.append(Regex.escape(ch.toString()))
            }
        }
        sb.append("$")
        return Regex(sb.toString()).matches(cleanNumber)
    }
}
