package com.aftab234.yakitate.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aftab234.yakitate.ui.diary.DiaryScreen
import com.aftab234.yakitate.ui.pantry.PantryRecipesScreen
import com.aftab234.yakitate.ui.scanner.ScannerScreen
import com.aftab234.yakitate.ui.settings.SettingsScreen

enum class TopRoute(val route: String, val label: String, val icon: ImageVector) {
    DIARY("diary", "Diary", Icons.Default.Book),
    SCAN("scan", "Scan", Icons.Default.QrCodeScanner),
    PANTRY("pantry", "Pantry", Icons.Default.Kitchen),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun YakitateNavHost(viewModel: YakitateViewModel) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val statusBanner by viewModel.statusBanner.collectAsState()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusBanner()
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    fun navigateTop(route: TopRoute) {
        navController.navigate(route.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                TopRoute.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentRoute == tab.route,
                        onClick = { navigateTop(tab) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopRoute.DIARY.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TopRoute.DIARY.route) {
                val selectedDate by viewModel.selectedDate.collectAsState()
                val logs by viewModel.dailyLogs.collectAsState()
                val goal by viewModel.dailyGoal.collectAsState()
                val mealSlot by viewModel.selectedMealSlot.collectAsState()

                DiaryScreen(
                    selectedDate = selectedDate,
                    logs = logs,
                    goal = goal,
                    defaultMealSlot = mealSlot,
                    onShiftDate = viewModel::shiftDate,
                    onPickDate = viewModel::setDate,
                    onOpenScanner = { mode ->
                        viewModel.setScanMode(mode)
                        navigateTop(TopRoute.SCAN)
                    },
                    onQuickAdd = viewModel::quickAddDirect,
                    onUpdateLog = viewModel::updateLog,
                    onDeleteLog = viewModel::deleteLog
                )
            }

            composable(TopRoute.SCAN.route) {
                val scanMode by viewModel.scanMode.collectAsState()
                val pendingBarcode by viewModel.pendingBarcodeForOcr.collectAsState()
                val barcodeBusy by viewModel.barcodeBusy.collectAsState()
                val scannedFood by viewModel.scannedFoodForLog.collectAsState()
                val missingBarcode by viewModel.missingBarcodePrompt.collectAsState()
                val labelVerification by viewModel.labelVerification.collectAsState()
                val plateBusy by viewModel.plateBusy.collectAsState()
                val plateResult by viewModel.plateResult.collectAsState()
                val plateError by viewModel.plateError.collectAsState()
                val mealSlot by viewModel.selectedMealSlot.collectAsState()
                val providers by viewModel.visionProviders.collectAsState()

                ScannerScreen(
                    scanMode = scanMode,
                    pendingBarcodeForOcr = pendingBarcode,
                    barcodeBusy = barcodeBusy,
                    scannedFoodForLog = scannedFood,
                    missingBarcodePrompt = missingBarcode,
                    labelVerification = labelVerification,
                    plateBusy = plateBusy,
                    plateResult = plateResult,
                    plateError = plateError,
                    hasReadyVisionProvider = providers.any { it.isReady() },
                    defaultMealSlot = mealSlot,
                    onSelectScanMode = viewModel::setScanMode,
                    onBarcodeDetected = viewModel::onBarcodeDetected,
                    onDismissBarcodeDialogs = viewModel::dismissBarcodeDialogs,
                    onLogScannedFood = viewModel::logFood,
                    onStartLabelVerifyForExisting = viewModel::startLabelVerifyForExisting,
                    onSwitchToOcrForMissingBarcode = viewModel::switchToOcrForMissingBarcode,
                    onOpenBlankLabelVerify = viewModel::openBlankLabelVerify,
                    onProcessOcrBoxes = { boxes -> viewModel.processOcrBoxes(boxes) },
                    onDismissLabelVerification = viewModel::dismissLabelVerification,
                    onSaveVerifiedLabel = viewModel::saveVerifiedLabelAndOptionallyLog,
                    onAnalyzePlateBytes = viewModel::analyzePlatePhoto,
                    onDismissPlateDialogs = viewModel::dismissPlateDialogs,
                    onLogPlateItems = viewModel::logPlateItems,
                    onOpenVisionSettings = { navigateTop(TopRoute.SETTINGS) }
                )
            }

            composable(TopRoute.PANTRY.route) {
                val query by viewModel.searchQuery.collectAsState()
                val verifiedOnly by viewModel.verifiedOnly.collectAsState()
                val foods by viewModel.searchResults.collectAsState()
                val recipes by viewModel.recipes.collectAsState()
                val mealSlot by viewModel.selectedMealSlot.collectAsState()

                PantryRecipesScreen(
                    searchQuery = query,
                    verifiedOnly = verifiedOnly,
                    foods = foods,
                    recipes = recipes,
                    defaultMealSlot = mealSlot,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onVerifiedOnlyChange = viewModel::setVerifiedOnly,
                    onLogFood = viewModel::logFood,
                    onSaveFood = viewModel::saveFood,
                    onDeleteFood = viewModel::deleteFood,
                    onVerifyFoodViaOcr = { food ->
                        viewModel.startLabelVerifyForExisting(food)
                        navigateTop(TopRoute.SCAN)
                    },
                    onSaveRecipe = viewModel::saveRecipe,
                    onDeleteRecipe = viewModel::deleteRecipe,
                    onLogRecipe = viewModel::logRecipeServings
                )
            }

            composable(TopRoute.SETTINGS.route) {
                val goal by viewModel.dailyGoal.collectAsState()
                val providers by viewModel.visionProviders.collectAsState()
                val verifiedCount by viewModel.verifiedCount.collectAsState()
                val sourceCounts by viewModel.sourceCounts.collectAsState()
                val bitePalImportBusy by viewModel.bitePalImportBusy.collectAsState()

                SettingsScreen(
                    dailyGoal = goal,
                    providers = providers,
                    verifiedCount = verifiedCount,
                    sourceCounts = sourceCounts,
                    bitePalImportBusy = bitePalImportBusy,
                    onSaveDailyGoal = viewModel::saveDailyGoal,
                    onUpdateProviders = viewModel::updateVisionProviders,
                    onImportBundleUri = viewModel::importOfflineBundle,
                    onImportBitePalCsvUri = viewModel::importBitePalCsv
                )
            }
        }
    }
}
