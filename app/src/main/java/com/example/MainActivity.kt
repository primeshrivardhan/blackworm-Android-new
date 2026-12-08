package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import com.example.ui.components.DurvaIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.CachedFarmerEntity
import com.example.data.local.CachedRecordEntity
import com.example.data.local.CachedScheduleEntity
import com.example.data.local.DurvaDatabase
import com.example.data.remote.ConnectivityObserver
import com.example.data.remote.signOutUser
import com.example.data.repository.CompanyRepository
import com.example.data.repository.EcosystemRepository
import com.example.model.ActiveCompanySession
import com.example.model.AppModulePermission
import com.example.model.CompanySessionStore
import com.example.model.VerticalType
import com.example.ui.screens.AdminControlScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BusinessesScreen
import com.example.ui.screens.CompanyAuthScreen
import com.example.ui.screens.ConsultingHubScreen
import com.example.ui.screens.ConsultingModule
import com.example.ui.screens.DashboardScreen
import com.example.ui.theme.DurvaKavachTheme
import com.example.util.PdfFootprintGenerator
import com.example.util.StorageOptimizer
import com.example.util.configureAppCheck
import com.example.viewmodel.EcosystemViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", "Dashboard", DurvaIcons.Dashboard, DurvaIcons.Dashboard),
    BUSINESSES("businesses", "Businesses", DurvaIcons.Business, DurvaIcons.Business),
    HUB("consulting_hub", "Hub", DurvaIcons.Forum, DurvaIcons.Forum),
    ADMIN("admin_control", "Admin", DurvaIcons.AdminPanelSettings, DurvaIcons.AdminPanelSettings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            DurvaEcosystemRoot()
        }
    }
}

