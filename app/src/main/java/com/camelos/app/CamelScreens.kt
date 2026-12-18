package com.camelos.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream

data class DistroCardMeta(val id: String, val title: String, val verticalLabel: String, val sub: String, val desc: String, val available: Boolean)

val CamelDistros = listOf(
    DistroCardMeta("Debian 13 Trixie", "Debian 13", "debian", "Debian 13 arm64", "Debian 13 Trixie ARM64 brings full desktop Linux with Freedreno KGSL, Zink, Hangover Wine, and 50+ GUI tools.", true),
    DistroCardMeta("Ubuntu 26.04", "ubuntu", "ubuntu", "Ubuntu arm64", "Ubuntu PRoot ARM64 brings the power of Ubuntu Linux to Android for development, desktop apps, and everyday Linux tasks.", true),
    DistroCardMeta("Kali Linux", "kali linux", "kali linux", "Kali Rolling arm64", "Kali Linux ARM64 (kali-rolling repo) powered by Zink Vulkan or LLVMpipe for security testing & desktop workflows.", true),
    DistroCardMeta("ArchLinux", "archlinux", "archlinux", "Arch arm64", "Arch Linux ARM64 container support is coming soon! Stay tuned for a future Camel Hook update.", false)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DistroAccordionCarousel(
    selectedDistro: String,
    onSelectDistro: (String) -> Unit,
    onTip: (TipInfo) -> Unit
) {
    val pal = LocalCamelPalette.current
    var soonNotice by remember { mutableStateOf<String?>(null) }
    val activeMeta = CamelDistros.firstOrNull { it.id == selectedDistro } ?: CamelDistros[0]
    val activeIdx = CamelDistros.indexOf(activeMeta).coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().height(168.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CamelDistros.forEach { d ->
                val sel = d.id == activeMeta.id
                val wAnim by animateFloatAsState(if (sel) 2.35f else 0.72f, label = "distroW")
                Column(
                    Modifier
                        .weight(wAnim)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) pal.tileBg else pal.card)
                        .border(if (sel) 1.8.dp else 1.dp, if (sel) pal.gold else pal.border, RoundedCornerShape(12.dp))
                        .combinedClickable(
                            onClick = {
                                if (d.available) { onSelectDistro(d.id); soonNotice = null }
                                else soonNotice = "${d.title} is coming soon! Choose Debian, Ubuntu, or Kali Linux."
                            },
                            onLongClick = { onTip(TipInfo(d.title, d.desc)) }
                        )
                        .padding(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (sel) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DistroLogoIcon(d.id, Modifier.size(72.dp))
                        }
                        Text(d.title, color = pal.textMain, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(pal.panel).padding(vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(d.sub, color = pal.gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        DistroLogoIcon(d.id, Modifier.size(28.dp))
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                d.verticalLabel,
                                color = if (d.available) pal.textMain else pal.textDim,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.requiredWidth(120.dp).rotate(-90f)
                            )
                        }
                        if (!d.available) Text("SOON", color = pal.gold, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Indicator dots
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            CamelDistros.forEachIndexed { idx, _ ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (idx == activeIdx) 9.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (idx == activeIdx) pal.gold else pal.textDim.copy(alpha = 0.45f))
                )
            }
        }

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(10.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(activeMeta.desc, color = pal.textMain, fontSize = 11.sp, lineHeight = 15.sp)
            if (activeMeta.id == "Kali Linux") {
                Text("Note: Kali Linux runs with Zink Vulkan or LLVMpipe.", color = pal.cyan, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
            }
            if (soonNotice != null) Text(soonNotice!!, color = pal.gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

data class InstallState(
    val active: Boolean = false,
    val overallPct: Int = 0,
    val statusLine: String = "READY — ALL ENGINES STANDBY",
    val stages: List<Pair<String, Int>> = listOf(
        "INSTALL BASE AND CONFIG" to 0,
        "INSTALL LINUX BASE OS" to 0,
        "INSTALL DESKTOP ENV (XFCE4)" to 0,
        "INSTALL MESA KGSL & ICONS" to 0,
        "INSTALL WINE GLIBC (HANGOVER)" to 0,
        "INSTALL WINE BIONIC RUNTIME" to 0,
        "INSTALL CORE CAMEL OS" to 0,
        "INSTALL POST SETUP OS" to 0
    ),
    val logs: List<String> = emptyList(),
    val done: Boolean = false,
    val error: String? = null
)

fun updateInstallProgress(cur: InstallState, line: String): InstallState {
    val l = line.lowercase()
    val s = cur.stages.toMap().toMutableMap()
    fun bump(key: String, pct: Int) {
        val prev = s[key] ?: 0
        if (pct > prev) s[key] = pct.coerceIn(0, 100)
    }
    when {
        "preparing debian" in l || "fetching debian" in l || "token" in l -> bump("INSTALL BASE AND CONFIG", 65)
        "layer 1" in l || "bundled debian" in l -> { bump("INSTALL BASE AND CONFIG", 100); bump("INSTALL LINUX BASE OS", 40) }
        "layer 2" in l || "extract exit=0" in l -> bump("INSTALL LINUX BASE OS", 85)
        "apt-get update" in l || "apt update" in l -> { bump("INSTALL LINUX BASE OS", 100); bump("INSTALL DESKTOP ENV (XFCE4)", 25) }
        "xfce4" in l || "unpacking xfce" in l || "setting up xfce" in l -> bump("INSTALL DESKTOP ENV (XFCE4)", 70)
        "qogir" in l || "kali" in l || "comic" in l || "papirus" in l || "mesa" in l -> {
            bump("INSTALL DESKTOP ENV (XFCE4)", 100)
            bump("INSTALL MESA KGSL & ICONS", 75)
        }
        "hangover" in l || "wine" in l -> {
            bump("INSTALL MESA KGSL & ICONS", 100)
            bump("INSTALL WINE GLIBC (HANGOVER)", 70)
        }
        "proton" in l || "fexcore" in l || "dxvk" in l || "vkd3d" in l -> bump("INSTALL WINE BIONIC RUNTIME", 75)
        "core" in l || "bundled mesa" in l || "installed." in l -> {
            bump("INSTALL MESA KGSL & ICONS", 100)
            bump("INSTALL CORE CAMEL OS", 90)
        }
        "ready:" in l || "exit 0" in l || "setup complete" in l -> s.keys.forEach { bump(it, 100) }
        else -> {
            val activeKey = s.entries.firstOrNull { it.value in 1..95 }?.key ?: "INSTALL BASE AND CONFIG"
            bump(activeKey, (s[activeKey] ?: 10) + 2)
        }
    }
    val ordered = cur.stages.map { it.first to (s[it.first] ?: 0) }
    val avg = (ordered.sumOf { it.second } / ordered.size.coerceAtLeast(1)).coerceIn(0, 100)
    return cur.copy(overallPct = avg, statusLine = line.take(58), stages = ordered, logs = (cur.logs + line).takeLast(140))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeWizardScreen(
    initialInstallBionic: Boolean,
    initialInstallGlibc: Boolean,
    onContinue: (selectedDistro: String, installBionic: Boolean, installGlibc: Boolean) -> Unit,
    onExit: () -> Unit,
    onTip: (TipInfo) -> Unit
) {
    val pal = LocalCamelPalette.current
    var checked by remember { mutableStateOf(false) }
    var showFullLicense by remember { mutableStateOf(false) }
    var selectedDistro by remember { mutableStateOf("Debian 13 Trixie") }
    var installBionic by remember { mutableStateOf(initialInstallBionic) }
    var installGlibc by remember { mutableStateOf(initialInstallGlibc) }
    var notice by remember { mutableStateOf<String?>(null) }

    CamelChromeShell(
        title = "WELCOME TO CAMEL HOOK",
        subtitle = "THE ULTIMATE 3-IN-1 OS EXPERIENCE • LONG-PRESS ITEMS FOR HELP",
        statusText = "FIRST-TIME SETUP & USER AGREEMENT"
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.card)
                    .border(1.dp, pal.border, RoundedCornerShape(10.dp)).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(R.drawable.camel_hook_logo), contentDescription = "Camel Hook",
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Hello, User!", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        "Your all-in-one Linux environment, built for freedom, performance and control. Experience Linux on Android with Freedreno/Turnip acceleration, XFCE4 desktop, and Windows Bionic/GLibC support.",
                        color = pal.textMain, fontSize = 11.sp, lineHeight = 15.sp
                    )
                }
            }

            Text("1. DISCLAIMER & USER RESPONSIBILITY", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.tileBg.copy(alpha = 0.35f))
                    .border(1.dp, pal.border, RoundedCornerShape(8.dp))
                    .combinedClickable(
                        onClick = { showFullLicense = true },
                        onLongClick = { onTip(TipInfo("User Agreement", "Tap to read the full Camel Hook EULA and third-party open-source licenses.")) }
                    ).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "CAMEL HOOK (0.1-Alpha) by Aymen Gharsalli (Gass-OS) provides access to Debian GNU/Linux and Windows compatibility runtimes locally on your device, provided \"AS IS\" without warranty. You accept full responsibility for apps, packages, and activities inside your containers.",
                    color = pal.textMain, fontSize = 11.sp, lineHeight = 15.sp
                )
                Text("Tap here to read full Licenses & Privacy terms →", color = pal.gold, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.card)
                    .clickable { checked = !checked }.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = { checked = it })
                Text("I accept the User Agreement & Open-Source Licenses", color = pal.textMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            Text("2. CHOOSE A LINUX DISTRIBUTION BASE (GLIBC)", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple("debian", "DEBIAN 13\nTRIXIE", true),
                    Triple("ubuntu", "UBUNTU\n26.04", false),
                    Triple("kali", "KALI\nROOTLESS", false),
                    Triple("arch", "ARCH\nLINUX", false)
                ).forEach { (id, label, ready) ->
                    val sel = selectedDistro == id
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                            .background(if (sel) pal.tileBg else pal.card)
                            .border(1.5.dp, if (sel) pal.gold else pal.border, RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = {
                                    if (ready) { selectedDistro = id; notice = null }
                                    else notice = "${label.replace("\n", " ")} is coming soon! Debian 13 Trixie is active in this release."
                                },
                                onLongClick = { onTip(TipInfo(label.replace("\n", " "), if (ready) "Debian 13 Trixie ARM64 is the active GLibC rootfs." else "Scheduled for a future update.")) }
                            ).padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(Modifier.fillMaxWidth()) {
                            DistroLogoIcon(id, Modifier.size(36.dp).align(Alignment.Center))
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (ready) pal.green else pal.gold).align(Alignment.TopEnd))
                        }
                        Text(label, color = if (ready) pal.textMain else pal.textDim, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
                        if (!ready) Text("SOON", color = pal.gold, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (notice != null) Text(notice!!, color = pal.gold, fontSize = 11.sp)

            Text("3. SELECT A WINDOWS ENGINE (BIONIC / GLIBC)", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            listOf(
                Triple("Wine: Bionic Environment", "Run Windows apps & games on native Android Bionic + Turnip/DXVK/VKD3D 3.0b.", installBionic to { installBionic = !installBionic }),
                Triple("Wine: Glibc Environment", "Run Windows apps & games inside Debian GLibC with Hangover Wine + Freedreno.", installGlibc to { installGlibc = !installGlibc })
            ).forEach { (title, desc, statePair) ->
                val (enabled, toggle) = statePair
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.card)
                        .border(1.dp, if (enabled) pal.green else pal.border, RoundedCornerShape(8.dp))
                        .combinedClickable(onClick = toggle, onLongClick = { onTip(TipInfo(title, "$desc\n\nGreen = Install. Red = Skip.")) })
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WineGlassesIcon(Modifier.size(38.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(desc, color = pal.textDim, fontSize = 10.sp, lineHeight = 13.sp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(if (enabled) pal.green else pal.red))
                        Text(if (enabled) "INSTALL" else "SKIP", color = if (enabled) pal.green else pal.red, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onExit, modifier = Modifier.weight(1f)) { Text("DECLINE", color = pal.textDim, fontSize = 12.sp) }
            Button(enabled = checked, onClick = { onContinue(selectedDistro, installBionic, installGlibc) }, modifier = Modifier.weight(1.6f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                Text("CONTINUE →", color = Color(0xFF0A1017), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
    }

    if (showFullLicense) {
        AlertDialog(
            onDismissRequest = { showFullLicense = false }, containerColor = pal.panel, titleContentColor = pal.gold,
            title = { Text("CONDITIONS D'UTILISATION & LICENSES") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Developer: Aymen Gharsalli (Gass-OS) • Camel Hook 0.1-Alpha", color = pal.cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("1. Provided \"AS IS\" without warranty. You are solely responsible for packages, Windows software, and streams you execute locally.", color = pal.textMain, fontSize = 12.sp)
                    Text("2. Privacy: All containers run locally on your device. No personal telemetry is collected. Internet is used only for apt repositories, Wine addons, GitHub releases, or Radio/TV streams.", color = pal.textMain, fontSize = 12.sp)
                    Text("3. Third-Party Open-Source Components (GPL/LGPL/MIT/Apache-2.0/BSD): Debian GNU/Linux, XFCE4, Mesa (Freedreno/Turnip/Zink/LLVMpipe), PRoot, Termux:X11 (Lorie), Wine & Hangover, Box64, FEX-Emu, DXVK, VKD3D-Proton, PulseAudio, Papirus Icons, Qogir, Kali Themes, Winlator.", color = pal.textMain, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { checked = true; showFullLicense = false }) { Text("ACCEPT & CLOSE", color = pal.gold, fontWeight = FontWeight.Bold) } }
        )
    }
}

@Composable
fun PermissionsOnboardingScreen(permRefresh: Int, onRefresh: () -> Unit, onContinue: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    val hasStorage = remember(permRefresh) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }
    val hasNotif = remember(permRefresh) {
        if (Build.VERSION.SDK_INT >= 33) ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED else true
    }
    val hasBattery = remember(permRefresh) {
        (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isIgnoringBatteryOptimizations(ctx.packageName) == true
    }
    val hasInstallApps = remember(permRefresh) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.packageManager.canRequestPackageInstalls() else true
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefresh() }
    val storageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onRefresh() }

    CamelChromeShell(title = "CAMEL HOOK PERMISSIONS", subtitle = "ENABLE RECOMMENDED ANDROID ACCESS FOR STORAGE, AUDIO & GAMES", statusText = "SYSTEM PERMISSIONS CHECK") {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            @Composable
            fun PermCard(title: String, desc: String, granted: Boolean, onAllow: () -> Unit) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.card)
                        .border(1.dp, if (granted) pal.green else pal.border, RoundedCornerShape(8.dp)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(desc, color = pal.textDim, fontSize = 11.sp)
                    }
                    if (granted) Text("GRANTED", color = pal.green, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    else Button(onClick = onAllow, colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                        Text("ALLOW", color = Color(0xFF0A1017), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }
            PermCard("All Files / Storage Access", "Shares /sdcard/Download into Debian (/mnt/shared) and Wine (D:\\).", hasStorage) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val ok = runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))) }.isSuccess
                    if (!ok) runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                } else storageLauncher.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
            }
            PermCard("Notifications", "Keeps X11 Display and PulseAudio background services active.", hasNotif) {
                if (Build.VERSION.SDK_INT >= 33) {
                    if (ctx.applicationInfo.targetSdkVersion >= 33) notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)) }
                }
            }
            PermCard("Unrestricted Battery", "Prevents Android from freezing PRoot, X11, or Wine sessions.", hasBattery) {
                val ok = runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))) }.isSuccess
                if (!ok) runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }
            PermCard("Install Unknown Apps (Games)", "Allows 1-tap installation of bundled Camel Hook games (Kasserine City, Long Night).", hasInstallApps) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))) }
                }
            }
            PermCard("Internet & Network", "Used for apt repositories, Wine components, and Radio/TV streaming.", true) {}
        }
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
            Text("CONTINUE TO CAMEL HOOK →", color = Color(0xFF0A1017), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}

