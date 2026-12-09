package com.dinesh.pureblack

import android.app.Application
import android.content.SharedPreferences
import com.dinesh.pureblack.config.ConfigRepository
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

class PureBlackApp : Application() {

    override fun onCreate() {
        super.onCreate()
        XposedServiceHelper.registerListener(object : XposedServiceHelper.OnServiceListener {
            override fun onServiceBind(service: XposedService) {
                xposedService = service
                val prefs = runCatching { service.getRemotePreferences(REMOTE_GROUP) }.getOrNull()
                remotePrefs = prefs
                if (prefs != null) {
                    ConfigRepository(this@PureBlackApp).syncToRemote(prefs)
                }
            }

            override fun onServiceDied(service: XposedService) {
                xposedService = null
                remotePrefs = null
            }
        })
    }

    companion object {
        const val REMOTE_GROUP = "pureblack_config"

        @Volatile
        var xposedService: XposedService? = null
            private set

        @Volatile
        var remotePrefs: SharedPreferences? = null
            private set
    }
}
