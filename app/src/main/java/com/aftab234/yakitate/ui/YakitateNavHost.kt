package com.aftab234.yakitate.ui

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aftab234.yakitate.BuildConfig
import com.aftab234.yakitate.R
import com.aftab234.yakitate.ui.components.AnimeStickerIcon
import com.aftab234.yakitate.ui.components.ImportAiMealBlockDialog
import com.aftab234.yakitate.ui.components.LocalWellness
import com.aftab234.yakitate.ui.components.LocalWellnessActions
import com.aftab234.yakitate.ui.components.MascotCelebrationDialog
import com.aftab234.yakitate.ui.components.MascotVoiceOnboardingDialog
import com.aftab234.yakitate.ui.components.WellnessActions
import com.aftab234.yakitate.ui.diary.DiaryScreen
import com.aftab234.yakitate.ui.i18n.EnglishStrings
import com.aftab234.yakitate.ui.i18n.ItalianStrings
import com.aftab234.yakitate.ui.i18n.LocalAppLocale
import com.aftab234.yakitate.ui.i18n.LocalAppStrings
import com.aftab234.yakitate.ui.i18n.YakitateStrings
import com.aftab234.yakitate.ui.i18n.isItalianResolved
import com.aftab234.yakitate.ui.pantry.PantryRecipesScreen
import com.aftab234.yakitate.ui.scanner.ScannerScreen
import com.aftab234.yakitate.ui.settings.PluginsUi
import com.aftab234.yakitate.ui.settings.SettingsScreen
import com.aftab234.yakitate.ui.theme.AppThemeStyle
import com.aftab234.yakitate.ui.theme.LocalAppThemeStyle
import com.aftab234.yakitate.ui.widget.YakitateWidgetProvider
import java.util.Locale

enum class TopRoute(
    val route: String,
    @DrawableRes val iconRes: Int,
    @DrawableRes val newYearIconRes: Int
) {
    DIARY("diary", R.drawable.icon_nav_diary, R.drawable.icon_nav_diary_new_year),
    SCAN("scan", R.drawable.icon_nav_scan, R.drawable.icon_nav_scan_new_year),
    PANTRY("pantry", R.drawable.icon_nav_pantry, R.drawable.icon_nav_pantry_new_year),
    SETTINGS("settings", R.drawable.icon_nav_settings, R.drawable.icon_nav_settings_new_year);

    @DrawableRes
    fun iconFor(themeStyle: AppThemeStyle): Int =
        if (themeStyle == AppThemeStyle.NEW_YEAR) newYearIconRes else iconRes

    fun localizedLabel(s: YakitateStrings): String = when (this) {
        DIARY -> s.navDiary
        SCAN -> s.navScan
        PANTRY -> s.navPantry
        SETTINGS -> s.navSettings
    }
}

