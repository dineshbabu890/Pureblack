package com.dinesh.pureblack.model

import android.content.pm.ApplicationInfo
import android.os.Build

/**
 * Default safety exclusions for apps whose visual fidelity depends on calibrated
 * viewfinders, color grading, or full-screen GPU surfaces (games, camera, gallery).
 */
object AppExclusionRules {

    private val excludedExactPackages = setOf(
        "com.dinesh.pureblack",
        "com.sec.android.app.camera",
        "com.sec.android.gallery3d",
        "com.samsung.android.app.raw",
        "com.samsung.android.app.cameraassistant",
        "com.google.android.apps.photos",
        "com.google.android.GoogleCamera",
        "com.adobe.lrmobile",
        "com.niksoftware.snapseed",
        "com.android.systemui"
    )

    private val excludedKeywords = listOf(
        ".camera",
        ".gallery",
        ".photos",
        "expert_raw",
        "lightroom"
    )

    fun isDefaultExcluded(info: ApplicationInfo): Boolean {
        val pkg = info.packageName
        if (pkg in excludedExactPackages) return true

        val lower = pkg.lowercase()
        if (excludedKeywords.any { lower.contains(it) }) return true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            info.category == ApplicationInfo.CATEGORY_GAME
        ) {
            return true
        }

        @Suppress("DEPRECATION")
        if ((info.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return true
        }

        return false
    }
}
