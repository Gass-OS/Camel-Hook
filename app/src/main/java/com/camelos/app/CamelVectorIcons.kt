package com.camelos.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun CamelSilhouetteIcon(modifier: Modifier = Modifier, tint: Color = Color(0xFFE6C15A)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.16f, h * 0.86f)
            lineTo(w * 0.22f, h * 0.52f)
            quadraticTo(w * 0.20f, h * 0.36f, w * 0.34f, h * 0.32f)
            quadraticTo(w * 0.45f, h * 0.14f, w * 0.56f, h * 0.32f)
            quadraticTo(w * 0.68f, h * 0.36f, w * 0.72f, h * 0.22f)
            lineTo(w * 0.78f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.20f)
            lineTo(w * 0.82f, h * 0.28f)
            quadraticTo(w * 0.76f, h * 0.46f, w * 0.72f, h * 0.54f)
            lineTo(w * 0.74f, h * 0.86f)
            lineTo(w * 0.66f, h * 0.86f)
            lineTo(w * 0.64f, h * 0.60f)
            lineTo(w * 0.32f, h * 0.60f)
            lineTo(w * 0.25f, h * 0.86f)
            close()
        }
        drawPath(p, tint)
    }
}

@Composable
fun CamelBrandSquareMark(modifier: Modifier = Modifier) {
    val pal = LocalCamelPalette.current
    Canvas(modifier) {
        val gap = size.minDimension * 0.14f
        val cell = (size.minDimension - gap) / 2f
        val r = CornerRadius(cell * 0.24f, cell * 0.24f)
        drawRoundRect(pal.gold, Offset(0f, 0f), Size(cell, cell), r)
        drawRoundRect(pal.gold, Offset(cell + gap, 0f), Size(cell, cell), r)
        drawRoundRect(pal.gold, Offset(0f, cell + gap), Size(cell, cell), r)
        drawCircle(pal.gold, radius = cell * 0.48f, center = Offset(cell + gap + cell / 2f, cell + gap + cell / 2f))
    }
}

@Composable
fun TerminalTileIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF14222D), Color(0xFF070C12))),
            Offset(w * 0.08f, h * 0.12f), Size(w * 0.84f, h * 0.76f), CornerRadius(w * 0.14f)
        )
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF66F2D5), Color(0xFF3E657A))),
            Offset(w * 0.08f, h * 0.12f), Size(w * 0.84f, h * 0.76f), CornerRadius(w * 0.14f), style = Stroke(w * 0.045f)
        )
        // Window dots
        drawCircle(Color(0xFFFF5F56), w * 0.032f, Offset(w * 0.20f, h * 0.23f))
        drawCircle(Color(0xFFFFBD2E), w * 0.032f, Offset(w * 0.29f, h * 0.23f))
        drawCircle(Color(0xFF27C93F), w * 0.032f, Offset(w * 0.38f, h * 0.23f))
        val p = Path().apply {
            moveTo(w * 0.24f, h * 0.38f); lineTo(w * 0.42f, h * 0.51f); lineTo(w * 0.24f, h * 0.64f)
        }
        drawPath(p, Color(0xFF52E58D), style = Stroke(w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(Color(0xFFE6C15A), Offset(w * 0.48f, h * 0.64f), Offset(w * 0.72f, h * 0.64f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
    }
}

@Composable
fun TuxPenguinIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawOval(Brush.verticalGradient(listOf(Color(0xFF2E3744), Color(0xFF0E1218))), Offset(w * 0.21f, h * 0.25f), Size(w * 0.58f, h * 0.62f))
        drawOval(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFD6E0EA))), Offset(w * 0.30f, h * 0.40f), Size(w * 0.40f, h * 0.42f))
        drawCircle(Brush.verticalGradient(listOf(Color(0xFF333D4B), Color(0xFF11161E))), radius = w * 0.20f, center = Offset(w * 0.5f, h * 0.25f))
        drawCircle(Color.White, radius = w * 0.060f, center = Offset(w * 0.43f, h * 0.22f))
        drawCircle(Color.White, radius = w * 0.060f, center = Offset(w * 0.57f, h * 0.22f))
        drawCircle(Color(0xFF10141A), radius = w * 0.028f, center = Offset(w * 0.44f, h * 0.22f))
        drawCircle(Color(0xFF10141A), radius = w * 0.028f, center = Offset(w * 0.56f, h * 0.22f))
        val beak = Path().apply { moveTo(w * 0.42f, h * 0.28f); lineTo(w * 0.58f, h * 0.28f); lineTo(w * 0.50f, h * 0.37f); close() }
        drawPath(beak, Brush.verticalGradient(listOf(Color(0xFFFFB732), Color(0xFFE67E22))))
        drawOval(Brush.verticalGradient(listOf(Color(0xFFFFB732), Color(0xFFD35400))), Offset(w * 0.25f, h * 0.78f), Size(w * 0.20f, h * 0.12f))
        drawOval(Brush.verticalGradient(listOf(Color(0xFFFFB732), Color(0xFFD35400))), Offset(w * 0.55f, h * 0.78f), Size(w * 0.20f, h * 0.12f))
    }
}

