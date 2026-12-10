@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.josliblue.puestito.ui.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.repository.nombreCompleto
import com.josliblue.puestito.ui.common.Opcion
import com.josliblue.puestito.ui.common.Selector
import com.josliblue.puestito.util.comoMoneda
import com.josliblue.puestito.util.miniaturaCloudinary
import java.text.SimpleDateFormat
import java.util.Locale

/** Terminal de venta: buscar productos, armar el carrito y cobrar. Se abre desde "Nueva venta". */
@Composable
fun NuevaVentaScreen(
    onVolver: () -> Unit,
    viewModel: SalesViewModel = viewModel(factory = SalesViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var hojaCobro by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(mensaje) {
        mensaje?.let {
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Nueva venta") },
                navigationIcon = {
                    IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.cargando -> LoadingIndicator(Modifier.align(Alignment.Center))
                uiState.semana == null -> SinSemana()
                else -> Vender(uiState, viewModel, onCobrar = { hojaCobro = true })
            }
        }
    }

    // Al registrar la venta el carrito queda vacío: se cierra la hoja de cobro.
    LaunchedEffect(uiState.lineas.isEmpty()) {
        if (uiState.lineas.isEmpty()) hojaCobro = false
    }

    if (hojaCobro && uiState.lineas.isNotEmpty()) {
        HojaCobro(uiState, viewModel, onCerrar = { hojaCobro = false })
    }

    if (uiState.carrito.confirmarSinStock.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::cancelarConfirmacion,
            title = { Text("No alcanza el stock") },
            text = {
                Text(
                    "Estos productos no tienen stock suficiente:\n• " +
                        uiState.carrito.confirmarSinStock.joinToString("\n• ") +
                        "\n\nSi vendes igual, el stock quedará negativo. Revisa tu inventario después."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.cancelarConfirmacion()
                    viewModel.cobrar(aunqueFalteStock = true)
                    hojaCobro = false
                }) { Text("Vender igual") }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelarConfirmacion) { Text("Revisar") } },
        )
    }
}

