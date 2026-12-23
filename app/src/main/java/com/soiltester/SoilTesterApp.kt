package com.soiltester

import android.app.Application
import android.content.res.Configuration
import com.soiltester.data.Inbox
import com.soiltester.data.UserPreferences
import com.soiltester.data.sync.Connectivity
import com.soiltester.data.sync.SyncManager
import com.soiltester.data.local.AppDatabase

class SoilTesterApp : Application() {
    val database: AppDatabase by lazy { AppDatabase.create(this) }
    val preferences: UserPreferences by lazy { UserPreferences(this) }
    val inbox: Inbox by lazy { Inbox(database.notificationDao()) }
    val connectivity: Connectivity by lazy { Connectivity(this) }
    val sync: SyncManager by lazy {
        SyncManager(this, database.soilReadingDao(), database.plotDao(), database.notificationDao(), preferences)
    }

    override fun onCreate() {
        super.onCreate()
        L10n.init(this)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        L10n.init(this) // phone language changed while the app was running
    }
}
