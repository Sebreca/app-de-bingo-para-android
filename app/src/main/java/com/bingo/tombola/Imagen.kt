package com.bingo.tombola

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Dibuja un cartón. La misma función sirve para la vista previa y para el JPG, así que lo que se
 * ve es exactamente lo que se descarga. [marcadas] y [figura] solo se usan al mostrar ganadores.
 */
fun dibujarCarton(
    partida: Partida, carton: Carton, ancho: Int = 1080,
    marcadas: Set<Int> = emptySet(), figura: Set<Int> = emptySet(),
): Bitmap {
    val bmp = Bitmap.createBitmap(ancho, ancho * 1400 / 1080, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.scale(ancho / 1080f, ancho / 1080f)
    val color = COLORES_CARTON[partida.color.coerceIn(COLORES_CARTON.indices)].second
    val tinta = Color.rgb(43, 27, 23)
    val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
    val fuerte = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    c.drawColor(color)
    p.color = Color.rgb(255, 252, 244)
    c.drawRoundRect(RectF(28f, 28f, 1052f, 1372f), 36f, 36f, p)

    // Código, pequeño, arriba a la izquierda
    p.color = tinta
    p.typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    p.textSize = 32f
    c.drawText(carton.codigo, 62f, 88f, p)

    p.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    p.textAlign = Paint.Align.CENTER
    p.textSize = 64f
    while (p.measureText(partida.nombre) > 940f && p.textSize > 40f) p.textSize -= 2f
    val nombre = TextUtils.ellipsize(partida.nombre, p, 940f, TextUtils.TruncateAt.END).toString()
    c.drawText(nombre, 540f, 168f, p)

    val x0 = 60f
    val lado = 192f
    val yLetras = 205f
    val y0 = 345f
    p.typeface = fuerte
    for (i in 0..4) {
        val cx = x0 + lado * i + lado / 2
        p.color = COLORES_BOLA[i]
        c.drawRoundRect(RectF(x0 + lado * i + 5, yLetras, x0 + lado * (i + 1) - 5, y0 - 8), 22f, 22f, p)
        p.color = Color.WHITE
        p.textSize = 100f
        c.drawText(LETRAS[i].toString(), cx, yLetras + 101f, p)
    }
    for (i in 0..24) {
        val l = x0 + lado * (i % 5)
        val t = y0 + lado * (i / 5)
        val r = RectF(l + 5, t + 5, l + lado - 5, t + lado - 5)
        p.style = Paint.Style.FILL
        p.color = if (i in figura) Color.rgb(255, 221, 120) else Color.WHITE
        c.drawRoundRect(r, 18f, 18f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 5f
        p.color = color
        c.drawRoundRect(r, 18f, 18f, p)
        p.style = Paint.Style.FILL
        val n = carton.numeros[i]
        if (i in marcadas) {
            p.color = Color.argb(if (i in figura) 235 else 90, Color.red(color), Color.green(color), Color.blue(color))
            c.drawCircle(r.centerX(), r.centerY(), 80f, p)
        }
        p.color = if (i in marcadas && i in figura) Color.WHITE else tinta
        if (n == LIBRE) {
            p.textSize = 44f
            c.drawText("LIBRE", r.centerX(), r.centerY() + 16f, p)
        } else {
            p.textSize = 96f
            c.drawText(dosDigitos(n), r.centerX(), r.centerY() + 34f, p)
        }
    }
    p.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    p.color = tinta
    p.textSize = 27f
    val pie = "Se juega: " + partida.modalidades.joinToString(" · ") { it.titulo }
    while (p.measureText(pie) > 950f) p.textSize -= 1f
    c.drawText(pie, 540f, 1345f, p)
    return bmp
}

/** Guarda el cartón como JPG en Imágenes/Bingo. Lanza IOException si no se puede. */
fun guardarEnGaleria(context: Context, partida: Partida, carton: Carton) {
    val bmp = dibujarCarton(partida, carton)
    val limpio = partida.nombre.replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(40)
    val nombre = "Bingo_${limpio}_${carton.codigo}.jpg"
    fun escribir(out: OutputStream) {
        if (!bmp.compress(Bitmap.CompressFormat.JPEG, 94, out)) throw IOException("No se pudo crear el JPG")
    }
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val cr = context.contentResolver
            val datos = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, nombre)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Bingo")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, datos)
                ?: throw IOException("La galería no está disponible")
            try {
                (cr.openOutputStream(uri) ?: throw IOException("La galería no está disponible")).use(::escribir)
                cr.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                cr.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Bingo")
            dir.mkdirs()
            val f = File(dir, nombre)
            f.outputStream().use(::escribir)
            MediaScannerConnection.scanFile(context, arrayOf(f.path), arrayOf("image/jpeg"), null)
        }
    } finally {
        bmp.recycle()
    }
}
