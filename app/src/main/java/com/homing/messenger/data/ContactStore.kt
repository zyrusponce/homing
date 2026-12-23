package com.homing.messenger.data

import android.content.Context
import org.json.JSONObject

/** A contact the user added by phone number. Stored only on this phone. */
data class LocalContact(val name: String, val phone: String)

/**
 * Local map of thread id (the peer's phone hash) to contact name and number.
 * The server never receives names or raw numbers, so replies and labels come
 * from this phone's storage.
 */
object ContactStore {
    private const val PREFS = "homing_contacts"
    private const val KEY_CONTACTS = "contacts"

    fun all(context: Context): Map<String, LocalContact> {
        val raw = prefs(context).getString(KEY_CONTACTS, null) ?: return emptyMap()
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
        return buildMap {
            for (threadId in json.keys()) {
                val item = json.optJSONObject(threadId) ?: continue
                val name = item.optString("name").takeIf { it.isNotBlank() } ?: continue
                put(threadId, LocalContact(name = name, phone = item.optString("phone")))
            }
        }
    }

    fun put(context: Context, threadId: String, contact: LocalContact) {
        val json = JSONObject()
        all(context).forEach { (id, item) ->
            json.put(id, JSONObject().put("name", item.name).put("phone", item.phone))
        }
        json.put(threadId, JSONObject().put("name", contact.name).put("phone", contact.phone))
        prefs(context).edit().putString(KEY_CONTACTS, json.toString()).apply()
    }

    /** Thread key for a PH mobile number: the SHA-256 hash of its E.164 form. */
    fun threadIdFor(rawPhone: String): String? = PhoneHash.of(rawPhone)

    /** True when the value is a lowercase SHA-256 hex string used as a thread key. */
    fun isPhoneHash(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
