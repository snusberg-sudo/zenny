package com.faceentry.zenny.data.local

import android.content.Context

class SharedPreferencesStore(context: Context) : PreferencesStore {
    private val prefs = context.applicationContext.getSharedPreferences("zenny_prefs", Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
