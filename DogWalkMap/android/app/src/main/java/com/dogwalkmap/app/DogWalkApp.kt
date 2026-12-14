package com.dogwalkmap.app

import android.app.Application
import com.dogwalkmap.app.claude.ClaudeClient
import com.dogwalkmap.app.claude.SettingsStore
import com.dogwalkmap.app.data.AppDatabase
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.flow.MutableStateFlow

/** Simple manual dependency container, created once per process. */
class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.build(app)
    val settings = SettingsStore(app)
    val claude = ClaudeClient()
    /** Last map camera position, so "Ask Claude" knows which area the user is looking at. */
    val mapCenter = MutableStateFlow<LatLng?>(null)
    /** Set by the Walks/Notes/Contacts lists to ask the map to fly somewhere. */
    val focusRequest = MutableStateFlow<LatLng?>(null)
    val selectedWalkId = MutableStateFlow<Long?>(null)
}

class DogWalkApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
