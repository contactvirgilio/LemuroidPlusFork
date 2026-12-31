package com.swordfish.lemuroid.lib.preferences
object SharedPreferencesHelper { fun getLegacySharedPreferences(c: android.content.Context) = c.getSharedPreferences("legacy", 0) }
