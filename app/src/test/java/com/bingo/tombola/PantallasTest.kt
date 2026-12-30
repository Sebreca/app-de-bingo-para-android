package com.bingo.tombola

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as RConfig
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Recorre la app como un usuario y guarda capturas en build/capturas. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RConfig(sdk = [34])
abstract class Pantallas {
    @get:Rule val r = createAndroidComposeRule<MainActivity>()
    protected val m get() = androidx.lifecycle.ViewModelProvider(r.activity)[Modelo::class.java]

    protected fun foto(nombre: String) {
        r.waitForIdle()
        r.runOnUiThread {
            val v = r.activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); guardar(b, nombre)
        }
    }
    protected fun guardar(b: Bitmap, nombre: String) {
        File("build/capturas").mkdirs()
        File("build/capturas/$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    protected fun fotoDialogo(nombre: String) {
        r.waitForIdle()
        val v = (r.onNode(isDialog()).fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest).view.rootView
        r.runOnUiThread {
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            v.draw(Canvas(b)); guardar(b, nombre)
        }
    }
    protected fun tocar(t: String) = r.onNodeWithText(t).performScrollTo().performClick()
    protected fun boton(t: String) = r.onNodeWithText(t).performClick()

    protected fun crear(digital: Boolean, vararg mods: String, fotos: Boolean = false) {
        if (fotos) foto("01_inicio")
        boton("Nueva partida")
        r.onNodeWithText("Siguiente").assertIsNotEnabled()
        r.onNode(hasSetTextAction()).performTextInput("Bingo de los Reyes")
        boton("Siguiente")
        tocar(if (digital) "Digital" else "Física"); boton("Siguiente")
        r.onNodeWithText("Siguiente").assertIsNotEnabled()
        mods.forEach { tocar(it) }
        if (fotos) foto("02_modalidades")
        boton("Siguiente")
        if (mods.size > 1) { tocar("Sigue la partida"); boton("Siguiente") }
        tocar("Libre"); boton("Siguiente")
        if (fotos) foto("03_cartones")
        boton("Siguiente")
        if (fotos) foto("04_resumen")
        boton("Crear partida")
        r.waitForIdle()
    }
}

@RConfig(qualifiers = "w800dp-h360dp-land-xhdpi")
class PantallasDigitalTest : Pantallas() {
    @Test fun digital() {
        crear(true, "4 esquinas", "L", "X", "Horizontal", "Vertical", "Cartón lleno", fotos = true)
        val id = m.partidas[0].id
        val tombola = r.onNode(SemanticsMatcher("girar") { n ->
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsActions.OnClick) { null }?.label == "Girar la tómbola" })
        r.mainClock.autoAdvance = false
        tombola.performClick()
        r.mainClock.advanceTimeBy(1500)
        assertEquals(0, m.partida(id)!!.salidas.size)
        r.runOnUiThread {
            val v = r.activity.window.decorView
            val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); guardar(b, "05_girando") }
        r.mainClock.advanceTimeBy(2500)
        r.mainClock.autoAdvance = true
        r.waitForIdle()
        assertEquals(1, m.partida(id)!!.salidas.size)
        repeat(14) { r.runOnUiThread { m.bola(id, bolaAlAzar(m.partida(id)!!.salidas)!!); m.celebrar = emptyList() } }
        foto("06_digital")
        // Lo guardado se recupera igual
        r.waitUntil(5000) { Almacen(r.activity).cargar().firstOrNull() == m.partida(id) }
        assertEquals(m.partida(id)!!.victorias, Almacen(r.activity).cargar()[0].victorias)
    }
}

@RConfig(qualifiers = "w400dp-h860dp-xhdpi")
class PantallasFisicaTest : Pantallas() {
    @Test fun fisicaCartonesYGanador() {
        crear(false, "4 esquinas", "Cartón lleno")
        val id = m.partidas[0].id
        boton("Cartones"); r.waitForIdle(); Thread.sleep(1500); foto("07_cartones")
        r.onNodeWithContentDescription("Cartón ${m.partidas[0].cartones[0].codigo}").performClick()
        fotoDialogo("08_vista_previa")
        boton("Descargar JPG")
        r.waitUntil(5000) { m.aviso != null }
        println("AVISO: ${m.aviso}")
        r.runOnUiThread { m.participa(id, m.partidas[0].cartones[1].codigo, false); m.pantalla = Pantalla.Juego(id) }
        r.waitForIdle()
        val c = m.partida(id)!!.cartones[0]
        for (i in listOf(0, 4, 20)) r.onNodeWithContentDescription("${c.numeros[i]}, no ha salido").performClick()
        r.onNodeWithContentDescription("${c.numeros[4]}, salió").performClick()
        boton("Quitar")
        assertEquals(2, m.partida(id)!!.salidas.size)
        r.onNodeWithContentDescription("${c.numeros[4]}, no ha salido").performClick()
        r.onNodeWithContentDescription("${c.numeros[24]}, no ha salido").performClick()
        fotoDialogo("09_ganador")
        assertEquals(listOf(c.codigo), m.celebrar.map { it.codigo })
        r.onAllNodesWithText(c.codigo).onFirst().assertExists()
        boton("Seguir jugando")
        foto("10_fisica")
    }
}
