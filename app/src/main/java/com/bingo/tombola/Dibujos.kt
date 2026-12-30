package com.bingo.tombola

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Bola de bingo. El tamaño del texto depende de la bola, no del tamaño de letra del sistema. */
@Composable
fun Bola(n: Int, lado: Dp, modifier: Modifier = Modifier, texto: String = dosDigitos(n)) {
    val color = colorBola(n)
    Box(modifier.size(lado), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            drawCircle(color, r)
            drawCircle(Color.Black.copy(alpha = .18f), r - r * .04f, style = Stroke(r * .08f))
            drawCircle(Papel, r * .68f)
            drawOval(Color.White.copy(alpha = .5f), Offset(r * .5f, r * .1f), Size(r * .7f, r * .2f))
        }
        Text(texto, color = Tinta, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
            fontSize = with(LocalDensity.current) { (lado * .38f).toSp() },
            lineHeight = with(LocalDensity.current) { (lado * .42f).toSp() })
    }
}

/** Miniatura de 5×5 que muestra la forma de ganar. */
@Composable
fun Figura(m: Modalidad, lado: Dp = 48.dp, hecha: Color = Rojo, vacia: Color = Color(0xFFE4D6BB)) {
    val celdas = when (m) {
        Modalidad.HORIZONTAL, Modalidad.VERTICAL -> m.figuras[1]
        else -> m.figuras[0]
    }
    Canvas(Modifier.size(lado)) {
        val s = size.width / 5
        for (i in 0..24) drawRoundRect(if (i in celdas) hecha else vacia,
            Offset(i % 5 * s + s * .08f, i / 5 * s + s * .08f), Size(s * .84f, s * .84f), CornerRadius(s * .2f))
    }
}

const val GIRO_SEGUNDOS = 3f

/** Bolas dentro de la jaula, en coordenadas donde la jaula es un círculo de radio 1. */
private class Jaula(cantidad: Int) {
    val r = .115f
    val n = cantidad
    val x = FloatArray(n); val y = FloatArray(n)
    val vx = FloatArray(n); val vy = FloatArray(n)
    val color = IntArray(n) { it % 5 }
    var angulo = 0f

    init {
        val azar = Random(5)
        for (i in 0 until n) { x[i] = azar.nextFloat() * 1.2f - .6f; y[i] = azar.nextFloat() * .9f - .1f }
        repeat(240) { paso(1 / 60f, 0f) }
    }

    fun paso(dt: Float, giro: Float) {
        angulo = (angulo + giro * dt) % (2 * PI.toFloat())
        val lim = 1f - r - .02f
        for (i in 0 until n) {
            vy[i] += 5f * dt
            vx[i] *= .995f; vy[i] *= .995f
            x[i] += vx[i] * dt; y[i] += vy[i] * dt
            val d = hypot(x[i], y[i])
            if (d > lim) {
                val nx = x[i] / d; val ny = y[i] / d
                x[i] = nx * lim; y[i] = ny * lim
                val vn = vx[i] * nx + vy[i] * ny
                if (vn > 0) { vx[i] -= 1.5f * vn * nx; vy[i] -= 1.5f * vn * ny }
                // La pared arrastra las bolas en el sentido del giro.
                val tx = -ny; val ty = nx
                val arrastre = (giro * .75f - (vx[i] * tx + vy[i] * ty)) * .16f
                vx[i] += arrastre * tx; vy[i] += arrastre * ty
            }
        }
        repeat(2) {
            for (i in 0 until n) for (j in i + 1 until n) {
                val dx = x[j] - x[i]; val dy = y[j] - y[i]
                val d = hypot(dx, dy)
                if (d >= 2 * r || d < 1e-4f) continue
                val nx = dx / d; val ny = dy / d
                val s = (2 * r - d) / 2
                x[i] -= nx * s; y[i] -= ny * s; x[j] += nx * s; y[j] += ny * s
                val v = (vx[j] - vx[i]) * nx + (vy[j] - vy[i]) * ny
                if (v < 0) { val k = v * .8f; vx[i] += k * nx; vy[i] += k * ny; vx[j] -= k * nx; vy[j] -= k * ny }
            }
        }
    }
}

/**
 * Tómbola que gira al tocarla. Mientras [girando] sea verdadero anima el giro y al terminar
 * llama a [alTerminar].
 */
