package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.model.LiquidGlassConfig
import com.example.model.PortalConfig
import com.example.model.UserRole
import com.example.model.generateDeviceLabel
import com.example.ui.theme.AppThemeMode

object PortalPreferences {
    private const val PREF_NAME = "smart_teacher_prefs"
    private const val KEY_DEVICE_ID = "teacher_device_id"
    private const val KEY_THEME_INDEX = "teacher-theme"
    private const val KEY_SELECTED_END = "selected_portal_end"
    private const val KEY_VERIFIED_CODE_PREFIX = "verified_code_"
    private const val KEY_RTDB_KEY = "web_rtdb_sync_key"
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

    fun loadThemeMode(context: Context): AppThemeMode {
        val idx = prefs(context).getInt(KEY_THEME_INDEX, 0)
        return AppThemeMode.entries.getOrElse(idx) { AppThemeMode.LIGHT }
    }

    fun saveThemeMode(context: Context, mode: AppThemeMode) {
        prefs(context).edit().putInt(KEY_THEME_INDEX, mode.ordinal).apply()
    }

    fun saveSelectedEnd(context: Context, role: UserRole) {
        prefs(context).edit().putString(KEY_SELECTED_END, role.wireValue).apply()
    }

    fun loadSelectedEnd(context: Context): UserRole {
        val raw = prefs(context).getString(KEY_SELECTED_END, null)
        return UserRole.fromWire(raw)
    }

    fun saveVerifiedCode(context: Context, email: String, code: String) {
        val norm = PortalConfig.normalizeEmail(email)
        if (norm.isNotEmpty() && PortalConfig.isValidSixDigitCode(code)) {
            prefs(context).edit().putString("$KEY_VERIFIED_CODE_PREFIX$norm", code).apply()
        }
    }

    fun loadVerifiedCode(context: Context, email: String?): String? {
        val norm = PortalConfig.normalizeEmail(email)
        if (norm.isEmpty()) return null
        val code = prefs(context).getString("$KEY_VERIFIED_CODE_PREFIX$norm", null)
        return code?.takeIf { PortalConfig.isValidSixDigitCode(it) }
    }

    fun clearVerifiedCode(context: Context, email: String?) {
        val norm = PortalConfig.normalizeEmail(email)
        if (norm.isNotEmpty()) {
            prefs(context).edit().remove("$KEY_VERIFIED_CODE_PREFIX$norm").apply()
        }
    }

    fun saveRtdbSyncKey(context: Context, key: String) {
        prefs(context).edit().putString(KEY_RTDB_KEY, key.trim()).apply()
    }

    fun loadRtdbSyncKey(context: Context): String {
        return prefs(context).getString(KEY_RTDB_KEY, null).orEmpty()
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
}
