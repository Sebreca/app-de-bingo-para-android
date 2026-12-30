package com.bingo.tombola

import android.content.pm.ActivityInfo
import android.view.WindowManager
import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun Juego(m: Modelo, p: Partida) {
    val actividad = LocalContext.current as? Activity
    DisposableEffect(p.digital) {
        // La tómbola digital necesita la pantalla horizontal: tómbola a la izquierda, tablero a la derecha.
        if (p.digital) actividad?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        actividad?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            actividad?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            actividad?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    var quitar by remember { mutableStateOf<Int?>(null) }
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Barra(m, p)
        Box(Modifier.weight(1f).fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(20.dp)).background(Fieltro).padding(10.dp)) {
            if (p.digital) JuegoDigital(m, p)
            else JuegoFisico(p) { n -> if (n in p.salidas) quitar = n else m.bola(p.id, n) }
        }
    }
    quitar?.let { n ->
        Confirmar("¿Quitar la bola ${dosDigitos(n)}?", "Úsalo si la marcaste por error. Se vuelven a calcular los ganadores.",
            "Quitar", { quitar = null }) { m.quitarBola(p.id, n) }
    }
    if (m.celebrar.isNotEmpty()) Celebracion(p, m.celebrar) { m.celebrar = emptyList() }
}

@Composable
private fun Barra(m: Modelo, p: Partida) {
    var menu by remember { mutableStateOf(false) }
    var reiniciar by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton({ m.pantalla = Pantalla.Inicio }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver a mis partidas") }
        Column(Modifier.weight(1f)) {
            Text(p.nombre, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (p.participantes == 0) "Ningún cartón en juego" else "${p.participantes} cartones en juego",
                style = MaterialTheme.typography.bodySmall,
                color = if (p.participantes == 0) Rojo else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        FilledTonalButton({ m.pantalla = Pantalla.Cartones(p.id) }) { Text("Cartones") }
        Box {
            IconButton({ menu = true }) { Icon(Icons.Default.MoreVert, "Más opciones") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Efectos de sonido") }, { m.alternarEfectos() }, trailingIcon = { Switch(m.efectos, null) })
                DropdownMenuItem({ Text("Voz que canta") }, { m.alternarVoz() }, trailingIcon = { Switch(m.voz, null) })
                DropdownMenuItem({ Text("Reiniciar partida") }, { menu = false; reiniciar = true }, enabled = p.empezada)
            }
        }
    }
    if (reiniciar) Confirmar("¿Reiniciar la partida?", "Se vacía el tablero y se borran los ganadores. Los cartones se conservan.",
        "Reiniciar", { reiniciar = false }) { m.reiniciar(p.id) }
}

@Composable
private fun JuegoDigital(m: Modelo, p: Partida) {
    var girando by remember { mutableStateOf(false) }
    var audio by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { m.sonido.parar(audio) } }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(.36f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                Tombola(
                    girando, 75 - p.salidas.size, !p.terminada, Modifier.fillMaxSize(),
                    tocar = { girando = true; audio = m.sonido.girar() },
                    alTerminar = {
                        girando = false
                        // Se lee la partida actual, no la de cuando empezó el giro.
                        m.partida(p.id)?.let { a -> bolaAlAzar(a.salidas)?.let { m.bola(a.id, it) } }
                    },
                )
                if (!girando) UltimaBola(p, 84, Modifier.align(Alignment.BottomCenter))
            }
            Text(
                when {
                    girando -> "Girando…"
                    p.terminada -> "Partida terminada"
                    else -> "Toca la tómbola para girar"
                },
                Modifier.padding(top = 4.dp), color = Papel, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
            )
        }
        Column(Modifier.weight(.64f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Estado(p)
            Tablero(p, Modifier.weight(1f).fillMaxWidth(), null)
        }
    }
}

@Composable
private fun JuegoFisico(p: Partida, tocar: (Int) -> Unit) {
    BoxWithConstraints {
        val ancho = maxWidth > maxHeight
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                UltimaBola(p, if (ancho) 48 else 72)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        when {
                            p.terminada -> "Partida terminada"
                            p.empezada -> "Toca cada número que salga"
                            else -> "Toca el número de la primera bola"
                        }, color = Papel, style = MaterialTheme.typography.labelLarge)
                    Estado(p)
                }
            }
            Tablero(p, Modifier.weight(1f).fillMaxWidth(), tocar)
        }
    }
}

@Composable
private fun UltimaBola(p: Partida, lado: Int, modifier: Modifier = Modifier) {
    AnimatedContent(
        p.salidas.lastOrNull(), modifier.semantics { liveRegion = LiveRegionMode.Polite }, label = "bola",
        transitionSpec = {
            (slideInVertically(spring(.45f, Spring.StiffnessLow)) { -it } + scaleIn(spring(.45f, Spring.StiffnessLow), .2f)) togetherWith fadeOut()
        },
    ) { n -> if (n != null) Bola(n, lado.dp, Modifier.semantics { contentDescription = "Última bola: $n" }) }
}

