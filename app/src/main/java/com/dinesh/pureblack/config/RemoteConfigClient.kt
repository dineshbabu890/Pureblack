package com.dinesh.pureblack.config

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.dinesh.pureblack.model.AppMode
import com.dinesh.pureblack.model.PureBlackConfig
import com.dinesh.pureblack.model.ResolvedAppConfig

object RemoteConfigClient {

    private const val CACHE_TTL_MS = 2_000L

    @Volatile
    private var cachedConfig: ResolvedAppConfig = ResolvedAppConfig.FAIL_CLOSED

    @Volatile
    private var remotePrefs: SharedPreferences? = null

    @Volatile
    private var lastFetchElapsedMs: Long = 0L

    private var changeListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    fun current(): ResolvedAppConfig = cachedConfig

    fun bindRemotePreferences(prefs: SharedPreferences?, packageName: String) {
        remotePrefs = prefs
        if (prefs == null) return

        readFromRemotePrefs(prefs, packageName)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, _ ->
            readFromRemotePrefs(sp, packageName)
        }
        changeListener = listener
        runCatching { prefs.registerOnSharedPreferenceChangeListener(listener) }
    }

    fun refreshIfStale(context: Context, packageName: String, force: Boolean = false): ResolvedAppConfig {
        val rp = remotePrefs
        if (rp != null) {
            if (force) readFromRemotePrefs(rp, packageName)
            return cachedConfig
        }

        val now = SystemClock.elapsedRealtime()
        if (!force && (now - lastFetchElapsedMs) < CACHE_TTL_MS) {
            return cachedConfig
        }
        lastFetchElapsedMs = now
        cachedConfig = queryViaProvider(context, packageName)
        return cachedConfig
    }

    private fun readFromRemotePrefs(prefs: SharedPreferences, packageName: String) {
        val raw = runCatching { prefs.getString(ConfigRepository.KEY_CONFIG_JSON, null) }.getOrNull()
        if (raw.isNullOrBlank()) {
            cachedConfig = ResolvedAppConfig.FAIL_CLOSED
            return
        }
        val parsed = runCatching { PureBlackConfig.fromJsonString(raw) }.getOrNull()
        if (parsed == null) {
            cachedConfig = ResolvedAppConfig.FAIL_CLOSED
            return
        }
        cachedConfig = ResolvedAppConfig(
            mode = parsed.modeFor(packageName),
            luminanceThreshold = parsed.luminanceThreshold,
            saturationCap = parsed.saturationCap
        )
    }

    private fun queryViaProvider(context: Context, packageName: String): ResolvedAppConfig {
        val resolver = context.contentResolver ?: return ResolvedAppConfig.FAIL_CLOSED
        return runCatching {
            val bundle = resolver.call(
                PureBlackConfigProvider.BASE_URI,
                PureBlackConfigProvider.METHOD_GET_APP_CONFIG,
                packageName,
                null
            ) ?: return@runCatching ResolvedAppConfig.FAIL_CLOSED

            ResolvedAppConfig(
                mode = AppMode.fromId(bundle.getInt(PureBlackConfigProvider.COL_MODE, AppMode.OFF.id)),
                luminanceThreshold = bundle.getFloat(
                    PureBlackConfigProvider.COL_LUMINANCE,
                    PureBlackConfig.DEFAULT_LUMINANCE_THRESHOLD
                ),
                saturationCap = bundle.getFloat(
                    PureBlackConfigProvider.COL_SATURATION,
                    PureBlackConfig.DEFAULT_SATURATION_CAP
                )
            )
        }.getOrDefault(ResolvedAppConfig.FAIL_CLOSED)
    }
}
