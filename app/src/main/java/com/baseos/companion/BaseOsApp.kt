package com.baseos.companion

import android.app.Application
import com.baseos.companion.data.repository.BaseOsRepository

class BaseOsApp : Application() {
    lateinit var repository: BaseOsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = BaseOsRepository(this)
    }
}
