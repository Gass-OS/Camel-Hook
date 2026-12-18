package com.camelos.app

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class GuiAppItem(
    val name: String,
    val pkg: String,
    val bin: String,
    val category: String,
    val desc: String,
    val accent: Color,
    val fallbackPkg: String? = null
)

val DebianGuiCatalog = listOf(
    // Graphics & Design
    GuiAppItem("Blender", "blender", "blender", "Graphics & Design", "3D Modeling, Sculpting & Animation", Color(0xFFEA7600)),
    GuiAppItem("GIMP", "gimp", "gimp", "Graphics & Design", "GNU Image Manipulation Program", Color(0xFF8C7A6B)),
    GuiAppItem("Krita", "krita", "krita", "Graphics & Design", "Digital Painting & Sketching", Color(0xFF3BABFF)),
    GuiAppItem("Inkscape", "inkscape", "inkscape", "Graphics & Design", "Vector Graphics & SVG Editor", Color(0xFF4B5563)),
    GuiAppItem("Darktable", "darktable", "darktable", "Graphics & Design", "Photography Workflow & RAW Editor", Color(0xFF7C3AED)),
    GuiAppItem("RawTherapee", "rawtherapee", "rawtherapee", "Graphics & Design", "Advanced RAW Image Processing", Color(0xFF2563EB)),
    GuiAppItem("MyPaint", "mypaint", "mypaint", "Graphics & Design", "Pressure-Sensitive Digital Canvas", Color(0xFFDB2777)),
    GuiAppItem("Shotwell", "shotwell", "shotwell", "Graphics & Design", "Photo Organizer & Viewer", Color(0xFF059669)),
    GuiAppItem("Scribus", "scribus", "scribus", "Graphics & Design", "Desktop Publishing & Page Layout", Color(0xFF0284C7)),
    GuiAppItem("Dia", "dia", "dia", "Graphics & Design", "Technical Diagram & Flowchart Editor", Color(0xFFD97706)),
    GuiAppItem("MeshLab", "meshlab", "meshlab", "Graphics & Design", "3D Triangular Mesh Processing", Color(0xFF0D9488)),
    GuiAppItem("Sweet Home 3D", "sweethome3d", "sweethome3d", "Graphics & Design", "Interior & Floorplan 3D Design", Color(0xFF16A34A)),
    GuiAppItem("OpenSCAD", "openscad", "openscad", "Graphics & Design", "Parametric 3D CAD Modeler", Color(0xFFCA8A04)),
    GuiAppItem("FreeCAD", "freecad", "freecad", "Graphics & Design", "Parametric 3D Engineering CAD", Color(0xFFDC2626)),
    GuiAppItem("LibreCAD", "librecad", "librecad", "Graphics & Design", "2D CAD Drafting & Technical Drawing", Color(0xFF10B981)),
    // Video & Multimedia
    GuiAppItem("Kdenlive", "kdenlive", "kdenlive", "Video & Audio", "Non-Linear Multi-Track Video Editor", Color(0xFF3B82F6)),
    GuiAppItem("Shotcut", "shotcut", "shotcut", "Video & Audio", "Cross-Platform Video Editor", Color(0xFF0EA5E9)),
    GuiAppItem("OpenShot", "openshot-qt", "openshot-qt", "Video & Audio", "Easy Timeline Video Editor", Color(0xFF2563EB)),
    GuiAppItem("OBS Studio", "obs-studio", "obs", "Video & Audio", "Screen Recording & Streaming Studio", Color(0xFF374151)),
    GuiAppItem("VLC Media Player", "vlc", "vlc", "Video & Audio", "Universal Video & Audio Player", Color(0xFFF97316)),
    GuiAppItem("Kodi", "kodi", "kodi", "Video & Audio", "Home Theater Media Center", Color(0xFF0284C7)),
    GuiAppItem("HandBrake", "handbrake", "ghb", "Video & Audio", "Video Transcoder & Compressor", Color(0xFFE11D48)),
    GuiAppItem("Audacity", "audacity", "audacity", "Video & Audio", "Audio Editor & Multi-Track Recorder", Color(0xFF1D4ED8)),
    GuiAppItem("Ardour", "ardour", "ardour8", "Video & Audio", "Digital Audio Workstation (DAW)", Color(0xFFB91C1C)),
    GuiAppItem("LMMS", "lmms", "lmms", "Video & Audio", "Beat & Music Production Studio", Color(0xFF16A34A)),
    GuiAppItem("MuseScore", "musescore3", "mscore", "Video & Audio", "Music Notation & Score Composer", Color(0xFF2563EB), fallbackPkg = "musescore"),
    // Development & Programming
    GuiAppItem("Qt Creator", "qtcreator", "qtcreator", "Development", "C++ & Qt Cross-Platform IDE", Color(0xFF22C55E)),
    GuiAppItem("Geany", "geany", "geany", "Development", "Fast Lightweight IDE & Editor", Color(0xFFF59E0B)),
    GuiAppItem("KDevelop", "kdevelop", "kdevelop", "Development", "Feature-Rich C/C++/Python IDE", Color(0xFF3B82F6)),
    GuiAppItem("Code::Blocks", "codeblocks", "codeblocks", "Development", "C / C++ / Fortran IDE", Color(0xFF059669)),
    GuiAppItem("Thonny", "thonny", "thonny", "Development", "Python IDE with Built-In Debugger", Color(0xFF0284C7)),
    GuiAppItem("Bluefish", "bluefish", "bluefish", "Development", "HTML, PHP & Web Code Editor", Color(0xFF2563EB)),
    GuiAppItem("Meld", "meld", "meld", "Development", "Visual Diff & 3-Way Merge Tool", Color(0xFFEA580C)),
    GuiAppItem("Git Cola", "git-cola", "git-cola", "Development", "Sleek Graphical Git Client", Color(0xFFDC2626)),
    GuiAppItem("Gitg", "gitg", "gitg", "Development", "GNOME Git Repository Viewer", Color(0xFFE11D48)),
    GuiAppItem("Lazarus IDE", "lazarus", "lazarus-ide", "Development", "Visual Object Pascal Rapid IDE", Color(0xFF4F46E5)),
    GuiAppItem("Spyder", "spyder", "spyder", "Development", "Scientific Python IDE", Color(0xFFDC2626)),
    GuiAppItem("Eric IDE", "eric", "eric", "Development", "Full-Featured Python & Qt IDE", Color(0xFF0D9488)),
    // Security & System Administration
    GuiAppItem("GParted", "gparted", "gparted", "Security & System", "Partition & Disk Editor", Color(0xFFEF4444)),
    GuiAppItem("KDE Partition Mgr", "partitionmanager", "partitionmanager", "Security & System", "KDE Disk & Partition Tool", Color(0xFF3B82F6)),
    GuiAppItem("Synaptic", "synaptic", "synaptic", "Security & System", "Graphical APT Package Manager", Color(0xFFD97706)),
    GuiAppItem("Timeshift", "timeshift", "timeshift-gtk", "Security & System", "System Snapshot & Restore Tool", Color(0xFF10B981)),
    GuiAppItem("BleachBit", "bleachbit", "bleachbit", "Security & System", "System Cleaner & Privacy Tool", Color(0xFFE11D48)),
    GuiAppItem("GUFW Firewall", "gufw", "gufw", "Security & System", "Graphical Uncomplicated Firewall", Color(0xFF2563EB)),
    GuiAppItem("Seahorse", "seahorse", "seahorse", "Security & System", "Passwords, SSH & PGP Key Manager", Color(0xFF059669)),
    GuiAppItem("Kleopatra", "kleopatra", "kleopatra", "Security & System", "Certificate & OpenPGP Manager", Color(0xFF7C3AED)),
    GuiAppItem("Cockpit", "cockpit", "cockpit-bridge", "Security & System", "Web-Based System Admin Console", Color(0xFF0284C7)),
    GuiAppItem("Virt-Manager", "virt-manager", "virt-manager", "Security & System", "Virtual Machine Manager GUI", Color(0xFF4B5563)),
    // Office & Knowledge
    GuiAppItem("LibreOffice", "libreoffice", "libreoffice", "Office & Books", "Complete Writer, Calc & Impress Suite", Color(0xFF16A34A)),
    GuiAppItem("Thunderbird", "thunderbird", "thunderbird", "Office & Books", "Email, Calendar & News Client", Color(0xFF2563EB)),
    GuiAppItem("Calibre", "calibre", "calibre", "Office & Books", "E-Book Library & Reader", Color(0xFF9333EA))
)

