package com.example.callblocker

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BlocklistManager {
    private const val PREFS_NAME = "CallBlockerPrefs"
    private const val KEY_RULES = "wildcard_rules"
    private const val KEY_WHITELIST_CONTACTS = "whitelist_contacts"
    private const val KEY_CALL_LOGS = "blocked_call_logs"

    fun getRules(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_RULES, emptySet()) ?: emptySet()
        return set.toList().sorted()
    }

    fun addRule(context: Context, rule: String) {
        val cleanRule = rule.replace(" ", "").trim()
        if (cleanRule.isEmpty()) return

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentRules = prefs.getStringSet(KEY_RULES, emptySet())?.toMutableSet() ?: mutableSetOf()
        currentRules.add(cleanRule)
        prefs.edit().putStringSet(KEY_RULES, currentRules).apply()
    }

    fun removeRule(context: Context, rule: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentRules = prefs.getStringSet(KEY_RULES, emptySet())?.toMutableSet() ?: mutableSetOf()
        currentRules.remove(rule)
        prefs.edit().putStringSet(KEY_RULES, currentRules).apply()
    }

    fun isContactsWhitelisted(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_WHITELIST_CONTACTS, true)
    }

    fun setContactsWhitelisted(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_WHITELIST_CONTACTS, enabled).apply()
    }

    fun logBlockedCall(context: Context, number: String, matchedRule: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
        val timestamp = sdf.format(Date())
        
        val entry = "$timestamp | $number (Regel: $matchedRule)"
        
        val existing = getBlockedLogs(context).toMutableList()
        existing.add(0, entry)
        
        val trimmed = existing.take(50)
        prefs.edit().putString(KEY_CALL_LOGS, trimmed.joinToString("\n")).apply()
    }

    fun getBlockedLogs(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CALL_LOGS, "") ?: ""
        return if (raw.isEmpty()) emptyList() else raw.split("\n")
    }

    fun clearLogs(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_CALL_LOGS).apply()
    }
}
