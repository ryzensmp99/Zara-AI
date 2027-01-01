package com.zaraai.assistant

import android.app.Application
import com.zaraai.assistant.data.local.SecurePrefsManager
import com.zaraai.assistant.data.local.ZaraDatabase
import com.zaraai.assistant.data.remote.GeminiApiClient

class ZaraApplication : Application() {

    lateinit var securePrefs: SecurePrefsManager
        private set

    lateinit var database: ZaraDatabase
        private set

    lateinit var geminiApiClient: GeminiApiClient
        private set

    override fun onCreate() {
        super.onCreate()
        securePrefs = SecurePrefsManager(this)
        database = ZaraDatabase.getInstance(this)
        geminiApiClient = GeminiApiClient()
    }
}
