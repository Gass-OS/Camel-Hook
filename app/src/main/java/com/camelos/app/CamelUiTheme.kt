package com.camelos.app

import android.content.Context
import android.os.StatFs
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CamelUiStyle {
    CYBER_SLATE, AURORA_FROST, ROYAL_GOLD, GLASS_DARK, GNOME_ADWAITA,
    COSMIC_NEON, SILK_GOLD, CYBER_PRISM
}

data class CamelPalette(
    val id: String,
    val name: String,
    val style: CamelUiStyle,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val panel: Color,
    val card: Color,
    val tileBg: Color,
    val tileHeader: Color,
    val border: Color,
    val borderEnd: Color,
    val gold: Color,
    val cyan: Color,
    val green: Color,
    val red: Color,
    val textMain: Color,
    val textDim: Color
)

val CamelThemes = listOf(
    CamelPalette(
        "slate", "Cyber Slate", CamelUiStyle.CYBER_SLATE,
        Color(0xFF0E1B24), Color(0xFF132530), Color(0xFF0A131A),
        Color(0xFF13222D), Color(0xFF182B38), Color(0xFF203645), Color(0xFF152632),
        Color(0xFF2D556B), Color(0xFF4BE0E8), Color(0xFF4BE0E8), Color(0xFF66F2D5),
        Color(0xFF52E58D), Color(0xFFFF6B7A), Color(0xFFF2F8FB), Color(0xFF9DB9C7)
    ),
    CamelPalette(
        "navy", "Aurora Frost", CamelUiStyle.AURORA_FROST,
        Color(0xFF18193B), Color(0xFF202A52), Color(0xFF101830),
        Color(0xFF1A2244), Color(0xFF232F5A), Color(0xFF2C3B6E), Color(0xFF1E294D),
        Color(0xFF5469A6), Color(0xFFA29BFE), Color(0xFF7AE8FA), Color(0xFFA29BFE),
        Color(0xFF5EF2B8), Color(0xFFFF7A90), Color(0xFFF6F8FF), Color(0xFFB5C3E8)
    ),
    CamelPalette(
        "obsidian", "Royal Gold", CamelUiStyle.ROYAL_GOLD,
        Color(0xFF121722), Color(0xFF181D2B), Color(0xFF0C0F17),
        Color(0xFF151A26), Color(0xFF1C2232), Color(0xFF22293B), Color(0xFF171C29),
        Color(0xFF8C6E33), Color(0xFFE6C15A), Color(0xFFE6C15A), Color(0xFFF5D882),
        Color(0xFF69E699), Color(0xFFE06C75), Color(0xFFF8F4EA), Color(0xFFC2B79F)
    ),
    CamelPalette(
        "glass", "Glass Dark", CamelUiStyle.GLASS_DARK,
        Color(0xFF0B0B0D), Color(0xFF111115), Color(0xFF070709),
        Color(0xFF16161A), Color(0xFF1E1E24), Color(0xFF23232A), Color(0xFF1A1A20),
        Color(0xFF32323B), Color(0xFF4A4A55), Color(0xFF3B9EFF), Color(0xFF6EC1FF),
        Color(0xFF52E58D), Color(0xFFFF6B7A), Color(0xFFF5F5F7), Color(0xFF9A9AA6)
    ),
    CamelPalette(
        "gnome", "GNOME Adwaita", CamelUiStyle.GNOME_ADWAITA,
        Color(0xFF1E1E1E), Color(0xFF1E1E1E), Color(0xFF1A1A1A),
        Color(0xFF242424), Color(0xFF2E2E32), Color(0xFF343438), Color(0xFF28282C),
        Color(0xFF45454A), Color(0xFF58585F), Color(0xFF3584E4), Color(0xFF78AEED),
        Color(0xFF57E389), Color(0xFFF66151), Color(0xFFFFFFFF), Color(0xFFB5B5BA)
    ),
    CamelPalette(
        "cosmic", "Cosmic Neon", CamelUiStyle.COSMIC_NEON,
        Color(0xFF070B1A), Color(0xFF11193B), Color(0xFF060914),
        Color(0xCC121A36), Color(0xCC161F3E), Color(0xCC1C264A), Color(0xFF101730),
        Color(0xFF4BE0E8), Color(0xFFB565FF), Color(0xFF4BE0E8), Color(0xFFB565FF),
        Color(0xFF52E58D), Color(0xFFFF6B7A), Color(0xFFF5F7FF), Color(0xFFA8B8DC)
    ),
    CamelPalette(
        "silk_gold", "Silk Gold", CamelUiStyle.SILK_GOLD,
        Color(0xFF0D0B08), Color(0xFF1F170B), Color(0xFF080705),
        Color(0xCC18140F), Color(0xCC1E1912), Color(0xCC262017), Color(0xFF14100B),
        Color(0xFFD4A34B), Color(0xFF7A5B22), Color(0xFFE6C15A), Color(0xFF4B9EFF),
        Color(0xFF69E699), Color(0xFFE06C75), Color(0xFFF9F4E8), Color(0xFFC4B89E)
    ),
    CamelPalette(
        "cyber_prism", "Cyber Prism", CamelUiStyle.CYBER_PRISM,
        Color(0xFF09101D), Color(0xFF141B36), Color(0xFF120C24),
        Color(0xCC131B2E), Color(0xBB192138), Color(0xBB202945), Color(0xFF101626),
        Color(0xFF4BE0E8), Color(0xFFEC4899), Color(0xFF4BE0E8), Color(0xFFEC4899),
        Color(0xFF52E58D), Color(0xFFFF6B7A), Color(0xFFF7F9FF), Color(0xFFB0BED9)
    )
)

