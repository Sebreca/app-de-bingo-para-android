package com.bingo.tombola

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Un color por letra: B, I, N, G, O. */
val COLORES_BOLA = listOf(0xFF2563A8, 0xFFC8352B, 0xFFB87A00, 0xFF2A7F50, 0xFF7A3E8E).map { it.toInt() }
val COLORES_CARTON = listOf(
    "Rojo" to 0xFFC8352B, "Azul" to 0xFF2563A8, "Verde" to 0xFF2A7F50,
    "Morado" to 0xFF7A3E8E, "Naranja" to 0xFFD0661C, "Rosa" to 0xFFC23A78,
).map { it.first to it.second.toInt() }

val Crema = Color(0xFFF7EFDD)
val Papel = Color(0xFFFFFCF4)
val Tinta = Color(0xFF2B1B17)
val Rojo = Color(0xFFC8352B)
val Oro = Color(0xFFF2B632)
val Fieltro = Color(0xFF0F3B33)
val FieltroClaro = Color(0xFF1B5247)

fun colorBola(n: Int) = Color(COLORES_BOLA[columnaDe(n)])

@Composable
fun TemaBingo(contenido: @Composable () -> Unit) {
    val titulo = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Black)
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Rojo, onPrimary = Color.White,
            primaryContainer = Color(0xFFFBD9CF), onPrimaryContainer = Tinta,
            secondary = Fieltro, onSecondary = Color.White,
            secondaryContainer = Color(0xFFD5E6DE), onSecondaryContainer = Tinta,
            background = Crema, onBackground = Tinta, surface = Crema, onSurface = Tinta,
            onSurfaceVariant = Color(0xFF6B5750), surfaceVariant = Color(0xFFEADFC8),
            surfaceContainerLow = Papel, surfaceContainer = Papel,
            surfaceContainerHigh = Papel, surfaceContainerHighest = Color(0xFFEADFC8),
            outline = Color(0xFF9A857A), outlineVariant = Color(0xFFDCCDB2),
        ),
        typography = Typography(
            headlineLarge = titulo.copy(fontSize = 34.sp, lineHeight = 38.sp),
            headlineSmall = titulo.copy(fontSize = 24.sp, lineHeight = 29.sp),
            titleLarge = titulo.copy(fontSize = 20.sp, lineHeight = 25.sp),
        ),
        content = contenido,
    )
}