@Composable
fun InstallProgressScreen(
    installState: InstallState,
    onStartEasyInstall: () -> Unit,
    onOpenGames: () -> Unit,
    onOpenRadio: () -> Unit,
    onOpenTv: () -> Unit,
    onBackToMenu: () -> Unit,
    onLaunchDesktop: () -> Unit
) {
    val pal = LocalCamelPalette.current
    var showLogs by remember { mutableStateOf(false) }
    val quotes = remember {
        listOf(
            "\"The nice thing about Windows is - it does not just crash, it displays a dialog box and lets you press 'OK' first...\" — Hack the Gibson!",
            "Debian GNU/Linux 13 Trixie + Freedreno KGSL + Hangover Wine + Winlator Bionic — all running in your pocket.",
            "Tip: Long-press any tile in the Main Menu to see what it does and helpful shortcuts!",
            "Tip: You can play Kasserine City, Long Night, or stream Radio/TV while Camel Hook finishes setting up!"
        )
    }
    var qIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(6000L); qIdx = (qIdx + 1) % quotes.size } }

    CamelChromeShell(
        title = "CAMEL HOOK", subtitle = "CORE: 2-LINWIN ENGINE V0.9-ALPHA • AUTHOR: AYMEN GHARSALLI",
        statusText = installState.statusLine,
        progressPct = if (installState.active || installState.overallPct > 0) installState.overallPct else null,
        onBack = onBackToMenu
    ) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.card)
                    .border(1.dp, pal.border, RoundedCornerShape(10.dp)).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                Image(painter = painterResource(R.drawable.camel_hook_logo), contentDescription = null, modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                Column(Modifier.weight(1f)) {
                    Text("Camel 🐪 is thinking...", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(quotes[qIdx], color = pal.textMain, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
            if (!installState.active && !installState.done) {
                Button(onClick = onStartEasyInstall, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                    Text("CLICK & GO: START EASY INSTALL NOW", color = Color(0xFF0A1017), fontWeight = FontWeight.ExtraBold)
                }
            } else if (installState.done) {
                Button(onClick = onLaunchDesktop, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = pal.green)) {
                    Text("INSTALLATION COMPLETE — LAUNCH DESKTOP!", color = Color(0xFF08120A), fontWeight = FontWeight.ExtraBold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.card)
                    .border(1.dp, pal.border, RoundedCornerShape(8.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                installState.stages.forEach { (label, pct) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, color = pal.gold, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(145.dp), maxLines = 1)
                        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(3.dp)), color = if (pct >= 100) pal.green else pal.gold, trackColor = pal.bgBottom)
                        Text("$pct%", color = pal.textMain, fontSize = 9.sp, modifier = Modifier.width(28.dp))
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.tileBg.copy(alpha = 0.5f))
                    .border(1.dp, pal.gold, RoundedCornerShape(10.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("ENTERTAINMENT WHILE CAMEL HOOK GETS READY:", color = pal.gold, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = onOpenGames, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("🎮 GAMES", color = pal.gold, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    Button(onClick = onOpenRadio, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("📻 RADIO", color = pal.textMain, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    Button(onClick = onOpenTv, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.card)) { Text("📺 LIVE TV", color = pal.textMain, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }
            TextButton(onClick = { showLogs = !showLogs }) { Text(if (showLogs) "Hide Raw Install Log ▲" else "Show Raw Install Log ▼", color = pal.cyan, fontSize = 11.sp) }
            if (showLogs) {
                SelectionContainer {
                    Text(installState.logs.joinToString("\n").ifEmpty { "Waiting for output..." }, color = pal.textDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(Color(0xFF0A0E14)).padding(8.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainMenuGridScreen(
    installState: InstallState, debianReady: Boolean,
    onTerminal: () -> Unit, onDesktop: () -> Unit, onContainerConfig: () -> Unit,
    onWineConfig: () -> Unit, onTv: () -> Unit, onRadio: () -> Unit,
    onGames: () -> Unit, onGuiTools: () -> Unit, onMusic: () -> Unit, onSettings: () -> Unit,
    onOpenInstall: () -> Unit, onOpenHero: () -> Unit, onTip: (TipInfo) -> Unit
) {
    val pal = LocalCamelPalette.current
    val useGrouped = pal.style in setOf(
        CamelUiStyle.GLASS_DARK, CamelUiStyle.GNOME_ADWAITA,
        CamelUiStyle.COSMIC_NEON, CamelUiStyle.SILK_GOLD, CamelUiStyle.CYBER_PRISM
    )
    CamelChromeShell(
        title = "CAMEL HOOK™ OS",
        subtitle = if (debianReady) "DEBIAN 13 TRIXIE READY • LONG-PRESS ANY ITEM FOR HELP" else "TAP DESKTOP TO INSTALL • LONG-PRESS FOR HELP",
        statusText = if (installState.active) installState.statusLine else if (debianReady) "READY — LINUX & WINE ENGINES ONLINE" else "SETUP NEEDED — TAP LINUX DISTRO DESKTOP",
        progressPct = if (installState.active) installState.overallPct else null,
        onOpenInstall = if (installState.active) onOpenInstall else onOpenHero
    ) {
        if (useGrouped) {
            val rows1 = listOf(
                Triple("LINUX DISTRO DESKTOP", if (debianReady) "Debian 13 XFCE4 • Hangover" else "Tap to Easy Install", onDesktop) to (if (debianReady) "READY" else "INSTALL"),
                Triple("LINUX TERMINAL SHELL", "Debian 13 PRoot Console", onTerminal) to null,
                Triple("GUI TOOLS INSTALLER", "Blender, GIMP, VLC, IDEs & 50+ Apps", onGuiTools) to "APPS",
                Triple("LINUX CONTAINER CONFIG", "Profiles, Auto-GPU & Mesa", onContainerConfig) to null,
                Triple("WINE CONFIG GLIBC/BIONIC", "Wine-Hub & Bionic Proton", onWineConfig) to null
            )
            val rows2 = listOf(
                Triple("CAMEL HOOK™ GAMES", "Kasserine, Long Night, Langar, Shadow...", onGames) to "7 GAMES",
                Triple("MUSIC PLAYER (MP3)", "Local MP3 / Background Player", onMusic) to "MP3",
                Triple("STREAMING AND LIVE TV", "Live HLS Channels", onTv) to null,
                Triple("LISTENING TO THE RADIO", "Tunisia & Worldwide FM", onRadio) to null,
                Triple("SETTINGS AND CONFIG", "8 UI Styles, Fonts, GPU, About & Logs", onSettings) to null
            )
            @Composable
            fun GlassGroup(items: List<Pair<Triple<String, String, () -> Unit>, String?>>, icons: List<@Composable () -> Unit>, mod: Modifier) {
                Column(mod.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(pal.card).border(1.2.dp, Brush.linearGradient(listOf(pal.border, pal.borderEnd)), RoundedCornerShape(20.dp))) {
                    items.forEachIndexed { idx, (triple, badge) ->
                        val (t, sub, act) = triple
                        Row(Modifier.fillMaxWidth().weight(1f).combinedClickable(onClick = act, onLongClick = { onTip(TipInfo(t, sub)) }).padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) { icons[idx]() }
                            Column(Modifier.weight(1f)) {
                                Text(t, color = pal.textMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(sub, color = pal.textDim, fontSize = 10.sp, maxLines = 1)
                            }
                            if (badge != null) Text(badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(pal.gold).padding(horizontal = 7.dp, vertical = 2.dp))
                            Text("›", color = pal.textDim, fontSize = 18.sp)
                        }
                        if (idx < items.lastIndex) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(0.7.dp).background(pal.border.copy(alpha = 0.6f)))
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassGroup(rows1, listOf({ TuxPenguinIcon(Modifier.size(32.dp)) }, { TerminalTileIcon(Modifier.size(32.dp)) }, { GuiAppsTileIcon(Modifier.size(32.dp)) }, { DistroLogoIcon("debian", Modifier.size(30.dp)) }, { WineGlassesIcon(Modifier.size(32.dp)) }), Modifier.weight(1f))
                GlassGroup(rows2, listOf({ HandheldGamepadIcon(Modifier.size(32.dp)) }, { MusicPlayerTileIcon(Modifier.size(32.dp)) }, { TvMonitorIcon(Modifier.size(32.dp)) }, { RadioTileIcon(Modifier.size(32.dp)) }, { GearsSettingsIcon(Modifier.size(32.dp)) }), Modifier.weight(1f))
            }
        } else {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                @Composable
                fun TileRow(a: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), content = a)
                TileRow {
                    CamelMenuTile("LINUX TERMINAL SHELL", null, Modifier.weight(1f).fillMaxHeight(), onTerminal, { onTip(TipInfo("Linux Terminal Shell", "Debian 13 PRoot Console.")) }) { TerminalTileIcon() }
                    CamelMenuTile("LINUX DISTRO DESKTOP", if (debianReady) "READY" else "INSTALL", Modifier.weight(1f).fillMaxHeight(), onDesktop, { onTip(TipInfo("Linux Distro Desktop", "Launches Debian 13 XFCE4 + Hangover Wine.")) }) { TuxPenguinIcon() }
                }
                TileRow {
                    CamelMenuTile("GUI TOOLS INSTALLER", "50+ APPS", Modifier.weight(1f).fillMaxHeight(), onGuiTools, { onTip(TipInfo("GUI Tools Installer", "1-Click install Blender, GIMP, Krita, VLC, Qt Creator, LibreOffice & more.")) }) { GuiAppsTileIcon() }
                    CamelMenuTile("LINUX CONTAINER CONFIG", null, Modifier.weight(1f).fillMaxHeight(), onContainerConfig, { onTip(TipInfo("Container Config", "Profiles, Auto-GPU & Mesa selector.")) }) { DistroLogoIcon("debian", Modifier.size(56.dp)) }
                }
                TileRow {
                    CamelMenuTile("WINE CONFIG GLIBC/BIONIC", null, Modifier.weight(1f).fillMaxHeight(), onWineConfig, { onTip(TipInfo("Wine Config", "Wine-Hub & Bionic Proton.")) }) { WineGlassesIcon() }
                    CamelMenuTile("MUSIC PLAYER (MP3)", "MP3", Modifier.weight(1f).fillMaxHeight(), onMusic, { onTip(TipInfo("Music Player", "Play local .mp3 files from /sdcard/Download/music.")) }) { MusicPlayerTileIcon() }
                }
                TileRow {
                    CamelMenuTile("STREAMING AND LIVE TV", null, Modifier.weight(1f).fillMaxHeight(), onTv, { onTip(TipInfo("Live TV", "Watch live HLS channels.")) }) { TvMonitorIcon() }
                    CamelMenuTile("LISTENING TO THE RADIO", null, Modifier.weight(1f).fillMaxHeight(), onRadio, { onTip(TipInfo("Radio", "Stream live FM stations.")) }) { RadioTileIcon() }
                }
                TileRow {
                    CamelMenuTile("CAMEL HOOK™ GAMES", "7 GAMES", Modifier.weight(1f).fillMaxHeight(), onGames, { onTip(TipInfo("Games", "Play or install 7 native games by Aymen Gharsalli.")) }) { HandheldGamepadIcon() }
                    CamelMenuTile("SETTINGS AND CONFIG", null, Modifier.weight(1f).fillMaxHeight(), onSettings, { onTip(TipInfo("Settings", "8 UI Styles, Fonts, Auto-GPU, About & Logs.")) }) { GearsSettingsIcon() }
                }
            }
        }
    }
}

@Composable
fun ReadyHeroScreen(
    activeGfx: String,
    activeMesa: String,
    onLaunchDesktop: () -> Unit,
    onTerminal: () -> Unit,
    onWine: () -> Unit,
    onGames: () -> Unit,
    onSettings: () -> Unit,
    onMainMenu: () -> Unit
) {
    val pal = LocalCamelPalette.current
    CamelChromeShell(
        title = "HELLO, USER!",
        subtitle = "WELCOME TO CAMEL HOOK! • ONE SYSTEM • 3-IN-1 • LIMITLESS POSSIBILITIES",
        statusText = "DEBIAN TRIXIE XFCE4 • $activeGfx (MESA $activeMesa)"
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "You're running Debian GNU/Linux Trixie (ARM64) with XFCE4 Desktop, hardware-accelerated graphics ($activeGfx), and dual GLibC/Bionic Wine engines.",
                color = pal.textMain, fontSize = 11.sp, lineHeight = 15.sp
            )
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(12.dp)).border(1.5.dp, pal.gold, RoundedCornerShape(12.dp))
            ) {
                Image(painter = painterResource(R.drawable.camel_hero_bg), contentDescription = "Camel Hook Hero", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Box(Modifier.fillMaxSize().background(Color(0x44000000)))
                Text("ONE SYSTEM  •  3-IN-1  •  LIMITLESS POSSIBILITIES", color = pal.gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
                Row(
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).clip(RoundedCornerShape(12.dp))
                        .background(Color(0xCC111D28)).border(1.dp, pal.border, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.clickable { onLaunchDesktop() }) { TuxPenguinIcon(Modifier.size(34.dp)) }
                    Box(Modifier.clickable { onTerminal() }) { TerminalTileIcon(Modifier.size(34.dp)) }
                    Box(Modifier.clickable { onWine() }) { WineGlassesIcon(Modifier.size(34.dp)) }
                    Box(Modifier.clickable { onGames() }) { HandheldGamepadIcon(Modifier.size(34.dp)) }
                    Box(Modifier.clickable { onSettings() }) { GearsSettingsIcon(Modifier.size(34.dp)) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onLaunchDesktop, modifier = Modifier.weight(1.4f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                    Text("LAUNCH DESKTOP", color = Color(0xFF0A1017), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
                OutlinedButton(onClick = onMainMenu, modifier = Modifier.weight(1f)) {
                    Text("MAIN GRID", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LinuxContainerConfigScreen(
    profiles: List<LinuxProfile>,
    activeProfileId: String,
    debianInstalled: Boolean,
    onApplyProfile: (LinuxProfile) -> Unit,
    onSaveProfiles: (List<LinuxProfile>, String) -> Unit,
    onInstallOrRepair: () -> Unit,
    onBack: () -> Unit,
    onTip: (TipInfo) -> Unit
) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    var editorMode by remember { mutableStateOf(false) }
    val curIdx = profiles.indexOfFirst { it.id == activeProfileId }.coerceAtLeast(0)
    val activeProfile = profiles[curIdx]
    var stats by remember(activeProfile.gfx) { mutableStateOf(readHostStats(ctx, activeProfile.gfx)) }

    LaunchedEffect(activeProfile.gfx) {
        while (true) {
            stats = readHostStats(ctx, activeProfile.gfx)
            delay(2000L)
        }
    }

    if (!editorMode) {
        var deleteWarn by remember { mutableStateOf(false) }
        CamelChromeShell(
            title = "LINUX CONTAINER CONFIG",
            subtitle = "CAMEL HOOK APK CONFIG • PROFILE ${curIdx + 1}/${profiles.size}",
            statusText = "ACTIVE: ${activeProfile.name} (${activeProfile.gfx} • MESA ${activeProfile.mesaVer})",
            onBack = onBack
        ) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CURRENT PROFILE: ${activeProfile.name}", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(
                        Modifier.weight(0.9f).clip(RoundedCornerShape(10.dp)).background(pal.tileBg.copy(alpha = 0.65f))
                            .border(1.dp, pal.border, RoundedCornerShape(10.dp)).padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DistroLogoIcon(activeProfile.distro, Modifier.size(54.dp))
                        Text("${activeProfile.distro.uppercase()} ARM64", color = pal.textMain, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1.6f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "DESKTOP ENVIRONMENT: ${activeProfile.de.uppercase()}",
                            "HARDWARE ACCEL: ${activeProfile.gfx.uppercase()} (${activeProfile.mesaVer})",
                            "LINUX OS: ${activeProfile.distro.uppercase()}"
                        ).forEach { tag ->
                            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(pal.tileBg.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 6.dp)) {
                                Text(tag, color = pal.textMain, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.tileBg.copy(alpha = 0.4f))
                        .border(1.dp, pal.border, RoundedCornerShape(8.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text("Important: Switching to a New Linux Distribution!", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("Create a separate profile for each distribution or graphics preset so you do not overwrite your working Debian Trixie XFCE4 installation.", color = pal.textMain, fontSize = 10.sp, lineHeight = 14.sp)
                }

                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(10.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("PROFILE SYSTEM INFORMATION — LIVE STATUS", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("CPU LOAD / FREQ: ${stats.cpuPct}%", color = pal.textMain, fontSize = 11.sp)
                    Text("GPU ENGINE: ${stats.gpuLabel}", color = pal.cyan, fontSize = 11.sp)
                    Text("RAM USAGE: ${stats.ramPct}% (${stats.ramDetail})", color = pal.textMain, fontSize = 11.sp)
                    Text("DISK USAGE: ${stats.diskPct}% (${stats.diskDetail})", color = pal.textMain, fontSize = 11.sp)
                    Text("ROOTFS STATUS: ${if (debianInstalled) "INSTALLED & READY" else "NOT INSTALLED"}", color = if (debianInstalled) pal.green else pal.red, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(onClick = { val prev = profiles[(curIdx - 1 + profiles.size) % profiles.size]; onSaveProfiles(profiles, prev.id); onApplyProfile(prev) }, colors = ButtonDefaults.buttonColors(containerColor = pal.card), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("◀", color = pal.gold) }
                    Button(onClick = { val next = profiles[(curIdx + 1) % profiles.size]; onSaveProfiles(profiles, next.id); onApplyProfile(next) }, colors = ButtonDefaults.buttonColors(containerColor = pal.card), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("▶", color = pal.gold) }
                    Button(onClick = { onApplyProfile(activeProfile) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                        Text("APPLY THIS PROFILE", color = Color(0xFF0A1017), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { editorMode = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E6B48))) { Text("CREATE / EDIT PROFILE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    Button(onClick = { deleteWarn = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7D4838))) { Text("DELETE PROFILE", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }

                OutlinedButton(onClick = onInstallOrRepair, modifier = Modifier.fillMaxWidth()) {
                    Text(if (debianInstalled) "REPAIR / UPDATE DEBIAN XFCE4" else "EASY INSTALL DEBIAN XFCE4", color = pal.gold, fontWeight = FontWeight.Bold)
                }
            }
        }
        if (deleteWarn) {
            AlertDialog(
                onDismissRequest = { deleteWarn = false }, containerColor = pal.panel, titleContentColor = pal.gold,
                title = { Text("Delete Profile '${activeProfile.name}'?") },
                text = { Text(if (activeProfile.id == "default") "Default profile cannot be removed (it keeps your system safe)." else "Remove profile '${activeProfile.name}'? Your Debian rootfs files will remain intact.", color = pal.textMain) },
                confirmButton = {
                    if (activeProfile.id != "default") {
                        TextButton(onClick = { val nextList = profiles.filterNot { it.id == activeProfile.id }; onSaveProfiles(nextList, nextList[0].id); onApplyProfile(nextList[0]); deleteWarn = false }) { Text("DELETE", color = pal.red, fontWeight = FontWeight.Bold) }
                    } else TextButton(onClick = { deleteWarn = false }) { Text("OK", color = pal.gold) }
                },
                dismissButton = { if (activeProfile.id != "default") TextButton(onClick = { deleteWarn = false }) { Text("CANCEL", color = pal.textDim) } }
            )
        }
    } else {
        var newName by remember { mutableStateOf(if (activeProfile.id == "default") "PROFILE-${profiles.size + 1}" else activeProfile.name) }
        var distro by remember { mutableStateOf(activeProfile.distro) }
        var de by remember { mutableStateOf(activeProfile.de) }
        var gfx by remember { mutableStateOf(activeProfile.gfx) }
        var mesaVer by remember { mutableStateOf(activeProfile.mesaVer) }
        var msg by remember { mutableStateOf<String?>(null) }

        CamelChromeShell(title = "LINUX CONTAINER CONFIG", subtitle = "CREATE / EDIT CONTAINER PROFILE", statusText = "EDITING: $newName", onBack = { editorMode = false }) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("PROFILE NAME") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                Text("1- SELECT LINUX DISTRIBUTION", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                DistroAccordionCarousel(distro, {
                    distro = it
                    if (it == "Kali Linux" && gfx == "KGSL Freedreno") gfx = "Zink Vulkan"
                }, onTip)

                Text("2- CHOOSE DESKTOP ENVIRONMENT", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("XFCE4" to true, "KDE Plasma" to true, "GNOME" to false).forEach { (deName, avail) ->
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (de == deName) pal.tileBg else pal.card)
                                .border(1.5.dp, if (de == deName) pal.gold else pal.border, RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { if (avail) { de = deName; msg = null } else msg = "$deName desktop is coming soon! XFCE4 is active." },
                                    onLongClick = { onTip(TipInfo(deName, if (avail) "XFCE4 4.20 with 2x scaling, Kali-Dark, Papirus-Dark, and Qogir." else "$deName / Wayland support is planned for a future release.")) }
                                ).padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(deName.uppercase(), color = if (avail) pal.gold else pal.textDim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text(if (avail) "ACTIVE" else "COMING SOON", color = if (avail) pal.green else pal.textDim, fontSize = 8.sp)
                        }
                    }
                }

                Text("3- CHOOSE HARDWARE ACCELERATION", color = pal.textMain, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        Triple("LLVMpipe", "UNIVERSAL:\nLLVMPipe", "Software CPU fallback (works on any GPU)"),
                        Triple("KGSL Freedreno", "FREEDRENO\nKGSL", "Fastest native Adreno OpenGL + Turnip Vulkan (1240+ FPS)"),
                        Triple("Zink Vulkan", "ZINK VULKAN\nWRAPPER", "OpenGL over Turnip Vulkan translation layer")
                    ).forEach { (gId, gLbl, tipBody) ->
                        val sel = gfx == gId
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if (sel) pal.tileBg else pal.card)
                                .border(1.5.dp, if (sel) pal.gold else pal.border, RoundedCornerShape(8.dp))
                                .combinedClickable(onClick = { gfx = gId }, onLongClick = { onTip(TipInfo(gId, tipBody)) }).padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) { Text(gLbl, color = if (sel) pal.gold else pal.textMain, fontSize = 9.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp) }
                    }
                }

                Text("MESA KGSL VERSION", color = pal.textMain, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("27.0", "26.3", "26.2").forEach { v ->
                        FilterChip(selected = mesaVer == v, onClick = { mesaVer = v }, label = { Text("Mesa $v", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                    }
                }

                if (msg != null) Text(msg!!, color = pal.gold, fontSize = 11.sp)

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val cleanName = newName.trim().ifEmpty { "PROFILE-${profiles.size + 1}" }
                            val created = LinuxProfile("p_${System.currentTimeMillis()}", cleanName, distro, de, gfx, mesaVer)
                            onSaveProfiles(profiles + created, created.id); editorMode = false
                        },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)
                    ) { Text("SAVE PROFILE", color = Color(0xFF0A1017), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp) }

                    Button(
                        onClick = {
                            val cleanName = newName.trim().ifEmpty { "PROFILE-${profiles.size + 1}" }
                            val created = LinuxProfile("p_${System.currentTimeMillis()}", cleanName, distro, de, gfx, mesaVer)
                            onSaveProfiles(profiles + created, created.id); onApplyProfile(created); editorMode = false
                        },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3E6B48))
                    ) { Text("SAVE & APPLY", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsConfigScreen(
    themeId: String,
    fontId: String,
    uiScale: Float,
    trackpad: Boolean,
    res: String,
    gfx: String,
    mesaVer: String,
    autoGpu: Boolean,
    dxvkHud: Boolean,
    onChangeTheme: (String) -> Unit,
    onChangeFont: (String) -> Unit,
    onChangeScale: (Float) -> Unit,
    onChangeTrackpad: (Boolean) -> Unit,
    onChangeRes: (String) -> Unit,
    onChangeGfx: (String, String) -> Unit,
    onToggleAutoGpu: (Boolean) -> Unit,
    onToggleDxvkHud: (Boolean) -> Unit,
    onAbout: () -> Unit,
    onPermissions: () -> Unit,
    onAgreement: () -> Unit,
    onResetSystem: () -> Unit,
    onBack: () -> Unit,
    onTip: (TipInfo) -> Unit
) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    val smartGpu = remember { detectSmartGpuPreset(ctx) }
    var section by remember { mutableStateOf("root") }
    var showResetDialog by remember { mutableStateOf(false) }
    var devLogsText by remember { mutableStateOf("") }

    fun loadDevLogs() {
        val parts = listOf(
            "=== crash ===" to File("/sdcard/Download/camelos-crash.txt"),
            "=== exit ===" to File("/sdcard/Download/camelos-exit.txt"),
            "=== desktop.log ===" to File(ctx.filesDir, "tmp/desktop.log"),
            "=== wine.log ===" to File(ctx.filesDir, "tmp/wine.log")
        ).joinToString("\n\n") { (hdr, f) ->
            "$hdr\n" + (if (f.exists()) runCatching { f.readLines().takeLast(25).joinToString("\n") }.getOrDefault("err") else "(none)")
        }
        devLogsText = parts
    }

    CamelChromeShell(
        title = when (section) {
            "ui" -> "APPEARANCE & UI DESIGN"
            "gfx" -> "GRAPHICS & AUTO-GPU"
            "input" -> "INPUT & DISPLAY"
            "dev" -> "DEVELOPER OPTIONS & LOGS"
            else -> "SETTINGS AND CONFIG"
        },
        subtitle = "SMART GPU: ${smartGpu.familyName}",
        statusText = "UI: ${paletteById(themeId).name.uppercase()} • GPU: $gfx (MESA $mesaVer)",
        onBack = { if (section != "root") section = "root" else onBack() }
    ) {
        if (section == "root") {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Grouped Settings Card 1: Engine & System (inspired by PC Engine / Settings reference)
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.card).border(1.dp, pal.border, RoundedCornerShape(16.dp))) {
                    listOf(
                        Triple("UI Design Styles & Fonts", "${paletteById(themeId).name} • ${(uiScale * 100).toInt()}%", { section = "ui" }),
                        Triple("Graphics & Auto-GPU (Adreno / Mali)", "${if (autoGpu) "Auto: " else "Manual: "}$gfx • Mesa $mesaVer", { section = "gfx" }),
                        Triple("Input, Pointer & X11 Display", "${if (trackpad) "Trackpad" else "Direct Touch"} • $res", { section = "input" }),
                        Triple("Developer Options & Logs", "Crash, Exit & Desktop/Wine Logs", { loadDevLogs(); section = "dev" })
                    ).forEachIndexed { i, (t, sub, act) ->
                        Row(
                            Modifier.fillMaxWidth().combinedClickable(onClick = act, onLongClick = { onTip(TipInfo(t, sub)) }).padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(t, color = pal.textMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(sub, color = pal.textDim, fontSize = 10.sp)
                            }
                            Text("›", color = pal.textDim, fontSize = 18.sp)
                        }
                        if (i < 3) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(0.7.dp).background(pal.border.copy(alpha = 0.6f)))
                    }
                }

                // Grouped Settings Card 2: Privacy, Permissions, About & Reset
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.card).border(1.dp, pal.border, RoundedCornerShape(16.dp))) {
                    listOf(
                        Triple("About Developer (Aymen Gharsalli)", "Gass-OS • GitHub • YouTube • Projects", onAbout),
                        Triple("Camel Hook Permissions", "Storage, Notifications, Battery & Install", onPermissions),
                        Triple("Conditions d'utilisation & EULA", "User Agreement & Third-Party Licenses", onAgreement),
                        Triple("Delete & Reset System", "Clear Debian rootfs & reset setup", { showResetDialog = true })
                    ).forEachIndexed { i, (t, sub, act) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { act() }.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(t, color = if (i == 3) pal.red else pal.textMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(sub, color = pal.textDim, fontSize = 10.sp)
                            }
                            Text("›", color = pal.textDim, fontSize = 18.sp)
                        }
                        if (i < 3) Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(0.7.dp).background(pal.border.copy(alpha = 0.6f)))
                    }
                }
            }
        } else if (section == "ui") {
            val prefs = remember { ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE) }
            var clkStyle by remember { mutableIntStateOf(prefs.getInt("clock_style", 1)) }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("SELECT UI DESIGN STYLE (8 LAYOUTS)", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                CamelThemes.forEach { t ->
                    val sel = themeId == t.id
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(t.card)
                            .border(2.dp, Brush.horizontalGradient(listOf(if (sel) pal.gold else t.border, t.borderEnd)), RoundedCornerShape(12.dp))
                            .clickable { onChangeTheme(t.id) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.name.uppercase(), color = t.gold, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            Text(
                                when (t.style) {
                                    CamelUiStyle.CYBER_SLATE -> "Cyber Slate • Glowing cyan header + 2x4 tile grid"
                                    CamelUiStyle.AURORA_FROST -> "Aurora Frost • Gradient glass tiles + pill badges"
                                    CamelUiStyle.ROYAL_GOLD -> "Royal Gold • Luxury pedestals, camel crest & boxed clock"
                                    CamelUiStyle.GLASS_DARK -> "Glass Dark • Sleek grouped list rows (PC Engine style)"
                                    CamelUiStyle.GNOME_ADWAITA -> "GNOME Adwaita • Libadwaita HeaderBar & grouped rows"
                                    CamelUiStyle.COSMIC_NEON -> "Cosmic Neon • Cyber grid + cyan/violet gradient glass"
                                    CamelUiStyle.SILK_GOLD -> "Silk Gold • Liquid gold silk waves + smoky glass cards"
                                    CamelUiStyle.CYBER_PRISM -> "Cyber Prism • Cyan/magenta aura + neon prism borders"
                                },
                                color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp
                            )
                        }
                        if (sel) Text("ACTIVE", color = t.green, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }
                Text("CLOCK & DATE STYLE (OR LONG-PRESS CLOCK ANYWHERE)", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "Dynamic Island", 0 to "Neon Pill", 2 to "Boxed", 3 to "Minimal").forEach { (id, lbl) ->
                        FilterChip(selected = clkStyle == id, onClick = { clkStyle = id; prefs.edit().putInt("clock_style", id).apply() }, label = { Text(lbl, fontSize = 10.sp) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("SYSTEM FONT TYPES", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("jakarta" to "Plus Jakarta", "jetbrains" to "JetBrains Mono", "system" to "System").forEach { (fId, fLbl) ->
                        FilterChip(selected = fontId == fId, onClick = { onChangeFont(fId) }, label = { Text(fLbl, fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("UI SCALE: ${(uiScale * 100).toInt()}%", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Slider(value = uiScale, onValueChange = onChangeScale, valueRange = 0.85f..1.20f)
            }
        } else if (section == "gfx") {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.card).border(1.dp, pal.border, RoundedCornerShape(12.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("DETECTED HARDWARE", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(smartGpu.familyName, color = pal.textMain, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(smartGpu.reason, color = pal.textDim, fontSize = 11.sp)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-Select Optimal Driver (Adreno vs Mali)", color = pal.textMain, fontSize = 12.sp)
                        Switch(checked = autoGpu, onCheckedChange = {
                            onToggleAutoGpu(it)
                            if (it) onChangeGfx(smartGpu.recommendedGfx, mesaVer)
                        })
                    }
                }
                Text("LINUX / HANGOVER GPU DRIVER", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                listOf(
                    Triple("KGSL Freedreno", "Adreno: Freedreno KGSL + Turnip", "Best for Snapdragon Adreno (1240+ FPS OpenGL, DX12 VKD3D)"),
                    Triple("Zink Vulkan", "Adreno / Mali: Zink Vulkan Wrapper", "OpenGL translated over Vulkan (useful on Mali PanVK / testing)"),
                    Triple("LLVMpipe", "Universal: LLVMpipe (CPU)", "Software OpenGL + Lavapipe Vulkan fallback for any chip")
                ).forEach { (gId, title, desc) ->
                    val sel = gfx == gId
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.card)
                            .border(1.5.dp, if (sel) pal.gold else pal.border, RoundedCornerShape(10.dp))
                            .clickable { onToggleAutoGpu(false); onChangeGfx(gId, mesaVer) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(title, color = if (sel) pal.gold else pal.textMain, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(desc, color = pal.textDim, fontSize = 10.sp)
                        }
                        if (sel) Text("ACTIVE", color = pal.green, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    }
                }
                Text("BUNDLED MESA KGSL VERSION", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("27.0", "26.3", "26.2").forEach { v ->
                        FilterChip(selected = mesaVer == v, onClick = { onChangeGfx(gfx, v) }, label = { Text("Mesa $v", fontSize = 11.sp) }, modifier = Modifier.weight(1f))
                    }
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(pal.card).padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("DXVK / VKD3D HUD (FPS, RAM, GPU Load)", color = pal.textMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Show real-time overlay in DX10/11/12 games", color = pal.textDim, fontSize = 10.sp)
                    }
                    Switch(checked = dxvkHud, onCheckedChange = onToggleDxvkHud)
                }
            }
        } else if (section == "input") {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("POINTER MODE", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Trackpad Cursor", false to "Direct Touch").forEach { (isPad, lbl) ->
                        FilterChip(selected = trackpad == isPad, onClick = { onChangeTrackpad(isPad) }, label = { Text(lbl) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("DEBIAN X11 DISPLAY RESOLUTION", color = pal.gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Native", "1080p", "720p").forEach { rOpt ->
                        FilterChip(selected = res == rOpt, onClick = { onChangeRes(rOpt) }, label = { Text(rOpt) }, modifier = Modifier.weight(1f))
                    }
                }
                Text("Note: Wine Hangover Desktop automatically switches to 1280×720 Fullscreen while open and restores your Debian resolution when closed.", color = pal.textDim, fontSize = 11.sp)
            }
        } else if (section == "dev") {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { loadDevLogs() }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                        Text("REFRESH LOGS", color = Color(0xFF0A1017), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = {
                        runCatching { ctx.cacheDir.deleteRecursively(); ctx.cacheDir.mkdirs() }
                        loadDevLogs()
                    }, modifier = Modifier.weight(1f)) { Text("CLEAR APP CACHE", color = pal.textMain, fontSize = 11.sp) }
                }
                Card(Modifier.fillMaxWidth().weight(1f).border(1.dp, pal.border, RoundedCornerShape(8.dp)), colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0F14))) {
                    SelectionContainer {
                        Text(devLogsText, color = pal.textDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxSize().padding(10.dp).verticalScroll(rememberScrollState()))
                    }
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false }, containerColor = pal.panel, titleContentColor = pal.red,
            title = { Text("Delete & Reset System?") },
            text = { Text("This deletes Debian PRoot rootfs and resets EULA/setup preferences so you can reinstall fresh. Wine-Hub containers are separate.", color = pal.textMain) },
            confirmButton = { TextButton(onClick = { showResetDialog = false; onResetSystem() }) { Text("RESET NOW", color = pal.red, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showResetDialog = false }) { Text("CANCEL", color = pal.textDim) } }
        )
    }
}

data class CamelGameEntry(val title: String, val pkg: String, val iconRes: Int, val assetApk: String?, val repoUrl: String, val desc: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CamelGamesScreen(onBack: () -> Unit, onOpenKasserineStories: () -> Unit, onTip: (TipInfo) -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    var gameMsg by remember { mutableStateOf<String?>(null) }

    val games = remember {
        listOf(
            CamelGameEntry("MONSTER MERGE", "com.gassos.monstermerge", R.drawable.game_monster_merge, null, "https://github.com/Gass-OS/Monster-Merge/actions", "Merge & battle monsters (Godot ARM64)."),
            CamelGameEntry("PHANTOM OPS", "com.phantomops.kasserine", R.drawable.game_phantom_ops, null, "https://github.com/Gass-OS/Phantom-Ops/actions", "Tactical action shooter inspired by Kasserine."),
            CamelGameEntry("KASSERINE CITY", "com.gassos.kasserinecity", R.drawable.game_kasserine, "games/KasserineCity.apk", "https://github.com/Gass-OS/Kasserine-City", "Native 3D open-world game set in Kasserine, Tunisia."),
            CamelGameEntry("LONG NIGHT", "com.aymen.longnight", R.drawable.game_long_night, "games/LongNight.apk", "https://github.com/Gass-OS/long-night", "Survival night adventure built by Aymen Gharsalli."),
            CamelGameEntry("KASSERINE STORIES", "com.gassos.kasserinestories", -1, null, "https://github.com/Gass-OS/kasserine-", "Story-driven adventure set in Kasserine, Tunisia."),
            CamelGameEntry("SHADOW WARRIORS", "com.shadowwarriors.tunisia", -2, null, "https://github.com/Gass-OS/SHADOW-WARRIORS/actions", "3D action combat game built in Godot ARM64."),
            CamelGameEntry("LANGAR", "com.gassos.typhooncontainer.debug", -3, "games/Langar.apk", "https://github.com/Gass-OS", "Native 3D/WebGL game bundled inside Camel Hook.")
        )
    }

    fun launchOrInstall(g: CamelGameEntry) {
        val launch = ctx.packageManager.getLaunchIntentForPackage(g.pkg)
        if (launch != null) { ctx.startActivity(launch); return }
        if (g.assetApk != null) {
            runCatching {
                val out = File(ctx.cacheDir, g.assetApk.substringAfterLast('/'))
                ctx.assets.open(g.assetApk).use { ins -> FileOutputStream(out).use { ins.copyTo(it) } }
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.FileProvider", out)
                ctx.startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                gameMsg = "Installing ${g.title}..."
            }.onFailure { gameMsg = "Install error: ${it.message}" }
        } else {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(g.repoUrl))) }
            gameMsg = "Opening ${g.title} GitHub page..."
        }
    }

    CamelChromeShell(title = "CAMEL HOOK™ GAMES", subtitle = "7 NATIVE GAMES BY AYMEN GHARSALLI • TAP TO PLAY OR INSTALL", statusText = gameMsg ?: "TAP A GAME TO LAUNCH OR INSTALL", onBack = onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            games.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { g ->
                        val isEmbedded = g.pkg == "com.gassos.kasserinestories"
                        val installed = remember(gameMsg) { isEmbedded || ctx.packageManager.getLaunchIntentForPackage(g.pkg) != null }
                        CamelMenuTile(
                            title = g.title,
                            badge = if (installed) "PLAY" else if (g.assetApk != null) "INSTALL" else "GET",
                            modifier = Modifier.weight(1f).height(152.dp),
                            onClick = { if (isEmbedded) onOpenKasserineStories() else launchOrInstall(g) },
                            onLongClick = { onTip(TipInfo(g.title, "${g.desc}\n\nPackage: ${g.pkg}\nSource: ${g.repoUrl}")) }
                        ) {
                            when (g.iconRes) {
                                -1 -> KasserineStoriesIcon(Modifier.size(66.dp))
                                -2 -> ShadowWarriorsIcon(Modifier.size(66.dp))
                                -3 -> LangarGameIcon(Modifier.size(66.dp))
                                else -> Image(painter = painterResource(g.iconRes), contentDescription = g.title, modifier = Modifier.size(66.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(pal.card).border(1.dp, pal.border, RoundedCornerShape(8.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("COMING SOON: MORE GAMES COMING SOON... STAY TUNED", color = pal.green, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("Created by: Aymen Gharsalli", color = pal.gold, fontSize = 11.sp)
                Text("Adresse e-mail: iirc69mrgh@gmail.com", color = pal.gold, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun TerminalShellScreen(
    linuxOutput: String, linuxCmd: String, isBusy: Boolean,
    onCmdChange: (String) -> Unit, onRunCmd: (String) -> Unit,
    onSetupDesktop: () -> Unit, onPickExe: () -> Unit, wineReady: Boolean, onBack: () -> Unit
) {
    val pal = LocalCamelPalette.current
    val clipboard = LocalClipboardManager.current
    val kb = LocalSoftwareKeyboardController.current
    val scroll = rememberScrollState()
    LaunchedEffect(linuxOutput) { scroll.animateScrollTo(scroll.maxValue) }

    CamelChromeShell(title = "TERMINAL SHELL", subtitle = "DEBIAN 13 TRIXIE ARM64 PROOT CONSOLE", statusText = if (isBusy) "EXECUTING COMMAND..." else "SHELL READY", onBack = onBack) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isBusy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = pal.gold, trackColor = pal.card)
            Card(Modifier.fillMaxWidth().weight(1f).border(1.dp, pal.border, RoundedCornerShape(8.dp)), colors = CardDefaults.cardColors(containerColor = Color(0xFF0A1016))) {
                SelectionContainer {
                    Text("$:\n$linuxOutput", color = Color(0xFFDBE6EE), fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.fillMaxSize().padding(10.dp).verticalScroll(scroll))
                }
            }
            OutlinedTextField(value = linuxCmd, onValueChange = onCmdChange, label = { Text("command:") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "ENTER" to { onRunCmd(linuxCmd) },
                    "CLEAR" to { onCmdChange("") },
                    "UNAME" to { onCmdChange("uname -a && free -h"); onRunCmd("uname -a && free -h") },
                    "GLMARK" to { onCmdChange("glmark2 -b build"); onRunCmd("glmark2 -b build") },
                    "VK" to { onCmdChange("vkmark"); onRunCmd("vkmark") },
                    "KEYBOARD" to { kb?.show() ?: Unit },
                    "COPY" to { clipboard.setText(AnnotatedString(linuxOutput)) },
                    "INSTALL XFCE" to onSetupDesktop
                ).forEach { (lbl, act) ->
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(pal.card).border(1.dp, pal.gold, RoundedCornerShape(6.dp)).clickable(enabled = !isBusy || lbl == "COPY" || lbl == "CLEAR") { act() }.padding(horizontal = 9.dp, vertical = 6.dp)) {
                        Text(lbl, color = pal.gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (wineReady) {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).background(pal.card).border(1.dp, pal.cyan, RoundedCornerShape(6.dp)).clickable { onPickExe() }.padding(horizontal = 9.dp, vertical = 6.dp)) {
                        Text("IMPORT .EXE", color = pal.cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AboutDeveloperScreen(onBack: () -> Unit, onOpenEula: () -> Unit, onOpenPerms: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    val openUrl: (String) -> Unit = { u -> runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } }

    CamelChromeShell(title = "ABOUT DEVELOPER", subtitle = "AYMEN GHARSALLI • GASS-OS PROJECTS", statusText = "CAMEL HOOK™ BY AYMEN GHARSALLI", onBack = onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(Modifier.fillMaxWidth().border(1.dp, pal.border, RoundedCornerShape(10.dp)), colors = CardDefaults.cardColors(containerColor = pal.card)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Aymen Gharsalli", color = pal.gold, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Solo Individual Developer", color = pal.green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Focused on Linux OS, Android apps, and hybrid Linux / Windows / Android systems.", color = pal.textMain, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { openUrl("https://github.com/Gass-OS") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                            Text("GitHub (Gass-OS)", color = Color(0xFF0A1017), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { openUrl("https://youtube.com/@luxtrust-os") }, modifier = Modifier.weight(1f)) {
                            Text("YouTube @luxtrust-os", color = pal.gold, fontSize = 11.sp)
                        }
                    }
                }
            }
            Text("PROJECTS", color = pal.gold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            listOf(
                Triple("GassNative", "Bring a complete Debian ARM64 Linux environment and desktop experience to Android.", "https://github.com/Gass-OS/GassNative-"),
                Triple("Kasserine-City", "Native 3D Android open-world game inspired by Kasserine, Tunisia. Godot and GitHub Actions.", "https://github.com/Gass-OS/Kasserine-City"),
                Triple("WINE-HUB", "Experimental Windows app and game compatibility on Android ARM64. A Gass-OS downstream project based on Winlator.", "https://github.com/Gass-OS/WINE-HUB"),
                Triple("GNOME-Termux", "Native GNOME Shell and Mutter running directly on Android through Termux.", "https://github.com/Gass-OS/GNOME-Termux")
            ).forEach { (title, desc, url) ->
                Card(Modifier.fillMaxWidth().clickable { openUrl(url) }, colors = CardDefaults.cardColors(containerColor = pal.card)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(title, color = pal.gold, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(desc, color = pal.textDim, fontSize = 11.sp)
                        Text(url, color = pal.cyan, fontSize = 10.sp)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenEula, modifier = Modifier.weight(1f)) { Text("User Agreement", color = pal.textMain, fontSize = 11.sp) }
                OutlinedButton(onClick = onOpenPerms, modifier = Modifier.weight(1f)) { Text("Permissions", color = pal.textMain, fontSize = 11.sp) }
            }
        }
    }
}
