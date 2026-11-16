package com.rvazidnazm.catatin

import android.app.Application
import com.rvazidnazm.catatin.data.NoteRepository
import com.rvazidnazm.catatin.data.SecretStore
import com.rvazidnazm.catatin.data.SettingsStore

class NotaApp : Application() {

    val repo: NoteRepository by lazy { NoteRepository(this) }
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val secrets: SecretStore by lazy { SecretStore(this) }

    override fun onCreate() {
        super.onCreate()
        settings.applyTheme()
    }
}

val android.content.Context.nota: NotaApp
    get() = applicationContext as NotaApp
