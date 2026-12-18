package com.camelos.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.*
import android.view.Choreographer
import android.view.SurfaceHolder
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.termux.x11.LorieView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

class DisplayActivity : ComponentActivity() {
    private var serviceMessenger: Messenger? = null
    private var lorieView: LorieView? = null
    private var bionicX: BionicXServer? = null
    private val bionicMode: Boolean by lazy { intent.getStringExtra("wine_cmd") != null }
    private fun bionicView(ctx: Context): android.view.View {
        val bx = BionicXServer(ctx, 1280, 720); bionicX = bx; bx.start()
        statusText = "Winlator X"
        mainHandler.postDelayed({ launchSessionWhenReady() }, 800)
        return bx.root
    }
    private var pendingSurface: android.view.Surface? = null
    private var desktopProc: java.lang.Process? = null
    private var wineProc: java.lang.Process? = null
    private var x11Ready = false
    private var lastW = 1920
    private var lastH = 1080
    private var statusText by mutableStateOf("Starting X11...")
    private var audioStatus by mutableStateOf("PA:...")
    private var showSessionMenu by mutableStateOf(false)
    private var cursorX by mutableFloatStateOf(400f)
    private var cursorY by mutableFloatStateOf(300f)
    private lateinit var linux: LinuxEngine
    private lateinit var audio: AudioEngine
    private val cursorState = IntArray(6)
    private var baseResMode = "Native"
    private var activeResOverride: String? = null
    private var lastResCheckMs = 0L
    private var inputControlsView: com.winlator.widget.InputControlsView? = null
    private var activeProfileName by mutableStateOf("Off")
    private var showInputDialog by mutableStateOf(false)
    private var overlayOpacity by mutableFloatStateOf(0.4f)

