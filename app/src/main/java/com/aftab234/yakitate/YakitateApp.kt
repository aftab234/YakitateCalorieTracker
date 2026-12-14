package com.aftab234.yakitate

import android.app.Application
import com.aftab234.yakitate.data.db.CuratedFoodSeeder
import com.aftab234.yakitate.data.db.OfflineBundleImporter
import com.aftab234.yakitate.data.db.YakitateDatabase
import com.aftab234.yakitate.data.health.HealthConnectManager
import com.aftab234.yakitate.data.importer.BitePalImporter
import com.aftab234.yakitate.data.remote.AppUpdateChecker
import com.aftab234.yakitate.data.remote.OpenFoodFactsClient
import com.aftab234.yakitate.data.repository.FoodRepository
import com.aftab234.yakitate.data.security.SecureKeyStore
import com.aftab234.yakitate.data.vision.MultiProviderPlateVisionClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    private val database = YakitateDatabase.getInstance(app)
    private val dao = database.dao()
    val healthConnect = HealthConnectManager(app)

    val repository = FoodRepository(
        dao = dao,
        seeder = CuratedFoodSeeder(app, dao),
        bundleImporter = OfflineBundleImporter(app, dao),
        bitePalImporter = BitePalImporter(app, dao),
        offClient = OpenFoodFactsClient(),
        keyStore = SecureKeyStore(app),
        plateVision = MultiProviderPlateVisionClient(),
        healthConnect = healthConnect,
        appContext = app
    )

    val updateChecker = AppUpdateChecker(context = app)
}

class YakitateApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.repository.initializeDatabase()
        }
    }
}
