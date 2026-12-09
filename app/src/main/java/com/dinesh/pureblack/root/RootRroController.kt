package com.dinesh.pureblack.root

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class RootEnvironment(val label: String) {
    KERNELSU("KernelSU (Persistent)"),
    TEMP_ROOT("Temp Root (su -c)"),
    NONE("No Root Detected")
}

data class RroStatus(
    val environment: RootEnvironment,
    val overlayInstalled: Boolean,
    val overlayEnabled: Boolean,
    val message: String
)

class RootRroController {

    suspend fun inspectStatus(): RroStatus = withContext(Dispatchers.IO) {
        val env = detectEnvironment()
        if (env == RootEnvironment.NONE) {
            return@withContext RroStatus(
                environment = env,
                overlayInstalled = false,
                overlayEnabled = false,
                message = "Grant root (KernelSU or Temp Root su) to toggle the System RRO."
            )
        }

        val listOut = runSu("cmd overlay list android 2>/dev/null | grep $OVERLAY_PKG || true")
        val installed = listOut.contains(OVERLAY_PKG)
        val enabled = listOut.contains("[x] $OVERLAY_PKG")

        val msg = when {
            !installed -> "RRO not mounted. Flash PureBlack-KSU.zip or install overlay APK."
            enabled -> "System RRO active (${env.label})."
            else -> "System RRO installed and ready (${env.label})."
        }

        RroStatus(
            environment = env,
            overlayInstalled = installed,
            overlayEnabled = enabled,
            message = msg
        )
    }

    suspend fun setOverlayEnabled(enable: Boolean): RroStatus = withContext(Dispatchers.IO) {
        val env = detectEnvironment()
        if (env == RootEnvironment.NONE) {
            return@withContext inspectStatus()
        }

        val action = if (enable) "enable" else "disable"
        val commands = buildString {
            if (env == RootEnvironment.KERNELSU) {
                append("mkdir -p /data/adb/pureblack && ")
                append("echo '${if (enable) "1" else "0"}' > /data/adb/pureblack/rro_enabled && ")
            }
            append("cmd overlay $action --user 0 $OVERLAY_PKG 2>/dev/null || cmd overlay $action $OVERLAY_PKG 2>/dev/null")
            if (enable) {
                append(" && (cmd overlay set-priority --user 0 $OVERLAY_PKG highest 2>/dev/null || true)")
            }
        }
        runSu(commands)
        inspectStatus()
    }

    private fun detectEnvironment(): RootEnvironment {
        val idOut = runSu("id")
        if (!idOut.contains("uid=0")) return RootEnvironment.NONE

        val ksuCheck = runSu("[ -d /data/adb/ksu ] || command -v ksud >/dev/null 2>&1 && echo KSU || echo TEMP")
        return if (ksuCheck.contains("KSU")) {
            RootEnvironment.KERNELSU
        } else {
            RootEnvironment.TEMP_ROOT
        }
    }

    private fun runSu(command: String): String {
        return runCatching {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            output.trim()
        }.getOrDefault("")
    }

    companion object {
        const val OVERLAY_PKG = "com.dinesh.pureblack.overlay"
    }
}
