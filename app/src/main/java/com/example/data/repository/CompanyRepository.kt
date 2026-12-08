package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.DurvaDatabase
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.model.ActiveCompanySession
import com.example.model.AppModulePermission
import com.example.model.BusinessUnit
import com.example.model.CompanyDirectoryEntry
import com.example.model.CompanyMember
import com.example.model.CompanyProfile
import com.example.model.CompanyStaffAccount
import com.example.model.FarmerRecord
import com.example.model.OperationRecord
import com.example.model.ScheduleRecord
import com.example.model.UserRole
import com.example.util.CompanyCrypto
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class CompanyRepository(
    private val db: FirebaseFirestore,
    private val localDb: DurvaDatabase,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = DurvaDatabase.getInstance(context.applicationContext)
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google authentication required first.")

    suspend fun hasUnmigratedLocalData(): Boolean {
        return localDb.farmerDao().getUnlinkedFarmers().isNotEmpty() ||
            localDb.scheduleDao().getUnlinkedSchedules().isNotEmpty() ||
            localDb.recordDao().getUnlinkedRecords().isNotEmpty() ||
            localDb.businessDao().getUnlinkedBusinesses().isNotEmpty()
    }

    suspend fun createCompanyProfile(
        companyName: String,
        branchLocation: String,
        loginId: String,
        password: String,
        migrateExistingData: Boolean
    ): Result<ActiveCompanySession> {
        val cleanName = companyName.trim().take(100)
        val cleanBranch = branchLocation.trim().take(120).ifBlank { "Maharashtra" }
        val normalizedLogin = CompanyCrypto.normalizeLoginId(loginId).take(50)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("कृपया कंपनीचे नाव टाका."))
        }
        if (normalizedLogin.length < 3) {
            return Result.failure(IllegalArgumentException("Login ID किमान 3 अक्षरांचा असावा."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("पासवर्ड किमान 6 अक्षरांचा असावा."))
        }

        return try {
            val uid = requireUserId()
            val directoryKey = CompanyCrypto.directoryKeyForLoginId(normalizedLogin)
            val existingDir = db.collection("company_directory").document(directoryKey).get().await()
            if (existingDir.exists()) {
                return Result.failure(IllegalStateException("हा Login ID आधीपासून वापरात आहे. कृपया दुसरा Login ID निवडा."))
            }

            val companyId = "comp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val salt = CompanyCrypto.generateSaltBase64()
            val hash = CompanyCrypto.hashPassword(password, salt)
            val operatorName = (auth.currentUser?.displayName ?: "$cleanName Admin").trim().take(80)

            val companyProfile = CompanyProfile(
                companyId = companyId,
                name = cleanName,
                branchLocation = cleanBranch,
                loginId = normalizedLogin,
                ownerUid = uid,
                deleted = false
            )
            db.collection("companies").document(companyId).set(companyProfile.toCreateMap()).await()

            val dirEntry = CompanyDirectoryEntry(
                companyId = companyId,
                companyName = cleanName,
                loginId = normalizedLogin,
                accountType = "COMPANY_ADMIN",
                staffId = "admin",
                displayName = operatorName,
                role = UserRole.SUPER_ADMIN.name,
                allowedModules = AppModulePermission.ALL_KEYS,
                passwordSalt = salt,
                passwordHash = hash,
                active = true,
                createdByUid = uid
            )
            db.collection("company_directory").document(directoryKey).set(dirEntry.toCreateMap()).await()

            val member = CompanyMember(
                userId = uid,
                companyId = companyId,
                directoryKey = directoryKey,
                passwordHash = hash,
                loginId = normalizedLogin,
                displayName = operatorName,
                accountType = "COMPANY_ADMIN",
                staffId = "admin",
                role = UserRole.SUPER_ADMIN.name,
                allowedModules = AppModulePermission.ALL_KEYS,
                active = true
            )
            db.collection("companies").document(companyId)
                .collection("members").document(uid)
                .set(member.toCreateMap()).await()

            if (migrateExistingData) {
                migrateLegacyDataToCompany(uid, companyId)
            }

            Result.success(
                ActiveCompanySession(
                    uid = uid,
                    companyId = companyId,
                    companyName = cleanName,
                    branchLocation = cleanBranch,
                    loginId = normalizedLogin,
                    directoryKey = directoryKey,
                    accountType = "COMPANY_ADMIN",
                    staffId = "admin",
                    displayName = operatorName,
                    role = UserRole.SUPER_ADMIN.name,
                    allowedModules = AppModulePermission.ALL_KEYS,
                    active = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "companies")
            Result.failure(e)
        }
    }

    suspend fun loginToCompanyProfile(
        loginId: String,
        password: String,
        migrateExistingData: Boolean
    ): Result<ActiveCompanySession> {
        val normalizedLogin = CompanyCrypto.normalizeLoginId(loginId).take(50)
        if (normalizedLogin.length < 3 || password.isBlank()) {
            return Result.failure(IllegalArgumentException("कृपया वैध Login ID आणि Password टाका."))
        }

        return try {
            val uid = requireUserId()
            val directoryKey = CompanyCrypto.directoryKeyForLoginId(normalizedLogin)
            val dirSnap = db.collection("company_directory").document(directoryKey).get().await()
            if (!dirSnap.exists()) {
                return Result.failure(IllegalStateException("हा Login ID किंवा कंपनी प्रोफाइल सापडले नाही."))
            }

            val entry = dirSnap.toObject(
                CompanyDirectoryEntry::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("कंपनी प्रोफाइल वाचता आले नाही."))

            if (!entry.active) {
                return Result.failure(IllegalStateException("हे लॉगिन खाते कंपनी अॅडमिनने तात्पुरते बंद केले आहे."))
            }

            val verified = CompanyCrypto.verifyPassword(
                password = password,
                saltBase64 = entry.passwordSalt,
                expectedHashBase64 = entry.passwordHash
            )
            if (!verified) {
                return Result.failure(IllegalArgumentException("चुकीचा Password. कृपया पुन्हा प्रयत्न करा."))
            }

            val sanitizedModules = AppModulePermission.sanitizeList(entry.allowedModules)
            val memberRef = db.collection("companies").document(entry.companyId)
                .collection("members").document(uid)
            val memberSnap = memberRef.get().await()
            val member = CompanyMember(
                userId = uid,
                companyId = entry.companyId,
                directoryKey = directoryKey,
                passwordHash = entry.passwordHash,
                loginId = entry.loginId,
                displayName = entry.displayName,
                accountType = entry.accountType,
                staffId = entry.staffId,
                role = entry.role,
                allowedModules = sanitizedModules,
                active = true
            )
            if (memberSnap.exists()) {
                memberRef.update(member.toRefreshMap()).await()
            } else {
                memberRef.set(member.toCreateMap()).await()
            }

            val companySnap = runCatching {
                db.collection("companies").document(entry.companyId).get().await()
            }.getOrNull()
            val companyProfile = companySnap?.toObject(CompanyProfile::class.java)

            if (migrateExistingData) {
                migrateLegacyDataToCompany(uid, entry.companyId)
            }

            Result.success(
                ActiveCompanySession(
                    uid = uid,
                    companyId = entry.companyId,
                    companyName = companyProfile?.name?.ifBlank { entry.companyName } ?: entry.companyName,
                    branchLocation = companyProfile?.branchLocation?.ifBlank { "Maharashtra" } ?: "Maharashtra",
                    loginId = entry.loginId,
                    directoryKey = directoryKey,
                    accountType = entry.accountType,
                    staffId = entry.staffId,
                    displayName = entry.displayName,
                    role = entry.role,
                    allowedModules = sanitizedModules,
                    active = true
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "company_directory")
            Result.failure(e)
        }
    }

    suspend fun refreshSessionFromCloud(session: ActiveCompanySession): Result<ActiveCompanySession> {
        return try {
            val uid = requireUserId()
            if (uid != session.uid) return Result.failure(IllegalStateException("UID mismatch"))
            val dirSnap = db.collection("company_directory").document(session.directoryKey).get().await()
            val dir = dirSnap.toObject(CompanyDirectoryEntry::class.java)
                ?: return Result.success(session)
            val compSnap = db.collection("companies").document(session.companyId).get().await()
            val comp = compSnap.toObject(CompanyProfile::class.java)

            val refreshed = session.copy(
                companyName = comp?.name?.ifBlank { dir.companyName } ?: dir.companyName,
                branchLocation = comp?.branchLocation?.ifBlank { session.branchLocation } ?: session.branchLocation,
                displayName = dir.displayName.ifBlank { session.displayName },
                role = dir.role.ifBlank { session.role },
                allowedModules = AppModulePermission.sanitizeList(dir.allowedModules),
                active = dir.active
            )
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createStaffUser(
        companyId: String,
        companyName: String,
        displayName: String,
        loginId: String,
        password: String,
        role: UserRole,
        allowedModules: List<String>
    ): Result<CompanyStaffAccount> {
        val cleanName = displayName.trim().take(80)
        val normalizedLogin = CompanyCrypto.normalizeLoginId(loginId).take(50)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("युजरचे नाव आवश्यक आहे."))
        }
        if (normalizedLogin.length < 3) {
            return Result.failure(IllegalArgumentException("Login ID किमान 3 अक्षरांचा असावा."))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password किमान 6 अक्षरांचा असावा."))
        }

        return try {
            val uid = requireUserId()
            val directoryKey = CompanyCrypto.directoryKeyForLoginId(normalizedLogin)
            val existing = db.collection("company_directory").document(directoryKey).get().await()
            if (existing.exists()) {
                return Result.failure(IllegalStateException("हा Login ID आधीच वापरात आहे."))
            }

            val staffId = "staff_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val safeRole = if (role == UserRole.SUPER_ADMIN) UserRole.AGRI_MANAGER else role
            val cleanModules = AppModulePermission.sanitizeList(allowedModules)
            val salt = CompanyCrypto.generateSaltBase64()
            val hash = CompanyCrypto.hashPassword(password, salt)

            val dirEntry = CompanyDirectoryEntry(
                companyId = companyId,
                companyName = companyName,
                loginId = normalizedLogin,
                accountType = "STAFF",
                staffId = staffId,
                displayName = cleanName,
                role = safeRole.name,
                allowedModules = cleanModules,
                passwordSalt = salt,
                passwordHash = hash,
                active = true,
                createdByUid = uid
            )
            db.collection("company_directory").document(directoryKey).set(dirEntry.toCreateMap()).await()

            val staffAccount = CompanyStaffAccount(
                staffId = staffId,
                companyId = companyId,
                loginId = normalizedLogin,
                directoryKey = directoryKey,
                displayName = cleanName,
                role = safeRole.name,
                allowedModules = cleanModules,
                active = true,
                createdByUid = uid
            )
            db.collection("companies").document(companyId)
                .collection("staff_accounts").document(staffId)
                .set(staffAccount.toCreateMap()).await()

            Result.success(staffAccount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "companies/$companyId/staff_accounts")
            Result.failure(e)
        }
    }

    suspend fun updateStaffPermissions(
        companyId: String,
        staff: CompanyStaffAccount,
        active: Boolean,
        role: UserRole,
        allowedModules: List<String>
    ): Result<Unit> {
        return try {
            requireUserId()
            val safeRole = if (role == UserRole.SUPER_ADMIN) UserRole.AGRI_MANAGER else role
            val cleanModules = AppModulePermission.sanitizeList(allowedModules)
            db.collection("company_directory").document(staff.directoryKey)
                .update(
                    mapOf(
                        "active" to active,
                        "role" to safeRole.name,
                        "allowedModules" to cleanModules,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            db.collection("companies").document(companyId)
                .collection("staff_accounts").document(staff.staffId)
                .update(
                    mapOf(
                        "active" to active,
                        "role" to safeRole.name,
                        "allowedModules" to cleanModules,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "companies/$companyId/staff_accounts/${staff.staffId}")
            Result.failure(e)
        }
    }

    fun observeStaffAccounts(companyId: String): Flow<List<CompanyStaffAccount>> = flow {
        require(companyId.isNotBlank())
        val path = "companies/$companyId/staff_accounts"
        emitAll(
            db.collection("companies").document(companyId).collection("staff_accounts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CompanyStaffAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    /**
     * Safely migrates any unlinked local Room records or legacy /users/{uid}/... cloud records
     * into /companies/{companyId}/... without deleting or overwriting existing cloud docs.
     */
    suspend fun migrateLegacyDataToCompany(uid: String, companyId: String): Int {
        var migrated = 0

        // 1. Migrate unlinked local Room businesses (tag with companyId & upload if absent)
        val unlinkedBusinesses = localDb.businessDao().getUnlinkedBusinesses()
        for (biz in unlinkedBusinesses) {
            val targetId = if (biz.id.startsWith("biz_") && !biz.id.contains(companyId)) {
                "${companyId}_${biz.id}".take(100)
            } else {
                biz.id
            }
            val tagged = biz.copy(id = targetId, companyId = companyId, userId = uid, syncStatus = "PENDING_CREATE")
            localDb.businessDao().upsert(tagged)
            runCatching {
                val docRef = db.collection("companies").document(companyId).collection("businesses").document(targetId)
                if (!docRef.get().await().exists()) {
                    val model = BusinessUnit(
                        id = targetId,
                        companyId = companyId,
                        userId = uid,
                        verticalId = tagged.verticalId,
                        name = tagged.name,
                        sector = tagged.sector,
                        branchLocation = tagged.branchLocation,
                        description = tagged.description,
                        deleted = tagged.isDeleted
                    )
                    docRef.set(model.toCreateMap()).await()
                }
                localDb.businessDao().upsert(tagged.copy(syncStatus = "SYNCED"))
                migrated++
            }
        }

        // 2. Migrate unlinked local farmers
        val unlinkedFarmers = localDb.farmerDao().getUnlinkedFarmers()
        for (farmer in unlinkedFarmers) {
            val tagged = farmer.copy(companyId = companyId, userId = uid, syncStatus = "PENDING_CREATE")
            localDb.farmerDao().upsert(tagged)
            runCatching {
                val docRef = db.collection("companies").document(companyId).collection("farmers").document(tagged.id)
                if (!docRef.get().await().exists()) {
                    val model = FarmerRecord(
                        id = tagged.id,
                        companyId = companyId,
                        userId = uid,
                        verticalId = tagged.verticalId,
                        fullName = tagged.fullName,
                        mobileNumber = tagged.mobileNumber,
                        portalPin = tagged.portalPin,
                        photoUri = tagged.photoUri,
                        country = tagged.country,
                        state = tagged.state,
                        district = tagged.district,
                        taluka = tagged.taluka,
                        village = tagged.village,
                        pinCode = tagged.pinCode,
                        latitude = tagged.latitude,
                        longitude = tagged.longitude,
                        dealerName = tagged.dealerName,
                        dealerOwner = tagged.dealerOwner,
                        dealerPhone = tagged.dealerPhone,
                        cropsJson = tagged.cropsJson,
                        deleted = tagged.isDeleted
                    )
                    docRef.set(model.toCreateMap()).await()
                }
                localDb.farmerDao().upsert(tagged.copy(syncStatus = "SYNCED"))
                migrated++
            }
        }

        // 3. Migrate unlinked local schedules
        val unlinkedSchedules = localDb.scheduleDao().getUnlinkedSchedules()
        for (sched in unlinkedSchedules) {
            val tagged = sched.copy(companyId = companyId, userId = uid, syncStatus = "PENDING_CREATE")
            localDb.scheduleDao().upsert(tagged)
            runCatching {
                val docRef = db.collection("companies").document(companyId).collection("schedules").document(tagged.id)
                if (!docRef.get().await().exists()) {
                    val model = ScheduleRecord(
                        id = tagged.id,
                        companyId = companyId,
                        userId = uid,
                        verticalId = tagged.verticalId,
                        farmerId = tagged.farmerId,
                        farmerName = tagged.farmerName,
                        cropName = tagged.cropName,
                        season = tagged.season,
                        scheduleDateIso = tagged.scheduleDateIso,
                        dayNumber = tagged.dayNumber,
                        stepNumber = tagged.stepNumber,
                        method = tagged.method,
                        productsJson = tagged.productsJson,
                        advisoryTip = tagged.advisoryTip,
                        isDone = tagged.isDone,
                        deleted = tagged.isDeleted
                    )
                    docRef.set(model.toCreateMap()).await()
                }
                localDb.scheduleDao().upsert(tagged.copy(syncStatus = "SYNCED"))
                migrated++
            }
        }

        // 4. Migrate unlinked local records (dealers, products, consultants, operations)
        val unlinkedRecords = localDb.recordDao().getUnlinkedRecords()
        for (rec in unlinkedRecords) {
            val tagged = rec.copy(companyId = companyId, userId = uid, syncStatus = "PENDING_CREATE")
            localDb.recordDao().upsert(tagged)
            runCatching {
                val docRef = db.collection("companies").document(companyId).collection("records").document(tagged.id)
                if (!docRef.get().await().exists()) {
                    val model = OperationRecord(
                        id = tagged.id,
                        companyId = companyId,
                        userId = uid,
                        verticalId = tagged.verticalId,
                        recordType = tagged.recordType,
                        title = tagged.title,
                        subtitle = tagged.subtitle,
                        locationName = tagged.locationName,
                        latitude = tagged.latitude,
                        longitude = tagged.longitude,
                        amountInr = tagged.amountInr,
                        quantity = tagged.quantity,
                        status = tagged.status,
                        branchName = tagged.branchName,
                        notes = tagged.notes,
                        deleted = tagged.isDeleted
                    )
                    docRef.set(model.toCreateMap()).await()
                }
                localDb.recordDao().upsert(tagged.copy(syncStatus = "SYNCED"))
                migrated++
            }
        }

        // 5. Pull any legacy cloud records from /users/{uid}/... that are not yet in /companies/{companyId}/...
        runCatching {
            val legacyFarmers = db.collection("users").document(uid).collection("farmers").get().await()
                .toObjects(FarmerRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (f in legacyFarmers) {
                val targetRef = db.collection("companies").document(companyId).collection("farmers").document(f.id)
                if (!targetRef.get().await().exists()) {
                    targetRef.set(f.copy(companyId = companyId, userId = uid).toCreateMap()).await()
                    migrated++
                }
            }
        }
        runCatching {
            val legacySchedules = db.collection("users").document(uid).collection("schedules").get().await()
                .toObjects(ScheduleRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (s in legacySchedules) {
                val targetRef = db.collection("companies").document(companyId).collection("schedules").document(s.id)
                if (!targetRef.get().await().exists()) {
                    targetRef.set(s.copy(companyId = companyId, userId = uid).toCreateMap()).await()
                    migrated++
                }
            }
        }
        runCatching {
            val legacyRecords = db.collection("users").document(uid).collection("records").get().await()
                .toObjects(OperationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (r in legacyRecords) {
                val targetRef = db.collection("companies").document(companyId).collection("records").document(r.id)
                if (!targetRef.get().await().exists()) {
                    targetRef.set(r.copy(companyId = companyId, userId = uid).toCreateMap()).await()
                    migrated++
                }
            }
        }
        runCatching {
            val legacyBusinesses = db.collection("users").document(uid).collection("businesses").get().await()
                .toObjects(BusinessUnit::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (b in legacyBusinesses) {
                val targetId = if (b.id.startsWith("biz_") && !b.id.contains(companyId)) {
                    "${companyId}_${b.id}".take(100)
                } else {
                    b.id
                }
                val targetRef = db.collection("companies").document(companyId).collection("businesses").document(targetId)
                if (!targetRef.get().await().exists()) {
                    targetRef.set(b.copy(id = targetId, companyId = companyId, userId = uid).toCreateMap()).await()
                    migrated++
                }
            }
        }

        return migrated
    }
}
