@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.clientes

import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.data.pagado
import com.josliblue.puestito.ui.common.expandirDesde
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import com.josliblue.puestito.ui.common.BarraSecundaria
import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.material3.ButtonDefaults
import com.josliblue.puestito.ui.common.rememberHapticos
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.Timestamp
import com.josliblue.puestito.data.model.Abono
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.data.repository.nombreCompleto
import com.josliblue.puestito.util.comoMoneda
import java.text.SimpleDateFormat
import java.util.Locale

/** Gestión de clientes: lista por nombre (sin deudas; eso está en Deudores). */
@Composable
fun ClientesScreen(
    onVolver: () -> Unit,
    onAbrirCliente: (String) -> Unit,
    onNuevoCliente: () -> Unit,
    viewModel: ClientesViewModel = viewModel(factory = ClientesViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            BarraSecundaria(titulo = "Clientes", onVolver = onVolver)
        },
        // Crear: FAB, igual que en Categorías y Tiendas.
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNuevoCliente,
                modifier = Modifier.expandirDesde("cliente-nuevo", RoundedCornerShape(16.dp)).then(Modifier.expresivo())
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = "Nuevo cliente")
            }
        }
    ) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = uiState.busqueda,
                    onValueChange = viewModel::buscar,
                    placeholder = { Text("Buscar por nombre o teléfono") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${uiState.clientes.size} clientes",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = uiState.mostrarInactivos,
                        onClick = { viewModel.mostrarInactivos(!uiState.mostrarInactivos) },
                        label = { Text("Ver inactivos") }, modifier = Modifier.expresivo()
                    )
                }
            }
            if (uiState.clientes.isEmpty()) {
                item { Text("No hay clientes" + if (uiState.busqueda.isNotEmpty()) " con ese nombre." else ". Crea uno con el botón +.") }
            }
            items(uiState.clientes, key = { it.id }) { c -> FilaCliente(c, onClick = { onAbrirCliente(c.id) }) }
        }
    }
}

