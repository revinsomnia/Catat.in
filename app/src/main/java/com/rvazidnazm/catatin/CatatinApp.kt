package com.rvazidnazm.catatin

import android.app.Application
import com.rvazidnazm.catatin.data.NoteRepository
import com.rvazidnazm.catatin.data.SecretStore
import com.rvazidnazm.catatin.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class CatatinApp : Application() {

    val repo: NoteRepository by lazy { NoteRepository(this) }
    val settings: SettingsStore by lazy { SettingsStore(this) }
    val secrets: SecretStore by lazy { SecretStore(this) }

    /** Simpan catatan tidak boleh ikut batal saat activity diputar/ditutup. Satu antrean agar urutan simpan terjaga. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    override fun onCreate() {
        super.onCreate()
        settings.applyTheme()
    }
}

val android.content.Context.catat: CatatinApp
    get() = applicationContext as CatatinApp