fun paletteById(id: String): CamelPalette = CamelThemes.firstOrNull { it.id == id } ?: CamelThemes[0]

fun fontFamilyById(id: String): FontFamily = when (id) {
    "jakarta" -> FontFamily(Font(R.font.plus_jakarta_sans))
    "jetbrains" -> FontFamily(Font(R.font.jetbrains_mono))
    else -> FontFamily.SansSerif
}

val LocalCamelPalette = staticCompositionLocalOf { CamelThemes[0] }

@Composable
fun CamelThemeContainer(themeId: String, fontId: String, uiScale: Float, content: @Composable () -> Unit) {
    val pal = remember(themeId) { paletteById(themeId) }
    val ff = remember(fontId) { fontFamilyById(fontId) }
    val base = LocalDensity.current
    val scaledDensity = remember(base, uiScale) { Density(base.density, base.fontScale * uiScale.coerceIn(0.85f, 1.25f)) }
    val baseTypo = Typography()
    val typo = remember(ff) {
        Typography(
            displayLarge = baseTypo.displayLarge.copy(fontFamily = ff), headlineLarge = baseTypo.headlineLarge.copy(fontFamily = ff),
            headlineMedium = baseTypo.headlineMedium.copy(fontFamily = ff), titleLarge = baseTypo.titleLarge.copy(fontFamily = ff),
            titleMedium = baseTypo.titleMedium.copy(fontFamily = ff), titleSmall = baseTypo.titleSmall.copy(fontFamily = ff),
            bodyLarge = baseTypo.bodyLarge.copy(fontFamily = ff), bodyMedium = baseTypo.bodyMedium.copy(fontFamily = ff),
            bodySmall = baseTypo.bodySmall.copy(fontFamily = ff), labelLarge = baseTypo.labelLarge.copy(fontFamily = ff),
            labelMedium = baseTypo.labelMedium.copy(fontFamily = ff), labelSmall = baseTypo.labelSmall.copy(fontFamily = ff)
        )
    }
    val colors = darkColorScheme(primary = pal.gold, secondary = pal.cyan, background = pal.bgBottom, surface = pal.panel, onPrimary = Color.White, onBackground = pal.textMain, onSurface = pal.textMain)
    CompositionLocalProvider(LocalCamelPalette provides pal, LocalDensity provides scaledDensity) {
        MaterialTheme(colorScheme = colors, typography = typo, content = content)
    }
}

