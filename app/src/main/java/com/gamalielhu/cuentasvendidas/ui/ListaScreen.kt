@file:OptIn(ExperimentalMaterial3Api::class)

package com.gamalielhu.cuentasvendidas.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gamalielhu.cuentasvendidas.data.AccountRecord
import com.gamalielhu.cuentasvendidas.data.Fechas
import com.gamalielhu.cuentasvendidas.data.Status
import com.gamalielhu.cuentasvendidas.data.Vencimientos
import com.gamalielhu.cuentasvendidas.data.servicioVisible
import com.gamalielhu.cuentasvendidas.notifications.WhatsApp

private val TIPOS_EXCEL = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel",
    "text/csv",
    "text/comma-separated-values",
    "application/octet-stream",
)

private val VerdeWhatsApp = Color(0xFF128C7E)

@Composable
fun ListaScreen(vm: CuentasViewModel) {
    val todas by vm.todas.collectAsStateWithLifecycle()
    val busqueda by vm.busqueda.collectAsStateWithLifecycle()
    val filtro by vm.filtro.collectAsStateWithLifecycle()
    val hoy = remember { Vencimientos.hoy() }
    val visibles = remember(todas, busqueda, filtro) { vm.filtrar(todas, busqueda, filtro, hoy) }
    val conteos = remember(todas) { Filtro.entries.associateWith { f -> todas.count { vm.cumple(it, f, hoy) } } }
    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::abrirArchivo)
    }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.mensaje) {
        vm.mensaje?.let { snack.showSnackbar(it); vm.mensaje = null }
    }

    Scaffold(
        containerColor = Fondo,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Cuentas vendidas", fontWeight = FontWeight.Bold)
                        Text(
                            "${todas.size} cuentas · ${conteos[Filtro.POR_VENCER]} por vencer · ${conteos[Filtro.VENCIDAS]} vencidas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = { TextButton(onClick = { selector.launch(TIPOS_EXCEL) }) { Text("Importar") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Fondo),
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = vm::nueva,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
            ) { Icon(Icons.Default.Add, "Nueva cuenta") }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = busqueda,
                onValueChange = { vm.busqueda.value = it },
                placeholder = { Text("Buscar cliente, correo o tarjeta") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (busqueda.isNotEmpty()) IconButton(onClick = { vm.busqueda.value = "" }) {
                        Icon(Icons.Default.Clear, "Borrar búsqueda")
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color.White,
                    focusedContainerColor = Color.White,
                    unfocusedBorderColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Filtro.entries.forEach { f ->
                    FilterChip(
                        selected = filtro == f,
                        onClick = { vm.filtro.value = f },
                        label = { Text("${f.etiqueta} ${conteos[f] ?: 0}") },
                    )
                }
            }
            if (vm.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (visibles.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (todas.isEmpty()) "Aún no hay cuentas.\nToca «Importar» o el botón +."
                        else "Ninguna cuenta con este filtro.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visibles, key = { it.id }) { r -> TarjetaCuenta(r, hoy, vm) }
                }
            }
        }
    }
}

/** Color de marca aproximado de cada servicio (para el círculo con la inicial). */
private fun colorServicio(nombre: String): Color {
    val n = nombre.lowercase()
    return when {
        "netflix" in n -> Color(0xFFE50914)
        "iptv" in n -> Color(0xFF1565C0)
        "spotify" in n -> Color(0xFF1DB954)
        "disney" in n -> Color(0xFF113CCF)
        "prime" in n -> Color(0xFF00A8E1)
        "hbo" in n || "max" in n -> Color(0xFF5822B4)
        "paramount" in n -> Color(0xFF0064FF)
        "crunch" in n -> Color(0xFFF47521)
        "apple" in n -> Color(0xFF333333)
        "claro" in n -> Color(0xFFD52B1E)
        "directv" in n -> Color(0xFF0099DA)
        else -> listOf(Color(0xFF6A1B9A), Color(0xFF00838F), Color(0xFF558B2F), Color(0xFFAD1457), Color(0xFF4E342E))[
            (n.hashCode() and 0x7fffffff) % 5
        ]
    }
}

