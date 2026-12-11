@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.inventory

import com.josliblue.puestito.ui.common.MarcaSubiendo
import com.josliblue.puestito.ui.common.fotoPendiente
import com.josliblue.puestito.data.fotos.TipoItemFoto
import com.josliblue.puestito.ui.common.expandirDesde
import com.josliblue.puestito.ui.common.OpcionGestion
import com.josliblue.puestito.ui.common.SeccionGestion
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Category
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.foundation.lazy.LazyColumn
import com.josliblue.puestito.ui.common.BarraSecundaria
import com.josliblue.puestito.ui.common.TarjetaAccion
import com.josliblue.puestito.ui.common.BarraPrincipal
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import com.josliblue.puestito.ui.common.expresivo
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import com.josliblue.puestito.ui.common.rememberHapticos
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.util.comoMoneda
import com.josliblue.puestito.util.miniaturaCloudinary
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

/**
 * Inventario:
 * 1. Tarjeta grande "Nueva compra".
 * 2. Historial de gastos (últimas 3 compras o gastos de la sección actual) con "Ver todos".
 * 3. Productos: fila horizontal con los activos en orden alfabético (hasta 10)
 *    y "Ver todos", que abre [ProductosScreen] con todos los productos.
 * 4. Gestión: Categorías, Tiendas y Nuevo producto.
 */
@Composable
fun InventoryScreen(
    contentPadding: PaddingValues,
    onAbrirProducto: (String) -> Unit,
    onPerfil: () -> Unit,
    onNuevaCompra: () -> Unit,
    onVerCompras: () -> Unit,
    onVerProductos: () -> Unit,
    onCategorias: () -> Unit,
    onTiendas: () -> Unit,
    onNuevoProducto: () -> Unit,
    viewModel: InventoryViewModel = viewModel(factory = InventoryViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        modifier = Modifier.padding(contentPadding),
        contentWindowInsets = WindowInsets(0),
        topBar = { BarraPrincipal(titulo = "Inventario", onPerfil = onPerfil) },
    ) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "nueva_compra") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    TarjetaAccion(
                        titulo = "Nueva compra",
                        habilitada = uiState.seccionAbierta,
                        onClick = onNuevaCompra,
                        clave = "nueva-compra",
                    )
                }
            }
            item(key = "historial") {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    HistorialGastos(gastos = uiState.gastosRecientes, seccionAbierta = uiState.seccionAbierta, onVerTodos = onVerCompras)
                }
            }
            item(key = "productos") {
                FilaProductos(
                    productos = uiState.productosFila,
                    nombresCategoria = uiState.nombresCategoria,
                    nombresTienda = uiState.nombresTienda,
                    onAbrirProducto = onAbrirProducto,
                    onVerTodos = onVerProductos,
                )
            }
            item(key = "gestion") {
                SeccionGestion(
                    listOf(
                        OpcionGestion("Categorías", Icons.Filled.Category, onCategorias, clave = "gestion-categorias"),
                        OpcionGestion("Tiendas", Icons.Filled.Storefront, onTiendas, clave = "gestion-tiendas"),
                        OpcionGestion("Nuevo producto", Icons.Filled.AddBox, onNuevoProducto, clave = "producto-nuevo"),
                    )
                )
            }
        }
    }
}

/**
 * "Productos": encabezado con "Ver todos" y fila horizontal con los productos activos
 * en orden alfabético (hasta 10). "Ver todos" del encabezado abre la lista completa.
 */