    private fun xKeyToAndroidKey(xId: Int): Int = when (xId) {
        9 -> android.view.KeyEvent.KEYCODE_ESCAPE
        in 10..18 -> android.view.KeyEvent.KEYCODE_1 + (xId - 10)
        19 -> android.view.KeyEvent.KEYCODE_0
        20 -> android.view.KeyEvent.KEYCODE_MINUS
        21 -> android.view.KeyEvent.KEYCODE_EQUALS
        22 -> android.view.KeyEvent.KEYCODE_DEL
        23 -> android.view.KeyEvent.KEYCODE_TAB
        24 -> android.view.KeyEvent.KEYCODE_Q
        25 -> android.view.KeyEvent.KEYCODE_W
        26 -> android.view.KeyEvent.KEYCODE_E
        27 -> android.view.KeyEvent.KEYCODE_R
        28 -> android.view.KeyEvent.KEYCODE_T
        29 -> android.view.KeyEvent.KEYCODE_Y
        30 -> android.view.KeyEvent.KEYCODE_U
        31 -> android.view.KeyEvent.KEYCODE_I
        32 -> android.view.KeyEvent.KEYCODE_O
        33 -> android.view.KeyEvent.KEYCODE_P
        34 -> android.view.KeyEvent.KEYCODE_LEFT_BRACKET
        35 -> android.view.KeyEvent.KEYCODE_RIGHT_BRACKET
        36, 104 -> android.view.KeyEvent.KEYCODE_ENTER
        37 -> android.view.KeyEvent.KEYCODE_CTRL_LEFT
        38 -> android.view.KeyEvent.KEYCODE_A
        39 -> android.view.KeyEvent.KEYCODE_S
        40 -> android.view.KeyEvent.KEYCODE_D
        41 -> android.view.KeyEvent.KEYCODE_F
        42 -> android.view.KeyEvent.KEYCODE_G
        43 -> android.view.KeyEvent.KEYCODE_H
        44 -> android.view.KeyEvent.KEYCODE_J
        45 -> android.view.KeyEvent.KEYCODE_K
        46 -> android.view.KeyEvent.KEYCODE_L
        47 -> android.view.KeyEvent.KEYCODE_SEMICOLON
        48 -> android.view.KeyEvent.KEYCODE_APOSTROPHE
        49 -> android.view.KeyEvent.KEYCODE_GRAVE
        50 -> android.view.KeyEvent.KEYCODE_SHIFT_LEFT
        51 -> android.view.KeyEvent.KEYCODE_BACKSLASH
        52 -> android.view.KeyEvent.KEYCODE_Z
        53 -> android.view.KeyEvent.KEYCODE_X
        54 -> android.view.KeyEvent.KEYCODE_C
        55 -> android.view.KeyEvent.KEYCODE_V
        56 -> android.view.KeyEvent.KEYCODE_B
        57 -> android.view.KeyEvent.KEYCODE_N
        58 -> android.view.KeyEvent.KEYCODE_M
        59 -> android.view.KeyEvent.KEYCODE_COMMA
        60 -> android.view.KeyEvent.KEYCODE_PERIOD
        61 -> android.view.KeyEvent.KEYCODE_SLASH
        62 -> android.view.KeyEvent.KEYCODE_SHIFT_RIGHT
        64 -> android.view.KeyEvent.KEYCODE_ALT_LEFT
        65 -> android.view.KeyEvent.KEYCODE_SPACE
        66 -> android.view.KeyEvent.KEYCODE_CAPS_LOCK
        in 67..76 -> android.view.KeyEvent.KEYCODE_F1 + (xId - 67)
        95 -> android.view.KeyEvent.KEYCODE_F11
        96 -> android.view.KeyEvent.KEYCODE_F12
        105 -> android.view.KeyEvent.KEYCODE_CTRL_RIGHT
        108 -> android.view.KeyEvent.KEYCODE_ALT_RIGHT
        110 -> android.view.KeyEvent.KEYCODE_MOVE_HOME
        111 -> android.view.KeyEvent.KEYCODE_DPAD_UP
        112 -> android.view.KeyEvent.KEYCODE_PAGE_UP
        113 -> android.view.KeyEvent.KEYCODE_DPAD_LEFT
        114 -> android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        115 -> android.view.KeyEvent.KEYCODE_MOVE_END
        116 -> android.view.KeyEvent.KEYCODE_DPAD_DOWN
        117 -> android.view.KeyEvent.KEYCODE_PAGE_DOWN
        118 -> android.view.KeyEvent.KEYCODE_INSERT
        119 -> android.view.KeyEvent.KEYCODE_FORWARD_DEL
        else -> 0
    }
    private val mainHandler = Handler(Looper.getMainLooper())

    private val cursorTicker = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            val lv = lorieView
            if (lv != null && lv.fetchCursor(cursorState) && lv.width > 0 && lv.height > 0) {
                cursorX = cursorState[0].toFloat() * lv.width / lv.x11Width
                cursorY = cursorState[1].toFloat() * lv.height / lv.x11Height
            }
            if (!isFinishing && !isDestroyed) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private fun syncSurfaces() {
        if (!x11Ready) return
        pendingSurface?.let { sendSurface(X11Service.MSG_SURFACE, it) }
        lorieView?.resizeDisplay(lastW, lastH)
    }

