package com.dinesh.pureblack.config

import android.content.Context
import android.os.SystemClock
import com.dinesh.pureblack.model.AppMode
import com.dinesh.pureblack.model.PureBlackConfig
import com.dinesh.pureblack.model.ResolvedAppConfig

/**
 * Lightweight, fail-closed config client executed inside hooked target processes.
 * Always defaults to ResolvedAppConfig.FAIL_CLOSED (AppMode.OFF) if the ContentProvider
 * cannot be reached, times out, or throws any exception on One UI 9.
 */
object RemoteConfigClient {

    private const val CACHE_TTL_MS = 2_000L

    @Volatile
    private var cachedConfig: ResolvedAppConfig = ResolvedAppConfig.FAIL_CLOSED

    @Volatile
    private var lastFetchElapsedMs: Long = 0L

    fun current(): ResolvedAppConfig = cachedConfig

    fun refreshIfStale(context: Context, packageName: String, force: Boolean = false): ResolvedAppConfig {
        val now = SystemClock.elapsedRealtime()
        if (!force && (now - lastFetchElapsedMs) < CACHE_TTL_MS) {
            return cachedConfig
        }
        lastFetchElapsedMs = now

        val fetched = queryViaProvider(context, packageName)
        cachedConfig = fetched
        return fetched
    }

    private fun queryViaProvider(context: Context, packageName: String): ResolvedAppConfig {
        val resolver = context.contentResolver ?: return ResolvedAppConfig.FAIL_CLOSED

        // Fast path: ContentResolver.call()
        runCatching {
            val bundle = resolver.call(
                PureBlackConfigProvider.BASE_URI,
                PureBlackConfigProvider.METHOD_GET_APP_CONFIG,
                packageName,
                null
            )
            if (bundle != null && bundle.containsKey(PureBlackConfigProvider.COL_MODE)) {
                return ResolvedAppConfig(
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
            }
        }

        // Secondary path: ContentResolver.query()
        return runCatching {
            resolver.query(
                PureBlackConfigProvider.appUri(packageName),
                null,
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use ResolvedAppConfig.FAIL_CLOSED
                val modeIdx = cursor.getColumnIndex(PureBlackConfigProvider.COL_MODE)
                val lumIdx = cursor.getColumnIndex(PureBlackConfigProvider.COL_LUMINANCE)
                val satIdx = cursor.getColumnIndex(PureBlackConfigProvider.COL_SATURATION)
                if (modeIdx < 0 || lumIdx < 0 || satIdx < 0) return@use ResolvedAppConfig.FAIL_CLOSED

                ResolvedAppConfig(
                    mode = AppMode.fromId(cursor.getInt(modeIdx)),
                    luminanceThreshold = cursor.getFloat(lumIdx),
                    saturationCap = cursor.getFloat(satIdx)
                )
            } ?: ResolvedAppConfig.FAIL_CLOSED
        }.getOrDefault(ResolvedAppConfig.FAIL_CLOSED)
    }
}
