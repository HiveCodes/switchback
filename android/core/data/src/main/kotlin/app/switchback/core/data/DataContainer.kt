package app.switchback.core.data

import android.content.Context

/** Holds one instance of each repository for the whole app. Created once in the Application. */
class DataContainer(context: Context) {
    private val appContext = context.applicationContext

    val trails: TrailRepository = BundledTrailRepository(appContext)
    val saved: SavedTrailsRepository = DataStoreSavedTrailsRepository(appContext)
    val hikes: HikeRepository = FileHikeRepository(appContext)
    val preferences: PreferencesRepository = DataStorePreferencesRepository(appContext)
}
