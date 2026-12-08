package com.example.model

import android.content.Context
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject

enum class AppModulePermission(
    val key: String,
    val label: String,
    val marathiLabel: String
) {
    FARMER("FARMER", "Farmer", "शेतकरी"),
    SCHEDULE("SCHEDULE", "Schedule", "शेड्युल"),
    PRODUCT("PRODUCT", "Product", "प्रॉडक्ट"),
    DEALER("DEALER", "Dealer", "डीलर"),
    CONSULTANT("CONSULTANT", "Consultant", "सल्लागार"),
    RECORDS("RECORDS", "Operations", "रेकॉर्ड्स"),
    BUSINESSES("BUSINESSES", "Businesses", "व्यवसाय"),
    HUB("HUB", "Hub Chat", "संवाद हब"),
    ADMIN("ADMIN", "Admin Controls", "अॅडमिन नियंत्रण");

    companion object {
        val ALL_KEYS: List<String> = entries.map { it.key }
        val DEFAULT_STAFF_KEYS: List<String> = listOf("FARMER", "SCHEDULE", "PRODUCT", "DEALER")

        fun sanitizeList(keys: List<String>): List<String> {
            val valid = keys.filter { k -> entries.any { it.key == k } }.distinct().take(10)
            return if (valid.isEmpty()) listOf(FARMER.key) else valid
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CompanyProfile(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val name: String = "",
    val branchLocation: String = "",
    val loginId: String = "",
    val ownerUid: String = "",
    val deleted: Boolean = false,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "name" to name.trim().take(100).ifBlank { "PS Durva Kavach" },
        "branchLocation" to branchLocation.trim().take(120).ifBlank { "Maharashtra" },
        "loginId" to loginId.trim().take(50),
        "ownerUid" to ownerUid,
        "deleted" to false,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CompanyDirectoryEntry(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val companyName: String = "",
    val loginId: String = "",
    val accountType: String = "COMPANY_ADMIN",
    val staffId: String = "admin",
    val displayName: String = "",
    val role: String = UserRole.SUPER_ADMIN.name,
    val allowedModules: List<String> = AppModulePermission.ALL_KEYS,
    val passwordSalt: String = "",
    val passwordHash: String = "",
    val active: Boolean = true,
    val createdByUid: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "companyName" to companyName.trim().take(100).ifBlank { "PS Durva Kavach" },
        "loginId" to loginId.trim().take(50),
        "accountType" to accountType,
        "staffId" to staffId,
        "displayName" to displayName.trim().take(80).ifBlank { "Operator" },
        "role" to role,
        "allowedModules" to AppModulePermission.sanitizeList(allowedModules),
        "passwordSalt" to passwordSalt,
        "passwordHash" to passwordHash,
        "active" to active,
        "createdByUid" to createdByUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CompanyMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val companyId: String = "",
    val directoryKey: String = "",
    val passwordHash: String = "",
    val loginId: String = "",
    val displayName: String = "",
    val accountType: String = "COMPANY_ADMIN",
    val staffId: String = "admin",
    val role: String = UserRole.SUPER_ADMIN.name,
    val allowedModules: List<String> = AppModulePermission.ALL_KEYS,
    val active: Boolean = true,
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "companyId" to companyId,
        "directoryKey" to directoryKey,
        "passwordHash" to passwordHash,
        "loginId" to loginId.trim().take(50),
        "displayName" to displayName.trim().take(80).ifBlank { "Operator" },
        "accountType" to accountType,
        "staffId" to staffId,
        "role" to role,
        "allowedModules" to AppModulePermission.sanitizeList(allowedModules),
        "active" to true,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toRefreshMap(): Map<String, Any> = mapOf(
        "directoryKey" to directoryKey,
        "passwordHash" to passwordHash,
        "loginId" to loginId.trim().take(50),
        "displayName" to displayName.trim().take(80).ifBlank { "Operator" },
        "accountType" to accountType,
        "staffId" to staffId,
        "role" to role,
        "allowedModules" to AppModulePermission.sanitizeList(allowedModules),
        "active" to true,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CompanyStaffAccount(
    @DocumentId val id: String = "",
    val staffId: String = "",
    val companyId: String = "",
    val loginId: String = "",
    val directoryKey: String = "",
    val displayName: String = "",
    val role: String = UserRole.FIELD_OPERATOR.name,
    val allowedModules: List<String> = AppModulePermission.DEFAULT_STAFF_KEYS,
    val active: Boolean = true,
    val createdByUid: String = "",
    @com.google.firebase.firestore.ServerTimestamp val createdAt: Timestamp? = null,
    @com.google.firebase.firestore.ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "staffId" to staffId,
        "companyId" to companyId,
        "loginId" to loginId.trim().take(50),
        "directoryKey" to directoryKey,
        "displayName" to displayName.trim().take(80).ifBlank { "Staff User" },
        "role" to role,
        "allowedModules" to AppModulePermission.sanitizeList(allowedModules),
        "active" to active,
        "createdByUid" to createdByUid,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
data class ActiveCompanySession(
    val uid: String,
    val companyId: String,
    val companyName: String,
    val branchLocation: String,
    val loginId: String,
    val directoryKey: String,
    val accountType: String,
    val staffId: String,
    val displayName: String,
    val role: String,
    val allowedModules: List<String>,
    val active: Boolean = true
) {
    val isCompanyAdmin: Boolean
        get() = accountType == "COMPANY_ADMIN"

    fun canAccess(moduleKey: String): Boolean =
        isCompanyAdmin || moduleKey in allowedModules
}

data class SavedCompanyHint(
    val companyId: String,
    val companyName: String,
    val branchLocation: String,
    val loginId: String
)

object CompanySessionStore {
    private const val PREFS = "durva_company_sessions_v1"
    private const val KEY_PREFIX = "session_"
    private const val HINTS_PREFIX = "hints_"

    fun loadSession(context: Context, uid: String): ActiveCompanySession? {
        if (uid.isBlank()) return null
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_PREFIX$uid", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val companyId = obj.optString("companyId")
            if (companyId.isBlank()) return null
            val modulesArr = obj.optJSONArray("allowedModules") ?: JSONArray()
            val modules = buildList {
                for (i in 0 until modulesArr.length()) {
                    val m = modulesArr.optString(i)
                    if (m.isNotBlank()) add(m)
                }
            }
            ActiveCompanySession(
                uid = uid,
                companyId = companyId,
                companyName = obj.optString("companyName", "PS Durva Kavach"),
                branchLocation = obj.optString("branchLocation", "Maharashtra"),
                loginId = obj.optString("loginId"),
                directoryKey = obj.optString("directoryKey"),
                accountType = obj.optString("accountType", "COMPANY_ADMIN"),
                staffId = obj.optString("staffId", "admin"),
                displayName = obj.optString("displayName", "Operator"),
                role = obj.optString("role", UserRole.SUPER_ADMIN.name),
                allowedModules = AppModulePermission.sanitizeList(modules),
                active = obj.optBoolean("active", true)
            )
        }.getOrNull()
    }

    fun saveSession(context: Context, session: ActiveCompanySession) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val json = JSONObject().apply {
            put("companyId", session.companyId)
            put("companyName", session.companyName)
            put("branchLocation", session.branchLocation)
            put("loginId", session.loginId)
            put("directoryKey", session.directoryKey)
            put("accountType", session.accountType)
            put("staffId", session.staffId)
            put("displayName", session.displayName)
            put("role", session.role)
            put("allowedModules", JSONArray(session.allowedModules))
            put("active", session.active)
        }
        prefs.edit().putString("$KEY_PREFIX${session.uid}", json.toString()).apply()
        saveHint(
            context = context,
            uid = session.uid,
            hint = SavedCompanyHint(
                companyId = session.companyId,
                companyName = session.companyName,
                branchLocation = session.branchLocation,
                loginId = session.loginId
            )
        )
    }

    fun clearSession(context: Context, uid: String) {
        if (uid.isBlank()) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove("$KEY_PREFIX$uid")
            .apply()
    }

    fun loadHints(context: Context, uid: String): List<SavedCompanyHint> {
        if (uid.isBlank()) return emptyList()
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("$HINTS_PREFIX$uid", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val loginId = obj.optString("loginId")
                    if (loginId.isNotBlank()) {
                        add(
                            SavedCompanyHint(
                                companyId = obj.optString("companyId"),
                                companyName = obj.optString("companyName"),
                                branchLocation = obj.optString("branchLocation"),
                                loginId = loginId
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveHint(context: Context, uid: String, hint: SavedCompanyHint) {
        val existing = loadHints(context, uid)
            .filterNot { it.loginId.equals(hint.loginId, ignoreCase = true) }
        val updated = (listOf(hint) + existing).take(10)
        val arr = JSONArray()
        updated.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("companyId", h.companyId)
                    put("companyName", h.companyName)
                    put("branchLocation", h.branchLocation)
                    put("loginId", h.loginId)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("$HINTS_PREFIX$uid", arr.toString())
            .apply()
    }
}
