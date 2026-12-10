@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.josliblue.puestito.ui.sales

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.repository.nombreCompleto
import com.josliblue.puestito.ui.common.rememberHapticos
import com.josliblue.puestito.util.comoMoneda
import com.josliblue.puestito.util.miniaturaCloudinary

private val Redondeo = RoundedCornerShape(24.dp)
private val RedondeoPresionado = RoundedCornerShape(12.dp)

/**
 * Nueva venta, versión rápida: pantalla completa, sin buscador ni flecha (se sale con "atrás" del sistema).
 * Cuadrícula de 2 columnas × 3 filas (2/5, 2/5, 1/5): 4 productos arriba y abajo Vender y Fiar.
 * Si hay más de 4 productos, se desliza de lado para ver los siguientes 4.
 * Tocar un producto suma 1; mantenerlo presionado lo quita del carrito.
 */
@Composable
fun NuevaVentaScreen(
    viewModel: SalesViewModel = viewModel(factory = SalesViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var hojaFiar by rememberSaveable { mutableStateOf(false) }
    val hapticos = rememberHapticos()

    LaunchedEffect(mensaje) {
        mensaje?.let {
            hapticos.segunMensaje(it)
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .safeDrawingPadding()
            .padding(8.dp)
    ) {
        when {
            uiState.cargando -> LoadingIndicator(Modifier.align(Alignment.Center))
            uiState.semana == null -> Text(
                "Para vender, primero abre una semana en Caja chica.",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(32.dp)
            )
            else -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Chips de categorías (solo las que tienen productos vendibles); scroll horizontal si son muchas.
                if (uiState.categorias.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = uiState.categoriaId.isEmpty(),
                                onClick = { hapticos.seleccionar(); viewModel.elegirCategoria("") },
                                label = { Text("Todas") }
                            )
                        }
                        items(uiState.categorias, key = { it.id }) { c ->
                            FilterChip(
                                selected = uiState.categoriaId == c.id,
                                onClick = { hapticos.seleccionar(); viewModel.elegirCategoria(c.id) },
                                label = { Text(c.nombre) }
                            )
                        }
                    }
                }
                // Filas 1 y 2 (2/5 + 2/5): los productos, de 4 en 4. Al cambiar de categoría vuelve a la página 1.
                key(uiState.categoriaId) {
                    Productos(
                        productos = uiState.productos,
                        cantidades = uiState.carrito.cantidades,
                        onMas = { id -> hapticos.sumar(); viewModel.agregar(id) },
                        onMenos = { id -> hapticos.toque(); viewModel.quitar(id) },
                        onQuitarTodo = { id ->
                            if ((uiState.carrito.cantidades[id] ?: 0) > 0) hapticos.largo()
                            viewModel.cambiarCantidad(id, -(uiState.carrito.cantidades[id] ?: 0))
                        },
                        modifier = Modifier.weight(4f)
                    )
                }
                // Fila 3 (1/5): Vender y Fiar.
                val hayAlgo = uiState.lineas.isNotEmpty()
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        // La vibración de "listo" llega con el aviso "Venta registrada" (o la de error si falla).
                        onClick = { viewModel.cobrarCon(FormaPago.EFECTIVO) },
                        enabled = hayAlgo,
                        shapes = ButtonDefaults.shapes(shape = Redondeo, pressedShape = RedondeoPresionado),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Vender", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (hayAlgo) Text(uiState.total.comoMoneda(), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    FilledTonalButton(
                        onClick = { hapticos.toque(); hojaFiar = true },
                        enabled = hayAlgo,
                        shapes = ButtonDefaults.shapes(shape = Redondeo, pressedShape = RedondeoPresionado),
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Fiar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (hayAlgo) Text("${uiState.unidadesEnCarrito} u.", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter))
    }

    if (hojaFiar && uiState.lineas.isNotEmpty()) {
        HojaFiar(
            uiState = uiState,
            onElegir = { id -> viewModel.cobrarCon(FormaPago.FIADO, id); hojaFiar = false },
            onNuevo = { n, a, t ->
                viewModel.crearCliente(n, a, t)?.let { id -> viewModel.cobrarCon(FormaPago.FIADO, id) }
                hojaFiar = false
            },
            onCerrar = { hojaFiar = false },
        )
    }

    val faltaStock = uiState.carrito.confirmarSinStock.isNotEmpty()
    LaunchedEffect(faltaStock) { if (faltaStock) hapticos.rechazar() }
    if (faltaStock) {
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
                }, shapes = ButtonDefaults.shapes()) { Text("Vender igual") }
            },
            dismissButton = { TextButton(onClick = viewModel::cancelarConfirmacion) { Text("Revisar") } },
        )
    }
}

