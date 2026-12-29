package com.listify.musicplayer

import android.app.Application
import com.listify.musicplayer.di.AppContainer
import com.listify.musicplayer.worker.WorkScheduler

class ListifyApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        WorkScheduler.schedulePeriodicJobs(this)
    }
}
