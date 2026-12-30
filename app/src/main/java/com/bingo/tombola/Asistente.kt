package com.bingo.tombola

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

private enum class Paso(val pregunta: String) {
    NOMBRE("¿Cómo se llama la partida?"),
    TOMBOLA("¿Qué tómbola vas a usar?"),
    MODALIDADES("¿A qué van a jugar?"),
    SIGUE("¿Qué pasa cuando alguien gana?"),
    CENTRO("¿Cómo es la casilla del centro?"),
    CARTONES("¿Cuántos cartones quieres?"),
    RESUMEN("¿Todo bien?"),
}

@Composable
fun Asistente(cancelar: () -> Unit, crear: (Config) -> Unit) {
    var c by remember { mutableStateOf(Config()) }
    var cantidad by remember { mutableStateOf("10") }
    var paso by remember { mutableStateOf(Paso.NOMBRE) }
    var enviado by remember { mutableStateOf(false) }
    // Con una sola modalidad no hay nada que decidir después del primer ganador.
    val pasos = Paso.entries.filter { it != Paso.SIGUE || c.modalidades.size > 1 }
    val i = pasos.indexOf(paso)
    val n = cantidad.toIntOrNull()
    val valido = when (paso) {
        Paso.NOMBRE -> c.nombre.isNotBlank()
        Paso.MODALIDADES -> c.modalidades.isNotEmpty()
        Paso.CARTONES -> n != null && n in 0..MAX_CARTONES
        else -> true
    }
    val atras = { if (i == 0) cancelar() else paso = pasos[i - 1] }
    BackHandler(onBack = atras)

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val avance by animateFloatAsState((i + 1f) / pasos.size, label = "avance")
        LinearProgressIndicator({ avance }, Modifier.widthIn(max = 600.dp).fillMaxWidth().height(8.dp).clip(CircleShape), drawStopIndicator = {})
        AnimatedContent(
            paso, Modifier.weight(1f).widthIn(max = 600.dp).fillMaxWidth(), label = "paso",
            transitionSpec = {
                val d = if (targetState > initialState) 1 else -1
                (slideInHorizontally { it * d / 2 } + fadeIn()) togetherWith (slideOutHorizontally { -it * d / 2 } + fadeOut())
            },
        ) { p ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(p.pregunta, style = MaterialTheme.typography.headlineLarge)
                Spacer(Modifier.height(4.dp))
                when (p) {
                    Paso.NOMBRE -> OutlinedTextField(
                        c.nombre, { c = c.copy(nombre = it.take(40)) }, Modifier.fillMaxWidth(),
                        label = { Text("Nombre") }, placeholder = { Text("Bingo familiar") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                    Paso.TOMBOLA -> {
                        Opcion("Digital", "La tómbola gira en pantalla y saca las bolas al azar", c.digital) { c = c.copy(digital = true) }
                        Opcion("Física", "Tú sacas las bolas y las marcas en el tablero", !c.digital) { c = c.copy(digital = false) }
                    }
                    Paso.MODALIDADES -> {
                        Text("Elige una o varias.")
                        Modalidad.entries.forEach { mod ->
                            val sel = mod in c.modalidades
                            Opcion(mod.titulo, mod.detalle, sel, multiple = true, icono = { Figura(mod) }) {
                                c = c.copy(modalidades = if (sel) c.modalidades - mod else c.modalidades + mod)
                            }
                        }
                    }
                    Paso.SIGUE -> {
                        Opcion("Sigue la partida", "Se juega hasta que haya ganador en cada modalidad", c.sigue) { c = c.copy(sigue = true) }
                        Opcion("Termina", "Gana el primero que complete cualquier modalidad", !c.sigue) { c = c.copy(sigue = false) }
                    }
                    Paso.CENTRO -> {
                        Opcion("Libre", "Ya viene marcada para todos", c.centroLibre) { c = c.copy(centroLibre = true) }
                        Opcion("Con número", "Hay que marcarla como las demás", !c.centroLibre) { c = c.copy(centroLibre = false) }
                    }
                    Paso.CARTONES -> {
                        OutlinedTextField(
                            cantidad, { cantidad = it.filter(Char::isDigit).take(3) }, Modifier.fillMaxWidth(),
                            label = { Text("Cantidad de cartones") }, singleLine = true, isError = !valido && paso == p,
                            supportingText = { Text("De 0 a $MAX_CARTONES. Puedes agregar más antes de sacar la primera bola.") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        Text("Color de los cartones", style = MaterialTheme.typography.titleLarge)
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            COLORES_CARTON.forEachIndexed { k, (nombre, color) ->
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape).background(Color(color))
                                        .selectable(c.color == k, role = Role.RadioButton) { c = c.copy(color = k) }
                                        .semantics { contentDescription = nombre },
                                    contentAlignment = Alignment.Center,
                                ) { if (c.color == k) Icon(Icons.Default.Check, null, tint = Color.White) }
                            }
                        }
                    }
                    Paso.RESUMEN -> {
                        Dato("Nombre", c.nombre.trim())
                        Dato("Tómbola", if (c.digital) "Digital" else "Física")
                        Dato("Modalidades", c.modalidades.sorted().joinToString { it.titulo })
                        if (c.modalidades.size > 1) Dato("Tras un ganador", if (c.sigue) "Sigue la partida" else "Termina")
                        Dato("Centro", if (c.centroLibre) "Libre" else "Con número")
                        Dato("Cartones", "$cantidad, color ${COLORES_CARTON[c.color].first.lowercase()}")
                    }
                }
            }
        }
        Row(Modifier.widthIn(max = 600.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton({ atras() }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(if (i == 0) "Cancelar" else "Atrás") }
            Button(
                {
                    if (paso != Paso.RESUMEN) paso = pasos[i + 1]
                    else if (!enviado) { enviado = true; crear(c.copy(cartones = n ?: 0)) }
                },
                Modifier.weight(1f).heightIn(min = 52.dp), enabled = valido,
            ) { Text(if (paso == Paso.RESUMEN) "Crear partida" else "Siguiente") }
        }
    }
}

@Composable
private fun Dato(nombre: String, valor: String) = Column {
    Text(nombre, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(valor, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun Opcion(
    titulo: String, detalle: String, elegida: Boolean, multiple: Boolean = false,
    icono: (@Composable () -> Unit)? = null, tocar: () -> Unit,
) {
    val fondo by animateColorAsState(if (elegida) MaterialTheme.colorScheme.primaryContainer else Papel, label = "fondo")
    val forma = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(forma).background(fondo)
            .border(BorderStroke(2.dp, if (elegida) Rojo else MaterialTheme.colorScheme.outlineVariant), forma)
            .then(
                if (multiple) Modifier.toggleable(elegida, role = Role.Checkbox) { tocar() }
                else Modifier.selectable(elegida, role = Role.RadioButton, onClick = tocar)
            ).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        icono?.invoke()
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge)
            Text(detalle, style = MaterialTheme.typography.bodyMedium)
        }
        if (multiple) Checkbox(elegida, null) else RadioButton(elegida, null)
    }
}