/** Todas las ventas de la semana, con su total y la opción de anular. Se abre desde "Ver todos". */
@Composable
fun HistorialVentasScreen(
    onVolver: () -> Unit,
    viewModel: SalesViewModel = viewModel(factory = SalesViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var ventaPorAnular by remember { mutableStateOf<Transaccion?>(null) }

    LaunchedEffect(mensaje) {
        mensaje?.let {
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Ventas de la semana") },
                navigationIcon = {
                    IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.cargando -> LoadingIndicator(Modifier.align(Alignment.Center))
                uiState.semana == null -> SinSemana()
                else -> VentasSemana(uiState, onAnular = { ventaPorAnular = it })
            }
        }
    }

    ventaPorAnular?.let { venta ->
        AlertDialog(
            onDismissRequest = { ventaPorAnular = null },
            title = { Text("¿Anular esta venta?") },
            text = {
                Text(
                    "${venta.descripcion}\n${venta.valor.comoMoneda()}\n\nSe devolverá el stock" +
                        (if (venta.formaPago == FormaPago.FIADO) " y se quitará la deuda del cliente." else ".") +
                        " La venta queda en la lista marcada como anulada."
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.anular(venta); ventaPorAnular = null }) {
                    Text("Anular", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { ventaPorAnular = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun SinSemana() {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(
            "Para vender, primero abre una semana en Caja chica.",
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun Vender(uiState: SalesUiState, viewModel: SalesViewModel, onCobrar: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = uiState.busqueda,
            onValueChange = viewModel::buscar,
            placeholder = { Text("Buscar producto") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (uiState.productos.isEmpty()) {
                item {
                    Text(
                        "No hay productos vendibles" + if (uiState.busqueda.isNotEmpty()) " con ese nombre." else ".",
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            items(uiState.productos, key = { it.id }) { p ->
                FilaProducto(
                    producto = p,
                    cantidad = uiState.carrito.cantidades[p.id] ?: 0,
                    onMas = { viewModel.agregar(p.id) },
                    onMenos = { viewModel.quitar(p.id) },
                )
            }
        }
        if (uiState.lineas.isNotEmpty()) {
            Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${uiState.unidadesEnCarrito} unidades", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            uiState.total.comoMoneda(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(onClick = viewModel::vaciar) { Text("Vaciar") }
                    Button(onClick = onCobrar) { Text("Cobrar") }
                }
            }
        }
    }
}

@Composable
private fun FilaProducto(producto: Producto, cantidad: Int, onMas: () -> Unit, onMenos: () -> Unit) {
    val enCarrito = cantidad > 0
    Card(
        onClick = onMas,
        modifier = Modifier.fillMaxWidth(),
        colors = if (enCarrito) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        else CardDefaults.cardColors()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Miniatura(producto)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(producto.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(producto.precioVentaUnitario.comoMoneda(), style = MaterialTheme.typography.bodyMedium)
                if (producto.stockeable) {
                    val quedan = producto.stock - cantidad
                    Text(
                        "Stock: ${producto.stock}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (quedan < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (enCarrito) {
                FilledTonalIconButton(onClick = onMenos) { Icon(Icons.Filled.Remove, contentDescription = "Quitar uno") }
                Text(
                    "$cantidad",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
            FilledTonalIconButton(onClick = onMas) { Icon(Icons.Filled.Add, contentDescription = "Agregar uno") }
        }
    }
}

@Composable
private fun Miniatura(producto: Producto) {
    val modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp))
    if (producto.fotoUrl.isNotEmpty()) {
        AsyncImage(
            model = miniaturaCloudinary(producto.fotoUrl, 120),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Surface(modifier = modifier, color = MaterialTheme.colorScheme.primaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Text(producto.nombre.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun HojaCobro(uiState: SalesUiState, viewModel: SalesViewModel, onCerrar: () -> Unit) {
    val estadoHoja = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var dialogoCliente by rememberSaveable { mutableStateOf(false) }
    val car = uiState.carrito

    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = estadoHoja) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cobrar", style = MaterialTheme.typography.headlineSmall)

            uiState.lineas.forEach { linea ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(linea.producto.nombre, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "${linea.producto.precioVentaUnitario.comoMoneda()} c/u",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(onClick = { viewModel.quitar(linea.producto.id) }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Quitar uno")
                    }
                    Text("${linea.cantidad}", modifier = Modifier.padding(horizontal = 8.dp))
                    FilledTonalIconButton(onClick = { viewModel.agregar(linea.producto.id) }) {
                        Icon(Icons.Filled.Add, contentDescription = "Agregar uno")
                    }
                    Text(
                        linea.subtotal.comoMoneda(),
                        modifier = Modifier.width(88.dp).padding(start = 8.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total", style = MaterialTheme.typography.titleLarge)
                Text(uiState.total.comoMoneda(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }

            Text("Forma de pago", style = MaterialTheme.typography.titleSmall)
            val formas = listOf(FormaPago.EFECTIVO to "Efectivo", FormaPago.FIADO to "Fiado")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                formas.forEachIndexed { i, (forma, texto) ->
                    SegmentedButton(
                        selected = car.formaPago == forma,
                        onClick = { viewModel.elegirFormaPago(forma) },
                        shape = SegmentedButtonDefaults.itemShape(i, formas.size),
                    ) { Text(texto) }
                }
            }

            Selector(
                etiqueta = if (car.formaPago == FormaPago.FIADO) "Cliente (obligatorio)" else "Cliente (opcional)",
                opciones = listOf(Opcion("", "Sin cliente")) + uiState.clientes.map {
                    Opcion(it.id, it.nombreCompleto() + if (it.saldoFiado > 0) " · debe ${it.saldoFiado.comoMoneda()}" else "")
                },
                seleccionado = car.clienteId,
                onSeleccionar = viewModel::elegirCliente,
            )
            OutlinedButton(onClick = { dialogoCliente = true }) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Nuevo cliente")
            }

            Button(
                onClick = {
                    viewModel.cobrar()
                    // Si la venta se registró, el carrito queda vacío y la hoja se cierra sola.
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Registrar venta de ${uiState.total.comoMoneda()}") }
            Spacer(Modifier.size(16.dp))
        }
    }

    if (dialogoCliente) {
        DialogoNuevoCliente(
            onCerrar = { dialogoCliente = false },
            onCrear = { n, a, t -> viewModel.crearCliente(n, a, t); dialogoCliente = false }
        )
    }
}

@Composable
private fun DialogoNuevoCliente(onCerrar: () -> Unit, onCrear: (String, String, String) -> Unit) {
    var nombres by rememberSaveable { mutableStateOf("") }
    var apellidos by rememberSaveable { mutableStateOf("") }
    var telefono by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Nuevo cliente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(nombres, { nombres = it }, label = { Text("Nombres") }, singleLine = true)
                OutlinedTextField(apellidos, { apellidos = it }, label = { Text("Apellidos (opcional)") }, singleLine = true)
                OutlinedTextField(telefono, { telefono = it }, label = { Text("Teléfono (opcional)") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onCrear(nombres, apellidos, telefono) }, enabled = nombres.isNotBlank()) { Text("Crear") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun VentasSemana(uiState: SalesUiState, onAnular: (Transaccion) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Semana ${uiState.semana?.numero ?: ""}", style = MaterialTheme.typography.labelLarge)
                    Text(
                        uiState.totales.total.comoMoneda(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text("Efectivo: ${uiState.totales.efectivo.comoMoneda()} · Fiado: ${uiState.totales.fiado.comoMoneda()}")
                    Text("${uiState.totales.cantidad} ventas", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (uiState.ventas.isEmpty()) {
            item { Text("Todavía no hay ventas esta semana.", modifier = Modifier.padding(8.dp)) }
        }
        items(uiState.ventas, key = { it.id }) { venta -> FilaVenta(venta, onAnular) }
        item { Spacer(Modifier.size(56.dp)) }
    }
}

@Composable
private fun FilaVenta(venta: Transaccion, onAnular: (Transaccion) -> Unit) {
    val tachado = if (venta.anulada) TextDecoration.LineThrough else null
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    venta.descripcion,
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = tachado,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val detalle = listOfNotNull(
                    venta.fecha?.toDate()?.let { SimpleDateFormat("EEE d, HH:mm", Locale.forLanguageTag("es")).format(it) } ?: "Ahora",
                    when {
                        venta.tipo == TipoTransaccion.ABONO -> "Abono"
                        venta.formaPago == FormaPago.FIADO -> "Fiado"
                        else -> "Efectivo"
                    },
                    venta.clienteNombre?.takeIf { it.isNotBlank() },
                    if (venta.anulada) "Anulada" else null,
                ).joinToString(" · ")
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (venta.anulada) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    venta.valor.comoMoneda(),
                    style = MaterialTheme.typography.titleMedium,
                    textDecoration = tachado
                )
                if (!venta.anulada && venta.tipo != TipoTransaccion.ABONO) {
                    TextButton(onClick = { onAnular(venta) }) { Text("Anular") }
                }
            }
        }
    }
}
