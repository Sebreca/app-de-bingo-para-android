package com.bingo.tombola

import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class ReglasTest {
    private val azar = Random(1)
    private fun partida(mods: List<Modalidad>, sigue: Boolean = true, libre: Boolean = true, n: Int = 1) =
        Partida("x", "Prueba", true, mods, sigue, libre, 0, "ABC", 0).conCartones(n, azar)
    private fun Partida.con(vararg celdas: Int, c: Int = 0) =
        celdas.map { cartones[c].numeros[it] }.filter { it != LIBRE }.fold(this) { p, b -> p.conBola(b) }

    @Test fun cartonesValidosYUnicos() {
        for (libre in listOf(true, false)) {
            val p = partida(Modalidad.entries, libre = libre, n = 300)
            assertEquals(300, p.cartones.map { it.numeros }.toSet().size)
            assertEquals("ABC-001", p.cartones[0].codigo); assertEquals("ABC-300", p.cartones[299].codigo)
            p.cartones.forEach { c ->
                assertEquals(25, c.numeros.toSet().size)
                c.numeros.forEachIndexed { i, n ->
                    if (libre && i == 12) assertEquals(LIBRE, n) else assertEquals(i % 5, columnaDe(n))
                }
            }
            assertEquals(300, p.conCartones(5, azar).cartones.size)
        }
    }

    @Test fun cadaModalidadGanaSoloAlCompletarse() {
        val figuras = mapOf(
            Modalidad.ESQUINAS to intArrayOf(0, 4, 20, 24),
            Modalidad.L to intArrayOf(0, 5, 10, 15, 20, 21, 22, 23, 24),
            Modalidad.X to intArrayOf(0, 6, 12, 18, 24, 4, 8, 16, 20),
            Modalidad.HORIZONTAL to intArrayOf(5, 6, 7, 8, 9),
            Modalidad.VERTICAL to intArrayOf(3, 8, 13, 18, 23),
            Modalidad.LLENO to IntArray(25) { it },
        )
        for (libre in listOf(true, false)) for ((mod, celdas) in figuras) {
            val casi = partida(listOf(mod), libre = libre).con(*celdas.dropLast(1).toIntArray())
            assertTrue("$mod antes de tiempo", casi.victorias.isEmpty())
            val fin = casi.con(celdas.last())
            assertEquals("$mod", listOf("ABC-001"), fin.victoriasDeUltimaBola().map { it.codigo })
            assertEquals(celdas.toSet(), fin.victorias[0].figura)
            assertTrue(fin.terminada)
            assertSame(fin, fin.conBola((1..75).first { it !in fin.salidas }))
        }
    }

    @Test fun sigueOTerminaTrasElPrimerGanador() {
        val mods = listOf(Modalidad.ESQUINAS, Modalidad.LLENO)
        assertTrue(partida(mods, sigue = false).con(0, 4, 20, 24).terminada)
        val p = partida(mods).con(0, 4, 20, 24)
        assertFalse(p.terminada)
        assertEquals(listOf(Modalidad.LLENO), p.pendientes)
        assertEquals(2, p.con(*IntArray(25) { it }).victorias.size)
    }

    @Test fun empateYCartonFueraDeJuego() {
        val base = partida(listOf(Modalidad.ESQUINAS), n = 1)
        val gemelo = base.cartones[0].let { it.copy("ABC-002", it.numeros.toMutableList().also { l -> l.set(1, l[1] % 15 + 16) }) }
        val p = base.copy(cartones = base.cartones + gemelo)
        assertEquals(2, p.con(0, 4, 20, 24).victorias.size)
        val solo = p.copy(cartones = listOf(p.cartones[0].copy(participa = false), gemelo))
        assertEquals(listOf("ABC-002"), solo.con(0, 4, 20, 24).victorias.map { it.codigo })
    }

    @Test fun deshacerQuitaLaVictoria() {
        val p = partida(listOf(Modalidad.ESQUINAS)).con(0, 4, 20, 24)
        val q = p.sinBola(p.salidas[1])
        assertTrue(q.victorias.isEmpty()); assertFalse(q.terminada)
        assertEquals(1, q.conBola(p.salidas[1]).victorias.size)
    }

    @Test fun tombolaSaca75SinRepetir() {
        val s = mutableListOf<Int>()
        while (true) s += bolaAlAzar(s, azar) ?: break
        assertEquals((1..75).toList(), s.sorted())
    }

    @Test fun partidasCompletasCoincidenConRevisionIndependiente() {
        repeat(40) {
            var p = partida(Modalidad.entries, n = 30)
            while (!p.terminada) p = p.conBola(bolaAlAzar(p.salidas, azar)!!)
            for (mod in Modalidad.entries) {
                // Bola en la que cada cartón completa la modalidad, calculada de otra forma.
                val momento = p.cartones.associate { c -> c.codigo to mod.figuras.minOf { f ->
                    f.maxOf { i -> if (c.numeros[i] == LIBRE) 0 else p.salidas.indexOf(c.numeros[i]).let { k -> if (k < 0) 999 else k + 1 } } } }
                val mejor = momento.values.min()
                val v = p.victorias.filter { it.modalidad == mod }
                assertEquals(momento.filterValues { it == mejor }.keys, v.map { it.codigo }.toSet())
                assertTrue(v.all { it.bola == mejor })
            }
        }
    }
}