data class SmartGpuPreset(val familyName: String, val recommendedGfx: String, val reason: String)

fun detectSmartGpuPreset(ctx: Context): SmartGpuPreset {
    val prof = com.winlator.core.GpuAutoProfile.detect(ctx)
    return when (prof.family) {
        com.winlator.core.GpuAutoProfile.Family.ADRENO -> SmartGpuPreset("Qualcomm Adreno (${prof.renderer.ifEmpty { "KGSL" }})", "KGSL Freedreno", "Adreno GPU detected (/dev/kgsl-3d0): Freedreno KGSL + Turnip gives highest FPS (1240+ FPS).")
        com.winlator.core.GpuAutoProfile.Family.MALI -> SmartGpuPreset("ARM Mali (${prof.renderer.ifEmpty { "Mali" }})", "Zink Vulkan", "ARM Mali GPU detected: Zink Vulkan (or LLVMpipe fallback) selected—Freedreno KGSL is Adreno-only.")
        else -> SmartGpuPreset(prof.renderer.ifEmpty { "Generic GPU" }, "LLVMpipe", "Non-Adreno GPU detected: LLVMpipe software rendering provides safest compatibility.")
    }
}

data class HostStats(val cpuPct: Int, val gpuLabel: String, val ramPct: Int, val ramDetail: String, val diskPct: Int, val diskDetail: String)

fun readHostStats(ctx: Context, gfx: String): HostStats {
    var ramPct = 0; var ramDetail = "N/A"
    runCatching {
        val lines = File("/proc/meminfo").readLines()
        val totalKb = lines.firstOrNull { it.startsWith("MemTotal:") }?.replace(Regex("[^0-9]"), "")?.toLongOrNull() ?: 0L
        val availKb = lines.firstOrNull { it.startsWith("MemAvailable:") }?.replace(Regex("[^0-9]"), "")?.toLongOrNull() ?: 0L
        if (totalKb > 0L) {
            val usedKb = (totalKb - availKb).coerceAtLeast(0L)
            ramPct = ((usedKb * 100L) / totalKb).toInt().coerceIn(0, 100)
            ramDetail = "${usedKb / 1024} / ${totalKb / 1024} MB"
        }
    }
    var diskPct = 0; var diskDetail = "N/A"
    runCatching {
        val st = StatFs(ctx.filesDir.absolutePath); val total = st.totalBytes; val avail = st.availableBytes
        if (total > 0L) {
            val used = (total - avail).coerceAtLeast(0L)
            diskPct = ((used * 100L) / total).toInt().coerceIn(0, 100)
            diskDetail = "${used / (1024L * 1024L * 1024L)} / ${total / (1024L * 1024L * 1024L)} GB"
        }
    }
    var cpuPct = 22
    runCatching {
        val policies = File("/sys/devices/system/cpu/cpufreq").listFiles { f -> f.name.startsWith("policy") }.orEmpty()
        var sumRatio = 0f; var cnt = 0
        for (p in policies) {
            val cur = File(p, "scaling_cur_freq").takeIf { it.canRead() }?.readText()?.trim()?.toFloatOrNull()
            val max = File(p, "cpuinfo_max_freq").takeIf { it.canRead() }?.readText()?.trim()?.toFloatOrNull()
            if (cur != null && max != null && max > 0f) { sumRatio += (cur / max).coerceIn(0f, 1f); cnt++ }
        }
        if (cnt > 0) cpuPct = ((sumRatio / cnt) * 100f).toInt().coerceIn(5, 100)
    }
    val gpuLabel = when (gfx) {
        "Zink Vulkan", "VirGL" -> "Zink Vulkan"
        "LLVMpipe" -> "LLVMpipe (CPU)"
        else -> "Freedreno KGSL"
    }
    return HostStats(cpuPct, gpuLabel, ramPct, ramDetail, diskPct, diskDetail)
}

