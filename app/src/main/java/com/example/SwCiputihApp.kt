package com.example

import android.app.Application
import com.example.di.AppContainer
import com.example.processing.VideoProcessingService
import com.example.selfhost.SelfHostService

class SwCiputihApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        VideoProcessingService.ensureChannel(this)
        SelfHostService.ensureChannel(this)
        container = AppContainer(this)
    }
}
