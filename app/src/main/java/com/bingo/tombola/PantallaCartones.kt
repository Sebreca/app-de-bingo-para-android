package com.bingo.tombola

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PantallaCartones(m: Modelo, p: Partida) {
    val contexto = LocalContext.current
    var verCodigo by remember { mutableStateOf<String?>(null) }
    var generar by remember { mutableStateOf(false) }
    var busqueda by remember { mutableStateOf("") }
    var enEspera by remember { mutableStateOf<List<Carton>>(emptyList()) }
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) m.descargar(p, enEspera) else m.aviso = "Sin permiso de almacenamiento no se pueden guardar los cartones"
    }
    val descargar = { l: List<Carton> ->
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            contexto.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            enEspera = l
            permiso.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else m.descargar(p, l)
    }
    val filtro = busqueda.filter { it.isLetterOrDigit() }
    val visibles = p.cartones.filter { it.codigo.replace("-", "").contains(filtro, ignoreCase = true) }

    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ m.pantalla = Pantalla.Juego(p.id) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver al juego") }
            Column(Modifier.weight(1f)) {
                Text("Cartones", style = MaterialTheme.typography.titleLarge)
                Text("${p.participantes} de ${p.cartones.size} en juego", style = MaterialTheme.typography.bodySmall)
            }
            Button({ generar = true }, Modifier.padding(end = 8.dp), enabled = !p.empezada && p.cartones.size < MAX_CARTONES) { Text("Generar") }
        }
        m.descarga?.let { (n, total) ->
            LinearProgressIndicator({ n / total.toFloat() }, Modifier.fillMaxWidth())
            Text("Guardando $n de $total…", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        LazyVerticalGrid(
            GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (p.empezada) Text("La partida ya empezó. Para agregar cartones tienes que reiniciarla.")
                    if (p.cartones.isEmpty()) Text("Todavía no hay cartones. Toca Generar para crearlos al azar.")
                    else {
                        Button({ descargar(p.cartones) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = m.descarga == null) {
                            Text("Descargar todos (${p.cartones.size})")
                        }
                        Text("Deja en juego solo los cartones que entregaste. Los demás no pueden ganar.", style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton({ m.participa(p.id, null, true) }, Modifier.weight(1f)) { Text("Todos en juego") }
                            OutlinedButton({ m.participa(p.id, null, false) }, Modifier.weight(1f)) { Text("Ninguno") }
                        }
                        OutlinedTextField(busqueda, { busqueda = it }, Modifier.fillMaxWidth(), singleLine = true,
                            label = { Text("Buscar por código") }, leadingIcon = { Icon(Icons.Default.Search, null) })
                        if (visibles.isEmpty()) Text("Ningún cartón tiene ese código.")
                    }
                }
            }
            items(visibles, key = { it.codigo }) { c ->
                Card(colors = CardDefaults.cardColors(containerColor = Papel), modifier = Modifier.animateItem()) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1080 / 1400f).alpha(if (c.participa) 1f else .4f)
                        .clickable(onClickLabel = "Ver cartón") { verCodigo = c.codigo }) {
                        val img by produceState<ImageBitmap?>(null, c.codigo, c.numeros) {
                            value = withContext(Dispatchers.Default) { dibujarCarton(p, c, 400).asImageBitmap() }
                        }
                        img?.let { Image(it, "Cartón ${c.codigo}", Modifier.fillMaxSize()) }
                    }
                    EnJuego(c) { m.participa(p.id, c.codigo, it) }
                }
            }
        }
    }

    verCodigo?.let { cod -> p.cartones.find { it.codigo == cod } }?.let { c ->
        VistaPrevia(m, p, c, { verCodigo = null }) { descargar(listOf(c)) }
    }
    if (generar) DialogoGenerar(MAX_CARTONES - p.cartones.size, { generar = false }) { m.generar(p.id, it) }
}

@Composable
private fun EnJuego(c: Carton, cambiar: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(c.participa, role = Role.Switch, onValueChange = cambiar).padding(10.dp, 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(c.codigo, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
        Text(if (c.participa) "En juego" else "Fuera", style = MaterialTheme.typography.bodySmall)
    }
    Switch(c.participa, null)
}

@Composable
private fun VistaPrevia(m: Modelo, p: Partida, c: Carton, cerrar: () -> Unit, descargar: () -> Unit) {
    Dialog(cerrar, DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.safeDrawingPadding().padding(16.dp).widthIn(max = 480.dp), RoundedCornerShape(24.dp), Papel) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                val img = remember(c.codigo) { dibujarCarton(p, c).asImageBitmap() }
                Image(img, "Vista previa del cartón ${c.codigo}", Modifier.weight(1f, false).aspectRatio(1080 / 1400f).clip(RoundedCornerShape(12.dp)))
                EnJuego(c) { m.participa(p.id, c.codigo, it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(cerrar, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Cerrar") }
                    Button({ descargar(); cerrar() }, Modifier.weight(1.4f).heightIn(min = 48.dp), enabled = m.descarga == null) { Text("Descargar JPG") }
                }
            }
        }
    }
}

@Composable
private fun DialogoGenerar(maximo: Int, cerrar: () -> Unit, generar: (Int) -> Unit) {
    var texto by remember { mutableStateOf("5") }
    val n = texto.toIntOrNull()
    val ok = n != null && n in 1..maximo
    AlertDialog(
        onDismissRequest = cerrar, title = { Text("Generar cartones") },
        text = {
            OutlinedTextField(texto, { texto = it.filter(Char::isDigit).take(3) }, singleLine = true, isError = !ok,
                label = { Text("Cantidad") }, supportingText = { Text("De 1 a $maximo") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        },
        confirmButton = { TextButton({ generar(n!!); cerrar() }, enabled = ok) { Text("Generar") } },
        dismissButton = { TextButton(cerrar) { Text("Cancelar") } },
    )
}