@Composable
private fun FilaCliente(cliente: Cliente, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.expandirDesde("cliente-${cliente.id}", RoundedCornerShape(12.dp))
            .then(Modifier.expresivo())
            .then(Modifier.fillMaxWidth())
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(cliente.nombreCompleto(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detalle = listOfNotNull(cliente.telefono, if (!cliente.activo) "Inactivo" else null).joinToString(" · ")
                if (detalle.isNotEmpty()) {
                    Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * Crear o editar un cliente, ver sus fiados y registrar abonos.
 * Con [soloDatos] (desde Gestión → Clientes) solo muestra sus datos y Desactivar/Reactivar,
 * sin saldo, fiados ni abonos.
 */
@Composable
fun ClienteScreen(
    onVolver: () -> Unit,
    soloDatos: Boolean = false,
    viewModel: ClienteViewModel = viewModel(factory = ClienteViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialogoAbono by rememberSaveable { mutableStateOf(false) }
    val hapticos = rememberHapticos()

    LaunchedEffect(mensaje) {
        mensaje?.let {
            hapticos.segunMensaje(it)
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }
    LaunchedEffect(uiState.listo) { if (uiState.listo) { hapticos.confirmar(); onVolver() } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            BarraSecundaria(titulo = if (uiState.esNuevo) "Nuevo cliente" else uiState.cliente?.nombreCompleto() ?: "Cliente", onVolver = onVolver)
        }
    ) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val conFiados = !uiState.esNuevo && !soloDatos
            if (conFiados) {
                item { TarjetaSaldo(uiState, onAbonar = { viewModel.prepararAbono(); dialogoAbono = true }) }
            }
            item { FormularioCliente(uiState.form, viewModel::cambiarForm, viewModel::guardar, uiState.esNuevo) }

            if (conFiados) {
                item {
                    Text("Fiados", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            FiltroFiados.PENDIENTES to "Pendientes",
                            FiltroFiados.PAGADOS to "Pagados",
                            FiltroFiados.TODOS to "Todos",
                        ).forEach { (f, texto) ->
                            FilterChip(selected = uiState.filtro == f, onClick = { viewModel.elegirFiltro(f) }, label = { Text(texto) }, modifier = Modifier.expresivo())
                        }
                    }
                }
                if (uiState.fiados.isEmpty()) {
                    item { Text("No hay fiados aquí.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(uiState.fiados, key = { it.id }) { f ->
                    TarjetaFiado(
                        fiado = f,
                        abierto = uiState.fiadoAbierto == f.id,
                        abonos = if (uiState.fiadoAbierto == f.id) uiState.abonosAbiertos else emptyList(),
                        onClick = { viewModel.abrirFiado(f.id) }
                    )
                }
            }
            if (!uiState.esNuevo) {
                uiState.cliente?.let { c ->
                    item {
                        TextButton(
                            onClick = { viewModel.cambiarActivo(!c.activo) },
                            modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())
                        ) {
                            Text(
                                if (c.activo) "Desactivar cliente" else "Reactivar cliente",
                                color = if (c.activo) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (dialogoAbono) {
        DialogoAbono(
            saldo = uiState.saldo,
            registrando = uiState.registrando,
            vistaPrevia = viewModel::vistaPreviaAbono,
            onCerrar = { dialogoAbono = false },
            onConfirmar = { monto -> if (viewModel.registrarAbono(monto)) dialogoAbono = false },
        )
    }
}

@Composable
private fun TarjetaSaldo(uiState: ClienteUiState, onAbonar: () -> Unit) {
    val debe = !Dinero.esCero(uiState.saldo) && uiState.saldo > 0
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (debe) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(if (debe) "Debe" else "Está al día", style = MaterialTheme.typography.labelLarge)
            Text(uiState.saldo.comoMoneda(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (!Dinero.esCero(uiState.aFavor)) {
                Text("Saldo a favor ${uiState.aFavor.comoMoneda()}", style = MaterialTheme.typography.bodyMedium)
            }
            if (debe) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = onAbonar, enabled = uiState.seccion != null, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(enabled = uiState.seccion != null).then(Modifier.fillMaxWidth())) {
                    Text("Registrar abono")
                }
                if (uiState.seccion == null) {
                    Text("Para cobrar, abre una sección en Caja chica.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun FormularioCliente(form: FormCliente, onCambio: (FormCliente) -> Unit, onGuardar: () -> Unit, esNuevo: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = form.nombres, onValueChange = { onCambio(form.copy(nombres = it)) },
            label = { Text("Nombres") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = form.apellidos, onValueChange = { onCambio(form.copy(apellidos = it)) },
            label = { Text("Apellidos (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = form.telefono, onValueChange = { onCambio(form.copy(telefono = it)) },
            label = { Text("Teléfono (opcional)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = onGuardar, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
            Text(if (esNuevo) "Crear cliente" else "Guardar datos")
        }
    }
}

@Composable
private fun TarjetaFiado(fiado: Fiado, abierto: Boolean, abonos: List<Abono>, onClick: () -> Unit) {
    val (estado, color) = when {
        fiado.anulado -> "Anulado" to MaterialTheme.colorScheme.onSurfaceVariant
        fiado.pagado -> "Pagado" to MaterialTheme.colorScheme.primary
        else -> "Pendiente" to MaterialTheme.colorScheme.error
    }
    Card(onClick = onClick, modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(fiado.descripcion.ifBlank { "Fiado" }, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${fiado.fecha.fechaCorta()} · $estado",
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(fiado.saldo.comoMoneda(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("de ${fiado.valor.comoMoneda()}", style = MaterialTheme.typography.bodySmall)
                }
            }
            if (abierto) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                if (abonos.isEmpty()) {
                    Text("Sin abonos todavía.", style = MaterialTheme.typography.bodySmall)
                }
                abonos.forEach { a ->
                    Row(Modifier.fillMaxWidth()) {
                        Text("Abono · ${a.fecha.fechaCorta()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Text(a.valor.comoMoneda(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogoAbono(
    saldo: Double,
    registrando: Boolean,
    vistaPrevia: (String) -> List<Pair<Fiado, Double>>,
    onCerrar: () -> Unit,
    onConfirmar: (String) -> Unit,
) {
    var monto by rememberSaveable { mutableStateOf(String.format(Locale.US, "%.2f", saldo)) }
    val reparto = vistaPrevia(monto)
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Registrar abono") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Debe ${saldo.comoMoneda()}. El pago se aplica primero a los fiados más antiguos.")
                OutlinedTextField(
                    value = monto,
                    onValueChange = { monto = it },
                    label = { Text("Monto que paga") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                reparto.forEach { (f, v) ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(f.descripcion.ifBlank { "Fiado" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(v.comoMoneda(), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text("Entra como ingreso en efectivo de la sección abierta.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(monto) }, enabled = !registrando, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Registrar") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
}

private fun Timestamp?.fechaCorta(): String =
    this?.toDate()?.let { SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es")).format(it) } ?: "Hoy"
