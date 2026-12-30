package com.bingo.tombola

import java.security.SecureRandom
import java.util.Random

/** Reglas del juego. Sin dependencias de Android para poder probarlas por separado. */

const val LETRAS = "BINGO"
const val LIBRE = 0
const val MAX_CARTONES = 300

/** Columna (0..4) a la que pertenece un número del 1 al 75. */
fun columnaDe(n: Int) = (n - 1) / 15
fun dosDigitos(n: Int) = n.toString().padStart(2, '0')

/** Las celdas van de 0 a 24, fila por fila. Cada figura es una forma posible de ganar. */
enum class Modalidad(val titulo: String, val detalle: String, val figuras: List<Set<Int>>) {
    ESQUINAS("4 esquinas", "Las cuatro puntas del cartón", listOf(setOf(0, 4, 20, 24))),
    L("L", "Columna izquierda y fila de abajo",
        listOf((0..4).map { it * 5 }.toSet() + (20..24))),
    X("X", "Las dos diagonales", listOf((0..4).flatMap { listOf(it * 6, it * 4 + 4) }.toSet())),
    HORIZONTAL("Horizontal", "Cualquier fila completa",
        (0..4).map { f -> (0..4).map { f * 5 + it }.toSet() }),
    VERTICAL("Vertical", "Cualquier columna completa",
        (0..4).map { c -> (0..4).map { it * 5 + c }.toSet() }),
    LLENO("Cartón lleno", "Todos los números", listOf((0..24).toSet())),
}

data class Carton(val codigo: String, val numeros: List<Int>, val participa: Boolean = true) {
    fun marcadas(salidas: Set<Int>): Set<Int> =
        numeros.indices.filter { numeros[it] == LIBRE || numeros[it] in salidas }.toSet()
}

/** [bola] es la posición (1..75) de la bola con la que se ganó. */
data class Victoria(val modalidad: Modalidad, val codigo: String, val bola: Int, val figura: Set<Int>)

data class Partida(
    val id: String,
    val nombre: String,
    val digital: Boolean,
    val modalidades: List<Modalidad>,
    val sigueTrasGanador: Boolean,
    val centroLibre: Boolean,
    val color: Int,
    val prefijo: String,
    val creada: Long,
    val cartones: List<Carton> = emptyList(),
    val salidas: List<Int> = emptyList(),
) {
    /**
     * Se recalcula repitiendo la partida bola por bola, así deshacer una bola o cambiar qué
     * cartones participan siempre deja un resultado coherente. Cada modalidad se cierra con la
     * primera bola que la completa; si varios cartones la completan a la vez, hay empate.
     */
    val victorias: List<Victoria> by lazy {
        val res = mutableListOf<Victoria>()
        val abiertas = modalidades.toMutableList()
        val enJuego = cartones.filter { it.participa }
        val vistas = HashSet<Int>()
        for ((i, bola) in salidas.withIndex()) {
            vistas += bola
            val nuevas = enJuego.filter { bola in it.numeros }.flatMap { c ->
                val m = c.marcadas(vistas)
                abiertas.mapNotNull { mod ->
                    val hechas = mod.figuras.filter { m.containsAll(it) }
                    if (hechas.isEmpty()) null
                    else Victoria(mod, c.codigo, i + 1, hechas.flatten().toSet())
                }
            }
            res += nuevas.sortedBy { it.modalidad }
            abiertas -= nuevas.map { it.modalidad }.toSet()
            if (abiertas.isEmpty() || (nuevas.isNotEmpty() && !sigueTrasGanador)) break
        }
        res
    }

    val pendientes get() = modalidades - victorias.map { it.modalidad }.toSet()
    val empezada get() = salidas.isNotEmpty()
    val terminada get() = pendientes.isEmpty() || salidas.size >= 75 ||
        (victorias.isNotEmpty() && !sigueTrasGanador)
    val participantes get() = cartones.count { it.participa }

    fun conBola(n: Int): Partida =
        if (terminada || n !in 1..75 || n in salidas) this else copy(salidas = salidas + n)

    fun sinBola(n: Int) = copy(salidas = salidas - n)

    /** Victorias logradas exactamente con la última bola. */
    fun victoriasDeUltimaBola() = victorias.filter { it.bola == salidas.size }

    fun conCartones(cantidad: Int, azar: Random = AZAR): Partida {
        val existentes = cartones.mapTo(HashSet()) { it.numeros }
        val nuevos = ArrayList<Carton>()
        val tope = minOf(cantidad, MAX_CARTONES - cartones.size)
        while (nuevos.size < tope) {
            val numeros = numerosAlAzar(centroLibre, azar)
            if (existentes.add(numeros)) {
                val n = cartones.size + nuevos.size + 1
                nuevos += Carton("$prefijo-${n.toString().padStart(3, '0')}", numeros)
            }
        }
        return copy(cartones = cartones + nuevos)
    }
}

val AZAR: Random = SecureRandom()

fun bolaAlAzar(salidas: List<Int>, azar: Random = AZAR): Int? =
    ((1..75) - salidas.toSet()).let { if (it.isEmpty()) null else it[azar.nextInt(it.size)] }

fun numerosAlAzar(centroLibre: Boolean, azar: Random = AZAR): List<Int> {
    val columnas = (0..4).map { c -> (c * 15 + 1..c * 15 + 15).shuffled(azar).take(5) }
    return List(25) { i -> if (i == 12 && centroLibre) LIBRE else columnas[i % 5][i / 5] }
}

/** Tres caracteres sin letras que se confunden (0/O, 1/I...). */
fun prefijoNuevo(usados: Set<String>, azar: Random = AZAR): String {
    val abc = "ACDEFGHJKMNPQRTUVWXY34679"
    while (true) {
        val p = (1..3).map { abc[azar.nextInt(abc.length)] }.joinToString("")
        if (p !in usados) return p
    }
}
