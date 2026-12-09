package com.dinesh.pureblack.config

import android.content.Context
import android.content.SharedPreferences
import com.dinesh.pureblack.PureBlackApp
import com.dinesh.pureblack.model.AppMode
import com.dinesh.pureblack.model.PureBlackConfig

class ConfigRepository(private val context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): PureBlackConfig {
        val raw = prefs.getString(KEY_CONFIG_JSON, null) ?: return PureBlackConfig()
        return runCatching { PureBlackConfig.fromJsonString(raw) }
            .getOrDefault(PureBlackConfig())
    }

    fun save(config: PureBlackConfig) {
        val json = config.toJsonString()
        prefs.edit().putString(KEY_CONFIG_JSON, json).apply()
        PureBlackApp.remotePrefs?.edit()?.putString(KEY_CONFIG_JSON, json)?.apply()
        context.contentResolver.notifyChange(PureBlackConfigProvider.BASE_URI, null)
    }

    fun syncToRemote(remotePrefs: SharedPreferences) {
        val json = load().toJsonString()
        remotePrefs.edit().putString(KEY_CONFIG_JSON, json).apply()
    }

    fun updateThresholds(luminanceThreshold: Float, saturationCap: Float): PureBlackConfig {
        val updated = load().copy(
            luminanceThreshold = luminanceThreshold.coerceIn(0.01f, 0.30f),
            saturationCap = saturationCap.coerceIn(0.00f, 0.65f)
        )
        save(updated)
        return updated
    }

    fun setAppMode(packageName: String, mode: AppMode): PureBlackConfig {
        val current = load()
        val mutable = current.perAppModes.toMutableMap()
        if (mode == AppMode.OFF) {
            mutable.remove(packageName)
        } else {
            mutable[packageName] = mode
        }
        val updated = current.copy(perAppModes = mutable)
        save(updated)
        return updated
    }

    companion object {
        private const val PREFS_NAME = "pureblack_config"
        const val KEY_CONFIG_JSON = "config_json"
    }
}
