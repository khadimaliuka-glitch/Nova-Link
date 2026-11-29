package com.novalink.app

import android.app.Application
import com.novalink.app.link.Notifier

class NovaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Core.init(this)
        Notifier.createChannels(this)
    }
}