@Composable
private fun FilaProductos(
    productos: List<Producto>,
    nombresCategoria: Map<String, String>,
    nombresTienda: Map<String, String>,
    onAbrirProducto: (String) -> Unit,
    onVerTodos: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Inventory2,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "PRODUCTOS",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onVerTodos, modifier = Modifier.expresivo()) { Text("Ver todos") }
        }
        if (productos.isEmpty()) {
            OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                Text(
                    "Aún no tienes productos. Créalos en Gestión → Nuevo producto.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(productos, key = { it.id }) { producto ->
                    Box(Modifier.width(168.dp)) {
                        TarjetaProducto(
                            producto = producto,
                            categoria = nombresCategoria[producto.categoriaID],
                            tiendaMejorCosto = nombresTienda[producto.mejorCostoTiendaID],
                            onClick = { onAbrirProducto(producto.id) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Todos los productos (se abre con "Ver todos" de la sección Productos):
 * chips de categoría, total y valor de la mercadería, y cuadrícula de 2 columnas
 * que carga de 10 en 10. La lupa de la barra convierte el título en un buscador.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductosScreen(
    contentPadding: PaddingValues,
    onAbrirProducto: (String) -> Unit,
    onVolver: () -> Unit,
    viewModel: InventoryViewModel = viewModel(factory = InventoryViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filtro = uiState.filtro
    val snackbar = remember { SnackbarHostState() }

    // El botón atrás del teléfono primero cierra el buscador.
    BackHandler(enabled = filtro.buscando) { viewModel.cerrarBuscador() }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (filtro.buscando) {
                BarraBusqueda(
                    texto = filtro.busqueda.orEmpty(),
                    onCambio = viewModel::buscar,
                    onCerrar = viewModel::cerrarBuscador,
                )
            } else {
                BarraSecundaria(titulo = "Productos", onVolver = onVolver) {
                    IconButton(onClick = viewModel::abrirBuscador, modifier = Modifier.expresivo()) {
                        Icon(Icons.Filled.Search, contentDescription = "Buscar producto")
                    }
                }
            }
        }
    ) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }

        // Deslizar hacia abajo desde arriba recarga. La cuadrícula llena toda la pantalla,
        // así que se puede arrastrar aunque esté vacía o con el buscador abierto.
        val estadoRecarga = rememberPullToRefreshState()
        // Vibra una vez cuando el gesto pasa el umbral (al soltar, recarga).
        val hapticos = rememberHapticos()
        LaunchedEffect(estadoRecarga) {
            snapshotFlow { estadoRecarga.distanceFraction >= 1f }
                .distinctUntilChanged()
                .collect { pasado -> if (pasado && !uiState.refrescando) hapticos.umbral() }
        }
        PullToRefreshBox(
            isRefreshing = uiState.refrescando,
            onRefresh = viewModel::recargar,
            state = estadoRecarga,
            modifier = Modifier.fillMaxSize().padding(padding),
            // Indicador Material 3 Expressive (la forma que cambia), en vez de la rueda clásica.
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = estadoRecarga,
                    isRefreshing = uiState.refrescando,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
        ) {
            // Carga por partes: al quedar 6 elementos o menos para el final, pide los siguientes 10.
            val estadoGrid = rememberLazyGridState()
            val hayMas by rememberUpdatedState(uiState.hayMas)
            LaunchedEffect(estadoGrid) {
                snapshotFlow {
                    val info = estadoGrid.layoutInfo
                    val ultimo = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    info.totalItemsCount > 0 && ultimo >= info.totalItemsCount - 1 - 6
                }
                    .distinctUntilChanged()
                    .collect { cerca -> if (cerca && hayMas) viewModel.cargarMas() }
            }
            // Si la nueva parte sigue sin llenar la pantalla, pide otra.
            LaunchedEffect(uiState.productos.size, hayMas) {
                val info = estadoGrid.layoutInfo
                val ultimo = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                if (hayMas && info.totalItemsCount > 0 && ultimo >= info.totalItemsCount - 1 - 6) viewModel.cargarMas()
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                state = estadoGrid,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                filaCompleta("chips") {
                    ChipsCategorias(
                        categorias = uiState.categoriasActivas.map { it.id to it.nombre },
                        seleccionada = filtro.categoriaId,
                        onSeleccionar = viewModel::filtrarCategoria,
                    )
                }

                filaCompleta("inactivos") {
                    // Toda la fila cambia el interruptor (más fácil de tocar).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(
                                value = filtro.mostrarInactivos,
                                role = Role.Switch,
                                onValueChange = viewModel::cambiarMostrarInactivos,
                            )
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Ver productos inactivos",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = filtro.mostrarInactivos,
                            onCheckedChange = null,
                            modifier = Modifier.expresivo(),
                        )
                    }
                }

                filaCompleta("resumen") {
                    Text(
                        text = if (filtro.buscando) {
                            "${uiState.totalFiltrados} resultados"
                        } else {
                            "${uiState.totalFiltrados} productos · Mercadería: ${uiState.valorInventario.comoMoneda()}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (uiState.productos.isEmpty()) {
                    filaCompleta("vacio") {
                        Text(
                            text = when {
                                uiState.totalProductos == 0 -> "Aún no tienes productos. Agrégalos desde Perfil → Gestión."
                                filtro.buscando -> "Ningún producto coincide con \"${filtro.busqueda}\"."
                                else -> "No hay productos en esta categoría."
                            },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                        )
                    }
                }

                items(uiState.productos, key = { it.id }, contentType = { "producto" }) { producto ->
                    TarjetaProducto(
                        producto = producto,
                        categoria = uiState.nombresCategoria[producto.categoriaID],
                        tiendaMejorCosto = uiState.nombresTienda[producto.mejorCostoTiendaID],
                        onClick = { onAbrirProducto(producto.id) },
                    )
                }

                if (uiState.hayMas) {
                    filaCompleta("cargando_mas") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), Alignment.Center) { LoadingIndicator() }
                    }
                }
            }
        }
    }
}