@Composable
fun DistroLogoIcon(distro: String, modifier: Modifier = Modifier.size(54.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val c = Offset(w / 2f, h / 2f)
        when {
            distro.contains("debian", true) -> {
                val r = w * 0.36f
                drawArc(Brush.linearGradient(listOf(Color(0xFFFF4D7E), Color(0xFFC20A47))), 10f, 300f, false, Offset(c.x - r, c.y - r), Size(r * 2, r * 2), style = Stroke(w * 0.095f, cap = StrokeCap.Round))
                val r2 = w * 0.20f
                drawArc(Color(0xFFFF3366), 40f, 260f, false, Offset(c.x - r2, c.y - r2), Size(r2 * 2, r2 * 2), style = Stroke(w * 0.085f, cap = StrokeCap.Round))
                drawCircle(Color(0xFFFF5C8A), w * 0.06f, Offset(c.x + w * 0.02f, c.y + w * 0.03f))
            }
            distro.contains("ubuntu", true) -> {
                drawCircle(Color(0xFFE95420), w * 0.42f, c)
                drawCircle(Color.White, w * 0.20f, c, style = Stroke(w * 0.06f))
                drawCircle(Color.White, w * 0.06f, Offset(c.x + w * 0.23f, c.y))
                drawCircle(Color.White, w * 0.06f, Offset(c.x - w * 0.12f, c.y - w * 0.20f))
                drawCircle(Color.White, w * 0.06f, Offset(c.x - w * 0.12f, c.y + w * 0.20f))
            }
            distro.contains("kali", true) -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.72f); quadraticTo(w * 0.35f, h * 0.20f, w * 0.80f, h * 0.30f)
                    quadraticTo(w * 0.55f, h * 0.42f, w * 0.72f, h * 0.65f); quadraticTo(w * 0.45f, h * 0.55f, w * 0.20f, h * 0.72f)
                }
                drawPath(p, Color(0xFF367BF0))
            }
            else -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.14f); lineTo(w * 0.84f, h * 0.84f); lineTo(w * 0.60f, h * 0.72f)
                    lineTo(w * 0.50f, h * 0.54f); lineTo(w * 0.40f, h * 0.72f); lineTo(w * 0.16f, h * 0.84f); close()
                }
                drawPath(p, Color(0xFF1793D1))
            }
        }
    }
}

@Composable
fun WineGlassesIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val wineGrad = Brush.verticalGradient(listOf(Color(0xFFFF4D6D), Color(0xFF9E1935)))
        val glassStroke = Color(0xFFEAF3FA)
        drawOval(wineGrad, Offset(w * 0.16f, h * 0.24f), Size(w * 0.28f, h * 0.30f))
        drawOval(glassStroke, Offset(w * 0.16f, h * 0.16f), Size(w * 0.28f, h * 0.38f), style = Stroke(w * 0.032f))
        drawLine(glassStroke, Offset(w * 0.30f, h * 0.54f), Offset(w * 0.30f, h * 0.80f), w * 0.032f)
        drawLine(glassStroke, Offset(w * 0.18f, h * 0.80f), Offset(w * 0.42f, h * 0.80f), w * 0.04f, StrokeCap.Round)

        drawOval(wineGrad, Offset(w * 0.54f, h * 0.28f), Size(w * 0.28f, h * 0.30f))
        drawOval(glassStroke, Offset(w * 0.54f, h * 0.20f), Size(w * 0.28f, h * 0.38f), style = Stroke(w * 0.032f))
        drawLine(glassStroke, Offset(w * 0.68f, h * 0.58f), Offset(w * 0.68f, h * 0.82f), w * 0.032f)
        drawLine(glassStroke, Offset(w * 0.56f, h * 0.82f), Offset(w * 0.80f, h * 0.82f), w * 0.04f, StrokeCap.Round)
        drawCircle(Color(0xFFE6C15A), w * 0.035f, Offset(w * 0.49f, h * 0.13f))
    }
}