@Composable
private fun Productos(
    productos: List<Producto>,
    cantidades: Map<String, Int>,
    onMas: (String) -> Unit,
    onMenos: (String) -> Unit,
    onQuitarTodo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (productos.isEmpty()) {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("No hay productos para vender. Agrégalos en Inventario.", style = MaterialTheme.typography.bodyLarge)
        }
        return
    }
    val paginas = productos.chunked(4)
    val pager = rememberPagerState { paginas.size }
    Box(modifier.fillMaxWidth()) {
        HorizontalPager(state = pager, pageSpacing = 8.dp, modifier = Modifier.fillMaxSize()) { i ->
            val pagina = paginas[i]
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (fila in 0..1) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (col in 0..1) {
                            val p = pagina.getOrNull(fila * 2 + col)
                            val celda = Modifier.weight(1f).fillMaxHeight()
                            if (p == null) Spacer(celda)
                            else CeldaProducto(
                                producto = p,
                                cantidad = cantidades[p.id] ?: 0,
                                onMas = { onMas(p.id) },
                                onMenos = { onMenos(p.id) },
                                onQuitarTodo = { onQuitarTodo(p.id) },
                                modifier = celda,
                            )
                        }
                    }
                }
            }
        }
        if (paginas.size > 1) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(paginas.size) { i ->
                    Box(
                        Modifier.size(8.dp).background(
                            if (i == pager.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun CeldaProducto(
    producto: Producto,
    cantidad: Int,
    onMas: () -> Unit,
    onMenos: () -> Unit,
    onQuitarTodo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enCarrito = cantidad > 0
    // Al presionar, el cuadro se encoge un poco con el resorte del tema (Material 3 Expressive).
    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado) 0.95f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "escalaCelda"
    )
    Surface(
        shape = Redondeo,
        color = if (enCarrito) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .graphicsLayer { scaleX = escala; scaleY = escala }
            .clip(Redondeo)
            .combinedClickable(interactionSource = interaccion, indication = androidx.compose.foundation.LocalIndication.current, onClick = onMas, onLongClick = onQuitarTodo)
    ) {
        Box(Modifier.fillMaxSize()) {
            val conFoto = producto.fotoUrl.isNotEmpty()
            if (conFoto) {
                AsyncImage(
                    model = miniaturaCloudinary(producto.fotoUrl, 600),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Oscurece la parte de abajo para que el nombre se lea sobre la foto.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))
                    )
                )
            } else {
                Text(
                    producto.nombre.take(1).uppercase(),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                val colorTexto = if (conFoto) Color.White else MaterialTheme.colorScheme.onSurface
                Text(
                    producto.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorTexto,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(producto.precioVentaUnitario.comoMoneda(), style = MaterialTheme.typography.bodyMedium, color = colorTexto)
                if (producto.stockeable && producto.stock - cantidad < 0) {
                    Text(
                        "Sin stock suficiente",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (conFoto) Color.White else MaterialTheme.colorScheme.error
                    )
                }
            }
            if (enCarrito) {
                FilledTonalIconButton(onClick = onMenos, shapes = IconButtonDefaults.shapes(), modifier = Modifier.align(Alignment.TopStart).padding(6.dp)) {
                    Icon(Icons.Filled.Remove, contentDescription = "Quitar uno")
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        // El número sube al sumar y baja al restar.
                        AnimatedContent(
                            targetState = cantidad,
                            transitionSpec = {
                                val dir = if (targetState > initialState) 1 else -1
                                (slideInVertically { h -> dir * h / 2 } + fadeIn()) togetherWith
                                    (slideOutVertically { h -> -dir * h / 2 } + fadeOut())
                            },
                            label = "contador"
                        ) { n ->
                            Text(
                                "$n",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Elegir a quién se le fía: un cliente de la lista o uno nuevo. Al elegirlo, la venta se registra. */
@Composable
private fun HojaFiar(
    uiState: SalesUiState,
    onElegir: (String) -> Unit,
    onNuevo: (String, String, String) -> Unit,
    onCerrar: () -> Unit,
) {
    var dialogoNuevo by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onCerrar) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text("¿A quién le fías?", style = MaterialTheme.typography.headlineSmall)
            Text(
                "${uiState.unidadesEnCarrito} unidades · ${uiState.total.comoMoneda()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(onClick = { dialogoNuevo = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Nuevo cliente")
            }
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(uiState.clientes.sortedBy { it.nombreCompleto().lowercase() }, key = { it.id }) { c ->
                ListItem(
                    headlineContent = { Text(c.nombreCompleto()) },
                    supportingContent = if (c.saldoFiado > 0) {
                        { Text("Debe ${c.saldoFiado.comoMoneda()}") }
                    } else null,
                    modifier = Modifier.clickable { onElegir(c.id) }
                )
            }
        }
        Spacer(Modifier.size(24.dp))
    }
    if (dialogoNuevo) {
        DialogoNuevoCliente(
            onCerrar = { dialogoNuevo = false },
            onCrear = { n, a, t -> dialogoNuevo = false; onNuevo(n, a, t) }
        )
    }
}
