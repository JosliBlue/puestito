@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.compras

import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.material3.ButtonDefaults
import com.josliblue.puestito.ui.common.rememberHapticos
import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.data.LineaCompra
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.ui.common.Opcion
import com.josliblue.puestito.ui.common.Selector
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda
import java.util.Locale

/** Registrar una compra de productos o un gasto suelto. Se abre desde "Nueva compra" en Inventario. */
@Composable
fun NuevaCompraScreen(
    onVolver: () -> Unit,
    viewModel: NuevaCompraViewModel = viewModel(factory = NuevaCompraViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val hapticos = rememberHapticos()

    LaunchedEffect(mensaje) {
        mensaje?.let {
            hapticos.segunMensaje(it)
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Nueva compra") },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.cargando -> LoadingIndicator(Modifier.align(Alignment.Center))
                uiState.semana == null -> Text(
                    "Para registrar compras o gastos, primero abre una semana en Caja chica.",
                    modifier = Modifier.align(Alignment.Center).padding(32.dp)
                )
                else -> Column(Modifier.fillMaxSize()) {
                    val modos = listOf(ModoCompra.COMPRA to "Compra de productos", ModoCompra.GASTO to "Gasto")
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        modos.forEachIndexed { i, (modo, texto) ->
                            SegmentedButton(
                                selected = uiState.borrador.modo == modo,
                                onClick = { viewModel.elegirModo(modo) },
                                shape = SegmentedButtonDefaults.itemShape(i, modos.size),
                                modifier = Modifier.expresivo(),
                            ) { Text(texto) }
                        }
                    }
                    if (uiState.borrador.modo == ModoCompra.COMPRA) {
                        FormularioCompra(uiState, viewModel)
                    } else {
                        FormularioGasto(uiState, viewModel)
                    }
                }
            }
        }
    }

    uiState.borrador.editando?.let { edicion ->
        DialogoLineaCompra(
            edicion = edicion,
            tiendaId = uiState.borrador.tiendaId,
            onCerrar = viewModel::cerrarEdicion,
            onAgregar = viewModel::agregarLinea,
        )
    }
}