@Composable
fun YakitateNavHost(
    viewModel: YakitateViewModel,
    launchAction: String? = null,
    onConsumeLaunchAction: () -> Unit = {},
    sharedAiText: String? = null,
    onConsumeSharedAiText: () -> Unit = {}
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val statusBanner by viewModel.statusBanner.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val timeFormat by viewModel.timeFormat.collectAsState()
    val systemIs24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val mascotVoiceEnabled by viewModel.mascotVoiceEnabled.collectAsState()
    val showMascotVoicePrompt by viewModel.showMascotVoicePrompt.collectAsState()
    val pendingCelebration by viewModel.pendingCelebration.collectAsState()
    val globalSelectedOutfit by viewModel.selectedOutfit.collectAsState()
    val mascotName by viewModel.mascotName.collectAsState()
    var pendingMensaFromWidget by remember { mutableStateOf(false) }
    var pendingSharedMealBlock by remember { mutableStateOf<String?>(null) }
    val isItalian = appLanguage.isItalianResolved()
    val strings = if (isItalian) ItalianStrings else EnglishStrings
    val locale = if (isItalian) Locale.ITALIAN else Locale.ENGLISH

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

    LaunchedEffect(sharedAiText) {
        val text = sharedAiText?.trim()
        if (!text.isNullOrEmpty()) {
            pendingSharedMealBlock = text
            navigateTop(TopRoute.DIARY)
            onConsumeSharedAiText()
        }
    }

    LaunchedEffect(launchAction) {
        when (launchAction) {
            YakitateWidgetProvider.LAUNCH_SCAN -> {
                viewModel.setScanMode(ScanMode.BARCODE)
                navigateTop(TopRoute.SCAN)
                onConsumeLaunchAction()
            }
            YakitateWidgetProvider.LAUNCH_MENSA -> {
                navigateTop(TopRoute.DIARY)
                pendingMensaFromWidget = true
                onConsumeLaunchAction()
            }
        }
    }

    val diaryDate by viewModel.selectedDate.collectAsState()
    val wellness by viewModel.wellness.collectAsState()
    val themeStyle = LocalAppThemeStyle.current
    val wellnessActions = remember(viewModel) {
        WellnessActions(update = viewModel::updateWellness, setFoodTags = viewModel::setFoodTags)
    }
    CompositionLocalProvider(
        LocalWellness provides wellness,
        LocalWellnessActions provides wellnessActions,
        LocalAppStrings provides strings,
        LocalAppLocale provides locale,
        com.aftab234.yakitate.ui.components.LocalLogDate provides diaryDate,
        com.aftab234.yakitate.ui.i18n.LocalUse24HourClock provides timeFormat.use24Hour(systemIs24Hour)
    ) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                androidx.compose.foundation.layout.Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        TopRoute.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val tabLabel = tab.localizedLabel(strings)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(tab) },
                                icon = {
                                    AnimeStickerIcon(
                                        resId = tab.iconFor(themeStyle),
                                        contentDescription = tabLabel,
                                        size = 30.dp,
                                        selected = selected
                                    )
                                },
                                label = {
                                    Text(
                                        tabLabel,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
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
                    val waterMl by viewModel.selectedDateWaterMl.collectAsState()
                    val activeFast by viewModel.activeFast.collectAsState()
                    val streakStats by viewModel.streakStats.collectAsState()
                    val selectedOutfit by viewModel.selectedOutfit.collectAsState()
                    val calendarMonth by viewModel.calendarMonth.collectAsState()
                    val monthSummaries by viewModel.monthSummaries.collectAsState()
                    val last30DaysSummaries by viewModel.last30DaysSummaries.collectAsState()
                    val last30DaysLogs by viewModel.last30DaysLogs.collectAsState()
                    val mealPresets by viewModel.mealPresets.collectAsState()
                    val weightEntries by viewModel.weightEntries.collectAsState()
                    val mensaFoods by viewModel.mensaFoods.collectAsState()
                    val previousFoods by viewModel.previousFoods.collectAsState()
                    val referenceFoods by viewModel.referenceFoods.collectAsState()
                    val recipes by viewModel.recipes.collectAsState()
                    val describeMealBusy by viewModel.describeMealBusy.collectAsState()
                    val describeMealResult by viewModel.describeMealResult.collectAsState()
                    val describeMealError by viewModel.describeMealError.collectAsState()
                    val providers by viewModel.visionProviders.collectAsState()
                    val plannerIncludeIndian by viewModel.plannerIncludeIndian.collectAsState()
                    val plannerExcludedIngredients by viewModel.plannerExcludedIngredients.collectAsState()
                    val aiSkills by viewModel.aiSkills.collectAsState()
                    val activeSkillIds by viewModel.activeSkillIds.collectAsState()
                    val externalAiUrl by viewModel.externalAiUrl.collectAsState()
                    val todayWorkouts by viewModel.selectedDateWorkouts.collectAsState()
                    val recentWorkouts by viewModel.recentWorkouts.collectAsState()
                    val hcDailyActivity by viewModel.hcDailyActivity.collectAsState()
                    val hcConnected by viewModel.hcConnected.collectAsState()
                    val hcSyncBusy by viewModel.hcSyncBusy.collectAsState()
                    val eatBackExerciseKcal by viewModel.eatBackExerciseKcal.collectAsState()

                    DiaryScreen(
                        selectedDate = selectedDate,
                        logs = logs,
                        goal = goal,
                        defaultMealSlot = mealSlot,
                        waterMl = waterMl,
                        activeFast = activeFast,
                        streakStats = streakStats,
                        selectedOutfit = selectedOutfit,
                        mascotVoiceEnabled = mascotVoiceEnabled,
                        mascotName = mascotName,
                        onToggleMascotVoice = viewModel::setMascotVoiceEnabled,
                        plannerIncludeIndian = plannerIncludeIndian,
                        onTogglePlannerIncludeIndian = viewModel::setPlannerIncludeIndian,
                        plannerExcludedIngredients = plannerExcludedIngredients,
                        onUpdatePlannerExcludedIngredients = viewModel::setPlannerExcludedIngredients,
                        aiSkills = aiSkills,
                        activeSkillIds = activeSkillIds,
                        externalAiUrl = externalAiUrl,
                        onSaveExternalAiUrl = viewModel::saveExternalAiUrl,
                        onSetSkillActive = viewModel::setSkillActive,
                        onRunSkillAssistant = viewModel::runSkillAssistant,
                        onSuggestNextMealWithAi = viewModel::runNextMealSuggestionWithAi,
                        onLogStructuredMealDishes = viewModel::logStructuredMealDishes,
                        onLogCoffeeDrink = viewModel::logCoffeeDrink,
                        onDescribeMensaTrayWithAi = viewModel::guessMensaTrayFromDescriptionWithAi,
                        todayWorkouts = todayWorkouts,
                        recentWorkouts = recentWorkouts,
                        hcDailyActivity = hcDailyActivity,
                        hcConnected = hcConnected,
                        hcSyncBusy = hcSyncBusy,
                        eatBackExerciseKcal = eatBackExerciseKcal,
                        onSyncHealthConnect = { viewModel.syncHealthConnect(showBanner = true) },
                        onLogManualWorkout = viewModel::logManualWorkout,
                        onDeleteWorkout = viewModel::deleteWorkout,
                        onOpenHealthConnectSettings = { navigateTop(TopRoute.SETTINGS) },
                        calendarMonth = calendarMonth,
                        monthSummaries = monthSummaries,
                        last30DaysSummaries = last30DaysSummaries,
                        last30DaysLogs = last30DaysLogs,
                        mealPresets = mealPresets,
                        weightEntries = weightEntries,
                        mensaFoods = mensaFoods,
                        previousFoods = previousFoods,
                        referenceFoods = referenceFoods,
                        recipes = recipes,
                        openMensaRequest = pendingMensaFromWidget,
                        onConsumeOpenMensaRequest = { pendingMensaFromWidget = false },
                        describeMealBusy = describeMealBusy,
                        describeMealResult = describeMealResult,
                        describeMealError = describeMealError,
                        hasReadyVisionProvider = providers.any { it.isReady() },
                        onShiftDate = viewModel::shiftDate,
                        onPickDate = viewModel::setDate,
                        onShiftCalendarMonth = viewModel::shiftCalendarMonth,
                        onSetCalendarMonth = viewModel::setCalendarMonth,
                        onOpenScanner = { mode ->
                            viewModel.setScanMode(mode)
                            navigateTop(TopRoute.SCAN)
                        },
                        onOpenPantrySearch = { navigateTop(TopRoute.PANTRY) },
                        onOpenAiSettings = { navigateTop(TopRoute.SETTINGS) },
                        onQuickAdd = viewModel::quickAddDirect,
                        onLogPreviousFood = viewModel::logPreviousFood,
                        onLogMensaTray = viewModel::logMensaTray,
                        onParseNaturalMeal = viewModel::parseNaturalMeal,
                        onLogParsedMealClauses = viewModel::logParsedMealClauses,
                        onAnalyzeMealDescription = viewModel::analyzeMealDescription,
                        onDismissDescribeMealDialogs = viewModel::dismissDescribeMealDialogs,
                        onLogDescribedMealItems = viewModel::logDescribedMealItems,
                        onAskAiExtrapolate = viewModel::extrapolateMissingWithAi,
                        onGuessMensaTray = viewModel::guessMensaTrayWithAi,
                        onAddWater = viewModel::addWater,
                        onStartFast = viewModel::startFast,
                        onEndFast = viewModel::endActiveFast,
                        onSaveWeight = viewModel::saveWeight,
                        onDeleteWeight = viewModel::deleteWeight,
                        onSelectOutfit = viewModel::selectOutfit,
                        onExportCsvToUri = { uri -> viewModel.exportCsvToUri(context, uri) },
                        onExportPdfReportUri = { uri, days -> viewModel.exportPdfReportToUri(context, uri, days, isItalian) },
                        onSaveLogsAsPreset = viewModel::saveLogsAsPreset,
                        onSaveFoodsAsPreset = viewModel::saveFoodsAsPreset,
                        onLogMealPreset = viewModel::logMealPreset,
                        onDeleteMealPreset = viewModel::deleteMealPreset,
                        onLogPlannedMeal = { planned -> viewModel.logPlannedMeal(planned) },
                        onUpdateLog = viewModel::updateLog,
                        countLogsNamed = viewModel::countLogsNamed,
                        onUpdateLogAndRenameOthers = viewModel::updateLogAndRenameOthers,
                        onDeleteLog = viewModel::deleteLog,
                        onDeleteLogGroup = viewModel::deleteLogGroup,
                        onMoveLogsToMealSlot = viewModel::moveLogsToMealSlot,
                        onCopyLogsTo = viewModel::copyLogsTo,
                        onHalfwayAnalyze = viewModel::analyzeHalfwayCheck,
                        onApplyHalfwayCheck = viewModel::applyHalfwayCheck,
                        onReverifyLabel = { log, food ->
                            viewModel.startLabelReverifyForLog(log, food)
                            navigateTop(TopRoute.SCAN)
                        }
                    )
                }

                composable(TopRoute.SCAN.route) {
                    val scanMode by viewModel.scanMode.collectAsState()
                    val pendingBarcode by viewModel.pendingBarcodeForOcr.collectAsState()
                    val pendingFoodForOcr by viewModel.pendingFoodForOcr.collectAsState()
                    val barcodeBusy by viewModel.barcodeBusy.collectAsState()
                    val scannedFood by viewModel.scannedFoodForLog.collectAsState()
                    val missingBarcode by viewModel.missingBarcodePrompt.collectAsState()
                    val labelVerification by viewModel.labelVerification.collectAsState()
                    val labelAiBusy by viewModel.labelAiBusy.collectAsState()
                    val labelAiError by viewModel.labelAiError.collectAsState()
                    val autoAiLabelReading by viewModel.autoAiLabelReading.collectAsState()
                    val plateBusy by viewModel.plateBusy.collectAsState()
                    val plateResult by viewModel.plateResult.collectAsState()
                    val plateError by viewModel.plateError.collectAsState()
                    val lastPlateJpeg by viewModel.lastPlateJpeg.collectAsState()
                    val mealSlot by viewModel.selectedMealSlot.collectAsState()
                    val providers by viewModel.visionProviders.collectAsState()
                    val previousFoods by viewModel.previousFoods.collectAsState()
                    val referenceFoods by viewModel.referenceFoods.collectAsState()
                    val recipes by viewModel.recipes.collectAsState()

                    ScannerScreen(
                        scanMode = scanMode,
                        pendingBarcodeForOcr = pendingBarcode,
                        pendingFoodForOcr = pendingFoodForOcr,
                        barcodeBusy = barcodeBusy,
                        scannedFoodForLog = scannedFood,
                        missingBarcodePrompt = missingBarcode,
                        labelVerification = labelVerification,
                        plateBusy = plateBusy,
                        plateResult = plateResult,
                        plateError = plateError,
                        lastPlateJpeg = lastPlateJpeg,
                        previousFoods = previousFoods,
                        referenceFoods = referenceFoods,
                        recipes = recipes,
                        hasReadyVisionProvider = providers.any { it.isReady() },
                        defaultMealSlot = mealSlot,
                        onSelectScanMode = viewModel::setScanMode,
                        onBarcodeDetected = viewModel::onBarcodeDetected,
                        onDismissBarcodeDialogs = viewModel::dismissBarcodeDialogs,
                        onLogScannedFood = viewModel::logFood,
                        onStartLabelVerifyForExisting = viewModel::startLabelVerifyForExisting,
                        onSwitchToOcrForMissingBarcode = viewModel::switchToOcrForMissingBarcode,
                        onOpenBlankLabelVerify = viewModel::openBlankLabelVerify,
                        onClearPendingOcr = viewModel::clearPendingOcrTarget,
                        onProcessOcrBoxes = { boxes, photo -> viewModel.processOcrBoxes(boxes, photoJpeg = photo) },
                        labelAiBusy = labelAiBusy,
                        labelAiError = labelAiError,
                        autoAiLabelReading = autoAiLabelReading,
                        onReadLabelWithAi = viewModel::readLabelWithAi,
                        onAutoAiLabelReadingChange = viewModel::setAutoAiLabelReading,
                        onDismissLabelVerification = viewModel::dismissLabelVerification,
                        onSaveVerifiedLabel = viewModel::saveVerifiedLabelAndOptionallyLog,
                        onSaveFood = viewModel::saveFood,
                        onAnalyzePlateBytes = viewModel::analyzePlatePhoto,
                        onDismissPlateDialogs = viewModel::dismissPlateDialogs,
                        onLogPlateItems = viewModel::logPlateItems,
                        onAskAiExtrapolate = viewModel::extrapolateMissingWithAi,
                        onAskAiInferDish = viewModel::inferDishFromIngredientsWithAi,
                        onLogDishGuess = viewModel::logDishGuess,
                        onOpenVisionSettings = { navigateTop(TopRoute.SETTINGS) }
                    )
                }

                composable(TopRoute.PANTRY.route) {
                    val query by viewModel.searchQuery.collectAsState()
                    val verifiedOnly by viewModel.verifiedOnly.collectAsState()
                    val foods by viewModel.searchResults.collectAsState()
                    val recipes by viewModel.recipes.collectAsState()
                    val mealSlot by viewModel.selectedMealSlot.collectAsState()
                    val mensaFoods by viewModel.mensaFoods.collectAsState()
                    val providers by viewModel.visionProviders.collectAsState()
                    val onlineSearchResults by viewModel.onlineSearchResults.collectAsState()
                    val onlineSearchBusy by viewModel.onlineSearchBusy.collectAsState()
                    val onlineSearchError by viewModel.onlineSearchError.collectAsState()

                    PantryRecipesScreen(
                        searchQuery = query,
                        verifiedOnly = verifiedOnly,
                        foods = foods,
                        recipes = recipes,
                        mensaFoods = mensaFoods,
                        defaultMealSlot = mealSlot,
                        hasReadyVisionProvider = providers.any { it.isReady() },
                        onlineSearchResults = onlineSearchResults,
                        onlineSearchBusy = onlineSearchBusy,
                        onlineSearchError = onlineSearchError,
                        onSearchOnlineFoods = viewModel::searchOnlineFoods,
                        onClearOnlineSearch = viewModel::clearOnlineSearch,
                        onCacheOnlineFood = viewModel::cacheOnlineFood,
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onVerifiedOnlyChange = viewModel::setVerifiedOnly,
                        onLogFood = viewModel::logFood,
                        onLogMensaTray = viewModel::logMensaTray,
                        onGuessMensaTray = viewModel::guessMensaTrayWithAi,
                        onDescribeMensaTrayWithAi = viewModel::guessMensaTrayFromDescriptionWithAi,
                        onAskAiExtrapolate = viewModel::extrapolateMissingWithAi,
                        onSaveFood = viewModel::saveFood,
                        onDeleteFood = viewModel::deleteFood,
                        onVerifyFoodViaOcr = { food ->
                            viewModel.startLabelVerifyForExisting(food)
                            navigateTop(TopRoute.SCAN)
                        },
                        onSaveRecipe = viewModel::saveRecipe,
                        onDeleteRecipe = viewModel::deleteRecipe,
                        onLogRecipe = viewModel::logRecipeServings,
                        onImportRecipeUrl = viewModel::importRecipeUrl,
                        onParsePastedRecipe = viewModel::parsePastedRecipe,
                        onRenameFood = viewModel::renameFood,
                        onRenameRecipe = viewModel::renameRecipe,
                        countFoodDiaryEntries = viewModel::countDiaryEntriesOfFood,
                        countRecipeDiaryEntries = viewModel::countDiaryEntriesOfRecipe
                    )
                }

                composable(TopRoute.SETTINGS.route) {
                    val goal by viewModel.dailyGoal.collectAsState()
                    val weightEntries by viewModel.weightEntries.collectAsState()
                    val selectedOutfit by viewModel.selectedOutfit.collectAsState()
                    val reminderSettings by viewModel.reminderSettings.collectAsState()
                    val providers by viewModel.visionProviders.collectAsState()
                    val verifiedCount by viewModel.verifiedCount.collectAsState()
                    val sourceCounts by viewModel.sourceCounts.collectAsState()
                    val bitePalImportBusy by viewModel.bitePalImportBusy.collectAsState()
                    val exportBusy by viewModel.exportBusy.collectAsState()
                    val restoreBusy by viewModel.restoreBusy.collectAsState()
                    val updateCheckBusy by viewModel.updateCheckBusy.collectAsState()
                    val usageCountEnabled by viewModel.usageCountEnabled.collectAsState()
                    val updateStatusText by viewModel.updateStatusText.collectAsState()
                    val aiSkills by viewModel.aiSkills.collectAsState()
                    val activeSkillIds by viewModel.activeSkillIds.collectAsState()
                    val pluginCatalog by viewModel.pluginCatalog.collectAsState()
                    val pluginListBusy by viewModel.pluginListBusy.collectAsState()
                    val pendingPluginImport by viewModel.pendingPluginImport.collectAsState()
                    val externalAiUrl by viewModel.externalAiUrl.collectAsState()
                    val hcAvailability by viewModel.hcAvailability.collectAsState()
                    val hcConnected by viewModel.hcConnected.collectAsState()
                    val hcSyncBusy by viewModel.hcSyncBusy.collectAsState()
                    val hcWriteEnabled by viewModel.hcWriteEnabled.collectAsState()
                    val eatBackExerciseKcal by viewModel.eatBackExerciseKcal.collectAsState()
                    val usdaApiKey by viewModel.usdaApiKey.collectAsState()

                    SettingsScreen(
                        dailyGoal = goal,
                        latestWeightKg = weightEntries.firstOrNull()?.weightKg,
                        selectedOutfit = selectedOutfit,
                        reminderSettings = reminderSettings,
                        mascotVoiceEnabled = mascotVoiceEnabled,
                        mascotName = mascotName,
                        providers = providers,
                        verifiedCount = verifiedCount,
                        sourceCounts = sourceCounts,
                        bitePalImportBusy = bitePalImportBusy,
                        exportBusy = exportBusy,
                        restoreBusy = restoreBusy,
                        updateCheckBusy = updateCheckBusy,
                        usageCountEnabled = usageCountEnabled,
                        onUsageCountChange = viewModel::setUsageCountEnabled,
                        updateStatusText = updateStatusText,
                        availableUpdate = availableUpdate,
                        appLanguage = appLanguage,
                        timeFormat = timeFormat,
                        hcAvailability = hcAvailability,
                        hcConnected = hcConnected,
                        hcSyncBusy = hcSyncBusy,
                        hcWriteEnabled = hcWriteEnabled,
                        eatBackExerciseKcal = eatBackExerciseKcal,
                        hcPermissions = viewModel.healthConnectPermissions(),
                        onBuildHcManageIntent = viewModel::buildHealthConnectManageIntent,
                        onRefreshHealthConnect = { sync -> viewModel.refreshHealthConnectStatus(sync) },
                        onSyncHealthConnect = { viewModel.syncHealthConnect(showBanner = true) },
                        onToggleHcWriteEnabled = viewModel::setHcWriteEnabled,
                        onToggleEatBackExerciseKcal = viewModel::setEatBackExerciseKcal,
                        plugins = PluginsUi(
                            installed = aiSkills,
                            activeIds = activeSkillIds,
                            catalog = pluginCatalog,
                            checkingForNew = pluginListBusy,
                            pendingImport = pendingPluginImport,
                            onImportMarkdown = viewModel::importAiSkillMarkdown,
                            onConfirmImport = viewModel::confirmPluginImport,
                            onCancelImport = viewModel::cancelPluginImport,
                            onInstall = viewModel::installPlugin,
                            onSetActive = viewModel::setSkillActive,
                            onDelete = viewModel::deleteAiSkill,
                            onCheckForNew = viewModel::checkForNewPlugins
                        ),
                        externalAiUrl = externalAiUrl,
                        onSaveExternalAiUrl = viewModel::saveExternalAiUrl,
                        usdaApiKey = usdaApiKey,
                        onSaveUsdaApiKey = viewModel::saveUsdaApiKey,
                        onSelectLanguage = viewModel::setAppLanguage,
                        onSelectTimeFormat = viewModel::setTimeFormat,
                        onUpdateReminderSettings = viewModel::updateReminderSettings,
                        onToggleMascotVoice = viewModel::setMascotVoiceEnabled,
                        onSaveMascotName = viewModel::setMascotName,
                        onSaveDailyGoal = viewModel::saveDailyGoal,
                        onUpdateProviders = viewModel::updateVisionProviders,
                        onImportBundleUri = viewModel::importOfflineBundle,
                        onImportBitePalCsvUris = viewModel::importBitePalCsvs,
                        onExportCsvUri = { uri -> viewModel.exportCsvToUri(context, uri) },
                        onExportJsonBackupUri = { uri, includePlugins -> viewModel.exportJsonBackupToUri(context, uri, includePlugins) },
                        onRestoreJsonBackupUri = { uri -> viewModel.restoreJsonBackupFromUri(context, uri) },
                        onCheckForUpdates = { viewModel.checkForUpdates(manual = true) },
                        onDownloadUpdate = { info ->
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl))
                                )
                            }
                        }
                    )
                }
            }
        }

        val pendingUpdate = availableUpdate
        if (showUpdateDialog && pendingUpdate != null) {
            AlertDialog(
                onDismissRequest = viewModel::dismissUpdateDialog,
                title = { Text("${strings.updateAvailableTitle}: v${pendingUpdate.version}", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "v${BuildConfig.VERSION_NAME} → v${pendingUpdate.version}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (pendingUpdate.notes.isNotBlank()) {
                            Text(
                                pendingUpdate.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.dismissUpdateDialog()
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(pendingUpdate.apkUrl))
                                )
                            }
                        }
                    ) {
                        Text(strings.downloadApkBtn)
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = viewModel::skipAvailableUpdate) {
                            Text("${strings.skipVersionBtn} v${pendingUpdate.version}")
                        }
                        TextButton(onClick = viewModel::dismissUpdateDialog) {
                            Text(strings.notNowBtn)
                        }
                    }
                }
            )
        }

        if (showMascotVoicePrompt) {
            MascotVoiceOnboardingDialog(
                selectedOutfit = globalSelectedOutfit,
                onEnableVoice = { viewModel.completeMascotVoiceOnboarding(true) },
                onKeepSilent = { viewModel.completeMascotVoiceOnboarding(false) }
            )
        } else {
            pendingCelebration?.let { event ->
                MascotCelebrationDialog(
                    event = event,
                    selectedOutfit = globalSelectedOutfit,
                    mascotName = mascotName,
                    voiceEnabled = mascotVoiceEnabled,
                    onToggleVoice = viewModel::setMascotVoiceEnabled,
                    onDismiss = viewModel::dismissCelebration
                )
            }
        }

        val sharedBlock = pendingSharedMealBlock
        if (sharedBlock != null) {
            val currentSlot by viewModel.selectedMealSlot.collectAsState()
            ImportAiMealBlockDialog(
                initialText = sharedBlock,
                defaultMealSlot = currentSlot,
                onDismiss = { pendingSharedMealBlock = null },
                onConfirmLog = { dishes, slot, asMensa, at, groupTitle ->
                    viewModel.logStructuredMealDishes(dishes, slot, asMensa, at = at, groupTitle = groupTitle)
                    pendingSharedMealBlock = null
                }
            )
        }
    }
}
