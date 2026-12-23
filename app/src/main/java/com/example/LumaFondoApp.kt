package com.example

import android.app.Application
import com.example.data.WallpaperRepository
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsDataStore

class LumaFondoApp : Application() {
    lateinit var repository: WallpaperRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        val settingsStore = SettingsDataStore(this)
        repository = WallpaperRepository(
            context = this,
            folderDao = database.folderDao(),
            zoneDao = database.locationZoneDao(),
            ruleDao = database.wallpaperRuleDao(),
            historyDao = database.wallpaperHistoryDao(),
            settingsStore = settingsStore
        )
    }
}