@Composable
private fun SelectorTienda(uiState: NuevaCompraUiState, viewModel: NuevaCompraViewModel, opcional: Boolean) {
    if (uiState.tiendas.isEmpty()) {
        Text(
            "No tienes tiendas. Créalas en Inventario → ⋮ → Tiendas.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }
    val opciones = (if (opcional) listOf(Opcion("", "Sin tienda")) else emptyList()) +
        uiState.tiendas.map { Opcion(it.id, it.nombre) }
    Selector(
        etiqueta = if (opcional) "Tienda (opcional)" else "Tienda",
        opciones = opciones,
        seleccionado = uiState.borrador.tiendaId,
        onSeleccionar = viewModel::elegirTienda,
    )
}

@Composable
private fun ColumnScope.FormularioCompra(
    uiState: NuevaCompraUiState,
    viewModel: NuevaCompraViewModel,
) {
    val b = uiState.borrador
    LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { SelectorTienda(uiState, viewModel, opcional = false) }
        if (b.lineas.isNotEmpty()) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "EN ESTA COMPRA",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 12.dp)
                    )
                    b.lineas.forEachIndexed { i, linea ->
                        if (i > 0) HorizontalDivider()
                        FilaLinea(linea, onQuitar = { viewModel.quitarLinea(i) })
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = b.busqueda,
                onValueChange = viewModel::buscar,
                placeholder = { Text("Buscar producto para agregar") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (uiState.productos.isEmpty()) {
            item { Text("No hay productos comprables" + if (b.busqueda.isNotEmpty()) " con ese nombre." else ".") }
        }
        items(uiState.productos, key = { it.id }) { p ->
            Card(onClick = { viewModel.abrirProducto(p) }, modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(p.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val detalle = listOfNotNull(
                            if (p.stockeable) "Stock: ${p.stock}" else null,
                            if (p.costoUnitario > 0) "Último costo: ${p.costoUnitario.comoMoneda()} c/u" else null,
                        ).joinToString(" · ")
                        if (detalle.isNotEmpty()) {
                            Text(detalle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text("Agregar", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
    if (b.lineas.isNotEmpty()) {
        Surface(tonalElevation = 3.dp, shadowElevation = 6.dp) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${b.lineas.size} productos", style = MaterialTheme.typography.bodyMedium)
                    Text(uiState.total.comoMoneda(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                Button(onClick = viewModel::registrarCompra, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(escalar = false)) { Text("Registrar compra") }
            }
        }
    }
}

@Composable
private fun FilaLinea(linea: LineaCompra, onQuitar: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(linea.producto.nombre, style = MaterialTheme.typography.bodyLarge)
            val como = if (linea.presentacion == Presentacion.PACK) {
                "${linea.cantidad} pack ×${linea.packReal} a ${linea.valorCompra.comoMoneda()} · +${linea.unidades} u."
            } else {
                "${linea.cantidad} u. a ${linea.valorCompra.comoMoneda()}"
            }
            Text(como, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(linea.subtotal.comoMoneda(), style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = onQuitar, modifier = Modifier.expresivo()) { Icon(Icons.Filled.Close, contentDescription = "Quitar") }
    }
}

@Composable
private fun DialogoLineaCompra(
    edicion: ProductoEnEdicion,
    tiendaId: String,
    onCerrar: () -> Unit,
    onAgregar: (Presentacion, String, String, String) -> Boolean,
) {
    val producto = edicion.producto
    var presentacion by rememberSaveable(producto.id) { mutableStateOf(Presentacion.UNIDAD) }
    var pack by rememberSaveable(producto.id) { mutableStateOf("12") }
    var cantidad by rememberSaveable(producto.id) { mutableStateOf("1") }
    var valor by rememberSaveable(producto.id) { mutableStateOf("") }
    val deLaTienda = edicion.precios.orEmpty().filter { it.tiendaID == tiendaId }

    // Cuando llegan los precios, sugiere el que ya tenías en esta tienda.
    LaunchedEffect(edicion.precios) {
        val sugerido = deLaTienda.firstOrNull()
        if (sugerido != null && valor.isEmpty()) {
            presentacion = sugerido.presentacion
            pack = sugerido.cantidadEnPack.toString()
            valor = String.format(Locale.US, "%.2f", sugerido.valorCompra)
        }
    }

    val packN = if (presentacion == Presentacion.UNIDAD) 1 else pack.toIntOrNull()
    val cantidadN = cantidad.toIntOrNull()
    val valorN = Dinero.parsear(valor)

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(producto.nombre) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (edicion.precios == null) {
                    LoadingIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else if (deLaTienda.isNotEmpty()) {
                    Text("Precios guardados en esta tienda", style = MaterialTheme.typography.labelMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(deLaTienda, key = { it.id }) { p ->
                            AssistChip(
                                onClick = {
                                    presentacion = p.presentacion
                                    pack = p.cantidadEnPack.toString()
                                    valor = String.format(Locale.US, "%.2f", p.valorCompra)
                                },
                                label = {
                                    Text(
                                        (if (p.presentacion == Presentacion.PACK) "Pack ×${p.cantidadEnPack}" else "Unidad") +
                                            " · " + p.valorCompra.comoMoneda()
                                    )
                                }, modifier = Modifier.expresivo()
                            )
                        }
                    }
                }
                val opciones = listOf(Presentacion.UNIDAD to "Unidad", Presentacion.PACK to "Pack")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    opciones.forEachIndexed { i, (pres, texto) ->
                        SegmentedButton(
                            selected = presentacion == pres,
                            onClick = { presentacion = pres },
                            shape = SegmentedButtonDefaults.itemShape(i, opciones.size),
                            modifier = Modifier.expresivo(),
                        ) { Text(texto) }
                    }
                }
                if (presentacion == Presentacion.PACK) {
                    CampoNumero("Unidades por pack", pack, decimal = false) { pack = it }
                }
                CampoNumero(if (presentacion == Presentacion.PACK) "Cuántos packs" else "Cuántas unidades", cantidad, decimal = false) { cantidad = it }
                CampoNumero(if (presentacion == Presentacion.PACK) "Precio por pack" else "Precio por unidad", valor, decimal = true) { valor = it }
                if (packN != null && cantidadN != null && valorN != null && cantidadN > 0) {
                    Text(
                        "Total ${Dinero.multiplicar(valorN, cantidadN).comoMoneda()}" +
                            if (producto.stockeable) " · el stock sube ${packN * cantidadN} unidades" else "",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onAgregar(presentacion, pack, cantidad, valor) }, modifier = Modifier.expresivo()) { Text("Agregar") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
}

@Composable
private fun CampoNumero(etiqueta: String, valor: String, decimal: Boolean, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun FormularioGasto(uiState: NuevaCompraUiState, viewModel: NuevaCompraViewModel) {
    var descripcion by rememberSaveable { mutableStateOf("") }
    var monto by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Un gasto es dinero que sale de la caja sin comprar productos: pasajes, bolsas, hielo…",
            style = MaterialTheme.typography.bodyMedium
        )
        OutlinedTextField(
            value = descripcion,
            onValueChange = { descripcion = it },
            label = { Text("¿En qué fue?") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        CampoNumero("Monto", monto, decimal = true) { monto = it }
        SelectorTienda(uiState, viewModel, opcional = true)
        Button(
            onClick = {
                if (viewModel.registrarGasto(descripcion, monto)) {
                    descripcion = ""
                    monto = ""
                }
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.expresivo(escalar = false).then(Modifier.fillMaxWidth())
        ) { Text("Registrar gasto") }
    }
}

/** Compras y gastos de la semana, con totales y anular. Se abre desde "Ver todos" en Inventario. */
@Composable
fun HistorialComprasScreen(
    onVolver: () -> Unit,
    viewModel: HistorialComprasViewModel = viewModel(factory = HistorialComprasViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var porAnular by remember { mutableStateOf<Transaccion?>(null) }
    val hapticos = rememberHapticos()

    LaunchedEffect(mensaje) {
        mensaje?.let {
            hapticos.segunMensaje(it)
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Compras y gastos") },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            uiState.semana?.let { "Semana ${it.numero}" } ?: "Sin semana abierta",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            Dinero.sumar(uiState.totalCompras, uiState.totalGastos).comoMoneda(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text("Compras: ${uiState.totalCompras.comoMoneda()} · Gastos: ${uiState.totalGastos.comoMoneda()}")
                    }
                }
            }
            if (uiState.movimientos.isEmpty()) {
                item { Text("Todavía no hay compras ni gastos esta semana.", modifier = Modifier.padding(8.dp)) }
            }
            items(uiState.movimientos, key = { it.id }) { t -> FilaMovimiento(t, onAnular = { porAnular = t }) }
        }
    }

    porAnular?.let { t ->
        val esCompra = t.tipo == TipoTransaccion.COMPRA
        AlertDialog(
            onDismissRequest = { porAnular = null },
            title = { Text(if (esCompra) "¿Anular esta compra?" else "¿Anular este gasto?") },
            text = {
                Text(
                    "${t.descripcion}\n${t.valor.comoMoneda()}\n\n" +
                        (if (esCompra) "El stock bajará otra vez. Los precios de compra guardados no cambian. " else "") +
                        "Queda en la lista marcado como anulado."
                )
            },
            confirmButton = {
                // La vibración de "listo" llega con el aviso "… anulada".
                TextButton(onClick = { viewModel.anular(t); porAnular = null }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(escalar = false)) {
                    Text("Anular", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { porAnular = null }, modifier = Modifier.expresivo()) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun FilaMovimiento(t: Transaccion, onAnular: () -> Unit) {
    val tachado = if (t.anulada) TextDecoration.LineThrough else null
    val cuando = t.fecha?.toDate()?.time?.let {
        DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    } ?: "Ahora"
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    t.descripcion.ifBlank { if (t.tipo == TipoTransaccion.COMPRA) "Compra" else "Gasto" },
                    style = MaterialTheme.typography.bodyLarge,
                    textDecoration = tachado,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    listOfNotNull(
                        if (t.tipo == TipoTransaccion.COMPRA) "Compra" else "Gasto",
                        t.tiendaNombre?.takeIf { it.isNotBlank() },
                        cuando,
                        if (t.anulada) "Anulado" else null,
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (t.anulada) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "-${t.valor.comoMoneda()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = if (t.anulada) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    textDecoration = tachado
                )
                if (!t.anulada) TextButton(onClick = onAnular, modifier = Modifier.expresivo()) { Text("Anular") }
            }
        }
    }
}
