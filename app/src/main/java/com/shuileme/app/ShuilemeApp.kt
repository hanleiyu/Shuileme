package com.shuileme.app

import android.app.Application
import com.shuileme.app.alarm.NotificationHelper

class ShuilemeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.ensureChannels(this)
        container.syncEngine.start()
    }
}
