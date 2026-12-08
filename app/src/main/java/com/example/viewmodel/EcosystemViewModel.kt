package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CachedBusinessEntity
import com.example.data.local.CachedChatMessageEntity
import com.example.data.local.CachedFarmerEntity
import com.example.data.local.CachedRecordEntity
import com.example.data.local.CachedScheduleEntity
import com.example.data.local.CachedUiOverrideEntity
import com.example.data.local.SyncCheckpointEntity
import com.example.data.remote.ConnectivityObserver
import com.example.data.repository.CompanyRepository
import com.example.data.repository.EcosystemRepository
import com.example.model.ActiveCompanySession
import com.example.model.AppModulePermission
import com.example.model.CompanyStaffAccount
import com.example.model.ConsultingJsonCodec
import com.example.model.DurvaHubPresets
import com.example.model.FarmerCropItem
import com.example.model.RecordStatus
import com.example.model.ScheduleProductItem
import com.example.model.UserRole
import com.example.model.VerticalType
import com.example.util.SelfHealingEngine
import com.example.util.SelfHealingEngine.autoRecoverStream
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class EcosystemViewModel(
    private val repository: EcosystemRepository,
    private val companyRepository: CompanyRepository,
    connectivityObserver: ConnectivityObserver,
    initialCompanySession: ActiveCompanySession,
    val userEmail: String?,
    private val onSessionUpdated: (ActiveCompanySession) -> Unit = {},
    private val onSessionRevoked: () -> Unit = {}
) : ViewModel() {

    val currentUserId: String = initialCompanySession.uid
    val currentCompanyId: String = initialCompanySession.companyId

    private val _companySession = MutableStateFlow(initialCompanySession)
    val companySession: StateFlow<ActiveCompanySession> = _companySession.asStateFlow()

    private val _activeVertical = MutableStateFlow(VerticalType.CONSULTING)
    val activeVertical: StateFlow<VerticalType> = _activeVertical.asStateFlow()

    private val _activeVerticalId = MutableStateFlow(1L)
    val activeVerticalId: StateFlow<Long> = _activeVerticalId.asStateFlow()

    private val _activeBusinessName = MutableStateFlow("Consulting")
    val activeBusinessName: StateFlow<String> = _activeBusinessName.asStateFlow()

    private val _activeRole = MutableStateFlow(UserRole.fromName(initialCompanySession.role))
    val activeRole: StateFlow<UserRole> = _activeRole.asStateFlow()

    private val _activeBranch = MutableStateFlow(initialCompanySession.branchLocation.ifBlank { VerticalType.CONSULTING.defaultBranch })
    val activeBranch: StateFlow<String> = _activeBranch.asStateFlow()

    private val _displayName = MutableStateFlow(initialCompanySession.displayName.ifBlank { "Durva Operator" })
    val displayName: StateFlow<String> = _displayName.asStateFlow()

    private val _manualUiOverrideEnabled = MutableStateFlow(false)
    val manualUiOverrideEnabled: StateFlow<Boolean> = _manualUiOverrideEnabled.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _syncInProgress = MutableStateFlow(false)
    val syncInProgress: StateFlow<Boolean> = _syncInProgress.asStateFlow()

    private val _cloudFailoverReadOnly = MutableStateFlow(false)
    val cloudFailoverReadOnly: StateFlow<Boolean> = _cloudFailoverReadOnly.asStateFlow()

    private val _selectedScheduleFarmerId = MutableStateFlow<String?>(null)
    val selectedScheduleFarmerId: StateFlow<String?> = _selectedScheduleFarmerId.asStateFlow()

    val isOnline: StateFlow<Boolean> = connectivityObserver.isOnlineFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = connectivityObserver.isCurrentlyOnline()
        )

    val staffAccounts: StateFlow<List<CompanyStaffAccount>> =
        companyRepository.observeStaffAccounts(currentCompanyId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    val businesses: StateFlow<List<CachedBusinessEntity>> =
        repository.observeBusinesses(currentCompanyId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    val farmers: StateFlow<List<CachedFarmerEntity>> = _activeVerticalId
        .flatMapLatest { verticalId ->
            repository.observeLocalFarmers(currentCompanyId, verticalId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val schedules: StateFlow<List<CachedScheduleEntity>> = _activeVerticalId
        .flatMapLatest { verticalId ->
            repository.observeLocalSchedules(currentCompanyId, verticalId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val activeRecords: StateFlow<List<CachedRecordEntity>> = _activeVerticalId
        .flatMapLatest { verticalId ->
            repository.observeLocalRecords(currentCompanyId, verticalId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    val allRecords: StateFlow<List<CachedRecordEntity>> =
        repository.observeAllLocalRecords(currentCompanyId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    val deletedRecords: StateFlow<List<CachedRecordEntity>> =
        repository.observeDeletedRecords(currentCompanyId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyList()
            )

    val pendingSyncCount: StateFlow<Int> =
        repository.observePendingSyncCount(currentCompanyId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = 0
            )

    val syncCheckpoint: StateFlow<SyncCheckpointEntity?> =
        repository.observeSyncCheckpoint(currentCompanyId)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = null
            )

    val uiOverridesMap: StateFlow<Map<String, CachedUiOverrideEntity>> =
        repository.observeUiOverrides(currentCompanyId)
            .map { list -> list.associateBy { "v${it.verticalId}_${it.fieldKey}" } }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = emptyMap()
            )

    val chatMessages: StateFlow<List<CachedChatMessageEntity>> = _activeVerticalId
        .flatMapLatest { verticalId ->
            repository.observeChatMessages(currentCompanyId, verticalId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = emptyList()
        )

    init {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            repository.ensureDefaultBusinesses(
                companyId = currentCompanyId,
                userId = currentUserId,
                canWriteBusinesses = initialCompanySession.canAccess(AppModulePermission.BUSINESSES.key)
            )
            refreshCompanySession()
        }

        repository.observeRemoteBusinessesSync(currentCompanyId, currentUserId)
            .autoRecoverStream()
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
            }
            .launchIn(viewModelScope)

        repository.observeRemoteFarmersSync(currentCompanyId, currentUserId)
            .autoRecoverStream { _cloudFailoverReadOnly.value = true }
            .onEach { _cloudFailoverReadOnly.value = false }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                _cloudFailoverReadOnly.value = true
            }
            .launchIn(viewModelScope)

        repository.observeRemoteSchedulesSync(currentCompanyId, currentUserId)
            .autoRecoverStream { _cloudFailoverReadOnly.value = true }
            .onEach { _cloudFailoverReadOnly.value = false }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                _cloudFailoverReadOnly.value = true
            }
            .launchIn(viewModelScope)

        repository.observeRemoteRecordsSync(currentCompanyId, currentUserId)
            .autoRecoverStream { _cloudFailoverReadOnly.value = true }
            .onEach { _cloudFailoverReadOnly.value = false }
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
                _cloudFailoverReadOnly.value = true
            }
            .launchIn(viewModelScope)

        repository.observeRemoteUiOverridesSync(currentCompanyId)
            .autoRecoverStream()
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
            }
            .launchIn(viewModelScope)

        repository.observeRemoteChatSync(currentCompanyId, currentUserId)
            .autoRecoverStream()
            .catch { error ->
                val fsErr = unwrapFirestoreError(error)
                if (fsErr == null && error is CancellationException) throw error
            }
            .launchIn(viewModelScope)

        isOnline
            .onEach { online ->
                if (online) {
                    refreshCompanySession()
                    triggerDeltaSync()
                } else {
                    _cloudFailoverReadOnly.value = true
                }
            }
            .launchIn(viewModelScope)
    }

    private fun refreshCompanySession() {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            companyRepository.refreshSessionFromCloud(_companySession.value)
                .onSuccess { refreshed ->
                    if (!refreshed.active) {
                        _statusBanner.value = "तुमचे खाते कंपनी अॅडमिनने बंद केले आहे."
                        onSessionRevoked()
                        return@onSuccess
                    }
                    _companySession.value = refreshed
                    _activeRole.value = UserRole.fromName(refreshed.role)
                    _displayName.value = refreshed.displayName.ifBlank { _displayName.value }
                    onSessionUpdated(refreshed)
                }
        }
    }

    fun selectScheduleFarmer(farmerId: String?) {
        _selectedScheduleFarmerId.value = farmerId
    }

    fun saveFarmer(
        existingId: String? = null,
        fullName: String,
        mobileNumber: String,
        portalPin: String,
        photoUri: String,
        country: String,
        state: String,
        district: String,
        taluka: String,
        village: String,
        pinCode: String,
        latitude: Double,
        longitude: Double,
        dealerName: String,
        dealerOwner: String,
        dealerPhone: String,
        crops: List<FarmerCropItem>
    ) {
        if (!_companySession.value.canAccess(AppModulePermission.FARMER.key)) {
            _statusBanner.value = "तुम्हाला शेतकरी विभाग बदलण्याची परवानगी नाही."
            return
        }
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val encodedCrops = ConsultingJsonCodec.encodeCrops(crops)
            val res = repository.upsertFarmer(
                companyId = currentCompanyId,
                userId = currentUserId,
                existingId = existingId,
                verticalId = _activeVerticalId.value,
                fullName = fullName,
                mobileNumber = mobileNumber,
                portalPin = portalPin,
                photoUri = photoUri,
                country = country,
                state = state,
                district = district,
                taluka = taluka,
                village = village,
                pinCode = pinCode,
                latitude = latitude,
                longitude = longitude,
                dealerName = dealerName,
                dealerOwner = dealerOwner,
                dealerPhone = dealerPhone,
                cropsJson = encodedCrops
            )
            res.onSuccess { farmerId ->
                _selectedScheduleFarmerId.value = farmerId
                _statusBanner.value = "शेतकरी माहिती सेव्ह व क्लाउड सिंक झाली."
            }.onFailure {
                _statusBanner.value = "माहिती ऑफलाईन सेव्ह झाली (नेटवर्क मिळताच ऑटो-सिंक होईल)."
            }
        }
    }

    fun deleteFarmer(farmerId: String) {
        if (!_companySession.value.canAccess(AppModulePermission.FARMER.key)) {
            _statusBanner.value = "परवानगी नाही."
            return
        }
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.softDeleteFarmer(currentCompanyId, currentUserId, farmerId)
            if (_selectedScheduleFarmerId.value == farmerId) {
                _selectedScheduleFarmerId.value = null
            }
            res.onSuccess {
                _statusBanner.value = "शेतकरी रेकॉर्ड सुरक्षितपणे काढले (Soft-Delete)."
            }.onFailure {
                _statusBanner.value = "ऑफलाईन अपडेट झाले; सिंक रांगेत आहे."
            }
        }
    }

    fun saveSchedule(
        existingId: String? = null,
        farmerId: String,
        farmerName: String,
        cropName: String,
        season: String,
        scheduleDateIso: String,
        dayNumber: Long,
        stepNumber: Long,
        method: String,
        products: List<ScheduleProductItem>,
        advisoryTip: String,
        isDone: Boolean = false
    ) {
        if (!_companySession.value.canAccess(AppModulePermission.SCHEDULE.key)) {
            _statusBanner.value = "तुम्हाला शेड्युल विभाग बदलण्याची परवानगी नाही."
            return
        }
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val encodedProducts = ConsultingJsonCodec.encodeProducts(products)
            val res = repository.upsertSchedule(
                companyId = currentCompanyId,
                userId = currentUserId,
                existingId = existingId,
                verticalId = _activeVerticalId.value,
                farmerId = farmerId,
                farmerName = farmerName,
                cropName = cropName,
                season = season,
                scheduleDateIso = scheduleDateIso,
                dayNumber = dayNumber,
                stepNumber = stepNumber,
                method = method,
                productsJson = encodedProducts,
                advisoryTip = advisoryTip,
                isDone = isDone
            )
            res.onSuccess {
                _statusBanner.value = "शेड्युल सेव्ह व सिंक झाले."
            }.onFailure {
                _statusBanner.value = "शेड्युल ऑफलाईन सेव्ह झाले (ऑटो-सिंक रांगेत)."
            }
        }
    }

    fun toggleScheduleDone(scheduleId: String, done: Boolean) {
        if (!_companySession.value.canAccess(AppModulePermission.SCHEDULE.key)) return
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            repository.toggleScheduleDone(currentCompanyId, currentUserId, scheduleId, done)
        }
    }

    fun deleteSchedule(scheduleId: String) {
        if (!_companySession.value.canAccess(AppModulePermission.SCHEDULE.key)) return
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.softDeleteSchedule(currentCompanyId, currentUserId, scheduleId)
            res.onSuccess {
                _statusBanner.value = "शेड्युल स्टेप काढली (Soft-Delete)."
            }.onFailure {
                _statusBanner.value = "ऑफलाईन अपडेट झाले; सिंक रांगेत आहे."
            }
        }
    }

    fun selectVertical(vertical: VerticalType) {
        _activeVerticalId.value = vertical.id
        _activeVertical.value = vertical
        _activeBusinessName.value = vertical.shortTitle
        val preset = DurvaHubPresets.identities.firstOrNull { it.vertical == vertical }
        if (preset != null) {
            _activeBranch.value = preset.branchName
        }
    }

    fun selectBusiness(business: CachedBusinessEntity) {
        _activeVerticalId.value = business.verticalId
        _activeBusinessName.value = business.name
        _activeBranch.value = business.branchLocation
        _activeVertical.value = when (business.sector) {
            "CONSULTING" -> VerticalType.CONSULTING
            "AGRI_CENTER" -> VerticalType.AGRI_CENTER
            "LOGISTICS" -> VerticalType.LOGISTICS
            else -> VerticalType.fromId(business.verticalId)
        }
    }

    fun addNewBusiness(
        name: String,
        sector: String,
        branchLocation: String,
        description: String?
    ) {
        if (!_companySession.value.canAccess(AppModulePermission.BUSINESSES.key)) {
            _statusBanner.value = "नवीन व्यवसाय जोडण्यासाठी अॅडमिन परवानगी आवश्यक आहे."
            return
        }
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.addBusiness(
                companyId = currentCompanyId,
                userId = currentUserId,
                name = name,
                sector = sector,
                branchLocation = branchLocation,
                description = description
            )
            res.onSuccess { biz ->
                selectBusiness(biz)
                _statusBanner.value = "Added '${biz.name}' to your company."
            }.onFailure {
                _statusBanner.value = "Saved business offline; sync queued."
            }
        }
    }

    fun createStaffAccount(
        displayName: String,
        loginId: String,
        password: String,
        role: UserRole,
        allowedModules: List<String>
    ) {
        if (!_companySession.value.isCompanyAdmin) {
            _statusBanner.value = "फक्त कंपनी अॅडमिन युजर तयार करू शकतात."
            return
        }
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = companyRepository.createStaffUser(
                companyId = currentCompanyId,
                companyName = _companySession.value.companyName,
                displayName = displayName,
                loginId = loginId,
                password = password,
                role = role,
                allowedModules = allowedModules
            )
            res.onSuccess { staff ->
                _statusBanner.value = "युजर '${staff.displayName}' (${staff.loginId}) तयार व सिंक झाला."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "युजर तयार करताना त्रुटी आली."
            }
        }
    }

    fun updateStaffAccount(
        staff: CompanyStaffAccount,
        active: Boolean,
        role: UserRole,
        allowedModules: List<String>
    ) {
        if (!_companySession.value.isCompanyAdmin) {
            _statusBanner.value = "फक्त कंपनी अॅडमिन परवानगी बदलू शकतात."
            return
        }
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = companyRepository.updateStaffPermissions(
                companyId = currentCompanyId,
                staff = staff,
                active = active,
                role = role,
                allowedModules = allowedModules
            )
            res.onSuccess {
                _statusBanner.value = "${staff.displayName} च्या परवानग्या अपडेट झाल्या."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "परवानगी अपडेट अयशस्वी."
            }
        }
    }

    fun toggleManualUiOverride(enabled: Boolean) {
        _manualUiOverrideEnabled.value = enabled
        _statusBanner.value = if (enabled) {
            "Manual UI Override ON: Tap any highlighted label to edit live."
        } else {
            "Manual UI Override OFF"
        }
    }

    fun saveUiLabelOverride(verticalId: Long, fieldKey: String, newLabel: String) {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.saveUiOverride(currentCompanyId, currentUserId, verticalId, fieldKey, newLabel)
            res.onSuccess { syncedToCloud ->
                _statusBanner.value = if (syncedToCloud) {
                    "UI label updated & synced across company devices."
                } else {
                    "UI label saved to local device cache."
                }
            }.onFailure {
                _statusBanner.value = "Could not update UI label"
            }
        }
    }

    fun resetUiLabelOverride(overrideId: String) {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            repository.resetUiOverride(overrideId)
            _statusBanner.value = "Label restored to default."
        }
    }

    fun triggerDeltaSync() {
        if (_syncInProgress.value) return
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            _syncInProgress.value = true
            val result = repository.runDeltaSync(currentCompanyId, currentUserId)
            result.onSuccess { count ->
                _cloudFailoverReadOnly.value = false
                if (count > 0) {
                    _statusBanner.value = "Delta sync complete: $count updated row(s)."
                }
            }.onFailure {
                _cloudFailoverReadOnly.value = true
            }
            _syncInProgress.value = false
        }
    }

    fun saveRecord(
        existingId: String? = null,
        vertical: VerticalType,
        recordType: String,
        title: String,
        subtitle: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        amountInr: Double,
        quantity: Long,
        status: RecordStatus,
        notes: String?
    ) {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.upsertRecord(
                companyId = currentCompanyId,
                userId = currentUserId,
                existingId = existingId,
                verticalId = _activeVerticalId.value,
                recordType = recordType,
                title = title,
                subtitle = subtitle,
                locationName = locationName,
                latitude = latitude,
                longitude = longitude,
                amountInr = amountInr,
                quantity = quantity,
                status = status,
                branchName = _activeBranch.value,
                notes = notes
            )
            res.onSuccess {
                _statusBanner.value = "Saved & synced to cloud."
            }.onFailure {
                _statusBanner.value = "Saved offline to SQLite cache (auto-sync queued)."
            }
        }
    }

    fun softDeleteRecord(recordId: String) {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.softDeleteOrRestoreRecord(currentCompanyId, currentUserId, recordId, deleted = true)
            res.onSuccess {
                _statusBanner.value = "Moved to Soft-Delete Vault (recoverable)."
            }.onFailure {
                _statusBanner.value = "Soft-deleted offline; sync queued."
            }
        }
    }

    fun restoreDeletedRecord(recordId: String) {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.softDeleteOrRestoreRecord(currentCompanyId, currentUserId, recordId, deleted = false)
            res.onSuccess {
                _statusBanner.value = "Record restored & synced."
            }.onFailure {
                _statusBanner.value = "Restored locally; sync queued."
            }
        }
    }

    fun sendChatMessage(senderRole: String, body: String) {
        viewModelScope.launch(SelfHealingEngine.safeExceptionHandler) {
            val res = repository.sendChatMessage(
                companyId = currentCompanyId,
                userId = currentUserId,
                verticalId = _activeVerticalId.value,
                senderName = _displayName.value,
                senderRole = senderRole,
                body = body
            )
            res.onFailure {
                _statusBanner.value = "Message queued offline; will deliver when online."
            }
        }
    }

    suspend fun buildBackupSnapshot(): String =
        repository.buildBackupSnapshotJson(currentCompanyId, _companySession.value.companyName, currentUserId)

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun resolveLabel(vertical: VerticalType, fieldKey: String, fallback: String): String {
        val id = "v${vertical.id}_$fieldKey"
        return uiOverridesMap.value[id]?.customLabel ?: fallback
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