fun isDebianAppInstalled(rootfs: File, item: GuiAppItem): Boolean {
    return File(rootfs, "usr/bin/${item.bin}").exists() ||
        File(rootfs, "var/lib/dpkg/info/${item.pkg}.list").exists() ||
        File(rootfs, "var/lib/dpkg/info/${item.pkg}:arm64.list").exists() ||
        (item.fallbackPkg != null && (
            File(rootfs, "var/lib/dpkg/info/${item.fallbackPkg}.list").exists() ||
                File(rootfs, "var/lib/dpkg/info/${item.fallbackPkg}:arm64.list").exists()
            ))
}

@Composable
fun GuiToolBadgeIcon(item: GuiAppItem) {
    Canvas(Modifier.size(44.dp)) {
        val w = size.width; val h = size.height
        drawRoundRect(
            Brush.linearGradient(listOf(item.accent.copy(alpha = 0.9f), item.accent.copy(alpha = 0.45f))),
            Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.24f)
        )
        drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(0f, 0f), Size(w, h), CornerRadius(w * 0.24f), style = Stroke(2f))
        when {
            item.pkg == "vlc" -> {
                val p = Path().apply { moveTo(w * 0.50f, h * 0.18f); lineTo(w * 0.74f, h * 0.80f); lineTo(w * 0.26f, h * 0.80f); close() }
                drawPath(p, Color.White)
            }
            item.pkg == "blender" -> {
                drawCircle(Color.White, w * 0.22f, Offset(w * 0.52f, h * 0.54f), style = Stroke(w * 0.10f))
                drawCircle(Color(0xFF2563EB), w * 0.11f, Offset(w * 0.52f, h * 0.54f))
            }
            item.category == "Video & Audio" -> {
                val p = Path().apply { moveTo(w * 0.38f, h * 0.28f); lineTo(w * 0.72f, h * 0.50f); lineTo(w * 0.38f, h * 0.72f); close() }
                drawPath(p, Color.White)
            }
            item.category == "Development" -> {
                val p = Path().apply { moveTo(w * 0.30f, h * 0.34f); lineTo(w * 0.48f, h * 0.50f); lineTo(w * 0.30f, h * 0.66f) }
                drawPath(p, Color.White, style = Stroke(w * 0.09f, cap = StrokeCap.Round))
                drawLine(Color.White, Offset(w * 0.54f, h * 0.66f), Offset(w * 0.72f, h * 0.66f), w * 0.09f, StrokeCap.Round)
            }
            item.category == "Security & System" -> {
                drawCircle(Color.White, w * 0.22f, Offset(w * 0.50f, h * 0.50f), style = Stroke(w * 0.09f))
                drawCircle(Color.White, w * 0.07f, Offset(w * 0.50f, h * 0.50f))
            }
            else -> {
                drawCircle(Color.White.copy(alpha = 0.9f), w * 0.24f, Offset(w * 0.50f, h * 0.50f), style = Stroke(w * 0.08f))
                drawCircle(Color.White, w * 0.08f, Offset(w * 0.50f, h * 0.50f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GuiToolsInstallerScreen(
    linuxEngine: LinuxEngine,
    onSetupDebian: () -> Unit,
    onBack: () -> Unit,
    onTip: (TipInfo) -> Unit
) {
    val pal = LocalCamelPalette.current
    val scope = rememberCoroutineScope()
    val debianReady = remember { linuxEngine.hasTrixie() && linuxEngine.hasDesktop() }
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    var busyPkg by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var logLines by remember { mutableStateOf(listOf<String>()) }
    var showLog by remember { mutableStateOf(false) }

    val cats = remember { listOf("All", "Graphics & Design", "Video & Audio", "Development", "Security & System", "Office & Books") }
    val filtered = remember(search, selectedCat) {
        DebianGuiCatalog.filter {
            (selectedCat == "All" || it.category == selectedCat) &&
                (search.isBlank() || it.name.contains(search, true) || it.desc.contains(search, true) || it.pkg.contains(search, true))
        }
    }

    fun runPkgAction(item: GuiAppItem, remove: Boolean) {
        if (busyPkg != null) return
        busyPkg = item.pkg
        showLog = true
        logLines = listOf("${if (remove) "Removing" else "Installing"} ${item.name} (${item.pkg})...")
        scope.launch {
            val cmd = if (remove) {
                "export DEBIAN_FRONTEND=noninteractive; apt-get remove -y ${item.pkg} ${item.fallbackPkg ?: ""}"
            } else {
                val fb = item.fallbackPkg
                if (fb != null) {
                    "export DEBIAN_FRONTEND=noninteractive; apt-get update && (apt-get install -y --no-install-recommends ${item.pkg} || apt-get install -y --no-install-recommends $fb)"
                } else {
                    "export DEBIAN_FRONTEND=noninteractive; apt-get update && apt-get install -y --no-install-recommends ${item.pkg}"
                }
            }
            runCatching {
                linuxEngine.runInProotStreaming(cmd) { ln ->
                    logLines = (logLines + ln).takeLast(60)
                }
            }.onFailure { e ->
                logLines = (logLines + "ERROR: ${e.message}").takeLast(60)
            }
            busyPkg = null
            refreshTick++
        }
    }

    CamelChromeShell(
        title = "DEBIAN TRIXIE GUI INSTALLER",
        subtitle = "DEBIAN 13 ARM64 • ${DebianGuiCatalog.size} DESKTOP APPLICATIONS",
        statusText = if (busyPkg != null) "INSTALLING / UPDATING $busyPkg..." else "CLICK & GO APP STORE READY",
        onBack = onBack
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!debianReady) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFF47252B))
                        .border(1.dp, pal.red, RoundedCornerShape(10.dp)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Install Debian XFCE4 Desktop first to add GUI apps.", color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Button(onClick = onSetupDebian, colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                        Text("SETUP", color = Color(0xFF0A1017), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search GUI tools (Blender, GIMP, VLC, Kdenlive...)", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                cats.forEach { cat ->
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(cat, fontSize = 11.sp, maxLines = 1) }
                    )
                }
            }

            if (busyPkg != null) LinearProgressIndicator(Modifier.fillMaxWidth(), color = pal.gold, trackColor = pal.card)

            if (showLog) {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Color(0xFF090E14)).border(1.dp, pal.border, RoundedCornerShape(8.dp)).padding(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("APT OUTPUT LOG", color = pal.gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("Hide", color = pal.cyan, fontSize = 10.sp, modifier = Modifier.clickable { showLog = false })
                    }
                    SelectionContainer {
                        Text(
                            logLines.takeLast(8).joinToString("\n"),
                            color = pal.textDim, fontSize = 10.sp, fontFamily = FontFamily.Monospace,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 95.dp).verticalScroll(rememberScrollState())
                        )
                    }
                }
            }

            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.pkg }) { item ->
                    val installed = remember(refreshTick, item.pkg) {
                        debianReady && isDebianAppInstalled(linuxEngine.rootfsDir, item)
                    }
                    val isThisBusy = busyPkg == item.pkg
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(pal.card)
                            .border(1.dp, if (installed) pal.green.copy(alpha = 0.7f) else pal.border, RoundedCornerShape(14.dp))
                            .combinedClickable(
                                onClick = {},
                                onLongClick = { onTip(TipInfo(item.name, "${item.desc}\n\nDebian package: ${item.pkg}\nCategory: ${item.category}\n\nAfter installing, launch it from XFCE Applications Menu or Terminal (${item.bin}).")) }
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GuiToolBadgeIcon(item)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(item.name, color = pal.textMain, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(item.desc, color = pal.textDim, fontSize = 11.sp, maxLines = 1)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Debian Trixie • ${item.pkg}",
                                    color = pal.gold, fontSize = 9.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(pal.panel).padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                if (installed) Text("✓ Installed", color = pal.green, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (isThisBusy) {
                            CircularProgressIndicator(Modifier.size(24.dp), color = pal.gold, strokeWidth = 2.5.dp)
                        } else if (installed) {
                            OutlinedButton(
                                enabled = debianReady && busyPkg == null,
                                onClick = { runPkgAction(item, remove = true) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("Remove", color = pal.red, fontSize = 11.sp) }
                        } else {
                            Button(
                                enabled = debianReady && busyPkg == null,
                                onClick = { runPkgAction(item, remove = false) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD70A53)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) { Text("Install", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

data class AudioTrack(val title: String, val pathOrUri: String, val isContentUri: Boolean = false)

object CamelMusicController {
    private var player: MediaPlayer? = null
    var tracks by mutableStateOf<List<AudioTrack>>(emptyList())
    var currentIndex by mutableIntStateOf(-1)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableIntStateOf(0)
    var durationMs by mutableIntStateOf(0)
    var repeatOne by mutableStateOf(false)
    var lastError by mutableStateOf<String?>(null)

    fun scanLocalTracks() {
        val dirs = listOf(
            File("/sdcard/Download/music"),
            File("/sdcard/Music"),
            File("/sdcard/Download")
        )
        val found = mutableListOf<AudioTrack>()
        val seen = HashSet<String>()
        val exts = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac")
        for (d in dirs) {
            if (!d.isDirectory) continue
            d.listFiles()?.sortedBy { it.name.lowercase() }?.forEach { f ->
                if (f.isFile && f.extension.lowercase() in exts && seen.add(f.absolutePath)) {
                    found.add(AudioTrack(f.nameWithoutExtension, f.absolutePath, false))
                }
            }
        }
        val existingUriTracks = tracks.filter { it.isContentUri }
        tracks = found + existingUriTracks
    }

    fun playAt(ctx: Context, idx: Int) {
        if (idx !in tracks.indices) return
        val tr = tracks[idx]
        runCatching {
            player?.stop()
            player?.release()
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                if (tr.isContentUri) setDataSource(ctx, Uri.parse(tr.pathOrUri))
                else setDataSource(tr.pathOrUri)
                prepare()
                start()
                setOnCompletionListener {
                    if (repeatOne) playAt(ctx, currentIndex)
                    else if (tracks.isNotEmpty()) playAt(ctx, (currentIndex + 1) % tracks.size)
                }
            }
            player = mp
            currentIndex = idx
            isPlaying = true
            durationMs = mp.duration.coerceAtLeast(1)
            positionMs = 0
            lastError = null
        }.onFailure {
            lastError = "Cannot play ${tr.title}: ${it.message}"
            isPlaying = false
        }
    }

    fun togglePlayPause() {
        val mp = player ?: return
        runCatching {
            if (mp.isPlaying) { mp.pause(); isPlaying = false }
            else { mp.start(); isPlaying = true }
        }
    }

    fun seekTo(ms: Int) {
        runCatching { player?.seekTo(ms); positionMs = ms }
    }

    fun poll() {
        val mp = player ?: return
        runCatching {
            isPlaying = mp.isPlaying
            positionMs = mp.currentPosition
            if (mp.duration > 0) durationMs = mp.duration
        }
    }

    fun stopAndRelease() {
        runCatching { player?.stop(); player?.release() }
        player = null
        isPlaying = false
        positionMs = 0
    }
}

private fun formatMs(ms: Int): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
}

@Composable
fun CamelMusicPlayerScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current

    val pickMp3 = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val added = uris.map { u ->
                var name = u.lastPathSegment ?: "Audio Track"
                runCatching {
                    ctx.contentResolver.query(u, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) name = c.getString(0)
                    }
                }
                AudioTrack(name.substringBeforeLast('.'), u.toString(), true)
            }
            val startIdx = CamelMusicController.tracks.size
            CamelMusicController.tracks = CamelMusicController.tracks + added
            CamelMusicController.playAt(ctx, startIdx)
        }
    }

    LaunchedEffect(Unit) {
        CamelMusicController.scanLocalTracks()
        while (true) {
            CamelMusicController.poll()
            delay(400L)
        }
    }

    val cur = CamelMusicController.tracks.getOrNull(CamelMusicController.currentIndex)

    CamelChromeShell(
        title = "CAMEL MUSIC PLAYER",
        subtitle = "${CamelMusicController.tracks.size} TRACKS • /sdcard/Download/music & LOCAL MP3",
        statusText = if (cur != null) "${if (CamelMusicController.isPlaying) "PLAYING" else "PAUSED"}: ${cur.title}" else "SELECT AN MP3 TRACK TO PLAY",
        onBack = onBack
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Now Playing card
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.card)
                    .border(1.2.dp, Brush.horizontalGradient(listOf(pal.gold, pal.borderEnd)), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MusicPlayerTileIcon(Modifier.size(54.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cur?.title ?: "No Track Selected", color = pal.gold, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            if (cur != null) "${formatMs(CamelMusicController.positionMs)} / ${formatMs(CamelMusicController.durationMs)}"
                            else "Plays in background while using Camel Hook",
                            color = pal.textDim, fontSize = 11.sp
                        )
                    }
                    OutlinedButton(onClick = { CamelMusicController.repeatOne = !CamelMusicController.repeatOne }) {
                        Text(if (CamelMusicController.repeatOne) "1x" else "ALL", color = pal.gold, fontSize = 11.sp)
                    }
                }

                Slider(
                    value = if (CamelMusicController.durationMs > 0) CamelMusicController.positionMs.toFloat() / CamelMusicController.durationMs else 0f,
                    onValueChange = { frac ->
                        CamelMusicController.seekTo((frac * CamelMusicController.durationMs).toInt())
                    },
                    enabled = cur != null
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            val list = CamelMusicController.tracks
                            if (list.isNotEmpty()) {
                                val prev = if (CamelMusicController.currentIndex <= 0) list.lastIndex else CamelMusicController.currentIndex - 1
                                CamelMusicController.playAt(ctx, prev)
                            }
                        },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.panel)
                    ) { Text("⏮ PREV", color = pal.textMain, fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                    Button(
                        onClick = {
                            if (cur == null && CamelMusicController.tracks.isNotEmpty()) CamelMusicController.playAt(ctx, 0)
                            else CamelMusicController.togglePlayPause()
                        },
                        modifier = Modifier.weight(1.3f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)
                    ) { Text(if (CamelMusicController.isPlaying) "⏸ PAUSE" else "▶ PLAY", color = Color(0xFF0A1017), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }

                    Button(
                        onClick = {
                            val list = CamelMusicController.tracks
                            if (list.isNotEmpty()) CamelMusicController.playAt(ctx, (CamelMusicController.currentIndex + 1) % list.size)
                        },
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.panel)
                    ) { Text("NEXT ⏭", color = pal.textMain, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
            }

            if (CamelMusicController.lastError != null) {
                Text(CamelMusicController.lastError!!, color = pal.red, fontSize = 11.sp)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { pickMp3.launch(arrayOf("audio/*")) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.gold)) {
                    Text("+ PICK MP3 FILES", color = Color(0xFF0A1017), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { CamelMusicController.scanLocalTracks() }, modifier = Modifier.weight(0.8f)) {
                    Text("RESCAN", color = pal.gold, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { CamelMusicController.stopAndRelease() }, modifier = Modifier.weight(0.7f)) {
                    Text("STOP", color = pal.red, fontSize = 11.sp)
                }
            }

            if (CamelMusicController.tracks.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No MP3s found yet in /sdcard/Download/music.\nGrant Storage access or tap + PICK MP3 FILES.", color = pal.textDim, fontSize = 12.sp)
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CamelMusicController.tracks.indices.toList()) { idx ->
                        val t = CamelMusicController.tracks[idx]
                        val active = idx == CamelMusicController.currentIndex
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (active) pal.tileBg else pal.card)
                                .border(1.dp, if (active) pal.gold else pal.border, RoundedCornerShape(10.dp))
                                .clickable { CamelMusicController.playAt(ctx, idx) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${idx + 1}. ${t.title}", color = if (active) pal.gold else pal.textMain, fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(if (active && CamelMusicController.isPlaying) "♫ PLAYING" else "▶", color = if (active) pal.green else pal.textDim, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun KasserineStoriesWebViewScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    BackHandler { onBack() }
    val assetLoader = remember {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
            .build()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    webChromeClient = WebChromeClient()
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: android.webkit.WebResourceRequest
                        ) = assetLoader.shouldInterceptRequest(request.url)
                    }
                    loadUrl("https://appassets.androidplatform.net/assets/kasserine_stories/index.html")
                }
            }
        )
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xCC111626))
                .border(1.dp, pal.gold, RoundedCornerShape(8.dp))
                .clickable { onBack() }
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text("✕ EXIT", color = pal.gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}
