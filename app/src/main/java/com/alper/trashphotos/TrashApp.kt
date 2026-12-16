package com.alper.trashphotos

import android.app.Application
import com.alper.trashphotos.data.AppDatabase

class TrashApp : Application() {
    val db: AppDatabase by lazy { AppDatabase.create(this) }
}

