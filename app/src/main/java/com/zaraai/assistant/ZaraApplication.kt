package com.zaraai.assistant

import android.app.Application
import com.zaraai.assistant.data.local.SecurePrefsManager
import com.zaraai.assistant.data.local.ZaraDatabase
import com.zaraai.assistant.data.remote.ZaraServerClient

class ZaraApplication : Application() {

    lateinit var securePrefs: SecurePrefsManager
        private set

    lateinit var database: ZaraDatabase
        private set

    lateinit var zaraServerClient: ZaraServerClient
        private set

    override fun onCreate() {
        super.onCreate()
        securePrefs = SecurePrefsManager(this)
        database = ZaraDatabase.getInstance(this)
        zaraServerClient = ZaraServerClient()
    }
}
