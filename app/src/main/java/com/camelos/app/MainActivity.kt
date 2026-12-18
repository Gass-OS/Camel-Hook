package com.camelos.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

object CamelNative {
    init { System.loadLibrary("camel_core") }
    external fun getRuntimeInfo(): String
    external fun dlCheck(path: String): String
    external fun initIpcProbe(sockPath: String): String
    external fun onSurfaceCreated(surface: android.view.Surface)
    external fun onTouchEvent(x: Int, y: Int)
    external fun onSurfaceDestroyed()
    external fun startAudio(pipePath: String): String
    external fun stopAudio()
}

private val NavyBg = Color(0xFF080B14)

class MainActivity : ComponentActivity() {
    companion object {
        @JvmStatic var hasBootedInProcess = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                val sw = java.io.StringWriter()
                e.printStackTrace(java.io.PrintWriter(sw))
                File("/sdcard/Download/camelos-crash.txt").writeText("Thread: ${t.name}\n$sw")
            }
            prevHandler?.uncaughtException(t, e)
        }
        val prefs = getSharedPreferences("camel_cfg", MODE_PRIVATE)
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val am = getSystemService(ACTIVITY_SERVICE) as? android.app.ActivityManager
                val exits = am?.getHistoricalProcessExitReasons(packageName, 0, 5).orEmpty()
                if (exits.isNotEmpty()) {
                    val sb = StringBuilder()
                    exits.forEach { ex ->
                        sb.append("reason=").append(ex.reason)
                            .append(" status=").append(ex.status)
                            .append(" desc=").append(ex.description)
                            .append(" rssKB=").append(ex.rss).append("\n")
                    }
                    File("/sdcard/Download/camelos-exit.txt").writeText(sb.toString())
                }
            }
        }
        CamelNative.getRuntimeInfo()

        setContent {
            val linuxEngine = remember { LinuxEngine(this@MainActivity) }
            val winEngine = remember { WindowsEngine(this@MainActivity) }
            val clipboard = LocalClipboardManager.current
            val scope = rememberCoroutineScope()

            var booted by remember { mutableStateOf(hasBootedInProcess) }
            var acceptedEula by remember { mutableStateOf(prefs.getBoolean("accepted_eula", false)) }
            var permsDone by remember { mutableStateOf(prefs.getBoolean("perms_done", false)) }
            var permRefresh by remember { mutableIntStateOf(0) }
            var wantBionicSetup by remember { mutableStateOf(true) }
            var wantGlibcSetup by remember { mutableStateOf(true) }

            var uiTheme by remember { mutableStateOf(prefs.getString("ui_theme", "slate")!!) }
            var uiFont by remember { mutableStateOf(prefs.getString("ui_font", "jakarta")!!) }
            var uiScale by remember { mutableFloatStateOf(prefs.getFloat("ui_scale", 1.0f)) }

            var screen by remember { mutableStateOf("menu") }
            var showExitDialog by remember { mutableStateOf(false) }
            var showEasyInstallPrompt by remember { mutableStateOf(false) }
            var activeTip by remember { mutableStateOf<TipInfo?>(null) }

            var isBusy by remember { mutableStateOf(false) }
            var installState by remember { mutableStateOf(InstallState()) }
            var linuxOutput by remember { mutableStateOf(linuxEngine.statusSummary()) }
            var winOutput by remember { mutableStateOf(winEngine.statusSummary()) }
            var wineLogText by remember { mutableStateOf(winEngine.readWineLog()) }
            var linuxCmd by remember { mutableStateOf("uname -a && cat /etc/os-release | head -n 2") }

            var translator by remember { mutableStateOf(prefs.getString("cpu", "FEX")!!) }
            var wineMode by remember { mutableStateOf(prefs.getString("wine_mode", "GLibC")!!) }
            var pendingWineMode by remember { mutableStateOf(wineMode) }
            var showWineChoice by remember { mutableStateOf(false) }
            var showWineDetails by remember { mutableStateOf(false) }

            var gfx by remember { mutableStateOf(prefs.getString("gfx", "KGSL Freedreno")!!) }
            var mesaVer by remember { mutableStateOf(prefs.getString("mesa_ver", "27.0")!!) }
            var autoGpu by remember { mutableStateOf(prefs.getBoolean("auto_gpu", true)) }
            var dxvkHud by remember { mutableStateOf(prefs.getBoolean("dxvk_hud", true)) }
            LaunchedEffect(Unit) {
                if (autoGpu && !prefs.contains("gfx_user_set")) {
                    val smart = detectSmartGpuPreset(this@MainActivity)
                    gfx = smart.recommendedGfx
                    prefs.edit().putString("gfx", gfx).apply()
                }
            }
            var gpuMode by remember {
                val raw = com.winlator.core.GpuAutoProfile.getMode(this@MainActivity)
                val norm = when (raw) {
                    "adreno_turnip", "virgl_zink", "llvmpipe" -> raw
                    else -> {
                        com.winlator.core.GpuAutoProfile.setMode(this@MainActivity, "adreno_turnip")
                        prefs.edit().putString("gfx", "KGSL Freedreno").apply()
                        gfx = "KGSL Freedreno"
                        "adreno_turnip"
                    }
                }
                mutableStateOf(norm)
            }
            val gpuDesc = remember(gpuMode) { com.winlator.core.GpuAutoProfile.describe(this@MainActivity) }
            var trackpad by remember { mutableStateOf(prefs.getBoolean("trackpad", true)) }
            var res by remember { mutableStateOf(prefs.getString("res", "Native")!!) }

            val initialProfs = remember { ProfileStore.load(this@MainActivity) }
            var profiles by remember { mutableStateOf(initialProfs.first) }
            var activeProfileId by remember { mutableStateOf(initialProfs.second) }

            val appendLinux: (String) -> Unit = { line ->
                runOnUiThread {
                    val next = if (linuxOutput.isEmpty()) line else "$linuxOutput\n$line"
                    linuxOutput = if (next.length > 16000) next.takeLast(16000) else next
                    if (installState.active) installState = updateInstallProgress(installState, line)
                }
            }
            val appendWin: (String) -> Unit = { line ->
                runOnUiThread {
                    val next = if (winOutput.isEmpty()) line else "$winOutput\n$line"
                    winOutput = if (next.length > 16000) next.takeLast(16000) else next
                    if (installState.active) installState = updateInstallProgress(installState, line)
                }
            }

            fun startEasyInstall(includeBionic: Boolean, includeGlibc: Boolean) {
                if (installState.active) { screen = "install"; return }
                screen = "install"
                isBusy = true
                installState = InstallState(active = true, overallPct = 5, statusLine = "STARTING EASY INSTALL...")
                scope.launch {
                    runCatching {
                        if (includeGlibc) linuxEngine.setupDebianDesktop(appendLinux)
                        if (includeBionic && !winEngine.isWineReady()) winEngine.setupBionicWinlator(appendWin)
                    }.onFailure { e ->
                        installState = installState.copy(error = e.message, statusLine = "ERROR: ${e.message}")
                    }
                    isBusy = false
                    installState = installState.copy(
                        active = false,
                        overallPct = if (installState.error == null) 100 else installState.overallPct,
                        done = installState.error == null,
                        stages = if (installState.error == null) installState.stages.map { it.first to 100 } else installState.stages,
                        statusLine = if (installState.error == null) "SETUP COMPLETE — READY TO LAUNCH!" else installState.statusLine
                    )
                }
            }

            fun applyProfile(p: LinuxProfile) {
                gfx = p.gfx
                mesaVer = p.mesaVer
                val modeId = when (p.gfx) {
                    "Zink Vulkan", "VirGL" -> "virgl_zink"
                    "LLVMpipe" -> "llvmpipe"
                    else -> "adreno_turnip"
                }
                gpuMode = modeId
                com.winlator.core.GpuAutoProfile.setMode(this@MainActivity, modeId)
                prefs.edit().putString("gfx", p.gfx).putString("mesa_ver", p.mesaVer).apply()
            }

            val pickWcp = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    isBusy = true; winOutput = "Importing package..."
                    scope.launch {
                        runCatching { winEngine.importWcp(uri, appendWin) }.onFailure { appendWin("ERR: $it") }
                        isBusy = false
                    }
                }
            }
            val pickExe = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    val exe = winEngine.copyExeFromUri(uri, "launch_app.exe")
                    if (exe != null) {
                        startActivity(Intent(this@MainActivity, com.winlator.XServerDisplayActivity::class.java)
                            .putExtra("bionic_cmd", exe.absolutePath))
                    }
                }
            }
            val pickDesktopExe = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                if (uri != null) {
                    isBusy = true
                    scope.launch {
                        try {
                            val destination = withContext(Dispatchers.IO) { winEngine.copyExeToWineDesktop(uri) }
                            appendWin("Imported to Wine Desktop: $destination")
                        } catch (e: Exception) {
                            appendWin("DESKTOP IMPORT ERROR: ${e.message}")
                        } finally { isBusy = false }
                    }
                }
            }

            val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
                    if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                        wineLogText = winEngine.readWineLog()
                        permRefresh++
                    }
                }
                lifecycleOwner.lifecycle.addObserver(obs)
                onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
            }

            BackHandler(enabled = booted) {
                if (!acceptedEula || !permsDone) showExitDialog = true
                else if (screen != "menu") screen = "menu"
                else showExitDialog = true
            }

            CamelThemeContainer(themeId = uiTheme, fontId = uiFont, uiScale = uiScale) {
                val pal = LocalCamelPalette.current
                Surface(Modifier.fillMaxSize(), color = pal.bgBottom) {
                    if (!booted) {
                        CamelSplash { hasBootedInProcess = true; booted = true }
                    } else if (!acceptedEula) {
                        WelcomeWizardScreen(
                            initialInstallBionic = wantBionicSetup,
                            initialInstallGlibc = wantGlibcSetup,
                            onContinue = { dist, b, g ->
                                wantBionicSetup = b; wantGlibcSetup = g
                                val updGfx = if (dist == "Kali Linux" && gfx == "KGSL Freedreno") "Zink Vulkan" else gfx
                                val updatedProfs = profiles.map { if (it.id == activeProfileId) it.copy(distro = dist, gfx = updGfx) else it }
                                profiles = updatedProfs
                                ProfileStore.save(this@MainActivity, updatedProfs, activeProfileId)
                                if (updGfx != gfx) { gfx = updGfx; prefs.edit().putString("gfx", updGfx).apply() }
                                prefs.edit().putBoolean("accepted_eula", true).apply()
                                acceptedEula = true
                            },
                            onExit = { finish() },
                            onTip = { activeTip = it }
                        )
                    } else if (!permsDone) {
                        PermissionsOnboardingScreen(
                            permRefresh = permRefresh,
                            onRefresh = { permRefresh++ },
                            onContinue = {
                                prefs.edit().putBoolean("perms_done", true).apply()
                                permsDone = true
                                if (wantGlibcSetup && (!linuxEngine.hasTrixie() || !linuxEngine.hasDesktop())) {
                                    startEasyInstall(wantBionicSetup, true)
                                } else {
                                    screen = if (linuxEngine.hasDesktop()) "hero" else "menu"
                                }
                            }
                        )
                    } else if (screen == "install") {
                        InstallProgressScreen(
                            installState = installState,
                            onStartEasyInstall = { startEasyInstall(wantBionicSetup, wantGlibcSetup) },
                            onOpenGames = { screen = "games" },
                            onOpenRadio = { screen = "radio" },
                            onOpenTv = { screen = "tv" },
                            onBackToMenu = { screen = "menu" },
                            onLaunchDesktop = { startActivity(Intent(this@MainActivity, DisplayActivity::class.java).putExtra("gfx", gfx).putExtra("wine_mode", "GLibC")) }
                        )
                    } else if (screen == "hero") {
                        ReadyHeroScreen(
                            activeGfx = gfx, activeMesa = mesaVer,
                            onLaunchDesktop = {
                                if (linuxEngine.hasTrixie() && linuxEngine.hasDesktop()) startActivity(Intent(this@MainActivity, DisplayActivity::class.java).putExtra("gfx", gfx).putExtra("wine_mode", "GLibC"))
                                else showEasyInstallPrompt = true
                            },
                            onTerminal = { screen = "linux" },
                            onWine = { wineLogText = winEngine.readWineLog(); screen = "windows" },
                            onGames = { screen = "games" },
                            onSettings = { screen = "settings" },
                            onMainMenu = { screen = "menu" }
                        )
                    } else if (screen == "linux") {
                        TerminalShellScreen(
                            linuxOutput = linuxOutput, linuxCmd = linuxCmd, isBusy = isBusy,
                            onCmdChange = { linuxCmd = it },
                            onRunCmd = { cmd ->
                                isBusy = true; linuxOutput = "$ $cmd"
                                scope.launch {
                                    runCatching { linuxEngine.runInProotStreaming(cmd, appendLinux) }.onFailure { appendLinux("ERROR: $it") }
                                    isBusy = false
                                }
                            },
                            onSetupDesktop = { startEasyInstall(false, true) },
                            onPickExe = { pickDesktopExe.launch(arrayOf("*/*")) },
                            wineReady = winEngine.isWineReady(),
                            onBack = { screen = "menu" }
                        )
                    } else if (screen == "container_cfg") {
                        LinuxContainerConfigScreen(
                            profiles = profiles, activeProfileId = activeProfileId,
                            debianInstalled = linuxEngine.hasTrixie() && linuxEngine.hasDesktop(),
                            onApplyProfile = { p -> applyProfile(p) },
                            onSaveProfiles = { list, act -> profiles = list; activeProfileId = act; ProfileStore.save(this@MainActivity, list, act) },
                            onInstallOrRepair = { startEasyInstall(false, true) },
                            onBack = { screen = "menu" },
                            onTip = { activeTip = it }
                        )
                    } else if (screen == "windows") {
                        val logScroll = rememberScrollState()
                        LaunchedEffect(winOutput) { logScroll.animateScrollTo(logScroll.maxValue) }
                        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                                Text("WINDOWS ENGINE (GLIBC / BIONIC)", color = pal.gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                OutlinedButton(onClick = { screen = "menu" }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) {
                                    Text("Back", color = pal.gold, maxLines = 1, softWrap = false)
                                }
                            }
                            Text(winEngine.statusSummary(), color = pal.green, fontSize = 12.sp)
                            Text(gpuDesc, color = pal.cyan, fontSize = 11.sp)
                            Button(
                                onClick = { startActivity(Intent(this@MainActivity, com.winlator.MainActivity::class.java)) },
                                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)
                            ) { Text("Launch Wine-Hub Gaming Engine", color = NavyBg, fontWeight = FontWeight.Bold) }
                            if (isBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = pal.gold, trackColor = pal.card)
                            Button(
                                enabled = !isBusy,
                                onClick = {
                                    isBusy = true; winOutput = "Setting up Winlator Bionic (Proton + FEX + DXVK)..."
                                    scope.launch {
                                        runCatching { winEngine.setupBionicWinlator(appendWin) }.onFailure { appendWin("ERROR: ${it.message}") }
                                        isBusy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)
                            ) { Text("Auto-Setup Winlator Bionic", color = NavyBg, fontWeight = FontWeight.Bold) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(enabled = !isBusy && winEngine.isWineReady(), onClick = { startActivity(Intent(this@MainActivity, com.winlator.XServerDisplayActivity::class.java).putExtra("bionic_cmd", "desktop")) }, modifier = Modifier.weight(1.2f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("Win Desktop", color = pal.green, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                                Button(enabled = !isBusy && winEngine.isWineReady(), onClick = { pickExe.launch(arrayOf("*/*")) }, modifier = Modifier.weight(0.9f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("Run .EXE", color = Color.White, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                                Button(enabled = !isBusy && winEngine.isWineReady(), onClick = { startActivity(Intent(this@MainActivity, com.winlator.XServerDisplayActivity::class.java).putExtra("bionic_cmd", "winecfg")) }, modifier = Modifier.weight(0.9f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("WineCfg", color = Color.White, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                                OutlinedButton(onClick = { wineLogText = winEngine.readWineLog(); clipboard.setText(AnnotatedString("$winOutput\n$wineLogText")) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Copy", color = pal.gold, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                            }
                            OutlinedButton(enabled = !isBusy && winEngine.isWineReady(), onClick = { pickDesktopExe.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = pal.gold)) { Text("Import to Wine Desktop") }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(enabled = !isBusy && winEngine.isWineReady(), onClick = { startActivity(Intent(this@MainActivity, com.winlator.XServerDisplayActivity::class.java).putExtra("bionic_cmd", "C:\\opt\\apps\\TestD3D.exe")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("Test DX9", color = pal.gold, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                                Button(enabled = !isBusy && winEngine.isWineReady(), onClick = { startActivity(Intent(this@MainActivity, com.winlator.XServerDisplayActivity::class.java).putExtra("bionic_cmd", "C:\\opt\\apps\\AIO-Graphics-Test-64bit.exe")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("Test DX11/12", color = pal.gold, maxLines = 1, softWrap = false, fontSize = 11.sp) }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(enabled = !isBusy, onClick = { pickWcp.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) { Text("Import .WCP", color = Color.White, fontSize = 11.sp) }
                                OutlinedButton(onClick = { wineLogText = winEngine.readWineLog(); winOutput = wineLogText }, modifier = Modifier.weight(1f)) { Text("Refresh wine.log", color = pal.gold, fontSize = 11.sp) }
                            }
                            Card(Modifier.fillMaxWidth().weight(1f), colors = CardDefaults.cardColors(containerColor = pal.card)) {
                                SelectionContainer { Text(winOutput, color = Color.LightGray, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxSize().padding(12.dp).verticalScroll(logScroll)) }
                            }
                        }
                    } else if (screen == "gui_tools") {
                        GuiToolsInstallerScreen(linuxEngine = linuxEngine, onSetupDebian = { startEasyInstall(wantBionicSetup, true) }, onBack = { screen = "menu" }, onTip = { activeTip = it })
                    } else if (screen == "music") {
                        CamelMusicPlayerScreen(onBack = { screen = "menu" })
                    } else if (screen == "kasserine_stories") {
                        KasserineStoriesWebViewScreen(onBack = { screen = "games" })
                    } else if (screen == "games") {
                        CamelGamesScreen(onBack = { screen = "menu" }, onOpenKasserineStories = { screen = "kasserine_stories" }, onTip = { activeTip = it })
                    } else if (screen == "radio" || screen == "tv") {
                        CamelMediaScreen(app = screen, onBack = { screen = "menu" })
                    } else if (screen == "about") {
                        AboutDeveloperScreen(onBack = { screen = "menu" }, onOpenEula = { acceptedEula = false }, onOpenPerms = { permsDone = false })
                    } else if (screen == "settings") {
                        SettingsConfigScreen(
                            themeId = uiTheme, fontId = uiFont, uiScale = uiScale, trackpad = trackpad, res = res,
                            gfx = gfx, mesaVer = mesaVer, autoGpu = autoGpu, dxvkHud = dxvkHud,
                            onChangeTheme = { uiTheme = it; prefs.edit().putString("ui_theme", it).apply() },
                            onChangeFont = { uiFont = it; prefs.edit().putString("ui_font", it).apply() },
                            onChangeScale = { uiScale = it; prefs.edit().putFloat("ui_scale", it).apply() },
                            onChangeTrackpad = { trackpad = it; prefs.edit().putBoolean("trackpad", it).apply() },
                            onChangeRes = { res = it; prefs.edit().putString("res", it).apply() },
                            onChangeGfx = { g, m ->
                                gfx = g; mesaVer = m
                                prefs.edit().putString("gfx", g).putString("mesa_ver", m).putBoolean("gfx_user_set", true).apply()
                            },
                            onToggleAutoGpu = { autoGpu = it; prefs.edit().putBoolean("auto_gpu", it).apply() },
                            onToggleDxvkHud = { dxvkHud = it; prefs.edit().putBoolean("dxvk_hud", it).apply() },
                            onAbout = { screen = "about" }, onPermissions = { permsDone = false }, onAgreement = { acceptedEula = false },
                            onResetSystem = {
                                scope.launch(Dispatchers.IO) {
                                    linuxEngine.stopDesktop(); linuxEngine.rootfsDir.deleteRecursively(); prefs.edit().clear().apply()
                                    withContext(Dispatchers.Main) { acceptedEula = false; permsDone = false; screen = "menu" }
                                }
                            },
                            onBack = { screen = "menu" }, onTip = { activeTip = it }
                        )
                    } else {
                        MainMenuGridScreen(
                            installState = installState,
                            debianReady = linuxEngine.hasTrixie() && linuxEngine.hasDesktop(),
                            onTerminal = { screen = "linux" },
                            onDesktop = { if (linuxEngine.hasTrixie() && linuxEngine.hasDesktop()) startActivity(Intent(this@MainActivity, DisplayActivity::class.java).putExtra("gfx", gfx).putExtra("wine_mode", "GLibC")) else showEasyInstallPrompt = true },
                            onContainerConfig = { screen = "container_cfg" },
                            onWineConfig = { wineLogText = winEngine.readWineLog(); screen = "windows" },
                            onTv = { screen = "tv" }, onRadio = { screen = "radio" }, onGames = { screen = "games" }, onGuiTools = { screen = "gui_tools" }, onMusic = { screen = "music" }, onSettings = { screen = "settings" },
                            onOpenInstall = { screen = "install" }, onOpenHero = { screen = "hero" }, onTip = { activeTip = it }
                        )
                    }

                    CamelTipDialog(activeTip) { activeTip = null }

                    if (showEasyInstallPrompt) {
                        AlertDialog(
                            onDismissRequest = { showEasyInstallPrompt = false }, containerColor = pal.panel, titleContentColor = pal.gold,
                            title = { Text("Install Debian XFCE4 Desktop?") },
                            text = { Text("Debian Trixie XFCE4 is not installed yet. Start 1-Click Easy Install now? You can play games, listen to Radio, or watch TV while it installs!", color = pal.textMain) },
                            confirmButton = { TextButton(onClick = { showEasyInstallPrompt = false; startEasyInstall(wantBionicSetup, true) }) { Text("EASY INSTALL", color = pal.gold, fontWeight = FontWeight.Bold) } },
                            dismissButton = { TextButton(onClick = { showEasyInstallPrompt = false }) { Text("CANCEL", color = pal.textDim) } }
                        )
                    }

                    if (showWineChoice) {
                        AlertDialog(
                            onDismissRequest = { showWineChoice = false }, containerColor = pal.panel, titleContentColor = pal.gold,
                            title = { Text("Choose Windows Environment") },
                            text = { Text("Select ONE Wine environment for this Debian session. Bionic and GLibC must not run together.", color = pal.textMain) },
                            confirmButton = {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(onClick = { pendingWineMode = "GLibC"; showWineChoice = false; showWineDetails = true }) { Text("GLibC", color = pal.gold) }
                                    TextButton(onClick = { pendingWineMode = "Bionic"; showWineChoice = false; showWineDetails = true }) { Text("Bionic", color = pal.gold) }
                                }
                            },
                            dismissButton = { TextButton(onClick = { showWineChoice = false }) { Text("Cancel", color = pal.textDim) } }
                        )
                    }

                    if (showWineDetails) {
                        val glibc = pendingWineMode == "GLibC"
                        AlertDialog(
                            onDismissRequest = { showWineDetails = false }, containerColor = pal.panel, titleContentColor = pal.gold,
                            title = { Text(if (glibc) "GLibC — Debian Wine" else "Bionic — Android Wine") },
                            text = {
                                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (glibc) "Uses Debian's GNU C Library (glibc), Hangover 11.16 Wine + DXVK 2.4.1 / VKD3D 3.0b inside XFCE4." else "Uses Android's Bionic C Library and Camel Hook's Proton ARM64EC runtime separately from Debian.", color = pal.textMain, fontSize = 12.sp)
                                    Text(if (glibc) "STATUS: WORKING (OPENGL + DX8-12)" else "STATUS: EXPERIMENTAL", color = if (glibc) pal.green else pal.gold, fontWeight = FontWeight.Bold)
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    wineMode = pendingWineMode; prefs.edit().putString("wine_mode", wineMode).apply(); showWineDetails = false
                                    startActivity(Intent(this@MainActivity, DisplayActivity::class.java).putExtra("gfx", gfx).putExtra("wine_mode", wineMode))
                                }) { Text("Confirm & Start XFCE4", color = pal.gold, fontWeight = FontWeight.Bold) }
                            },
                            dismissButton = { TextButton(onClick = { showWineDetails = false; showWineChoice = true }) { Text("Back", color = pal.textDim) } }
                        )
                    }

                    if (showExitDialog) {
                        AlertDialog(
                            onDismissRequest = { showExitDialog = false }, containerColor = pal.panel, titleContentColor = pal.gold,
                            title = { Text("Exit CAMEL HOOK?") }, text = { Text("Close Camel Hook?", color = pal.textMain) },
                            confirmButton = { TextButton(onClick = { finish() }) { Text("Exit", color = pal.gold) } },
                            dismissButton = { TextButton(onClick = { showExitDialog = false }) { Text("Cancel", color = pal.textDim) } }
                        )
                    }
                }
            }
        }
    }
}
