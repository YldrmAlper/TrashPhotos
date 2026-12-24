package com.alper.trashphotos

import android.app.Application
import com.alper.trashphotos.data.AppDatabase
import com.alper.trashphotos.data.StatsStore

class TrashApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.create(this) }
    val stats: StatsStore by lazy { StatsStore(this) }
}

