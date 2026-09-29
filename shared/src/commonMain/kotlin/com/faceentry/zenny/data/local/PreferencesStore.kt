package com.faceentry.zenny.data.local

/** Small non-sensitive settings (theme, …). Secrets belong in `TokenStore`, not here. */
interface PreferencesStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

class InMemoryPreferencesStore : PreferencesStore {
    private val values = mutableMapOf<String, String>()

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String) {
        values[key] = value
    }
}
