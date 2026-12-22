package app.ancla.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ancla.R
import app.ancla.domain.minutesToDepth
import kotlin.math.PI
import kotlin.math.sin

internal const val TURN = (2 * PI).toFloat()
private val AnchorSize = 120.dp

// Límites del dibujo dentro del lienzo de 108 de ic_anchor.
private const val ANCHOR_TOP = 30f / 108
private const val ANCHOR_BOTTOM = 80f / 108

/** Alturas de la escena en píxeles. [controls] es el alto que ocupan los botones de abajo. */
class SeaGeometry(height: Float, controls: Float, density: Density) {
    val surface = height * 0.25f
    private val shallowest = surface + with(density) { 44.dp.toPx() }
    private val anchorHeight = with(density) { AnchorSize.toPx() } * (ANCHOR_BOTTOM - ANCHOR_TOP)
    private val deepest =
        (height - controls - anchorHeight - with(density) { 12.dp.toPx() }).coerceAtLeast(shallowest + 1)
    val range = deepest - shallowest

    fun anchorTop(depth: Float) = shallowest + range * depth
}

/** Avanza de 0 a 1 sin fin. Android la detiene si el usuario quita las animaciones. */
@Composable
internal fun rememberCycle(millis: Int): State<Float> =
    rememberInfiniteTransition(label = "mar")
        .animateFloat(0f, 1f, infiniteRepeatable(tween(millis, easing = LinearEasing)), label = "ciclo")

/** Barco en la superficie con el ancla a [depth], de 0 (arriba) a 1 (fondo). */
@Composable
fun SurfaceScene(
    depth: () -> Float,
    controls: () -> Int,
    night: Boolean,
    marks: List<Int>,
    modifier: Modifier = Modifier,
) {
    val cycle = rememberCycle(9_000)
    val anchor = painterResource(R.drawable.ic_anchor)
    val measurer = rememberTextMeasurer()
    Canvas(modifier) {
        val geometry = SeaGeometry(size.height, controls().toFloat(), this)
        val phase = cycle.value * TURN
        val surface = geometry.surface

        drawRect(if (night) Sea.NightSky else Sea.Sky)
        drawCircle(
            if (night) Sea.Sand else Sea.Coral,
            radius = if (night) 20.dp.toPx() else 34.dp.toPx(),
            center = Offset(size.width * 0.76f, surface * 0.66f),
        )
        wave(surface, 7.dp.toPx(), phase, if (night) Sea.Water else Sea.Shallow)
        boat(Offset(center.x, surface + sin(phase) * 3.dp.toPx()), if (night) Sea.Seabed else Sea.Wood)
        wave(surface + 24.dp.toPx(), 8.dp.toPx(), -phase + 1f, if (night) Sea.Mid else Sea.Water)

        val water = size.height - surface
        band(surface + water * 0.30f, if (night) Sea.Deep else Sea.Mid)
        band(surface + water * 0.52f, if (night) Color(0xFF0B2E4C) else Sea.Deep)
        band(surface + water * 0.74f, Sea.Abyss)

        marks.forEach { minutes ->
            val y = geometry.anchorTop(minutesToDepth(minutes)) + 26.dp.toPx()
            val label = measurer.measure("$minutes", TextStyle(color = Color.White, fontSize = 13.sp))
            drawLine(Color.White, Offset(0f, y), Offset(14.dp.toPx(), y), 1.5.dp.toPx())
            drawText(label, topLeft = Offset(22.dp.toPx(), y - label.size.height / 2f))
        }

        val top = geometry.anchorTop(depth())
        val x = center.x + sin(phase) * 4.dp.toPx()
        drawLine(
            Sea.Sand,
            Offset(center.x, surface + 4.dp.toPx()),
            Offset(x, top),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
        )
        anchor(anchor, Offset(x, top))
    }
}

/** Fondo del mar: burbujas y el ancla apoyada en la arena. */
@Composable
fun SeabedScene(modifier: Modifier = Modifier) {
    val cycle = rememberCycle(18_000)
    val anchor = painterResource(R.drawable.ic_anchor)
    Canvas(modifier) {
        drawRect(Sea.Deep)
        band(size.height * 0.33f, Color(0xFF0A2B49))
        band(size.height * 0.68f, Sea.Abyss)
        BUBBLES.forEach { (x, start, radius, laps) ->
            val risen = (cycle.value * laps + start) % 1f
            val drift = sin(risen * TURN * 2) * 6.dp.toPx()
            drawCircle(
                Color(0xFF5FA9C4),
                radius = radius.dp.toPx(),
                center = Offset(size.width * x + drift, size.height * (1.05f - risen * 1.1f)),
                style = Stroke(1.5.dp.toPx()),
            )
        }
        val floor = size.height - 64.dp.toPx()
        anchor(anchor, Offset(center.x, floor - 52.dp.toPx()))
        val sand = Path().apply {
            moveTo(0f, floor + 14.dp.toPx())
            quadraticTo(size.width * 0.3f, floor - 10.dp.toPx(), size.width * 0.6f, floor + 8.dp.toPx())
            quadraticTo(size.width * 0.82f, floor + 20.dp.toPx(), size.width, floor)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(sand, Sea.Seabed)
    }
}

private data class Bubble(val x: Float, val start: Float, val radius: Int, val laps: Int)

// Las vueltas son enteras para que el ciclo se repita sin saltos.
private val BUBBLES = listOf(
    Bubble(0.12f, 0.10f, 6, 1),
    Bubble(0.22f, 0.55f, 4, 2),
    Bubble(0.34f, 0.82f, 9, 1),
    Bubble(0.68f, 0.30f, 5, 2),
    Bubble(0.78f, 0.70f, 11, 1),
    Bubble(0.88f, 0.05f, 4, 2),
    Bubble(0.92f, 0.45f, 7, 1),
)

private fun DrawScope.band(top: Float, color: Color) =
    drawRect(color, topLeft = Offset(0f, top), size = Size(size.width, size.height - top))

internal fun DrawScope.wave(y: Float, amplitude: Float, phase: Float, color: Color) {
    val length = 220.dp.toPx()
    val path = Path().apply {
        moveTo(0f, size.height)
        var x = 0f
        while (x <= size.width + 8) {
            lineTo(x, y + amplitude * sin(x / length * TURN + phase))
            x += 8
        }
        lineTo(size.width, size.height)
        close()
    }
    drawPath(path, color)
}

/** [waterline] es el centro del casco a la altura del agua. */
internal fun DrawScope.boat(waterline: Offset, color: Color, scale: Float = 1f) = scale(scale, waterline) {
    val (x, y) = waterline
    val half = 42.dp.toPx()
    val top = y - 12.dp.toPx()
    drawRoundRect(
        color,
        topLeft = Offset(x - 14.dp.toPx(), top - 18.dp.toPx()),
        size = Size(26.dp.toPx(), 20.dp.toPx()),
        cornerRadius = CornerRadius(4.dp.toPx()),
    )
    val hull = Path().apply {
        moveTo(x - half, top)
        lineTo(x + half, top)
        lineTo(x + half * 0.66f, top + 26.dp.toPx())
        lineTo(x - half * 0.66f, top + 26.dp.toPx())
        close()
    }
    drawPath(hull, color)
}

/** [top] es el punto donde se amarra la cuerda. */
private fun DrawScope.anchor(painter: Painter, top: Offset) {
    val side = AnchorSize.toPx()
    translate(top.x - side / 2, top.y - side * ANCHOR_TOP) {
        with(painter) { draw(Size(side, side)) }
    }
}