@Composable
fun DurvaEcosystemRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        DurvaKavachTheme(vertical = VerticalType.CONSULTING) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        var companySession by remember(uid) {
            mutableStateOf(CompanySessionStore.loadSession(context, uid))
        }

        val activeSession = companySession
        if (activeSession == null) {
            DurvaKavachTheme(vertical = VerticalType.CONSULTING) {
                CompanyAuthScreen(
                    uid = uid,
                    userEmail = user.email,
                    onCompanyAuthenticated = { newSession ->
                        CompanySessionStore.saveSession(context, newSession)
                        companySession = newSession
                    },
                    onSignOutGoogle = {
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
        } else {
            val vmKey = "${uid}_${activeSession.companyId}_${activeSession.staffId}"
            key(vmKey) {
                AuthenticatedEcosystemShell(
                    vmKey = vmKey,
                    initialCompanySession = activeSession,
                    userEmail = user.email,
                    onPersistSession = { updated ->
                        CompanySessionStore.saveSession(context, updated)
                    },
                    onSwitchCompany = {
                        CompanySessionStore.clearSession(context, uid)
                        companySession = null
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedEcosystemShell(
    vmKey: String,
    initialCompanySession: ActiveCompanySession,
    userEmail: String?,
    onPersistSession: (ActiveCompanySession) -> Unit,
    onSwitchCompany: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUserId = initialCompanySession.uid

    val viewModel: EcosystemViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                val localDb = DurvaDatabase.getInstance(app)
                val repo = EcosystemRepository(firestore, localDb, Firebase.auth)
                val companyRepo = CompanyRepository(firestore, localDb, Firebase.auth)
                val connectivity = ConnectivityObserver(app)
                EcosystemViewModel(
                    repository = repo,
                    companyRepository = companyRepo,
                    connectivityObserver = connectivity,
                    initialCompanySession = initialCompanySession,
                    userEmail = userEmail,
                    onSessionUpdated = onPersistSession,
                    onSessionRevoked = onSwitchCompany
                )
            }
        }
    )

    val liveCompanySession by viewModel.companySession.collectAsStateWithLifecycle()
    val staffAccounts by viewModel.staffAccounts.collectAsStateWithLifecycle()
    val activeVertical by viewModel.activeVertical.collectAsStateWithLifecycle()
    val activeVerticalId by viewModel.activeVerticalId.collectAsStateWithLifecycle()
    val activeBusinessName by viewModel.activeBusinessName.collectAsStateWithLifecycle()
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val activeBranch by viewModel.activeBranch.collectAsStateWithLifecycle()
    val displayName by viewModel.displayName.collectAsStateWithLifecycle()
    val businesses by viewModel.businesses.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isReadOnlyFailover by viewModel.cloudFailoverReadOnly.collectAsStateWithLifecycle()
    val isSyncing by viewModel.syncInProgress.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val syncCheckpoint by viewModel.syncCheckpoint.collectAsStateWithLifecycle()
    val manualOverrideEnabled by viewModel.manualUiOverrideEnabled.collectAsStateWithLifecycle()
    val overridesMap by viewModel.uiOverridesMap.collectAsStateWithLifecycle()
    val activeRecords by viewModel.activeRecords.collectAsStateWithLifecycle()
    val farmers by viewModel.farmers.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val selectedScheduleFarmerId by viewModel.selectedScheduleFarmerId.collectAsStateWithLifecycle()
    val deletedRecords by viewModel.deletedRecords.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val visibleTabs = remember(liveCompanySession) {
        AppTab.entries.filter { tab ->
            when (tab) {
                AppTab.DASHBOARD -> true
                AppTab.BUSINESSES -> liveCompanySession.canAccess(AppModulePermission.BUSINESSES.key)
                AppTab.HUB -> liveCompanySession.canAccess(AppModulePermission.HUB.key)
                AppTab.ADMIN -> true
            }
        }
    }

    val allowedConsultingModules = remember(liveCompanySession) {
        ConsultingModule.entries.filter { mod ->
            liveCompanySession.canAccess(mod.name)
        }.toSet()
    }

    LaunchedEffect(vmKey) {
        StorageOptimizer.runStartupMaintenance(
            context = context,
            db = DurvaDatabase.getInstance(context)
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    var pendingPdfRecord by remember { mutableStateOf<CachedRecordEntity?>(null) }
    var pendingFarmersPdf by remember { mutableStateOf<List<CachedFarmerEntity>?>(null) }
    var pendingSchedulePdf by remember { mutableStateOf<Pair<CachedFarmerEntity, List<CachedScheduleEntity>>?>(null) }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val record = pendingPdfRecord
        val farmersBatch = pendingFarmersPdf
        val schedBatch = pendingSchedulePdf
        pendingPdfRecord = null
        pendingFarmersPdf = null
        pendingSchedulePdf = null
        if (uri != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        when {
                            record != null -> PdfFootprintGenerator.writePdfToStream(
                                outputStream = out,
                                record = record,
                                operatorName = displayName,
                                userId = currentUserId
                            )
                            farmersBatch != null -> PdfFootprintGenerator.writeFarmersPdfToStream(
                                outputStream = out,
                                farmers = farmersBatch,
                                operatorName = displayName,
                                userId = currentUserId
                            )
                            schedBatch != null -> PdfFootprintGenerator.writeSchedulesPdfToStream(
                                outputStream = out,
                                farmer = schedBatch.first,
                                schedules = schedBatch.second,
                                operatorName = displayName,
                                userId = currentUserId
                            )
                        }
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Stamped PDF saved.")
                }.onFailure {
                    snackbarHostState.showSnackbar("PDF save failed.")
                }
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val snapshot = viewModel.buildBackupSnapshot()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(snapshot.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Encrypted-checksum JSON backup saved.")
                }.onFailure { err ->
                    snackbarHostState.showSnackbar("Backup export failed: ${err.localizedMessage}")
                }
            }
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: AppTab.DASHBOARD.route

    @OptIn(ExperimentalLayoutApi::class)
    val imeVisible = WindowInsets.isImeVisible

    DurvaKavachTheme(vertical = activeVertical) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useNavRail && !imeVisible) {
                        NavigationBar {
                            visibleTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(AppTab.DASHBOARD.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .statusBarsPadding()
                        .imePadding()
                ) {
                    if (useNavRail) {
                        NavigationRail {
                            visibleTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(AppTab.DASHBOARD.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = AppTab.DASHBOARD.route
                        ) {
                            composable(AppTab.BUSINESSES.route) {
                                BusinessesScreen(
                                    businesses = businesses,
                                    activeVerticalId = activeVerticalId,
                                    onSelectBusiness = { biz ->
                                        viewModel.selectBusiness(biz)
                                        navController.navigate(AppTab.DASHBOARD.route) {
                                            popUpTo(AppTab.DASHBOARD.route) { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    },
                                    onAddBusiness = viewModel::addNewBusiness
                                )
                            }

                            composable(AppTab.DASHBOARD.route) {
                                DashboardScreen(
                                    activeVertical = activeVertical,
                                    activeVerticalId = activeVerticalId,
                                    activeBusinessName = activeBusinessName,
                                    activeRole = activeRole,
                                    activeBranch = activeBranch,
                                    businesses = businesses,
                                    manualOverrideEnabled = manualOverrideEnabled,
                                    overridesMap = overridesMap,
                                    records = activeRecords,
                                    farmers = farmers,
                                    schedules = schedules,
                                    selectedScheduleFarmerId = selectedScheduleFarmerId,
                                    onSelectBusiness = viewModel::selectBusiness,
                                    onSaveOverride = viewModel::saveUiLabelOverride,
                                    onResetOverride = viewModel::resetUiLabelOverride,
                                    onSaveRecord = viewModel::saveRecord,
                                    onSoftDeleteRecord = viewModel::softDeleteRecord,
                                    onExportPdf = { rec ->
                                        pendingPdfRecord = rec
                                        createPdfLauncher.launch("DurvaKavach_${rec.recordType.replace(" ", "_")}_${rec.id}.pdf")
                                    },
                                    onSharePdf = { rec ->
                                        scope.launch {
                                            runCatching {
                                                val result = PdfFootprintGenerator.generateOperationPdfToCache(
                                                    context = context,
                                                    record = rec,
                                                    operatorName = displayName,
                                                    userId = currentUserId
                                                )
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    result.file
                                                )
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(
                                                        Intent.EXTRA_SUBJECT,
                                                        "PS Durva Kavach ${rec.recordType} (${result.footprintTimestamp})"
                                                    )
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Stamped PDF"))
                                            }.onFailure {
                                                snackbarHostState.showSnackbar("Share failed.")
                                            }
                                        }
                                    },
                                    onSelectScheduleFarmer = viewModel::selectScheduleFarmer,
                                    onSaveFarmer = viewModel::saveFarmer,
                                    onDeleteFarmer = viewModel::deleteFarmer,
                                    onExportFarmersPdf = { list ->
                                        pendingFarmersPdf = list
                                        createPdfLauncher.launch("DurvaKavach_Farmers_${System.currentTimeMillis()}.pdf")
                                    },
                                    onSaveSchedule = viewModel::saveSchedule,
                                    onToggleScheduleDone = viewModel::toggleScheduleDone,
                                    onDeleteSchedule = viewModel::deleteSchedule,
                                    onExportSchedulePdf = { farmer, list ->
                                        pendingSchedulePdf = farmer to list
                                        createPdfLauncher.launch("DurvaKavach_Schedule_${farmer.fullName.replace(" ", "_")}.pdf")
                                    },
                                    onShareSchedulePdf = { farmer, list ->
                                        scope.launch {
                                            runCatching {
                                                val result = PdfFootprintGenerator.generateSchedulesPdfToCache(
                                                    context = context,
                                                    farmer = farmer,
                                                    schedules = list,
                                                    operatorName = displayName,
                                                    userId = currentUserId
                                                )
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    result.file
                                                )
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(
                                                        Intent.EXTRA_SUBJECT,
                                                        "PS Durva Kavach Schedule - ${farmer.fullName}"
                                                    )
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Schedule PDF"))
                                            }.onFailure {
                                                snackbarHostState.showSnackbar("Schedule share failed.")
                                            }
                                        }
                                    },
                                    allowedConsultingModules = allowedConsultingModules
                                )
                            }

                            composable(AppTab.HUB.route) {
                                ConsultingHubScreen(
                                    activeVertical = activeVertical,
                                    activeVerticalId = activeVerticalId,
                                    activeBusinessName = activeBusinessName,
                                    activeBranch = activeBranch,
                                    messages = chatMessages,
                                    onSendMessage = viewModel::sendChatMessage
                                )
                            }

                            composable(AppTab.ADMIN.route) {
                                AdminControlScreen(
                                    companySession = liveCompanySession,
                                    staffAccounts = staffAccounts,
                                    displayName = displayName,
                                    userEmail = userEmail,
                                    activeVertical = activeVertical,
                                    activeVerticalId = activeVerticalId,
                                    activeBusinessName = activeBusinessName,
                                    activeRole = activeRole,
                                    activeBranch = activeBranch,
                                    businesses = businesses,
                                    isOnline = isOnline,
                                    isReadOnlyFailover = isReadOnlyFailover,
                                    pendingSyncCount = pendingCount,
                                    syncCheckpoint = syncCheckpoint,
                                    manualOverrideEnabled = manualOverrideEnabled,
                                    overrides = overridesMap.values.filter { it.verticalId == activeVerticalId },
                                    deletedRecords = deletedRecords.filter { it.verticalId == activeVerticalId },
                                    totalRecordsCount = activeRecords.size,
                                    onSelectBusiness = viewModel::selectBusiness,
                                    onToggleManualOverride = viewModel::toggleManualUiOverride,
                                    onResetOverride = viewModel::resetUiLabelOverride,
                                    onForceDeltaSync = viewModel::triggerDeltaSync,
                                    onRestoreRecord = viewModel::restoreDeletedRecord,
                                    onExportBackupJson = {
                                        createBackupLauncher.launch("DurvaKavach_Backup_${System.currentTimeMillis()}.json")
                                    },
                                    onCreateStaffAccount = viewModel::createStaffAccount,
                                    onUpdateStaffAccount = viewModel::updateStaffAccount,
                                    onSwitchCompany = onSwitchCompany,
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
