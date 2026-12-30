package com.bingo.tombola

import android.content.Context
import android.util.AtomicFile
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Cada partida se guarda en su propio archivo JSON dentro del almacenamiento privado. */
class Almacen(context: Context) {
    private val dir = File(context.filesDir, "partidas").apply { mkdirs() }
    private fun archivo(id: String) = AtomicFile(File(dir, "$id.json"))

    fun cargar(): List<Partida> = dir.listFiles().orEmpty()
        .filter { it.name.endsWith(".json") }
        .mapNotNull { f ->
            runCatching { deJson(JSONObject(String(AtomicFile(f).readFully()))) }
                .onFailure { Log.e("Almacen", "No se pudo leer ${f.name}", it) }.getOrNull()
        }.sortedByDescending { it.creada }

    @Synchronized
    fun guardar(p: Partida) {
        dir.mkdirs()
        val a = archivo(p.id)
        val out = a.startWrite()
        try {
            out.write(aJson(p).toString().toByteArray())
            a.finishWrite(out)
        } catch (e: Exception) {
            a.failWrite(out)
            throw e
        }
    }

    @Synchronized
    fun borrar(id: String) = archivo(id).delete()
}

fun aJson(p: Partida): JSONObject = JSONObject()
    .put("id", p.id).put("nombre", p.nombre).put("digital", p.digital)
    .put("modalidades", JSONArray(p.modalidades.map { it.name }))
    .put("sigue", p.sigueTrasGanador).put("libre", p.centroLibre)
    .put("color", p.color).put("prefijo", p.prefijo).put("creada", p.creada)
    .put("salidas", JSONArray(p.salidas))
    .put("cartones", JSONArray(p.cartones.map {
        JSONObject().put("c", it.codigo).put("n", JSONArray(it.numeros)).put("p", it.participa)
    }))

private fun JSONArray.enteros() = List(length()) { getInt(it) }

fun deJson(o: JSONObject): Partida = Partida(
    id = o.getString("id"), nombre = o.getString("nombre"), digital = o.getBoolean("digital"),
    modalidades = o.getJSONArray("modalidades").let { a -> List(a.length()) { Modalidad.valueOf(a.getString(it)) } },
    sigueTrasGanador = o.getBoolean("sigue"), centroLibre = o.getBoolean("libre"),
    color = o.getInt("color"), prefijo = o.getString("prefijo"), creada = o.getLong("creada"),
    salidas = o.getJSONArray("salidas").enteros(),
    cartones = o.getJSONArray("cartones").let { a ->
        List(a.length()) {
            val c = a.getJSONObject(it)
            Carton(c.getString("c"), c.getJSONArray("n").enteros(), c.getBoolean("p"))
        }
    },
)