@Composable
fun TvMonitorIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(Color(0xFF1D2832), Offset(w * 0.10f, h * 0.16f), Size(w * 0.80f, h * 0.52f), CornerRadius(w * 0.06f))
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF3E6C84), Color(0xFF283E52), Color(0xFF5D4B6E))),
            Offset(w * 0.14f, h * 0.20f), Size(w * 0.72f, h * 0.44f), CornerRadius(w * 0.03f)
        )
        // Play triangle
        val tri = Path().apply { moveTo(w * 0.44f, h * 0.34f); lineTo(w * 0.60f, h * 0.42f); lineTo(w * 0.44f, h * 0.50f); close() }
        drawPath(tri, Color(0xFFE6F4FA))
        drawLine(Color(0xFF8FA5B5), Offset(w * 0.50f, h * 0.68f), Offset(w * 0.50f, h * 0.82f), w * 0.055f)
        drawLine(Color(0xFF8FA5B5), Offset(w * 0.30f, h * 0.82f), Offset(w * 0.70f, h * 0.82f), w * 0.05f, StrokeCap.Round)
    }
}

@Composable
fun RadioTileIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawLine(Color(0xFFCED8E0), Offset(w * 0.22f, h * 0.26f), Offset(w * 0.76f, h * 0.10f), w * 0.035f, StrokeCap.Round)
        drawRoundRect(
            Brush.verticalGradient(listOf(Color(0xFFC48C54), Color(0xFF8C5A2B))),
            Offset(w * 0.10f, h * 0.24f), Size(w * 0.80f, h * 0.56f), CornerRadius(w * 0.08f)
        )
        drawRoundRect(Color(0xFFE8BE84), Offset(w * 0.16f, h * 0.32f), Size(w * 0.44f, h * 0.40f), CornerRadius(w * 0.04f))
        for (i in 0..3) {
            val y = h * (0.39f + i * 0.075f)
            drawLine(Color(0xFF6B4423), Offset(w * 0.20f, y), Offset(w * 0.56f, y), w * 0.025f, StrokeCap.Round)
        }
        drawCircle(Color(0xFF2B2219), w * 0.075f, Offset(w * 0.74f, h * 0.44f))
        drawCircle(Color(0xFFE6C15A), w * 0.065f, Offset(w * 0.74f, h * 0.65f))
    }
}

@Composable
fun HandheldGamepadIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(
            Brush.linearGradient(listOf(Color(0xFF5674D6), Color(0xFF33478F))),
            Offset(w * 0.06f, h * 0.25f), Size(w * 0.88f, h * 0.50f), CornerRadius(w * 0.20f)
        )
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF101A33), Color(0xFF1D3054))), Offset(w * 0.29f, h * 0.32f), Size(w * 0.42f, h * 0.36f), CornerRadius(w * 0.04f))
        drawLine(Color(0xFFE6C15A), Offset(w * 0.14f, h * 0.50f), Offset(w * 0.24f, h * 0.50f), w * 0.055f, StrokeCap.Round)
        drawLine(Color(0xFFE6C15A), Offset(w * 0.19f, h * 0.42f), Offset(w * 0.19f, h * 0.58f), w * 0.055f, StrokeCap.Round)
        drawCircle(Color(0xFFFF6B7A), w * 0.036f, Offset(w * 0.84f, h * 0.44f))
        drawCircle(Color(0xFF69F0AE), w * 0.036f, Offset(w * 0.77f, h * 0.52f))
        drawCircle(Color(0xFF4DD0E1), w * 0.036f, Offset(w * 0.84f, h * 0.58f))
    }
}

@Composable
fun GearsSettingsIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val c1 = Offset(w * 0.62f, h * 0.48f)
        drawCircle(Brush.linearGradient(listOf(Color(0xFFE2ECF2), Color(0xFF8FA4B5))), w * 0.22f, c1, style = Stroke(w * 0.10f))
        drawCircle(Color(0xFF1C2936), w * 0.10f, c1)
        val c2 = Offset(w * 0.28f, h * 0.35f)
        drawCircle(Color(0xFF4BE0E8), w * 0.14f, c2, style = Stroke(w * 0.075f))
        val c3 = Offset(w * 0.28f, h * 0.69f)
        drawCircle(Color(0xFFE6C15A), w * 0.12f, c3, style = Stroke(w * 0.07f))
    }
}

