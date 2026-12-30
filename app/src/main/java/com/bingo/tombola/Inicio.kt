package com.bingo.tombola

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun App(m: Modelo) {
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(m.aviso) {
        m.aviso?.let { snack.showSnackbar(it); m.aviso = null }
    }
    BackHandler(m.pantalla != Pantalla.Inicio) {
        val p = m.pantalla
        m.pantalla = if (p is Pantalla.Cartones) Pantalla.Juego(p.id) else Pantalla.Inicio
    }
    Surface(Modifier.fillMaxSize(), color = Crema) {
        Box {
            AnimatedContent(m.pantalla, label = "pantalla",
                transitionSpec = { (fadeIn() + scaleIn(initialScale = .95f)) togetherWith fadeOut() }) { p ->
                when (p) {
                    Pantalla.Inicio -> Inicio(m)
                    Pantalla.Nueva -> Asistente(cancelar = { m.pantalla = Pantalla.Inicio }, crear = m::crear)
                    is Pantalla.Juego -> m.partida(p.id)?.let { Juego(m, it) }
                    is Pantalla.Cartones -> m.partida(p.id)?.let { PantallaCartones(m, it) }
                }
            }
            SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding())
        }
    }
}

@Composable
fun Confirmar(titulo: String, texto: String, accion: String, cerrar: () -> Unit, aceptar: () -> Unit) {
    AlertDialog(
        onDismissRequest = cerrar,
        title = { Text(titulo) }, text = { Text(texto) },
        confirmButton = { TextButton({ cerrar(); aceptar() }) { Text(accion) } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun Inicio(m: Modelo) {
    var borrar by remember { mutableStateOf<Partida?>(null) }
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        LazyColumn(
            Modifier.widthIn(max = 640.dp).fillMaxSize().align(Alignment.TopCenter),
            contentPadding = PaddingValues(20.dp, 24.dp, 20.dp, 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 22, 38, 54, 70).forEachIndexed { i, n -> Bola(n, 52.dp, texto = LETRAS[i].toString()) }
                }
                Text("Mis partidas", Modifier.padding(top = 20.dp, bottom = 4.dp), style = MaterialTheme.typography.headlineLarge)
            }
            if (m.partidas.isEmpty()) item {
                Text("Aún no tienes partidas. Crea la primera y elige tómbola, modalidades y cartones.",
                    style = MaterialTheme.typography.bodyLarge)
            }
            items(m.partidas, key = { it.id }) { p ->
                Card(
                    onClick = { m.pantalla = Pantalla.Juego(p.id) },
                    modifier = Modifier.fillMaxWidth().animateItem(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Papel),
                ) {
                    Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.nombre, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("Tómbola ${if (p.digital) "digital" else "física"}, ${p.cartones.size} cartones", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                when {
                                    p.terminada -> "Terminada"
                                    p.empezada -> "En juego: ${p.salidas.size} de 75 bolas"
                                    else -> "Sin empezar"
                                },
                                color = if (p.empezada && !p.terminada) Rojo else MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        IconButton({ borrar = p }) { Icon(Icons.Default.Delete, "Borrar ${p.nombre}") }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { m.pantalla = Pantalla.Nueva },
            modifier = Modifier.align(Alignment.BottomCenter).padding(20.dp),
            containerColor = Rojo, contentColor = Color.White,
        ) {
            Icon(Icons.Default.Add, null)
            Text("Nueva partida", Modifier.padding(start = 12.dp))
        }
    }
    borrar?.let { p ->
        Confirmar("¿Borrar “${p.nombre}”?", "Se borran la partida y sus cartones de la app. Las imágenes ya descargadas se quedan en tu galería.",
            "Borrar", { borrar = null }) { m.borrar(p.id) }
    }
}
