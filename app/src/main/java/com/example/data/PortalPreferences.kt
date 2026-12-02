package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.AttendanceStatus
import com.example.model.ClassRoom
import com.example.model.ComplaintCategory
import com.example.model.ComplaintItem
import com.example.model.ComplaintStatus
import com.example.model.ExamMark
import com.example.model.LiquidGlassConfig
import com.example.model.NoticeCategory
import com.example.model.NoticeItem
import com.example.model.OfflineAccount
import com.example.model.Student
import com.example.model.UserRole
import com.example.model.generateDeviceLabel
import com.example.model.generateMasterKey
import com.example.model.sortStudentsByRollNo
import com.example.ui.theme.AppThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

object PortalPreferences {
    private const val PREF_NAME = "smart_teacher_prefs"
    private const val KEY_DEVICE_ID = "teacher_device_id"
    private const val KEY_MASTER_ID = "teacher_master_id"
    private const val KEY_THEME_INDEX = "teacher-theme"
    private const val KEY_OFFLINE_PREFIX = "offline_master_"
    private const val KEY_OFFLINE_NOTICES_PREFIX = "offline_notices_"
    private const val KEY_OFFLINE_COMPLAINTS_PREFIX = "offline_complaints_"
    private const val KEY_OFFLINE_ACCOUNTS = "offline_accounts_json"
    private const val KEY_ACTIVE_OFFLINE_EMAIL = "active_offline_email"
    private const val KEY_SELECTED_ONLINE_ROLE = "selected_online_role"
    private const val KEY_PENDING_ONLINE_ROLE = "pending_online_role_apply"
    private const val KEY_GLASS_BLUR = "glass_blur_dp"
    private const val KEY_GLASS_REFRACTION = "glass_refraction_dp"
    private const val KEY_GLASS_RADIUS = "glass_radius_dp"
    private const val KEY_GLASS_COMPACT_BAR = "glass_compact_bar"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getOrCreateDeviceId(context: Context): String {
        val sp = prefs(context)
        val existing = sp.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = generateDeviceLabel()
        sp.edit().putString(KEY_DEVICE_ID, created).apply()
        return created
    }

    fun getOrCreateMasterId(context: Context): String {
        val sp = prefs(context)
        val existing = sp.getString(KEY_MASTER_ID, null)?.uppercase(Locale.US)
        if (existing != null && existing.matches(Regex("^[A-Z0-9]{6}$"))) return existing
        val created = generateMasterKey()
        sp.edit().putString(KEY_MASTER_ID, created).apply()
        return created
    }

    fun saveMasterId(context: Context, masterId: String) {
        prefs(context).edit().putString(KEY_MASTER_ID, masterId.uppercase(Locale.US)).apply()
    }

    fun loadThemeMode(context: Context): AppThemeMode {
        val idx = prefs(context).getInt(KEY_THEME_INDEX, 0)
        return AppThemeMode.entries.getOrElse(idx) { AppThemeMode.LIGHT }
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        prefs(context).edit().putInt(KEY_THEME_INDEX, mode.ordinal).apply()
    }

    fun saveSelectedOnlineRole(context: Context, role: UserRole, markPending: Boolean = false) {
        prefs(context).edit()
            .putString(KEY_SELECTED_ONLINE_ROLE, role.wireValue)
            .putBoolean(KEY_PENDING_ONLINE_ROLE, markPending)
            .apply()
    }

    fun loadSelectedOnlineRole(context: Context): UserRole {
        val raw = prefs(context).getString(KEY_SELECTED_ONLINE_ROLE, null)
        return UserRole.fromWire(raw)
    }

    fun consumePendingOnlineRole(context: Context): UserRole? {
        val sp = prefs(context)
        if (!sp.getBoolean(KEY_PENDING_ONLINE_ROLE, false)) return null
        sp.edit().putBoolean(KEY_PENDING_ONLINE_ROLE, false).apply()
        return loadSelectedOnlineRole(context)
    }

    fun saveGlassConfig(context: Context, config: LiquidGlassConfig) {
        prefs(context).edit()
            .putFloat(KEY_GLASS_BLUR, config.blurDp)
            .putFloat(KEY_GLASS_REFRACTION, config.refractionDp)
            .putFloat(KEY_GLASS_RADIUS, config.cornerRadiusDp)
            .putBoolean(KEY_GLASS_COMPACT_BAR, config.compactBottomBar)
            .apply()
    }

    fun loadGlassConfig(context: Context): LiquidGlassConfig {
        val sp = prefs(context)
        return LiquidGlassConfig(
            blurDp = sp.getFloat(KEY_GLASS_BLUR, 16f),
            refractionDp = sp.getFloat(KEY_GLASS_REFRACTION, 20f),
            cornerRadiusDp = sp.getFloat(KEY_GLASS_RADIUS, 26f),
            compactBottomBar = sp.getBoolean(KEY_GLASS_COMPACT_BAR, false)
        )
    }

