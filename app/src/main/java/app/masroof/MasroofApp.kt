package app.masroof

import android.app.Application
import app.masroof.data.AppDatabase
import app.masroof.data.Repository
import app.masroof.data.Settings
import app.masroof.data.seedSeasons
import app.masroof.sms.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MasroofApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var repo: Repository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.build(this)
        repo = Repository(db.dao(), Settings(this))
        Notifier.ensureChannel(this)
        appScope.launch { repo.seedIfEmpty(); repo.seedSeasons() }
        repo.settings.prefs.value.let { Notifier.scheduleSummary(this, it.dailySummary, it.summaryHour) }
    }
}
