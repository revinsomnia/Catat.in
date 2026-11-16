package com.rvazidnazm.notesai

import android.app.Application
import com.rvazidnazm.notesai.data.NoteRepository
import com.rvazidnazm.notesai.data.SecretStore
import com.rvazidnazm.notesai.data.SettingsStore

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
