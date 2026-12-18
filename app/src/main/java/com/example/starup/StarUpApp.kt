package com.example.starup

import android.app.Application
import com.example.starup.data.AppContainer

class StarUpApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