data class LinuxProfile(val id: String, val name: String, val distro: String = "Debian 13 Trixie", val de: String = "XFCE4", val gfx: String = "KGSL Freedreno", val mesaVer: String = "27.0")

object ProfileStore {
    private const val KEY_PROFILES = "linux_profiles_json"
    private const val KEY_ACTIVE = "active_profile_id"

    fun load(ctx: Context): Pair<List<LinuxProfile>, String> {
        val prefs = ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PROFILES, null)
        val defGfx = prefs.getString("gfx", "KGSL Freedreno") ?: "KGSL Freedreno"
        val defMesa = prefs.getString("mesa_ver", "27.0") ?: "27.0"
        val list = mutableListOf<LinuxProfile>()
        if (!raw.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(LinuxProfile(o.optString("id", "default"), o.optString("name", "DEFAULT"), o.optString("distro", "Debian 13 Trixie"), o.optString("de", "XFCE4"), o.optString("gfx", defGfx), o.optString("mesaVer", defMesa)))
                }
            }
        }
        if (list.isEmpty()) list.add(LinuxProfile("default", "DEFAULT", "Debian 13 Trixie", "XFCE4", defGfx, defMesa))
        val active = prefs.getString(KEY_ACTIVE, list[0].id) ?: list[0].id
        return list to (if (list.any { it.id == active }) active else list[0].id)
    }

    fun save(ctx: Context, list: List<LinuxProfile>, activeId: String) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id); put("name", p.name); put("distro", p.distro); put("de", p.de); put("gfx", p.gfx); put("mesaVer", p.mesaVer)
            })
        }
        ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE).edit().putString(KEY_PROFILES, arr.toString()).putString(KEY_ACTIVE, activeId).apply()
    }
}

data class TipInfo(val title: String, val body: String)

@Composable
fun CamelTipDialog(tip: TipInfo?, onDismiss: () -> Unit) {
    if (tip == null) return
    val pal = LocalCamelPalette.current
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = pal.panel, titleContentColor = pal.gold,
        title = { Text(tip.title, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = { Text(tip.body, color = pal.textMain, fontSize = 13.sp, lineHeight = 19.sp) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("GOT IT", color = pal.gold, fontWeight = FontWeight.Bold) } }
    )
}

@Composable
fun CamelGradientDivider(modifier: Modifier = Modifier) {
    val pal = LocalCamelPalette.current
    Box(
        modifier.fillMaxWidth().height(if (pal.style == CamelUiStyle.GNOME_ADWAITA || pal.style == CamelUiStyle.GLASS_DARK) 1.dp else 2.dp)
            .background(Brush.horizontalGradient(listOf(pal.border.copy(alpha = 0.2f), pal.gold, pal.borderEnd, pal.border.copy(alpha = 0.2f))))
    )
}

