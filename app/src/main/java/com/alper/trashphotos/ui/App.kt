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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

private val TABS = setOf(Screen.HOME, Screen.DUPLICATES, Screen.BUCKETS, Screen.TRASH)

@Composable
fun TrashPhotosApp(vm: MainViewModel) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(Permissions.status(context)) }
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var trashFromSwipe by rememberSaveable { mutableStateOf(false) }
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

    fun openSwipe(asGrid: Boolean = false) {
        grid = asGrid
        screen = Screen.SWIPE
    }

    fun openTrash(fromSwipe: Boolean) {
        trashFromSwipe = fromSwipe
        screen = Screen.TRASH
    }

    fun back() {
        screen = if (screen == Screen.TRASH && trashFromSwipe) Screen.SWIPE else Screen.HOME
    }

    BackHandler(enabled = screen != Screen.HOME) { back() }

    Scaffold { padding ->
        val m = Modifier.padding(padding)
        if (access == MediaAccess.NONE) {
            PermissionScreen(
                onRequest = { permLauncher.launch(Permissions.required()) },
                onOpenSettings = { context.startActivity(Permissions.appSettingsIntent(context)) },
                modifier = m,
            )
            return@Scaffold
        }
        Column(m.fillMaxSize()) {
            val content = Modifier.weight(1f)
            when (screen) {
                Screen.HOME -> HomeScreen(
                    vm = vm,
                    access = access,
                    onStartSwipe = { filter ->
                        vm.setScope(null)
                        vm.selectSingleFilter(filter)
                        openSwipe()
                    },
                    onStartCandidates = {
                        vm.showAll(SwipeScope.Candidates)
                        openSwipe()
                    },
                    onStartAll = {
                        vm.showAll(null)
                        openSwipe()
                    },
                    onOpenStats = { screen = Screen.STATS },
                    onOpenSettings = { screen = Screen.SETTINGS },
                    onFixAccess = { permLauncher.launch(Permissions.required()) },
                    modifier = content,
                )
                Screen.SWIPE -> SwipeScreen(
                    vm = vm,
                    grid = grid,
                    onToggleGrid = { grid = !grid },
                    onBack = ::back,
                    onOpenTrash = { openTrash(fromSwipe = true) },
                    modifier = content,
                )
                Screen.BUCKETS -> BucketsScreen(vm = vm, onOpenSwipe = { openSwipe() }, modifier = content)
                Screen.DUPLICATES -> DuplicatesScreen(vm = vm, onOpenTrash = { openTrash(fromSwipe = false) }, modifier = content)
                Screen.TRASH -> TrashScreen(vm = vm, onBack = if (trashFromSwipe) ::back else null, modifier = content)
                Screen.STATS -> StatsScreen(vm = vm, onBack = ::back, modifier = content)
                Screen.SETTINGS -> SettingsScreen(vm = vm, onBack = ::back, modifier = content)
            }
            if (screen in TABS && !(screen == Screen.TRASH && trashFromSwipe)) {
                FloatingNav(
                    listOf(
                        NavItem(Glyphs.Cards, "Temizle", screen == Screen.HOME) { screen = Screen.HOME },
                        NavItem(Glyphs.Similar, "Benzerler", screen == Screen.DUPLICATES) { screen = Screen.DUPLICATES },
                        NavItem(Glyphs.Calendar, "Ay ve klasörler", screen == Screen.BUCKETS) { screen = Screen.BUCKETS },
                        NavItem(Glyphs.Trash, "Çöp", screen == Screen.TRASH) { openTrash(fromSwipe = false) },
                    ),
                    Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp, bottom = 12.dp),
                )
            }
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
        PillButton("İzin ver", onRequest)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onOpenSettings) { Text("Uygulama ayarlarını aç") }
    }
}