/** Contador y modalidades, con el código del ganador cuando ya lo hay. */
@Composable
private fun Estado(p: Partida) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        Text("${p.salidas.size}/75", color = Oro, style = MaterialTheme.typography.titleLarge)
        p.modalidades.forEach { mod ->
            val g = p.victorias.filter { it.modalidad == mod }
            Row(
                Modifier.clip(RoundedCornerShape(10.dp)).background(if (g.isEmpty()) FieltroClaro else Oro).padding(6.dp),
                Arrangement.spacedBy(6.dp), Alignment.CenterVertically,
            ) {
                Figura(mod, 24.dp, if (g.isEmpty()) Oro else Rojo, if (g.isEmpty()) Color(0xFF3A7365) else Color(0xFFD9971A))
                Column {
                    Text(mod.titulo, color = if (g.isEmpty()) Papel else Tinta, style = MaterialTheme.typography.labelMedium)
                    if (g.isNotEmpty()) Text(g.joinToString { it.codigo }, color = Tinta, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

/** Los 75 slots. Si hay más ancho que alto cada letra es una fila; si no, una columna. */
@Composable
private fun Tablero(p: Partida, modifier: Modifier, tocar: ((Int) -> Unit)?) {
    val salidas = p.salidas.toSet()
    val ultima = p.salidas.lastOrNull()
    BoxWithConstraints(modifier) {
        val horizontal = maxWidth > maxHeight
        val w = maxWidth / if (horizontal) 16 else 5
        val h = maxHeight / if (horizontal) 5 else 16
        val lado = min(w, h) - 3.dp
        @Composable
        fun celda(fila: Int, letra: Int) = Box(Modifier.size(w, h), Alignment.Center) {
            if (fila == 0) Text(LETRAS[letra].toString(), color = Oro, style = MaterialTheme.typography.titleLarge)
            else {
                val n = letra * 15 + fila
                Slot(n, n in salidas, n == ultima, lado, tocar?.takeIf { n in salidas || !p.terminada })
            }
        }
        if (horizontal) Column { for (l in 0..4) Row { for (f in 0..15) celda(f, l) } }
        else Row { for (l in 0..4) Column { for (f in 0..15) celda(f, l) } }
    }
}

@Composable
private fun Slot(n: Int, lleno: Boolean, ultimo: Boolean, lado: Dp, tocar: ((Int) -> Unit)?) {
    val escala = remember { Animatable(if (lleno) 1f else 0f) }
    LaunchedEffect(lleno) {
        if (lleno) escala.animateTo(1f, spring(.4f, Spring.StiffnessLow)) else escala.snapTo(0f)
    }
    Box(
        Modifier.fillMaxSize()
            .then(if (tocar != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable { tocar(n) } else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = "$n, ${if (lleno) "salió" else "no ha salido"}" },
        Alignment.Center,
    ) {
        Box(Modifier.size(lado).clip(CircleShape).background(Color(0xFF0A2A24)).border(1.dp, Color(0xFF3A7365), CircleShape), Alignment.Center) {
            Text(dosDigitos(n), color = Color(0xFF9CC4B8), fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                fontSize = with(LocalDensity.current) { (lado * .42f).toSp() }, lineHeight = with(LocalDensity.current) { (lado * .46f).toSp() })
        }
        if (lleno) Bola(n, lado, Modifier.scale(escala.value)
            .then(if (ultimo) Modifier.border(2.dp, Oro, CircleShape) else Modifier))
    }
}

@Composable
private fun Celebracion(p: Partida, victorias: List<Victoria>, cerrar: () -> Unit) {
    val entrada = remember { Animatable(.5f) }
    LaunchedEffect(Unit) { entrada.animateTo(1f, spring(.45f, Spring.StiffnessLow)) }
    val salidas = p.salidas.toSet()
    Dialog(cerrar, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize(), Alignment.Center) {
            Surface(Modifier.padding(16.dp).widthIn(max = 720.dp).scale(entrada.value), RoundedCornerShape(24.dp), Papel) {
                Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
                    Text("¡Bingo!", color = Rojo, style = MaterialTheme.typography.headlineLarge)
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp)) {
                        // Un mismo cartón puede completar varias modalidades con la misma bola.
                        victorias.groupBy { it.codigo }.forEach { (codigo, v) ->
                            val carton = p.cartones.first { it.codigo == codigo }
                            val img = remember(codigo) {
                                dibujarCarton(p, carton, 540, carton.marcadas(salidas), v.flatMap { it.figura }.toSet()).asImageBitmap()
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
                                Image(img, "Cartón ganador $codigo", Modifier.weight(1f, false).widthIn(max = 190.dp).aspectRatio(1080 / 1400f).clip(RoundedCornerShape(8.dp)))
                                Column(Modifier.weight(1f)) {
                                    Text("Cartón ganador", style = MaterialTheme.typography.bodyMedium)
                                    Text(codigo, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall)
                                    Text(v.joinToString { it.modalidad.titulo }, style = MaterialTheme.typography.titleLarge)
                                    Text("Con la bola ${dosDigitos(p.salidas[v[0].bola - 1])}", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                    if (victorias.groupBy { it.modalidad }.any { it.value.size > 1 }) Text("Hay empate", fontWeight = FontWeight.Bold)
                    Button(cerrar, Modifier.heightIn(min = 48.dp)) { Text(if (p.terminada) "Ver tablero" else "Seguir jugando") }
                }
            }
            Confeti(Modifier.fillMaxSize())
        }
    }
}
