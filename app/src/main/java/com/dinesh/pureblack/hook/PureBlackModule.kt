package com.dinesh.pureblack.hook

import android.app.Application
import android.util.Log
import com.dinesh.pureblack.config.RemoteConfigClient
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

/**
 * Vector / libxposed API 101 module entry point for PureBlack.
 *
 * Design guarantees:
 * 1. Never hooks itself or system_server.
 * 2. Fails closed: RemoteConfigClient defaults to AppMode.OFF until ContentProvider responds.
 * 3. Installs protective hooks on UI background surfaces + Compose canvas solid fills only.
 */
class PureBlackModule : XposedModule() {

    @Volatile
    private var hookedPackage: String? = null

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, TAG, "Loaded in process=${param.processName} api=$apiVersion")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (!param.isFirstPackage) return
        val pkg = param.packageName
        if (pkg == SELF_PACKAGE || pkg == "android") return
        if (hookedPackage == pkg) return
        hookedPackage = pkg

        // Bootstrap fail-closed config fetch as soon as Application context exists
        installApplicationConfigBootstrap(pkg)

        // Install Layer 2 UI surface & Compose hooks (all fail-closed when mode == OFF)
        SurfaceHooks.install(this, pkg, param.classLoader)
        ComposeCanvasHooks.install(this, param.classLoader)
    }

    private fun installApplicationConfigBootstrap(pkg: String) {
        runCatching {
            val onCreate = Application::class.java.getDeclaredMethod("onCreate")
            hook(onCreate)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val app = chain.thisObject as? Application
                    if (app != null) {
                        RemoteConfigClient.refreshIfStale(app, pkg, force = true)
                    }
                    chain.proceed()
                }
        }.onFailure {
            log(Log.WARN, TAG, "Failed to hook Application.onCreate for $pkg", it)
        }
    }

    companion object {
        private const val TAG = "PureBlackHook"
        private const val SELF_PACKAGE = "com.dinesh.pureblack"
    }
}