    private val replyMessenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            if (msg.what == X11Service.MSG_SURFACE_ACK) {
                lorieView?.resizeDisplay(lastW, lastH)
            } else if (msg.what == X11Service.MSG_XFD) {
                val pfd = if (Build.VERSION.SDK_INT >= 33) {
                    msg.data.getParcelable("pfd", ParcelFileDescriptor::class.java)
                } else {
                    @Suppress("DEPRECATION") msg.data.getParcelable("pfd")
                }
                if (pfd != null) {
                    x11Ready = true
                    lorieView?.activity?.onConnectionChanged = Runnable {
                        mainHandler.post { lorieView?.resizeDisplay(lastW, lastH) }
                    }
                    lorieView?.attachFd(pfd.detachFd())
                    syncSurfaces()
                    statusText = "X11 :0"
                    launchSessionWhenReady()
                }
            }
        }
    })

    private fun launchSessionWhenReady() {
        val wineCmd = intent.getStringExtra("wine_cmd")
        if (wineCmd != null) {
            if (wineProc != null && wineProc?.isAlive == true) return
            Thread {
                val rawW = lorieView?.x11Width ?: 1280
                val rawH = lorieView?.x11Height ?: 720
                val w = if (rawW > 1280) 1280 else rawW
                val h = if (rawW > 1280) (rawH * 1280 / rawW) else rawH
                val args = if (wineCmd == "desktop") {
                    listOf("C:\\windows\\system32\\explorer.exe", "/desktop=shell,${w}x${h}", "C:\\windows\\system32\\notepad.exe")
                } else if (wineCmd == "winecfg") {
                    listOf("C:\\windows\\system32\\explorer.exe", "/desktop=CAMEL,${w}x${h}", "C:\\windows\\system32\\winecfg.exe")
                } else {
                    listOf("C:\\windows\\system32\\explorer.exe", "/desktop=CAMEL,${w}x${h}", wineCmd)
                }
                runCatching { runCatching { wineProc = WindowsEngine(this@DisplayActivity).launchExe(args, hud = (wineCmd != "winecfg")) }.onFailure { e -> File(linux.tmpDir, "wine.log").appendText("\nCRASH: ${e.stackTraceToString()}\n") } }.onFailure { e -> File(linux.tmpDir, "wine.log").appendText("\nCRASH: ${e.stackTraceToString()}\n") }
                runOnUiThread { statusText = "Winlator Bionic" }
                Thread.sleep(1500)
                val p = wineProc
                if (p != null && !p.isAlive) {
                    runOnUiThread { statusText = "Wine exit=${p.exitValue()}" }
                }
            }.start()
            return
        }
        if (desktopProc != null && desktopProc?.isAlive == true) return
        Thread {
            if (linux.hasDesktop()) {
                desktopProc = linux.startDesktopBackground()
                runOnUiThread { statusText = "XFCE4" }
            } else {
                runOnUiThread { statusText = "Setup XFCE4 first" }
            }
        }.start()
    }

    private val conn = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            serviceMessenger = Messenger(binder)
            val m = Message.obtain(null, X11Service.MSG_INIT).apply { replyTo = replyMessenger }
            serviceMessenger?.send(m)
        }
        override fun onServiceDisconnected(name: ComponentName?) { serviceMessenger = null; x11Ready = false }
    }

    private fun sendSurface(what: Int, s: android.view.Surface?) {
        val m = Message.obtain(null, what).apply { data = Bundle().apply { putParcelable("surface", s) } }
        runCatching { serviceMessenger?.send(m) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        runCatching {
            val dos = File(filesDir, "winlator/prefix/dosdevices")
            for (n in listOf("d:", "e:")) {
                val l = java.nio.file.Paths.get(dos.path, n)
                if (java.nio.file.Files.isSymbolicLink(l)) java.nio.file.Files.delete(l)
            }
        }
        linux = LinuxEngine(this)
        audio = AudioEngine(this)
        audioStatus = audio.start()

        val prefs = getSharedPreferences("camel_cfg", MODE_PRIVATE)
        val resMode = prefs.getString("res", "Native") ?: "Native"
        baseResMode = resMode
        val scale = if (resMode == "Native") 2 else 1
        val dpi = when (resMode) { "Native" -> 80; "1080p" -> 108; else -> 96 }
        val xsettingsFile = File(linux.rootfsDir, "root/.config/xfce4/xfconf/xfce-perchannel-xml/xsettings.xml")
        val existingXml = if (xsettingsFile.exists()) xsettingsFile.readText() else ""
        val defaultTheme = when {
            File(linux.rootfsDir, "root/.themes/Kali-Dark").exists() || File(linux.rootfsDir, "usr/share/themes/Kali-Dark").exists() -> "Kali-Dark"
            File(linux.rootfsDir, "root/.themes/Qogir-Dark").exists() || File(linux.rootfsDir, "usr/share/themes/Qogir-Dark").exists() -> "Qogir-Dark"
            else -> "Adwaita"
        }
        val defaultIcon = when {
            File(linux.rootfsDir, "root/.icons/Papirus-Dark").exists() || File(linux.rootfsDir, "usr/share/icons/Papirus-Dark").exists() -> "Papirus-Dark"
            File(linux.rootfsDir, "root/.icons/Papirus").exists() || File(linux.rootfsDir, "usr/share/icons/Papirus").exists() -> "Papirus"
            else -> "Adwaita"
        }
        val themeName = Regex("name=\"ThemeName\"[^>]*value=\"([^\"]+)\"").find(existingXml)?.groupValues?.get(1) ?: defaultTheme
        val iconName = Regex("name=\"IconThemeName\"[^>]*value=\"([^\"]+)\"").find(existingXml)?.groupValues?.get(1) ?: defaultIcon
        xsettingsFile.apply {
            parentFile?.mkdirs()
            writeText(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<channel name=\"xsettings\" version=\"1.0\">\n" +
                "  <property name=\"Net\" type=\"empty\">\n" +
                "    <property name=\"ThemeName\" type=\"string\" value=\"$themeName\"/>\n" +
                "    <property name=\"IconThemeName\" type=\"string\" value=\"$iconName\"/>\n" +
                "  </property>\n" +
                "  <property name=\"Xft\" type=\"empty\">\n" +
                "    <property name=\"DPI\" type=\"int\" value=\"$dpi\"/>\n" +
                "  </property>\n" +
                "  <property name=\"Gdk\" type=\"empty\">\n" +
                "    <property name=\"WindowScalingFactor\" type=\"int\" value=\"$scale\"/>\n" +
                "  </property>\n" +
                "</channel>\n"
            )
        }

        if (!bionicMode) bindService(Intent(this, X11Service::class.java), conn, Context.BIND_AUTO_CREATE)
        Choreographer.getInstance().postFrameCallback(cursorTicker)

        setContent {
            val scope = rememberCoroutineScope()
            var trackpad by remember { mutableStateOf(prefs.getBoolean("trackpad", true)) }
            BackHandler { showSessionMenu = !showSessionMenu }

            Box(Modifier.fillMaxSize().background(Color(0xFF080B14))) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        if (bionicMode) bionicView(ctx) else LorieView(ctx).also { view ->
                            lorieView = view
                            view.trackpadMode = trackpad
                            view.resMode = resMode
                            view.holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(h: SurfaceHolder) { pendingSurface = h.surface; syncSurfaces() }
                                override fun surfaceChanged(h: SurfaceHolder, f: Int, w: Int, h2: Int) {
                                    lastW = w; lastH = h2; pendingSurface = h.surface; syncSurfaces()
                                }
                                override fun surfaceDestroyed(h: SurfaceHolder) {
                                    pendingSurface = null; if (x11Ready) sendSurface(X11Service.MSG_SURFACE, null)
                                }
                            })
                        }
                    }
                )

                if (!bionicMode) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            com.winlator.widget.InputControlsView(ctx).also { icv ->
                                inputControlsView = icv
                                icv.setOverlayOpacity(overlayOpacity)
                                icv.setFallbackTouchView(lorieView)
                                icv.visibility = if (activeProfileName != "Off") android.view.View.VISIBLE else android.view.View.GONE
                                icv.setExternalInputSink(object : com.winlator.widget.InputControlsView.ExternalInputSink {
                                    override fun onXKey(xKeycodeId: Int, down: Boolean) {
                                        val ak = xKeyToAndroidKey(xKeycodeId)
                                        if (ak > 0) lorieView?.injectAndroidKey(ak, down)
                                    }
                                    override fun onMouseButton(buttonCode: Int, down: Boolean) {
                                        lorieView?.injectMouseBtn(buttonCode, down)
                                    }
                                    override fun onMouseMoveDelta(dx: Float, dy: Float) {
                                        lorieView?.injectMouseDelta(dx, dy)
                                    }
                                })
                            }
                        },
                        update = { icv ->
                            icv.setFallbackTouchView(lorieView)
                            icv.setOverlayOpacity(overlayOpacity)
                            icv.visibility = if (activeProfileName != "Off" && icv.getProfile() != null) android.view.View.VISIBLE else android.view.View.GONE
                        }
                    )
                }

                if (trackpad && !showSessionMenu && !bionicMode) {
                    Canvas(Modifier.offset { IntOffset(cursorX.roundToInt(), cursorY.roundToInt()) }.size(8.dp)) {
                        val p = Path().apply {
                            moveTo(0f, 0f); lineTo(0f, size.height * 0.85f)
                            lineTo(size.width * 0.28f, size.height * 0.62f)
                            lineTo(size.width * 0.48f, size.height * 0.95f)
                            lineTo(size.width * 0.62f, size.height * 0.87f)
                            lineTo(size.width * 0.42f, size.height * 0.55f)
                            lineTo(size.width * 0.78f, size.height * 0.55f); close()
                        }
                        drawPath(p, Color.White)
                        drawPath(p, Color.Black, style = Stroke(width = 1.3f))
                    }
                }

                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 6.dp)
                        .background(Color(0xCC111D38), RoundedCornerShape(6.dp))
                        .border(1.dp, Color(0xFF344B7A), RoundedCornerShape(6.dp))
                        .clickable { showSessionMenu = !showSessionMenu }
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("☰", color = Color(0xFFD4A34B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("MENU", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                if (showInputDialog && !bionicMode) {
                    val profiles = remember(showInputDialog) {
                        runCatching { com.winlator.inputcontrols.InputControlsManager(this@DisplayActivity).getProfiles(true) }.getOrDefault(arrayListOf())
                    }
                    AlertDialog(
                        onDismissRequest = { showInputDialog = false },
                        containerColor = Color(0xFF111626), titleContentColor = Color(0xFFE6C15A),
                        title = { Text("Input Controls", fontSize = 15.sp) },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Opacity: ${(overlayOpacity * 100).roundToInt()}%", color = Color.LightGray, fontSize = 12.sp)
                                Slider(value = overlayOpacity, onValueChange = {
                                    overlayOpacity = it
                                    inputControlsView?.setOverlayOpacity(it)
                                }, valueRange = 0.15f..0.9f)
                                Button(onClick = {
                                    activeProfileName = "Off"
                                    inputControlsView?.setProfile(null)
                                    inputControlsView?.visibility = android.view.View.GONE
                                    showInputDialog = false
                                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = if (activeProfileName == "Off") Color(0xFF2B3A63) else Color(0xFF1D253D))) {
                                    Text("Off (Disabled)", color = Color.White)
                                }
                                profiles.forEach { prof ->
                                    Button(onClick = {
                                        activeProfileName = prof.getName()
                                        inputControlsView?.setProfile(prof)
                                        inputControlsView?.setShowTouchscreenControls(true)
                                        inputControlsView?.visibility = android.view.View.VISIBLE
                                        inputControlsView?.invalidate()
                                        showInputDialog = false
                                    }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = if (activeProfileName == prof.getName()) Color(0xFF2B3A63) else Color(0xFF1D253D))) {
                                        Text(prof.getName(), color = Color(0xFFE6C15A))
                                    }
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showInputDialog = false }) { Text("Close", color = Color(0xFFE6C15A)) } }
                    )
                }

                if (showSessionMenu) {
                    val gpuPref = remember { prefs.getString("gfx", "KGSL Freedreno") ?: "KGSL Freedreno" }
                    val gpuLabel = when (gpuPref) {
                        "Zink Vulkan", "VirGL" -> "Adreno 830™ (Zink Vulkan)"
                        "LLVMpipe" -> "LLVMpipe (Software)"
                        else -> "Adreno 830™ (Freedreno KGSL driver)"
                    }
                    val hostLabel = remember {
                        val mfg = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }
                        if (Build.MODEL.startsWith(mfg, true)) Build.MODEL else "$mfg ${Build.MODEL}"
                    }
                    val osLabel = if (bionicMode) "Android Bionic Wine" else "Debian GNU/Linux 13 (Trixie)"

                    Box(
                        Modifier
                            .fillMaxSize()
                            .clickable(
                                indication = null,
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                            ) { showSessionMenu = false }
                    ) {
                        Column(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 30.dp, end = 10.dp)
                                .width(270.dp)
                                .background(Color(0xF0111D38), RoundedCornerShape(10.dp))
                                .border(1.dp, Color(0xFF344B7A), RoundedCornerShape(10.dp))
                                .clickable(
                                    indication = null,
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                ) {}
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("▪ OS: $osLabel", color = Color(0xFFE2E8F0), fontSize = 11.sp)
                                Text("▪ HOST: $hostLabel", color = Color(0xFFE2E8F0), fontSize = 11.sp)
                                Text("▪ GPU: $gpuLabel", color = Color(0xFFE2E8F0), fontSize = 11.sp)
                            }

                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF182747), RoundedCornerShape(6.dp))
                                    .border(1.dp, Color(0xFFD4A34B), RoundedCornerShape(6.dp))
                                    .clickable {
                                        showSessionMenu = false
                                        mainHandler.postDelayed({ lorieView?.showKeyboard() }, 150)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text("▪ KEYBOARD", color = Color(0xFFE6C15A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }

                            if (!bionicMode) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF182747), RoundedCornerShape(6.dp))
                                        .border(1.dp, Color(0xFFD4A34B), RoundedCornerShape(6.dp))
                                        .clickable {
                                            showSessionMenu = false
                                            showInputDialog = true
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp)
                                ) {
                                    Text("▪ INPUT CONTROLLER ($activeProfileName)", color = Color(0xFFE6C15A), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }

                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF182747), RoundedCornerShape(6.dp))
                                        .border(1.dp, Color(0xFFD4A34B), RoundedCornerShape(6.dp))
                                        .clickable {
                                            trackpad = !trackpad
                                            lorieView?.trackpadMode = trackpad
                                            prefs.edit().putBoolean("trackpad", trackpad).apply()
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text("▪ POINTER: ${if (trackpad) "TRACKPAD" else "DIRECT TOUCH"}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF182747), RoundedCornerShape(6.dp))
                                        .border(1.dp, Color(0xFFD4A34B), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("▪ CONTROLLER TRANSPARENCY", color = Color(0xFFE6C15A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("${(overlayOpacity * 100).roundToInt()}%", color = Color.White, fontSize = 11.sp, modifier = Modifier.width(36.dp))
                                        Slider(
                                            value = overlayOpacity,
                                            onValueChange = {
                                                overlayOpacity = it
                                                inputControlsView?.setOverlayOpacity(it)
                                            },
                                            valueRange = 0.15f..1.0f,
                                            modifier = Modifier.weight(1f).height(24.dp)
                                        )
                                    }
                                }
                            }

                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { finish() }
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("← EXIT TO MENU", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }

                            Text(
                                "CAMEL HOOK ™ VERSION: 0.1-ALPHA PRE-RELEASE",
                                color = Color(0xFFD4A34B),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        Choreographer.getInstance().removeFrameCallback(cursorTicker)
        wineProc?.destroyForcibly()
        desktopProc?.destroyForcibly()
        runCatching { File(linux.tmpDir, ".camel_res_override").delete() }
        linux.stopDesktop()
        audio.stop()
        bionicX?.stop()
        lorieView?.destroyNative()
        runCatching { unbindService(conn) }
        super.onDestroy()
    }
}
