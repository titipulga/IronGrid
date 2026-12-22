package com.irongrid.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.irongrid.app.data.db.IronGridDatabase
import com.irongrid.app.data.repository.BackupRepository
import com.irongrid.app.data.repository.BodyweightRepository
import com.irongrid.app.data.repository.ExerciseRepository
import com.irongrid.app.data.repository.PhotoStore
import com.irongrid.app.data.repository.SettingsRepository
import com.irongrid.app.data.repository.TemplateRepository
import com.irongrid.app.data.repository.WorkoutRepository
import com.irongrid.app.timer.RestTimer
import com.irongrid.app.timer.RestTimerNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val Context.settingsStore by preferencesDataStore("settings")

/** Manual dependency injection: everything here lives as long as the process. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database = IronGridDatabase.create(context)
    val photos = PhotoStore(context)
    val exercises = ExerciseRepository(database.exerciseDao(), photos)
    val templates = TemplateRepository(database)
    val workouts = WorkoutRepository(database)
    val bodyweights = BodyweightRepository(database.bodyweightDao())
    val settings = SettingsRepository(context.settingsStore)
    val backup = BackupRepository(database, settings, exercises, photos)
    val restTimer = RestTimer(context, scope)
}

class IronGridApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RestTimerNotifications.createChannels(this)
        container.scope.launch { container.exercises.seedCatalog() }
    }
}

/** Creates a ViewModel with access to the [AppContainer]. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null, crossinline create: (AppContainer) -> VM): VM {
    val container = (LocalContext.current.applicationContext as IronGridApp).container
    return viewModel(key = key) { create(container) }
}
