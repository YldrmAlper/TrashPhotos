package com.alper.trashphotos.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.alper.trashphotos.data.SwipeScope
import com.alper.trashphotos.gallery.MediaAccess
import com.alper.trashphotos.gallery.Permissions
import kotlinx.coroutines.delay

private enum class Screen { HOME, SWIPE, BUCKETS, DUPLICATES, TRASH, STATS, SETTINGS }

@Composable
fun TrashPhotosApp(vm: MainViewModel) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(Permissions.status(context)) }
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var inForeground by remember { mutableStateOf(true) }
    var sessionStartMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = Permissions.status(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        access = Permissions.status(context)
        if (access != MediaAccess.NONE) vm.sync()
        sessionStartMs = System.currentTimeMillis()
        inForeground = true
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        inForeground = false
        val now = System.currentTimeMillis()
        vm.statsStore.addActiveTime(now - sessionStartMs)
        sessionStartMs = now
    }

    LaunchedEffect(inForeground) {
        while (inForeground) {
            delay(5_000)
            val now = System.currentTimeMillis()
            val delta = now - sessionStartMs
            if (delta > 0L) {
                vm.statsStore.addActiveTime(delta)
                sessionStartMs = now
            }
        }
    }

    LaunchedEffect(access) {
        if (access != MediaAccess.NONE) vm.sync()
    }

    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }

    Scaffold { padding ->
        val m = Modifier.padding(padding)
        if (access == MediaAccess.NONE) {
            PermissionScreen(
                onRequest = { permLauncher.launch(Permissions.required()) },
                onOpenSettings = { context.startActivity(Permissions.appSettingsIntent(context)) },
                modifier = m,
            )
        } else when (screen) {
            Screen.HOME -> HomeScreen(
                vm = vm,
                access = access,
                onStartSwipe = { filter ->
                    vm.setScope(null)
                    vm.selectSingleFilter(filter)
                    screen = Screen.SWIPE
                },
                onStartCandidates = {
                    vm.setScope(SwipeScope.Candidates)
                    vm.selectSingleFilter(null)
                    screen = Screen.SWIPE
                },
                onOpenBuckets = { screen = Screen.BUCKETS },
                onOpenDuplicates = { screen = Screen.DUPLICATES },
                onOpenTrash = { screen = Screen.TRASH },
                onOpenStats = { screen = Screen.STATS },
                onOpenSettings = { screen = Screen.SETTINGS },
                onFixAccess = { permLauncher.launch(Permissions.required()) },
                modifier = m,
            )
            Screen.BUCKETS -> BucketsScreen(
                vm = vm,
                onBack = { screen = Screen.HOME },
                onOpenSwipe = { screen = Screen.SWIPE },
                modifier = m,
            )
            Screen.SWIPE -> SwipeScreen(
                vm = vm,
                onBack = { screen = Screen.HOME },
                onOpenTrash = { screen = Screen.TRASH },
                modifier = m,
            )
            Screen.DUPLICATES -> DuplicatesScreen(
                vm = vm,
                onBack = { screen = Screen.HOME },
                onOpenTrash = { screen = Screen.TRASH },
                modifier = m,
            )
            Screen.TRASH -> TrashScreen(
                vm = vm,
                onBack = { screen = Screen.HOME },
                modifier = m,
            )
            Screen.STATS -> StatsScreen(
                vm = vm,
                onBack = { screen = Screen.HOME },
                modifier = m,
            )
            Screen.SETTINGS -> SettingsScreen(
                vm = vm,
                onBack = { screen = Screen.HOME },
                modifier = m,
            )
        }
    }
}

@Composable
private fun PermissionScreen(onRequest: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Galeri izni gerekli", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        Text(
            "Fotoğrafların sadece bu telefonda analiz edilir, hiçbir yere gönderilmez.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onRequest) { Text("İzin ver") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onOpenSettings) { Text("Uygulama ayarlarını aç") }
    }
}
