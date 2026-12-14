package com.tfassbender.bucketlist

import android.app.Application
import kotlinx.coroutines.launch

class BucketListApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.appScope.launch { container.auth.load() }
    }
}