/** Un elemento que ocupa las 2 columnas de la cuadrícula. */
private fun LazyGridScope.filaCompleta(key: String, contenido: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }) { contenido() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraBusqueda(texto: String, onCambio: (String) -> Unit, onCerrar: () -> Unit) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { foco.requestFocus() }

    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onCerrar, modifier = Modifier.expresivo()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cerrar búsqueda")
            }
        },
        title = {
            TextField(
                value = texto,
                onValueChange = onCambio,
                placeholder = { Text("Buscar producto") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(foco)
            )
        },
        actions = {
            if (texto.isNotEmpty()) {
                IconButton(onClick = { onCambio("") }, modifier = Modifier.expresivo()) {
                    Icon(Icons.Filled.Clear, contentDescription = "Borrar búsqueda")
                }
            }
        },
        windowInsets = WindowInsets(0),
    )
}

@Composable
private fun HistorialGastos(gastos: List<Transaccion>, seccionAbierta: Boolean, onVerTodos: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "HISTORIAL DE GASTOS",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onVerTodos, modifier = Modifier.expresivo()) { Text("Ver todos") }
        }
        OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            if (gastos.isEmpty()) {
                Text(
                    if (seccionAbierta) "Todavía no hay compras ni gastos en esta sección."
                    else "Abre una sección en Caja chica para ver sus compras y gastos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            gastos.forEachIndexed { i, gasto ->
                if (i > 0) HorizontalDivider()
                FilaGasto(gasto)
            }
        }
    }
}

@Composable
private fun FilaGasto(gasto: Transaccion) {
    val esCompra = gasto.tipo == TipoTransaccion.COMPRA
    val titulo = gasto.descripcion.ifBlank { if (esCompra) "Compra" else "Gasto" }
    val detalle = listOfNotNull(
        gasto.tiendaNombre?.takeIf { it.isNotBlank() },
        if (gasto.items.isNotEmpty()) "${gasto.items.size} productos" else null,
    ).joinToString(" • ")
    val cuando = gasto.fecha?.toDate()?.time?.let {
        DateUtils.getRelativeTimeSpanString(it, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    }.orEmpty()

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (esCompra) Icons.Filled.ShoppingBag else Icons.AutoMirrored.Filled.ReceiptLong,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detalle.isNotEmpty()) {
                Text(
                    detalle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "-${gasto.valor.comoMoneda()}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )
            Text(cuando, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ChipsCategorias(
    categorias: List<Pair<String, String>>,
    seleccionada: String,
    onSeleccionar: (String) -> Unit,
) {
    val opciones = listOf(TODAS_LAS_CATEGORIAS to "Todos") + categorias
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(opciones, key = { it.first }) { (id, nombre) ->
            val activa = id == seleccionada
            FilterChip(
                selected = activa,
                onClick = { onSeleccionar(id) },
                label = { Text(nombre) },
                leadingIcon = if (activa) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
                modifier = Modifier.expresivo(),
            )
        }
    }
}

@Composable
private fun TarjetaProducto(
    producto: Producto,
    categoria: String?,
    tiendaMejorCosto: String?,
    onClick: () -> Unit,
) {
    OutlinedCard(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        // Los inactivos se ven apagados (además de la etiqueta "Inactivo").
        // Al tocarla, la tarjeta se expande hasta la pantalla del producto.
        modifier = Modifier.expandirDesde("producto-${producto.id}", RoundedCornerShape(20.dp))
            .then(Modifier.expresivo())
            .then(Modifier.alpha(if (producto.activo) 1f else 0.6f))
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Foto del producto (miniatura de Cloudinary) o su inicial si no tiene foto.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Si la foto nueva aún no sube, se ve la copia local con una nubecita.
                val pendiente = fotoPendiente(TipoItemFoto.PRODUCTO, producto.id)
                if (pendiente != null) {
                    AsyncImage(
                        model = pendiente,
                        contentDescription = producto.nombre,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    MarcaSubiendo(Modifier.align(Alignment.BottomEnd).padding(8.dp))
                } else if (producto.fotoUrl.isNotBlank()) {
                    AsyncImage(
                        model = miniaturaCloudinary(producto.fotoUrl),
                        contentDescription = producto.nombre,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        producto.nombre.take(1).uppercase(),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (producto.stockeable) {
                    Etiqueta(
                        texto = if (producto.stock > 0) "${producto.stock} uds" else "Sin stock",
                        error = producto.stock <= 0,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    )
                }
                if (!producto.activo) {
                    Etiqueta(
                        texto = "Inactivo",
                        error = false,
                        modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                    )
                }
                if (categoria != null) {
                    Etiqueta(
                        texto = categoria,
                        error = false,
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    )
                }
            }

            Text(
                producto.nombre,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                // Una sola línea: si no cabe, termina en "…".
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (producto.activo) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Mejor precio de compra: la tienda a la izquierda y el costo por unidad a la derecha.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (producto.mejorCostoUnitario > 0) {
                    Text(
                        tiendaMejorCosto ?: "Otra tienda",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        producto.mejorCostoUnitario.comoMoneda(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                } else {
                    Text(
                        "Sin precio de compra",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Etiqueta(texto: String, error: Boolean, modifier: Modifier = Modifier) {
    Surface(
        color = if (error) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (error) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Text(
            texto,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
