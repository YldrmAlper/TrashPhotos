package com.alper.trashphotos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.alper.trashphotos.ui.MainViewModel
import com.alper.trashphotos.ui.TrashPhotosApp
import com.alper.trashphotos.ui.theme.TrashTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TrashTheme { TrashPhotosApp(vm) }
        }
    }
}

