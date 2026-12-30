package com.bingo.tombola

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface Pantalla {
    data object Inicio : Pantalla
    data object Nueva : Pantalla
    data class Juego(val id: String) : Pantalla
    data class Cartones(val id: String) : Pantalla
}

/** Respuestas del asistente de nueva partida. */
data class Config(
    val nombre: String = "",
    val digital: Boolean = true,
    val modalidades: Set<Modalidad> = emptySet(),
    val sigue: Boolean = true,
    val centroLibre: Boolean = true,
    val cartones: Int = 10,
    val color: Int = 0,
)

class Modelo(app: Application) : AndroidViewModel(app) {
    private val almacen = Almacen(app)
    val sonido = Sonido(app)
    private val ajustes = app.getSharedPreferences("ajustes", 0)

    var pantalla by mutableStateOf<Pantalla>(Pantalla.Inicio)
    var partidas by mutableStateOf(almacen.cargar())
        private set
    var celebrar by mutableStateOf<List<Victoria>>(emptyList())
    var aviso by mutableStateOf<String?>(null)
    /** Cartones guardados y total mientras dura una descarga. */
    var descarga by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var efectos by mutableStateOf(ajustes.getBoolean("efectos", true))
        private set
    var voz by mutableStateOf(ajustes.getBoolean("voz", true))
        private set

    // Un solo escritor, para que los guardados se apliquen en orden.
    private val escrituras = Channel<() -> Unit>(Channel.UNLIMITED)

    init {
        sonido.efectos = efectos
        sonido.voz = voz
        viewModelScope.launch(Dispatchers.IO) {
            for (tarea in escrituras) runCatching(tarea).onFailure {
                aviso = "No se pudo guardar la partida. Revisa el espacio libre del teléfono."
            }
        }
    }

    fun partida(id: String) = partidas.find { it.id == id }

    private fun poner(p: Partida) {
        partidas = partidas.map { if (it.id == p.id) p else it }
        escrituras.trySend { almacen.guardar(p) }
    }

    fun crear(c: Config) {
        val p = Partida(
            id = UUID.randomUUID().toString(), nombre = c.nombre.trim(), digital = c.digital,
            modalidades = c.modalidades.sorted(), sigueTrasGanador = c.sigue,
            centroLibre = c.centroLibre, color = c.color,
            prefijo = prefijoNuevo(partidas.map { it.prefijo }.toSet()),
            creada = System.currentTimeMillis(),
        ).conCartones(c.cartones)
        partidas = listOf(p) + partidas
        escrituras.trySend { almacen.guardar(p) }
        pantalla = Pantalla.Juego(p.id)
    }

    fun borrar(id: String) {
        partidas = partidas.filter { it.id != id }
        escrituras.trySend { almacen.borrar(id) }
    }

    fun bola(id: String, n: Int) {
        val antes = partida(id) ?: return
        val p = antes.conBola(n)
        if (p === antes) return
        poner(p)
        sonido.sacarBola()
        sonido.cantar(n)
        val v = p.victoriasDeUltimaBola()
        if (v.isNotEmpty()) {
            sonido.ganar()
            sonido.anunciar(v)
            celebrar = v
        }
    }

    fun quitarBola(id: String, n: Int) = partida(id)?.let { poner(it.sinBola(n)) }
    fun reiniciar(id: String) = partida(id)?.let { poner(it.copy(salidas = emptyList())) }
    fun generar(id: String, cantidad: Int) = partida(id)?.let { if (!it.empezada) poner(it.conCartones(cantidad)) }

    fun participa(id: String, codigo: String?, valor: Boolean) = partida(id)?.let { p ->
        poner(p.copy(cartones = p.cartones.map {
            if (codigo == null || it.codigo == codigo) it.copy(participa = valor) else it
        }))
    }

    fun alternarEfectos() {
        efectos = !efectos
        sonido.efectos = efectos
        ajustes.edit().putBoolean("efectos", efectos).apply()
    }

    fun alternarVoz() {
        voz = !voz
        sonido.voz = voz
        ajustes.edit().putBoolean("voz", voz).apply()
    }

    fun descargar(p: Partida, cartones: List<Carton>) {
        if (descarga != null || cartones.isEmpty()) return
        descarga = 0 to cartones.size
        viewModelScope.launch {
            var hechos = 0
            try {
                for (c in cartones) {
                    withContext(Dispatchers.IO) { guardarEnGaleria(getApplication(), p, c) }
                    hechos++
                    descarga = hechos to cartones.size
                }
                aviso = if (hechos == 1) "Cartón ${cartones[0].codigo} guardado en la galería, álbum Bingo"
                else "$hechos cartones guardados en la galería, álbum Bingo"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aviso = "Se guardaron $hechos de ${cartones.size} cartones. Revisa el espacio libre y vuelve a intentarlo."
            } finally {
                descarga = null
            }
        }
    }

    override fun onCleared() = sonido.cerrar()
}
