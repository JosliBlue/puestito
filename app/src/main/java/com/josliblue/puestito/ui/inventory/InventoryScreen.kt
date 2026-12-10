@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.inventory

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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
 * 2. Historial de gastos (últimas 3 compras o gastos) con "Ver todos".
 * 3. Chips de categoría.
 * 4. Cuadrícula de 2 columnas con los productos.
 *
 * Buscador: la lupa de la barra de arriba convierte el título en un campo de texto.
 * Mientras buscas se ocultan la tarjeta y el historial, y solo quedan los chips y los resultados.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(
    contentPadding: PaddingValues,
    onAbrirProducto: (String) -> Unit,
    onNuevoProducto: () -> Unit,
    onAbrirCategorias: () -> Unit,
    onAbrirTiendas: () -> Unit,
    onNuevaCompra: () -> Unit,
    onVerCompras: () -> Unit,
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
                BarraNormal(
                    mostrarInactivos = filtro.mostrarInactivos,
                    onBuscar = viewModel::abrirBuscador,
                    onNuevoProducto = onNuevoProducto,
                    onAbrirCategorias = onAbrirCategorias,
                    onAbrirTiendas = onAbrirTiendas,
                    onMostrarInactivos = { viewModel.mostrarInactivos(!filtro.mostrarInactivos) },
                )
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
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!filtro.buscando) {
                    filaCompleta("nueva_compra") { TarjetaNuevaCompra(onClick = onNuevaCompra) }
                    filaCompleta("historial") {
                        HistorialGastos(
                            gastos = uiState.gastosRecientes,
                            onVerTodos = onVerCompras,
                        )
                    }
                }

                filaCompleta("chips") {
                    ChipsCategorias(
                        categorias = uiState.categoriasActivas.map { it.id to it.nombre },
                        seleccionada = filtro.categoriaId,
                        onSeleccionar = viewModel::filtrarCategoria,
                    )
                }

                filaCompleta("resumen") {
                    Text(
                        text = if (filtro.buscando) {
                            "${uiState.productos.size} resultados"
                        } else {
                            "${uiState.productos.size} productos · Mercadería: ${uiState.valorInventario.comoMoneda()}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (uiState.productos.isEmpty()) {
                    filaCompleta("vacio") {
                        Text(
                            text = when {
                                uiState.totalProductos == 0 -> "Todavía no tienes productos."
                                filtro.buscando -> "Ningún producto coincide con \"${filtro.busqueda}\"."
                                else -> "No hay productos en esta categoría."
                            },
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)
                        )
                    }
                }

                items(uiState.productos, key = { it.id }) { producto ->
                    TarjetaProducto(
                        producto = producto,
                        categoria = uiState.nombresCategoria[producto.categoriaID],
                        tiendaMejorCosto = uiState.nombresTienda[producto.mejorCostoTiendaID],
                        onClick = { onAbrirProducto(producto.id) },
                    )
                }

                if (!filtro.buscando) {
                    item(key = "agregar") { TarjetaAgregarProducto(onClick = onNuevoProducto) }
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
private fun BarraNormal(
    mostrarInactivos: Boolean,
    onBuscar: () -> Unit,
    onNuevoProducto: () -> Unit,
    onAbrirCategorias: () -> Unit,
    onAbrirTiendas: () -> Unit,
    onMostrarInactivos: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    TopAppBar(
        title = { Text("Inventario", fontWeight = FontWeight.Bold) },
        actions = {
            IconButton(onClick = onBuscar, modifier = Modifier.expresivo()) {
                Icon(Icons.Filled.Search, contentDescription = "Buscar producto")
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.expresivo()) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("Nuevo producto") },
                        onClick = { menu = false; onNuevoProducto() }, modifier = Modifier.expresivo()
                    )
                    DropdownMenuItem(
                        text = { Text("Categorías") },
                        onClick = { menu = false; onAbrirCategorias() }, modifier = Modifier.expresivo()
                    )
                    DropdownMenuItem(
                        text = { Text("Tiendas") },
                        onClick = { menu = false; onAbrirTiendas() }, modifier = Modifier.expresivo()
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Ver inactivos") },
                        trailingIcon = { Checkbox(checked = mostrarInactivos, onCheckedChange = null) },
                        onClick = { menu = false; onMostrarInactivos() }, modifier = Modifier.expresivo()
                    )
                }
            }
        },
        windowInsets = WindowInsets(0),
    )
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
private fun TarjetaNuevaCompra(onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.expresivo().then(Modifier.fillMaxWidth().height(160.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text("Nueva compra", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HistorialGastos(gastos: List<Transaccion>, onVerTodos: () -> Unit) {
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
                    "Todavía no registras compras ni gastos.",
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
    OutlinedCard(onClick = onClick, shape = RoundedCornerShape(20.dp), modifier = Modifier.expresivo()) {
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
                if (producto.fotoUrl.isNotBlank()) {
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
                if (categoria != null) {
                    Etiqueta(
                        texto = categoria,
                        error = false,
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                    )
                }
            }

            Text(
                producto.nombre + if (!producto.activo) " (inactivo)" else "",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (producto.activo) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    if (producto.mejorCostoUnitario > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Mejor costo:",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "${producto.mejorCostoUnitario.comoMoneda()}/u",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            "En ${tiendaMejorCosto ?: "otra tienda"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            "Sin precios de compra",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

@Composable
private fun TarjetaAgregarProducto(onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, shape = RoundedCornerShape(20.dp), modifier = Modifier.expresivo()) {
        Column(
            modifier = Modifier.fillMaxWidth().aspectRatio(0.75f).padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(4.dp))
            Text("Agregar producto", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}