@Composable
fun rememberLiveClock(): Triple<String, String, String> {
    var triple by remember {
        val now = Date()
        Triple(
            SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now),
            SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(now),
            SimpleDateFormat("dd MMM", Locale.getDefault()).format(now)
        ).let { mutableStateOf(it) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            triple = Triple(
                SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(now),
                SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(now),
                SimpleDateFormat("dd MMM", Locale.getDefault()).format(now)
            )
            delay(1000L)
        }
    }
    return triple
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CamelClockWidget(timeStr: String, dateStr: String, shortDate: String) {
    val ctx = LocalContext.current
    val pal = LocalCamelPalette.current
    val prefs = remember { ctx.getSharedPreferences("camel_cfg", Context.MODE_PRIVATE) }
    var clockStyle by remember { mutableIntStateOf(prefs.getInt("clock_style", 1)) }
    var islandExpanded by remember { mutableStateOf(false) }
    val gfx = remember { prefs.getString("gfx", "KGSL Freedreno") ?: "KGSL Freedreno" }
    val stats = remember(islandExpanded) { if (islandExpanded) readHostStats(ctx, gfx) else null }

    fun cycleStyle() {
        clockStyle = (clockStyle + 1) % 4
        prefs.edit().putInt("clock_style", clockStyle).apply()
        islandExpanded = false
    }

    when (clockStyle) {
        1 -> { // Dynamic Island Pill (Tap to expand stats, Long-press to switch clock style)
            Column(
                Modifier
                    .animateContentSize()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF050608))
                    .border(1.2.dp, Brush.horizontalGradient(listOf(pal.gold, pal.borderEnd)), RoundedCornerShape(22.dp))
                    .combinedClickable(
                        onClick = { islandExpanded = !islandExpanded },
                        onLongClick = { cycleStyle() }
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(pal.green))
                    Text(timeStr, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("•", color = pal.gold, fontSize = 11.sp)
                    Text(shortDate, color = pal.textDim, fontSize = 10.sp)
                }
                if (islandExpanded && stats != null) {
                    Spacer(Modifier.height(4.dp))
                    Text("CPU ${stats.cpuPct}% • RAM ${stats.ramPct}% • ${stats.gpuLabel}", color = pal.gold, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        2 -> { // Boxed Telemetry
            Column(
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(pal.card)
                    .border(1.dp, pal.gold.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .combinedClickable(onClick = {}, onLongClick = { cycleStyle() })
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text("🕒 $timeStr", color = pal.gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("📅 $dateStr", color = pal.textDim, fontSize = 9.sp)
            }
        }
        3 -> { // Minimal Split
            Column(
                Modifier.combinedClickable(onClick = {}, onLongClick = { cycleStyle() }).padding(4.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(timeStr, color = pal.gold, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                Text(dateStr, color = pal.textDim, fontSize = 10.sp)
            }
        }
        else -> { // 0: Glowing Neon Pill
            Box(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(pal.gold.copy(alpha = 0.85f), pal.borderEnd.copy(alpha = 0.85f))))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .combinedClickable(onClick = {}, onLongClick = { cycleStyle() })
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(timeStr, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun CamelBackdropCanvas(style: CamelUiStyle, pal: CamelPalette) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        when (style) {
            CamelUiStyle.COSMIC_NEON -> {
                drawCircle(Brush.radialGradient(listOf(Color(0x444BE0E8), Color.Transparent), center = Offset(w * 0.25f, h * 0.28f), radius = w * 0.65f), radius = w * 0.65f, center = Offset(w * 0.25f, h * 0.28f))
                drawCircle(Brush.radialGradient(listOf(Color(0x44B565FF), Color.Transparent), center = Offset(w * 0.80f, h * 0.65f), radius = w * 0.70f), radius = w * 0.70f, center = Offset(w * 0.80f, h * 0.65f))
                val step = w / 10f
                for (i in 0..10) {
                    drawLine(Color(0x184BE0E8), Offset(i * step, h * 0.82f), Offset(w * 0.5f + (i - 5) * step * 1.8f, h), strokeWidth = 1.2f)
                }
                for (j in 0..4) {
                    val y = h * (0.84f + j * 0.04f)
                    drawLine(Color(0x184BE0E8), Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
                }
            }
            CamelUiStyle.SILK_GOLD -> {
                val p1 = Path().apply {
                    moveTo(0f, h * 0.15f)
                    cubicTo(w * 0.4f, h * 0.05f, w * 0.6f, h * 0.45f, w, h * 0.25f)
                    lineTo(w, h * 0.62f)
                    cubicTo(w * 0.55f, h * 0.80f, w * 0.35f, h * 0.40f, 0f, h * 0.52f)
                    close()
                }
                drawPath(p1, Brush.linearGradient(listOf(Color(0x33D4A34B), Color(0x117A5B22), Color(0x2AE6C15A))))
                drawCircle(Brush.radialGradient(listOf(Color(0x33E6C15A), Color.Transparent), center = Offset(w * 0.75f, h * 0.72f), radius = w * 0.6f), radius = w * 0.6f, center = Offset(w * 0.75f, h * 0.72f))
            }
            CamelUiStyle.CYBER_PRISM -> {
                drawCircle(Brush.radialGradient(listOf(Color(0x404BE0E8), Color.Transparent), center = Offset(w * 0.68f, h * 0.25f), radius = w * 0.6f), radius = w * 0.6f, center = Offset(w * 0.68f, h * 0.25f))
                drawCircle(Brush.radialGradient(listOf(Color(0x40EC4899), Color.Transparent), center = Offset(w * 0.32f, h * 0.65f), radius = w * 0.65f), radius = w * 0.65f, center = Offset(w * 0.32f, h * 0.65f))
                val p = Path().apply {
                    moveTo(0f, h * 0.85f); lineTo(w * 0.35f, h * 0.72f); lineTo(w * 0.65f, h * 0.90f); lineTo(w, h * 0.78f)
                }
                drawPath(p, Color(0x284BE0E8), style = Stroke(2f))
            }
            else -> {}
        }
    }
}

@Composable
fun CamelChromeShell(
    title: String,
    subtitle: String,
    statusText: String,
    progressPct: Int? = null,
    onBack: (() -> Unit)? = null,
    onOpenInstall: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val pal = LocalCamelPalette.current
    val (timeStr, dateStr, shortDate) = rememberLiveClock()

    val bgBrush = when (pal.style) {
        CamelUiStyle.AURORA_FROST -> Brush.linearGradient(listOf(Color(0xFF19153D), Color(0xFF1A2D5A), Color(0xFF12233E)))
        CamelUiStyle.ROYAL_GOLD -> Brush.verticalGradient(listOf(Color(0xFF141822), Color(0xFF0B0E15)))
        CamelUiStyle.GLASS_DARK -> Brush.verticalGradient(listOf(Color(0xFF0E0E11), Color(0xFF060608)))
        CamelUiStyle.GNOME_ADWAITA -> Brush.verticalGradient(listOf(Color(0xFF1E1E1E), Color(0xFF1E1E1E)))
        CamelUiStyle.COSMIC_NEON, CamelUiStyle.SILK_GOLD, CamelUiStyle.CYBER_PRISM, CamelUiStyle.CYBER_SLATE ->
            Brush.verticalGradient(listOf(pal.bgTop, pal.bgMid, pal.bgBottom))
    }

    val outerShape = when (pal.style) {
        CamelUiStyle.CYBER_SLATE, CamelUiStyle.ROYAL_GOLD -> RoundedCornerShape(14.dp)
        else -> RoundedCornerShape(0.dp)
    }

    Box(Modifier.fillMaxSize().background(bgBrush)) {
        CamelBackdropCanvas(pal.style, pal)
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 8.dp)
                .clip(outerShape)
                .background(if (pal.style == CamelUiStyle.CYBER_SLATE || pal.style == CamelUiStyle.ROYAL_GOLD) pal.panel.copy(alpha = 0.88f) else Color.Transparent)
                .let { m -> if (pal.style == CamelUiStyle.CYBER_SLATE || pal.style == CamelUiStyle.ROYAL_GOLD) m.border(1.2.dp, pal.border.copy(alpha = 0.7f), outerShape) else m }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (pal.style) {
                CamelUiStyle.GNOME_ADWAITA -> {
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(pal.card).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(pal.tileBg).clickable { onBack() }.padding(horizontal = 10.dp, vertical = 5.dp)) {
                                Text("←", color = pal.textMain, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        } else CamelSilhouetteIcon(Modifier.size(24.dp), tint = pal.cyan)
                        Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(title, color = pal.textMain, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text(subtitle, color = pal.textDim, fontSize = 9.sp, maxLines = 1)
                        }
                        CamelClockWidget(timeStr, dateStr, shortDate)
                    }
                }
                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (onBack != null) {
                                Text("‹", color = pal.gold, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() }.padding(horizontal = 4.dp))
                            } else if (pal.style == CamelUiStyle.ROYAL_GOLD) {
                                CamelSilhouetteIcon(Modifier.size(30.dp), tint = pal.gold)
                            }
                            Column {
                                Text(title, color = if (pal.style == CamelUiStyle.GLASS_DARK || pal.style == CamelUiStyle.COSMIC_NEON || pal.style == CamelUiStyle.CYBER_PRISM) pal.textMain else pal.gold, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                Text(subtitle, color = pal.textDim, fontSize = 9.sp, maxLines = 1)
                            }
                        }
                        CamelClockWidget(timeStr, dateStr, shortDate)
                    }
                }
            }

            if (pal.style == CamelUiStyle.CYBER_SLATE || pal.style == CamelUiStyle.AURORA_FROST || pal.style == CamelUiStyle.ROYAL_GOLD) CamelGradientDivider()

            Column(Modifier.weight(1f).fillMaxWidth(), content = content)

            if (onBack != null && pal.style != CamelUiStyle.GNOME_ADWAITA && pal.style != CamelUiStyle.GLASS_DARK) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(pal.card).border(1.dp, pal.border, RoundedCornerShape(8.dp)).clickable { onBack() }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Text("↩ BACK TO MAIN PAGE", color = pal.textMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    CamelBrandSquareMark(Modifier.size(24.dp))
                }
            }

            val footerShape = RoundedCornerShape(if (pal.style == CamelUiStyle.COSMIC_NEON || pal.style == CamelUiStyle.SILK_GOLD || pal.style == CamelUiStyle.CYBER_PRISM || pal.style == CamelUiStyle.GLASS_DARK) 18.dp else 10.dp)
            Column(
                Modifier.fillMaxWidth().clip(footerShape)
                    .background(pal.card)
                    .border(1.dp, Brush.horizontalGradient(listOf(pal.border, pal.borderEnd)), footerShape)
                    .let { m -> if (onOpenInstall != null) m.clickable { onOpenInstall() } else m }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(pal.green))
                        Text("STATUS: $statusText", color = pal.textMain, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    Text(dateStr, color = pal.textDim, fontSize = 10.sp)
                }
                if (progressPct != null) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LinearProgressIndicator(progress = { (progressPct.coerceIn(0, 100) / 100f) }, modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)), color = pal.green, trackColor = pal.bgBottom)
                        Text("${progressPct.coerceIn(0, 100)}%", color = pal.gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CamelMenuTile(
    title: String,
    badge: String? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    val pal = LocalCamelPalette.current
    val shape = RoundedCornerShape(if (pal.style == CamelUiStyle.AURORA_FROST || pal.style == CamelUiStyle.GLASS_DARK) 18.dp else 12.dp)
    val tileBrush = when (pal.style) {
        CamelUiStyle.AURORA_FROST -> Brush.verticalGradient(listOf(Color(0x50FFFFFF), Color(0x20FFFFFF)))
        CamelUiStyle.ROYAL_GOLD -> Brush.verticalGradient(listOf(Color(0xFF282F42), Color(0xFF171C28)))
        else -> Brush.verticalGradient(listOf(pal.tileBg, pal.card))
    }

    Column(
        modifier.clip(shape).background(tileBrush).border(1.dp, Brush.linearGradient(listOf(pal.border, pal.borderEnd)), shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().weight(1f).defaultMinSize(minHeight = 90.dp).padding(6.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Brush.radialGradient(listOf(pal.gold.copy(alpha = 0.18f), Color.Transparent))))
            icon()
            if (badge != null) {
                Text(
                    badge, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(10.dp)).background(pal.gold).padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Box(Modifier.fillMaxWidth().background(pal.tileHeader.copy(alpha = 0.78f)).padding(horizontal = 6.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(title, color = pal.gold, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
