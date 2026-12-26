package com.alper.trashphotos

import android.app.Application
import com.alper.trashphotos.crash.CrashReporter
import com.alper.trashphotos.data.AppDatabase
import com.alper.trashphotos.data.StatsStore

class TrashApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReporter.install(this)
    }

    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val stats: StatsStore by lazy { StatsStore(this) }
}