@Composable
fun Tombola(girando: Boolean, restantes: Int, activa: Boolean, modifier: Modifier, tocar: () -> Unit, alTerminar: () -> Unit) {
    val jaula = remember(min(restantes, 26)) { Jaula(min(restantes, 26)) }
    var cuadro by remember { mutableLongStateOf(0L) }
    val fin by rememberUpdatedState(alTerminar)
    val jaulaActual by rememberUpdatedState(jaula)
    LaunchedEffect(girando) {
        var previo = withFrameNanos { it }
        var t = 0f
        // Tras el giro se sigue simulando un momento para que las bolas se asienten.
        val total = if (girando) GIRO_SEGUNDOS else 1.5f
        while (t < total) {
            withFrameNanos { ahora ->
                val dt = ((ahora - previo) / 1e9f).coerceIn(0f, .1f)
                previo = ahora
                t += dt
                val giro = if (!girando) 0f
                else 7.5f * min(1f, t / .4f) * min(1f, (GIRO_SEGUNDOS - t) / .9f).coerceAtLeast(0f)
                repeat(3) { jaulaActual.paso(min(dt, .04f) / 3, giro) }
                cuadro = ahora
            }
        }
        if (girando) fin()
    }
    val toque = remember { MutableInteractionSource() }
    Canvas(
        modifier.clickable(toque, null, enabled = activa && !girando, onClickLabel = "Girar la tómbola", role = Role.Button, onClick = tocar)
    ) {
        cuadro // redibuja en cada cuadro de la simulación
        val R = min(size.width / 2.5f, size.height / 2.45f)
        val c = Offset(size.width / 2, R * 1.08f)
        val metal = Color(0xFFD9A441)
        val sombra = Color(0xFF7D5518)
        // Patas y base
        val piso = c.y + R * 1.28f
        for (s in listOf(-1, 1)) drawLine(sombra, c, Offset(c.x + s * R * .72f, piso), R * .09f, StrokeCap.Round)
        drawRoundRect(metal, Offset(c.x - R * .95f, piso - R * .05f), Size(R * 1.9f, R * .12f), CornerRadius(R * .06f))
        // Interior
        drawCircle(Brush.radialGradient(listOf(Color(0xFF24685A), Color(0xFF0A2A24)), c, R), R, c)
        for (i in 0 until jaula.n) {
            val o = Offset(c.x + jaula.x[i] * R, c.y + jaula.y[i] * R)
            val rb = jaula.r * R
            drawCircle(Color(COLORES_BOLA[jaula.color[i]]), rb, o)
            drawCircle(Papel, rb * .55f, o)
            drawCircle(Color.White.copy(alpha = .55f), rb * .18f, Offset(o.x - rb * .5f, o.y - rb * .55f))
        }
        // Rejilla: aros y radios que giran con la jaula
        rotate(jaula.angulo * 180 / PI.toFloat(), c) {
            for (k in 0 until 6) {
                val a = k * PI.toFloat() / 6
                val d = Offset(cos(a) * R, sin(a) * R)
                drawLine(metal.copy(alpha = .55f), c - d, c + d, R * .014f)
            }
            for (k in 0 until 12) {
                val a = k * PI.toFloat() / 6
                drawCircle(sombra, R * .028f, Offset(c.x + cos(a) * R, c.y + sin(a) * R))
            }
        }
        for (k in 1..2) drawCircle(metal.copy(alpha = .45f), R * k / 3, c, style = Stroke(R * .014f))
        drawCircle(metal, R, c, style = Stroke(R * .07f))
        drawCircle(Color.White.copy(alpha = .35f), R * 1.02f, c, style = Stroke(R * .012f))
        // Manivela
        rotate(jaula.angulo * 180 / PI.toFloat(), c) {
            drawLine(sombra, c, Offset(c.x + R * .34f, c.y), R * .07f, StrokeCap.Round)
            drawCircle(Rojo, R * .085f, Offset(c.x + R * .34f, c.y))
        }
        drawCircle(metal, R * .085f, c)
    }
}

/** Lluvia de confeti para celebrar. */
@Composable
fun Confeti(modifier: Modifier = Modifier) {
    val piezas = remember { List(110) { FloatArray(6) { Random.nextFloat() } } }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val inicio = withFrameNanos { it }
        while (t < 7f) withFrameNanos { t = (it - inicio) / 1e9f }
    }
    Canvas(modifier) {
        piezas.forEachIndexed { i, p ->
            val y = (t - p[1] * 2.5f) * (.28f + p[2] * .22f)
            if (y < 0 || y > 1.05f) return@forEachIndexed
            val x = p[0] + sin(t * (1 + p[3] * 2) + p[4] * 6) * .03f
            val lado = (6 + p[5] * 7).dp.toPx()
            val o = Offset(x * size.width, y * size.height)
            rotate(t * 200 * (p[3] - .5f) + p[4] * 360, o) {
                drawRect(if (i % 6 == 5) Oro else Color(COLORES_BOLA[i % 5]), o - Offset(lado / 2, lado / 4),
                    Size(lado, lado * .6f * abs(cos(t * 4 + i)).coerceAtLeast(.15f)))
            }
        }
    }
}