@Composable
private fun Avatar(servicio: String) {
    val iniciales = servicio.split(' ', '+', '.').filter { it.isNotBlank() }.take(2)
        .joinToString("") { it.take(1) }.uppercase().ifEmpty { "?" }
    Box(
        Modifier.size(42.dp).background(colorServicio(servicio), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(iniciales, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun TarjetaCuenta(r: AccountRecord, hoy: Long, vm: CuentasViewModel) {
    val ctx = LocalContext.current
    val portapapeles = LocalClipboardManager.current
    var menu by remember { mutableStateOf(false) }
    var menuRenovar by remember { mutableStateOf(false) }
    var confirmarBorrar by remember { mutableStateOf(false) }
    val servicio = r.servicioVisible()
    val estado = remember(r, hoy) { Vencimientos.estado(r, hoy) }

    Card(
        onClick = { vm.editar(r) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(start = 14.dp, top = 12.dp, end = 4.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(servicio)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(servicio, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(
                        r.accountEmailOrUser + if (r.profile.isNotBlank()) " · perfil ${r.profile}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                EtiquetaEstado(estado)
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opciones") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Copiar correo y contraseña") },
                            onClick = {
                                menu = false
                                portapapeles.setText(AnnotatedString(buildString {
                                    append(r.accountEmailOrUser)
                                    if (r.password.isNotBlank()) append("\n${r.password}")
                                    if (r.profile.isNotBlank()) append("\nPerfil: ${r.profile}")
                                    if (r.pin.isNotBlank()) append("\nPIN: ${r.pin}")
                                }))
                                vm.mensaje = "Copiado"
                            },
                        )
                        DropdownMenuItem(text = { Text("Editar") }, onClick = { menu = false; vm.editar(r) })
                        DropdownMenuItem(text = { Text("Eliminar") }, onClick = { menu = false; confirmarBorrar = true })
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 10.dp)) {
                Icon(Icons.Default.Person, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(
                    listOf(r.clientName, r.clientPhone).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Sin cliente" },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (r.cardUsed.isNotBlank()) {
                    Surface(color = Azul.copy(alpha = 0.10f), shape = RoundedCornerShape(8.dp)) {
                        Text(
                            "💳 ${r.cardUsed}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Azul,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.padding(end = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CuadroFecha("Proveedor", r.supplierExpiryDate, hoy, Modifier.weight(1f))
                CuadroFecha("Cliente", r.clientExpiryDate, hoy, Modifier.weight(1f))
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(Modifier.padding(end = 10.dp), color = Fondo)
            Row(
                Modifier.padding(top = 8.dp, end = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (WhatsApp.tieneNumero(r)) {
                    Button(
                        onClick = { WhatsApp.abrir(ctx, r) },
                        colors = ButtonDefaults.buttonColors(containerColor = VerdeWhatsApp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Avisar por WhatsApp", maxLines = 1)
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Box {
                    OutlinedButton(
                        onClick = { menuRenovar = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Renovar")
                    }
                    DropdownMenu(expanded = menuRenovar, onDismissRequest = { menuRenovar = false }) {
                        DropdownMenuItem(
                            text = { Text("Cliente +1 mes") },
                            onClick = { menuRenovar = false; vm.renovar(r, proveedor = false) },
                        )
                        DropdownMenuItem(
                            text = { Text("Proveedor +1 mes") },
                            onClick = { menuRenovar = false; vm.renovar(r, proveedor = true) },
                        )
                    }
                }
            }
        }
    }

    if (confirmarBorrar) AlertDialog(
        onDismissRequest = { confirmarBorrar = false },
        title = { Text("¿Eliminar cuenta?") },
        text = { Text("$servicio · ${r.accountEmailOrUser} · ${r.clientName}") },
        confirmButton = { TextButton(onClick = { confirmarBorrar = false; vm.borrar(r) }) { Text("Eliminar") } },
        dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun CuadroFecha(titulo: String, fecha: Long?, hoy: Long, modifier: Modifier = Modifier) {
    val dias = fecha?.let { it - hoy }
    val color = colorDias(dias)
    Surface(color = color.copy(alpha = 0.10f), shape = RoundedCornerShape(12.dp), modifier = modifier) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text("Vence $titulo".lowercase().replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Fechas.formato(fecha) ?: "—", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(textoDias(dias), style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}
