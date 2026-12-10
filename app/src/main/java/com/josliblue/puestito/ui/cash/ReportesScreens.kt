@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.cash

import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.data.VentaProducto
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.util.comoMoneda
import java.util.Locale

/** Reporte de una temporada. [temporadaId] null = la temporada abierta. */
@Composable
fun ReporteTemporadaScreen(
    temporadaId: String?,
    onVolver: () -> Unit,
    viewModel: ReporteViewModel = viewModel(key = "reporte-${temporadaId ?: "abierta"}", factory = ReporteViewModel.factory(temporadaId))
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (temporadaId == null) "Reporte de la temporada" else "Temporada cerrada") },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val temporada = uiState.temporada
            when {
                uiState.cargando -> LoadingIndicator(Modifier.align(Alignment.Center))
                temporada == null -> Vacio("No hay una temporada abierta.", Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item { TarjetaResumen(temporada, uiState) }
                    if (uiState.puntos.isNotEmpty()) {
                        item {
                            TarjetaGrafico("Ventas por semana", "Ventas en efectivo y abonos vs. compras y gastos.") {
                                BarrasSemanas(uiState.puntos)
                            }
                        }
                    }
                    item {
                        Column {
                            Text("Productos más vendidos", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "El margen usa el costo por unidad actual de cada producto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (uiState.productos.isEmpty()) {
                        item { Vacio("Todavía no hay ventas en esta temporada.") }
                    } else {
                        items(uiState.productos, key = { it.productoId }) { FilaProducto(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaResumen(temporada: Temporada, uiState: ReporteUiState) {
    val cerrada = temporada.fondoFinal != null
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "${temporada.fechaInicio.corta()} – ${if (cerrada) temporada.fechaFin.corta() else "en curso"}",
                style = MaterialTheme.typography.titleMedium
            )
            Fila("Fondo inicial", temporada.fondoInicial)
            Fila("Inventario inicial", temporada.inventarioInicial)
            val cierre = uiState.cierre
            if (cierre != null) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                if (!cerrada) {
                    Text(
                        "Hasta la última semana cerrada",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Fila("Fondo final", cierre.fondoFinal)
                Fila("Ahorros", cierre.ahorros)
                Fila("Inventario final", cierre.inventarioFinal)
                Fila("Ganancia", cierre.ganancia, if (cierre.ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified, negrita = true)
            }
            uiState.puntos.lastOrNull()?.let {
                Fila("Flujo de caja neto", it.flujo)
            }
        }
    }
}

@Composable
private fun FilaProducto(p: VentaProducto) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    p.nombre,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text("${p.unidades} u.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Fila("Ingresos", p.ingresos)
            Fila(
                "Margen" + (p.margenPorcentaje?.let { " (${String.format(Locale.US, "%.0f", it)}%)" } ?: ""),
                p.margen,
                if (p.margen < 0) MaterialTheme.colorScheme.error else Color.Unspecified
            )
        }
    }
}

@Composable
private fun Vacio(texto: String, modifier: Modifier = Modifier) {
    Text(
        texto,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(16.dp)
    )
}

/** Historial de temporadas cerradas. */
@Composable
fun TemporadasScreen(
    onVolver: () -> Unit,
    onAbrirTemporada: (String) -> Unit,
    viewModel: TemporadasViewModel = viewModel(factory = TemporadasViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Temporadas anteriores") },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                uiState.cargando -> LoadingIndicator(Modifier.align(Alignment.Center))
                uiState.temporadas.isEmpty() ->
                    Vacio("Aún no has terminado ninguna temporada.", Modifier.align(Alignment.Center))
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(uiState.temporadas, key = { it.id }) { t ->
                        Card(Modifier.fillMaxWidth().clickable { onAbrirTemporada(t.id) }) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    "${t.fechaInicio.corta()} – ${t.fechaFin.corta()}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val ganancia = t.ganancia ?: 0.0
                                Fila("Ganancia", ganancia, if (ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified, negrita = true)
                                Fila("Fondo final", t.fondoFinal ?: 0.0)
                                t.ahorros?.let { Fila("Ahorros", it) }
                                Fila("Inventario final", t.inventarioFinal ?: 0.0)
                            }
                        }
                    }
                }
            }
        }
    }
}