    fun getOfflineAccounts(context: Context): List<OfflineAccount> {
        val raw = prefs(context).getString(KEY_OFFLINE_ACCOUNTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val email = obj.optString("email", "").trim()
                    if (email.isNotEmpty()) {
                        add(
                            OfflineAccount(
                                email = email,
                                displayName = obj.optString("displayName", "User"),
                                passcode = obj.optString("passcode", ""),
                                role = UserRole.fromWire(obj.optString("role", "teacher"))
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveOfflineAccounts(context: Context, accounts: List<OfflineAccount>) {
        val arr = JSONArray()
        accounts.forEach { acc ->
            arr.put(JSONObject().apply {
                put("email", acc.email)
                put("displayName", acc.displayName)
                put("passcode", acc.passcode)
                put("role", acc.role.wireValue)
            })
        }
        prefs(context).edit().putString(KEY_OFFLINE_ACCOUNTS, arr.toString()).apply()
    }

    fun signInOffline(
        context: Context,
        email: String,
        displayName: String,
        passcode: String,
        role: UserRole
    ): Result<OfflineAccount> {
        val cleanEmail = email.trim().lowercase(Locale.US)
        val cleanPin = passcode.trim()
        if (cleanEmail.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter an email or offline ID."))
        }
        if (cleanPin.length < 4) {
            return Result.failure(IllegalArgumentException("Passcode must be at least 4 characters."))
        }
        val accounts = getOfflineAccounts(context).toMutableList()
        val existingIdx = accounts.indexOfFirst { it.email.equals(cleanEmail, ignoreCase = true) }
        val resolvedAccount: OfflineAccount
        if (existingIdx >= 0) {
            val existing = accounts[existingIdx]
            if (existing.passcode != cleanPin) {
                return Result.failure(IllegalArgumentException("Incorrect passcode for $cleanEmail."))
            }
            resolvedAccount = existing.copy(
                displayName = displayName.trim().ifBlank { existing.displayName },
                role = role
            )
            accounts[existingIdx] = resolvedAccount
        } else {
            val defaultName = cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
            resolvedAccount = OfflineAccount(
                email = cleanEmail,
                displayName = displayName.trim().ifBlank { defaultName },
                passcode = cleanPin,
                role = role
            )
            accounts.add(0, resolvedAccount)
        }
        saveOfflineAccounts(context, accounts.take(10))
        prefs(context).edit().putString(KEY_ACTIVE_OFFLINE_EMAIL, resolvedAccount.email).apply()
        return Result.success(resolvedAccount)
    }

    fun activateSavedOfflineAccount(context: Context, account: OfflineAccount): OfflineAccount {
        prefs(context).edit().putString(KEY_ACTIVE_OFFLINE_EMAIL, account.email).apply()
        return account
    }

    fun updateCurrentOfflineRole(context: Context, role: UserRole): OfflineAccount? {
        val active = getCurrentOfflineSession(context) ?: return null
        val updated = active.copy(role = role)
        val accounts = getOfflineAccounts(context).map {
            if (it.email.equals(active.email, ignoreCase = true)) updated else it
        }
        saveOfflineAccounts(context, accounts)
        return updated
    }

    fun getCurrentOfflineSession(context: Context): OfflineAccount? {
        val activeEmail = prefs(context).getString(KEY_ACTIVE_OFFLINE_EMAIL, null) ?: return null
        return getOfflineAccounts(context).firstOrNull { it.email.equals(activeEmail, ignoreCase = true) }
    }

    fun clearOfflineSession(context: Context) {
        prefs(context).edit().remove(KEY_ACTIVE_OFFLINE_EMAIL).apply()
    }

    fun offlineKey(masterId: String): String = "$KEY_OFFLINE_PREFIX${masterId.uppercase(Locale.US)}"
    fun offlineNoticesKey(masterId: String): String = "$KEY_OFFLINE_NOTICES_PREFIX${masterId.uppercase(Locale.US)}"
    fun offlineComplaintsKey(masterId: String): String = "$KEY_OFFLINE_COMPLAINTS_PREFIX${masterId.uppercase(Locale.US)}"

    fun loadOfflineClasses(context: Context, masterId: String): List<ClassRoom> {
        val raw = prefs(context).getString(offlineKey(masterId), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val studentsArr = obj.optJSONArray("students") ?: JSONArray()
                    val students = buildList {
                        for (j in 0 until studentsArr.length()) {
                            val sObj = studentsArr.getJSONObject(j)
                            val marksArr = sObj.optJSONArray("marks") ?: JSONArray()
                            val marks = buildList {
                                for (k in 0 until marksArr.length()) {
                                    val mObj = marksArr.getJSONObject(k)
                                    add(
                                        ExamMark(
                                            id = mObj.optLong("id", 0L),
                                            subject = mObj.optString("subject", ""),
                                            obtained = mObj.optDouble("obtained", 0.0),
                                            max = mObj.optDouble("max", 100.0)
                                        )
                                    )
                                }
                            }
                            add(
                                Student(
                                    id = sObj.getString("id"),
                                    rollNo = sObj.optString("rollNo", ""),
                                    name = sObj.optString("name", ""),
                                    marks = marks
                                )
                            )
                        }
                    }
                    val attObj = obj.optJSONObject("attendance") ?: JSONObject()
                    val attendance = buildMap<String, Map<String, String>> {
                        val keys = attObj.keys()
                        while (keys.hasNext()) {
                            val dateKey = keys.next()
                            val dayObj = attObj.optJSONObject(dateKey) ?: continue
                            val dayMap = buildMap<String, String> {
                                val sKeys = dayObj.keys()
                                while (sKeys.hasNext()) {
                                    val sId = sKeys.next()
                                    put(sId, dayObj.optString(sId))
                                }
                            }
                            put(dateKey, dayMap)
                        }
                    }
                    add(
                        ClassRoom(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            sortOrder = obj.optLong("sortOrder", i.toLong()),
                            students = sortStudentsByRollNo(students),
                            attendance = attendance
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveOfflineClasses(context: Context, masterId: String, classes: List<ClassRoom>) {
        val arr = JSONArray()
        classes.forEach { cls ->
            val obj = JSONObject().apply {
                put("id", cls.id)
                put("name", cls.name)
                put("sortOrder", cls.sortOrder)
                put("students", JSONArray().apply {
                    cls.students.forEach { st ->
                        put(JSONObject().apply {
                            put("id", st.id)
                            put("rollNo", st.rollNo)
                            put("name", st.name)
                            put("marks", JSONArray().apply {
                                st.marks.forEach { m ->
                                    put(JSONObject().apply {
                                        put("id", m.id)
                                        put("subject", m.subject)
                                        put("obtained", m.obtained)
                                        put("max", m.max)
                                    })
                                }
                            })
                        })
                    }
                })
                put("attendance", JSONObject().apply {
                    cls.attendance.forEach { (dateKey, dayMap) ->
                        put(dateKey, JSONObject().apply {
                            dayMap.forEach { (sId, stVal) -> put(sId, stVal) }
                        })
                    }
                })
            }
            arr.put(obj)
        }
        prefs(context).edit().putString(offlineKey(masterId), arr.toString()).apply()
    }

    fun loadOfflineNotices(context: Context, masterId: String): List<NoticeItem> {
        val raw = prefs(context).getString(offlineNoticesKey(masterId), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        NoticeItem(
                            id = obj.getString("id"),
                            authorUid = obj.optString("authorUid", "local"),
                            authorName = obj.optString("authorName", "Principal"),
                            authorRole = UserRole.fromWire(obj.optString("authorRole", "principal")),
                            title = obj.optString("title", ""),
                            body = obj.optString("body", ""),
                            category = NoticeCategory.fromWire(obj.optString("category", "General")),
                            pinned = obj.optBoolean("pinned", false),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveOfflineNotices(context: Context, masterId: String, notices: List<NoticeItem>) {
        val arr = JSONArray()
        notices.forEach { n ->
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("authorUid", n.authorUid)
                put("authorName", n.authorName)
                put("authorRole", n.authorRole.wireValue)
                put("title", n.title)
                put("body", n.body)
                put("category", n.category.wireValue)
                put("pinned", n.pinned)
                put("createdAtMillis", n.createdAtMillis)
            })
        }
        prefs(context).edit().putString(offlineNoticesKey(masterId), arr.toString()).apply()
    }

    fun loadOfflineComplaints(context: Context, masterId: String): List<ComplaintItem> {
        val raw = prefs(context).getString(offlineComplaintsKey(masterId), null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val rep = obj.optLong("repliedAtMillis", -1L)
                    add(
                        ComplaintItem(
                            id = obj.getString("id"),
                            senderUid = obj.optString("senderUid", "local"),
                            senderName = obj.optString("senderName", "Student"),
                            senderRole = UserRole.fromWire(obj.optString("senderRole", "student")),
                            category = ComplaintCategory.fromWire(obj.optString("category", "Other")),
                            subject = obj.optString("subject", ""),
                            description = obj.optString("description", ""),
                            urgency = obj.optInt("urgency", 3).coerceIn(1, 5),
                            anonymous = obj.optBoolean("anonymous", false),
                            status = ComplaintStatus.fromWire(obj.optString("status", "Pending")),
                            principalReply = obj.optString("principalReply", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L),
                            repliedAtMillis = if (rep > 0L) rep else null
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveOfflineComplaints(context: Context, masterId: String, complaints: List<ComplaintItem>) {
        val arr = JSONArray()
        complaints.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("senderUid", c.senderUid)
                put("senderName", c.senderName)
                put("senderRole", c.senderRole.wireValue)
                put("category", c.category.wireValue)
                put("subject", c.subject)
                put("description", c.description)
                put("urgency", c.urgency)
                put("anonymous", c.anonymous)
                put("status", c.status.wireValue)
                put("principalReply", c.principalReply)
                put("createdAtMillis", c.createdAtMillis)
                put("repliedAtMillis", c.repliedAtMillis ?: -1L)
            })
        }
        prefs(context).edit().putString(offlineComplaintsKey(masterId), arr.toString()).apply()
    }
}
