@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.perfil

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.Timestamp
import com.josliblue.puestito.data.TipoHistorial
import com.josliblue.puestito.data.model.Estado
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.ui.common.BarraSecundaria
import com.josliblue.puestito.util.comoMoneda
import kotlinx.coroutines.flow.distinctUntilChanged
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Historial completo (Perfil > Historial): ventas, gastos y abonos de cualquier temporada,
 * de todas sus secciones o de una sola. Fuera de aquí la app muestra solo la sección o temporada actual.
 */
@Composable
fun HistorialScreen(
    onVolver: () -> Unit,
    viewModel: HistorialViewModel = viewModel(factory = HistorialViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(topBar = { BarraSecundaria(titulo = "Historial", onVolver = onVolver) }) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        if (uiState.temporadas.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(24.dp), Alignment.Center) {
                Text(
                    "Todavía no hay temporadas. Inicia una en Caja chica.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            return@Scaffold
        }

        val estadoLista = rememberLazyListState()
        val hayMas by rememberUpdatedState(uiState.hayMas)
        LaunchedEffect(estadoLista) {
            snapshotFlow {
                val info = estadoLista.layoutInfo
                val ultimo = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                info.totalItemsCount > 0 && ultimo >= info.totalItemsCount - 1 - 3
            }
                .distinctUntilChanged()
                .collect { cerca -> if (cerca && hayMas) viewModel.cargarMas() }
        }
        // Si la nueva parte sigue sin llenar la pantalla, pide otra.
        LaunchedEffect(uiState.movimientos.size, hayMas) {
            val info = estadoLista.layoutInfo
            val ultimo = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            if (hayMas && info.totalItemsCount > 0 && ultimo >= info.totalItemsCount - 1 - 3) viewModel.cargarMas()
        }

        LazyColumn(
            state = estadoLista,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item(key = "temporadas") {
                Filtro("Temporada") {
                    items(uiState.temporadas, key = { it.id }) { t ->
                        val actual = t.estado == Estado.ABIERTA
                        FilterChip(
                            selected = t.id == uiState.temporada?.id,
                            onClick = { viewModel.elegirTemporada(t.id) },
                            label = { Text(if (actual) "Actual · desde el ${t.fechaInicio.dia()}" else "${t.fechaInicio.dia()} – ${t.fechaFin.dia()}") }
                        )
                    }
                }
            }
            item(key = "secciones") {
                Filtro("Sección") {
                    item(key = "todas") {
                        FilterChip(
                            selected = uiState.seccionId == null,
                            onClick = { viewModel.elegirSeccion(null) },
                            label = { Text("Todas") }
                        )
                    }
                    items(uiState.secciones, key = { it.id }) { s ->
                        FilterChip(
                            selected = s.id == uiState.seccionId,
                            onClick = { viewModel.elegirSeccion(s.id) },
                            label = { Text("S${s.numero}") }
                        )
                    }
                }
            }
            item(key = "tipo") {
                val tipos = TipoHistorial.entries
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    tipos.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = uiState.tipo == t,
                            onClick = { viewModel.elegirTipo(t) },
                            shape = SegmentedButtonDefaults.itemShape(i, tipos.size),
                            label = { Text(t.titulo) }
                        )
                    }
                }
            }
            item(key = "total") {
                Card(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Total de ${uiState.tipo.titulo.lowercase()}" +
                                (uiState.secciones.firstOrNull { it.id == uiState.seccionId }?.let { " · sección ${it.numero}" } ?: " · toda la temporada"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(uiState.total.comoMoneda(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${uiState.cantidad} movimiento${if (uiState.cantidad == 1) "" else "s"} (las anuladas no suman)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            when {
                uiState.cargandoMovimientos -> item(key = "cargando") {
                    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { LoadingIndicator() }
                }
                uiState.movimientos.isEmpty() -> item(key = "vacio") {
                    Text(
                        "No hay ${uiState.tipo.titulo.lowercase()} con estos filtros.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                else -> {
                    items(uiState.movimientos, key = { it.id }) { t ->
                        FilaMovimiento(t, numeroSeccion = uiState.secciones.firstOrNull { it.id == t.seccionID }?.numero)
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                    if (uiState.hayMas) item(key = "cargando_mas") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), Alignment.Center) { LoadingIndicator() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Filtro(titulo: String, chips: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            titulo,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = chips
        )
    }
}

@Composable
private fun FilaMovimiento(t: Transaccion, numeroSeccion: Int?) {
    val titulo = when (t.tipo) {
        TipoTransaccion.VENTA -> t.items.joinToString { "${it.cantidad} ${it.nombre}" }.ifBlank { t.descripcion.ifBlank { "Venta" } }
        TipoTransaccion.ABONO -> "Abono de ${t.clienteNombre?.takeIf { it.isNotBlank() } ?: "cliente"}"
        TipoTransaccion.COMPRA -> t.descripcion.ifBlank { t.items.joinToString { it.nombre }.ifBlank { "Compra" } }
        TipoTransaccion.GASTO -> t.descripcion.ifBlank { "Gasto" }
    }
    val detalle = listOfNotNull(
        t.fecha.diaYHora(),
        numeroSeccion?.let { "S$it" },
        when (t.tipo) {
            TipoTransaccion.VENTA -> listOfNotNull(
                if (t.formaPago == FormaPago.FIADO) "Fiado" else "Efectivo",
                t.clienteNombre?.takeIf { it.isNotBlank() } ?: "Consumidor final".takeIf { t.formaPago != FormaPago.FIADO },
            ).joinToString(" · ")
            TipoTransaccion.COMPRA, TipoTransaccion.GASTO ->
                listOfNotNull(if (t.tipo == TipoTransaccion.COMPRA) "Compra" else "Gasto", t.tiendaNombre?.takeIf { it.isNotBlank() }).joinToString(" · ")
            TipoTransaccion.ABONO -> null
        },
        "Anulada".takeIf { t.anulada },
    ).joinToString(" · ")
    ListItem(
        headlineContent = { Text(titulo, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(detalle) },
        trailingContent = {
            Text(
                t.valor.comoMoneda(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                textDecoration = if (t.anulada) TextDecoration.LineThrough else null,
                color = if (t.anulada) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
        }
    )
}

private fun Timestamp?.dia(): String =
    this?.let { SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es")).format(it.toDate()) } ?: "…"

private fun Timestamp?.diaYHora(): String =
    this?.let { SimpleDateFormat("d MMM, HH:mm", Locale.forLanguageTag("es")).format(it.toDate()) } ?: "Ahora"
