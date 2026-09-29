package com.faceentry.zenny.data.local

import platform.Foundation.NSUserDefaults

class UserDefaultsStore : PreferencesStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun getString(key: String): String? = defaults.stringForKey(key)

    override fun putString(key: String, value: String) {
        defaults.setObject(value, forKey = key)
    }
}