@Composable
fun ShadowWarriorsIcon(modifier: Modifier = Modifier.size(64.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawCircle(Brush.radialGradient(listOf(Color(0xFF8B1E2E), Color(0xFF1A0E16))), w * 0.44f, Offset(w * 0.5f, h * 0.5f))
        // Crossed katana blades
        drawLine(Color(0xFFE6EEF5), Offset(w * 0.24f, h * 0.76f), Offset(w * 0.78f, h * 0.22f), w * 0.06f, StrokeCap.Round)
        drawLine(Color(0xFFE6EEF5), Offset(w * 0.76f, h * 0.76f), Offset(w * 0.22f, h * 0.22f), w * 0.06f, StrokeCap.Round)
        drawLine(Color(0xFFE6C15A), Offset(w * 0.30f, h * 0.62f), Offset(w * 0.38f, h * 0.70f), w * 0.07f, StrokeCap.Round)
        drawLine(Color(0xFFE6C15A), Offset(w * 0.70f, h * 0.62f), Offset(w * 0.62f, h * 0.70f), w * 0.07f, StrokeCap.Round)
    }
}

@Composable
fun KasserineStoriesIcon(modifier: Modifier = Modifier.size(64.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF3E2712), Color(0xFF1E140B))), Offset(w * 0.10f, h * 0.12f), Size(w * 0.80f, h * 0.76f), CornerRadius(w * 0.14f))
        // Desert sun + dunes + book lines
        drawCircle(Color(0xFFE6C15A), w * 0.16f, Offset(w * 0.50f, h * 0.36f))
        val dune = Path().apply {
            moveTo(w * 0.12f, h * 0.72f); quadraticTo(w * 0.35f, h * 0.48f, w * 0.62f, h * 0.68f)
            quadraticTo(w * 0.78f, h * 0.54f, w * 0.88f, h * 0.68f); lineTo(w * 0.88f, h * 0.86f); lineTo(w * 0.12f, h * 0.86f); close()
        }
        drawPath(dune, Brush.verticalGradient(listOf(Color(0xFFD98A36), Color(0xFF8C4A18))))
    }
}

@Composable
fun GuiAppsTileIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val gap = w * 0.10f
        val box = (w * 0.68f - gap) / 2f
        val ox = w * 0.16f; val oy = h * 0.16f
        val r = CornerRadius(box * 0.25f)
        drawRoundRect(Color(0xFFD70A53), Offset(ox, oy), Size(box, box), r)
        drawRoundRect(Color(0xFF4BE0E8), Offset(ox + box + gap, oy), Size(box, box), r)
        drawRoundRect(Color(0xFFE6C15A), Offset(ox, oy + box + gap), Size(box, box), r)
        drawRoundRect(Color(0xFF52E58D), Offset(ox + box + gap, oy + box + gap), Size(box, box), r)
    }
}

@Composable
fun MusicPlayerTileIcon(modifier: Modifier = Modifier.size(62.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawCircle(Brush.radialGradient(listOf(Color(0xFF7B3FE4), Color(0xFF28184A))), w * 0.44f, Offset(w * 0.5f, h * 0.5f))
        drawCircle(Color(0xFFE6C15A), w * 0.08f, Offset(w * 0.36f, h * 0.66f))
        drawCircle(Color(0xFFE6C15A), w * 0.08f, Offset(w * 0.62f, h * 0.60f))
        drawLine(Color(0xFFE6C15A), Offset(w * 0.42f, h * 0.64f), Offset(w * 0.42f, h * 0.32f), w * 0.06f, StrokeCap.Round)
        drawLine(Color(0xFFE6C15A), Offset(w * 0.68f, h * 0.58f), Offset(w * 0.68f, h * 0.28f), w * 0.06f, StrokeCap.Round)
        drawLine(Color(0xFF4BE0E8), Offset(w * 0.42f, h * 0.32f), Offset(w * 0.68f, h * 0.28f), w * 0.07f, StrokeCap.Round)
    }
}

@Composable
fun LangarGameIcon(modifier: Modifier = Modifier.size(64.dp)) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF1E3A5F), Color(0xFF0B1626))), Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.84f), CornerRadius(w * 0.18f))
        val hull = Path().apply {
            moveTo(w * 0.20f, h * 0.62f); lineTo(w * 0.80f, h * 0.62f); lineTo(w * 0.70f, h * 0.78f); lineTo(w * 0.30f, h * 0.78f); close()
        }
        drawPath(hull, Color(0xFFE6C15A))
        val sail = Path().apply {
            moveTo(w * 0.48f, h * 0.20f); lineTo(w * 0.72f, h * 0.56f); lineTo(w * 0.48f, h * 0.56f); close()
        }
        drawPath(sail, Color(0xFF4BE0E8))
    }
}
