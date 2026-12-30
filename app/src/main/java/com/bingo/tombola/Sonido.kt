package com.bingo.tombola

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Efectos de sonido y voz que canta los números. */
class Sonido(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()
    private val giro = pool.load(context, R.raw.giro, 1)
    private val bola = pool.load(context, R.raw.bola, 1)
    private val ganador = pool.load(context, R.raw.ganador, 1)
    private var vozLista = false
    private var tts: TextToSpeech? = null

    var efectos = true
    var voz = true
        set(v) { field = v; if (!v) tts?.stop() }

    init {
        tts = TextToSpeech(context.applicationContext) { estado ->
            if (estado == TextToSpeech.SUCCESS) {
                val t = tts
                vozLista = t != null && listOf(Locale("es", "MX"), Locale("es", "US"), Locale("es", "ES"), Locale("es"))
                    .any { t.setLanguage(it) >= TextToSpeech.LANG_AVAILABLE }
                t?.setSpeechRate(.9f)
            }
        }
    }

    private fun tocar(id: Int, vol: Float = 1f): Int = if (efectos) pool.play(id, vol, vol, 1, 0, 1f) else 0
    fun girar() = tocar(giro)
    fun parar(id: Int) { if (id != 0) pool.stop(id) }
    fun sacarBola() { tocar(bola, .8f) }
    fun ganar() { tocar(ganador) }

    fun cantar(n: Int) = decir("${LETRAS[columnaDe(n)]}, $n", TextToSpeech.QUEUE_FLUSH)
    fun anunciar(v: List<Victoria>) = v.groupBy { it.modalidad }.forEach { (m, g) ->
        decir("¡Bingo! ${m.titulo}. ${if (g.size > 1) "Empate entre ${g.size} cartones" else "Cartón ${g[0].codigo.replace("-", " ").toList().joinToString(" ")}"}",
            TextToSpeech.QUEUE_ADD)
    }

    private fun decir(texto: String, cola: Int) {
        if (voz && vozLista) tts?.speak(texto, cola, null, texto)
    }

    fun callar() { tts?.stop(); pool.autoPause() }
    fun cerrar() { tts?.shutdown(); pool.release() }
}
