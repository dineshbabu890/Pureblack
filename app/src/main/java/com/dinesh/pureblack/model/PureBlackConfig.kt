package com.dinesh.pureblack.model

import org.json.JSONObject

data class PureBlackConfig(
    val luminanceThreshold: Float = DEFAULT_LUMINANCE_THRESHOLD,
    val saturationCap: Float = DEFAULT_SATURATION_CAP,
    val perAppModes: Map<String, AppMode> = emptyMap()
) {
    fun modeFor(packageName: String): AppMode = perAppModes[packageName] ?: AppMode.OFF

    fun toJsonString(): String {
        val root = JSONObject()
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("luminanceThreshold", luminanceThreshold.toDouble())
        root.put("saturationCap", saturationCap.toDouble())

        val appsObj = JSONObject()
        for ((pkg, mode) in perAppModes) {
            if (mode != AppMode.OFF) {
                appsObj.put(pkg, mode.id)
            }
        }
        root.put("apps", appsObj)
        return root.toString(2)
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val DEFAULT_LUMINANCE_THRESHOLD = 0.10f
        const val DEFAULT_SATURATION_CAP = 0.12f

        fun fromJsonString(json: String): PureBlackConfig {
            val root = JSONObject(json)
            val lum = root.optDouble("luminanceThreshold", DEFAULT_LUMINANCE_THRESHOLD.toDouble())
                .toFloat().coerceIn(0.01f, 0.30f)
            val sat = root.optDouble("saturationCap", DEFAULT_SATURATION_CAP.toDouble())
                .toFloat().coerceIn(0.00f, 0.40f)

            val map = linkedMapOf<String, AppMode>()
            val appsObj = root.optJSONObject("apps")
            if (appsObj != null) {
                val keys = appsObj.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next()
                    val mode = AppMode.fromId(appsObj.optInt(pkg, AppMode.OFF.id))
                    if (mode != AppMode.OFF) {
                        map[pkg] = mode
                    }
                }
            }
            return PureBlackConfig(
                luminanceThreshold = lum,
                saturationCap = sat,
                perAppModes = map
            )
        }
    }
}

data class ResolvedAppConfig(
    val mode: AppMode,
    val luminanceThreshold: Float,
    val saturationCap: Float
) {
    val isEnabled: Boolean get() = mode != AppMode.OFF

    companion object {
        /** Strict fail-closed default when config cannot be read. */
        val FAIL_CLOSED = ResolvedAppConfig(
            mode = AppMode.OFF,
            luminanceThreshold = PureBlackConfig.DEFAULT_LUMINANCE_THRESHOLD,
            saturationCap = PureBlackConfig.DEFAULT_SATURATION_CAP
        )
    }
}
