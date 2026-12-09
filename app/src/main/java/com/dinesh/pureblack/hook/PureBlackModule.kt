package com.dinesh.pureblack.hook

import android.app.Application
import android.util.Log
import com.dinesh.pureblack.PureBlackApp
import com.dinesh.pureblack.config.RemoteConfigClient
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam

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

        val remote = runCatching { getRemotePreferences(PureBlackApp.REMOTE_GROUP) }.getOrNull()
        RemoteConfigClient.bindRemotePreferences(remote, pkg)
        log(Log.INFO, TAG, "Attached pkg=$pkg remotePrefs=${remote != null} mode=${RemoteConfigClient.current().mode}")

        installApplicationConfigBootstrap(pkg)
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
        }
    }

    companion object {
        private const val TAG = "PureBlackHook"
        private const val SELF_PACKAGE = "com.dinesh.pureblack"
    }
}
