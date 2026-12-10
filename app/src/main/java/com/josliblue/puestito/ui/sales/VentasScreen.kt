@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.sales

import com.josliblue.puestito.ui.common.expresivo
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.data.Deudor
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.util.comoMoneda

/**
 * Pantalla principal de Ventas (misma estructura que Inventario):
 * 1. Tarjeta grande "Nueva venta".
 * 2. Historial de ventas de la semana (las últimas 3) con "Ver todos".
 * 3. Historial de deudores (los 3 que más deben) con "Ver todos".
 */
@Composable
fun VentasScreen(
    contentPadding: PaddingValues,
    onNuevaVenta: () -> Unit,
    onVerVentas: () -> Unit,
    onVerDeudores: () -> Unit,
    onVerClientes: () -> Unit,
    onAbrirCliente: (String) -> Unit,
    viewModel: VentasViewModel = viewModel(factory = VentasViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var menu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Ventas") },
                actions = {
                    IconButton(onClick = { menu = true }, modifier = Modifier.expresivo()) { Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Ventas de la semana") }, onClick = { menu = false; onVerVentas() }, modifier = Modifier.expresivo())
                        DropdownMenuItem(text = { Text("Deudores") }, onClick = { menu = false; onVerDeudores() }, modifier = Modifier.expresivo())
                        DropdownMenuItem(text = { Text("Clientes") }, onClick = { menu = false; onVerClientes() }, modifier = Modifier.expresivo())
                    }
                },
                windowInsets = WindowInsets(0),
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                TarjetaNuevaVenta(
                    habilitada = uiState.semana != null,
                    onClick = onNuevaVenta
                )
            }
            item {
                Seccion(
                    titulo = "HISTORIAL DE VENTAS",
                    icono = Icons.Filled.History,
                    colorIcono = MaterialTheme.colorScheme.primary,
                    onVerTodos = onVerVentas,
                    vacio = if (uiState.semana == null) "No hay semana abierta." else "Todavía no hay ventas esta semana.",
                    filas = uiState.ventas.take(3),
                ) { FilaVentaResumen(it) }
            }
            item {
                Seccion(
                    titulo = "HISTORIAL DE DEUDORES",
                    icono = Icons.Filled.AccountBalanceWallet,
                    colorIcono = MaterialTheme.colorScheme.tertiary,
                    onVerTodos = onVerDeudores,
                    vacio = "Nadie te debe. 🎉",
                    filas = uiState.deudores.take(3),
                ) { d -> FilaDeudor(d, onClick = { onAbrirCliente(d.clienteId) }) }
            }
        }
    }
}

@Composable
private fun TarjetaNuevaVenta(habilitada: Boolean, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        enabled = habilitada,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.expresivo(enabled = habilitada).then(Modifier.fillMaxWidth().height(160.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text("Nueva venta", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (!habilitada) {
                Text("Abre una semana en Caja chica", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun <T> Seccion(
    titulo: String,
    icono: ImageVector,
    colorIcono: Color,
    onVerTodos: () -> Unit,
    vacio: String,
    filas: List<T>,
    fila: @Composable (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, contentDescription = null, tint = colorIcono, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onVerTodos, modifier = Modifier.expresivo()) { Text("Ver todos") }
        }
        OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            if (filas.isEmpty()) {
                Text(
                    vacio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
            filas.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider()
                fila(item)
            }
        }
    }
}

/** Una venta en el resumen: ícono por forma de pago, detalle, monto y "hace cuánto". */
@Composable
internal fun FilaVentaResumen(venta: Transaccion) {
    if (venta.tipo == TipoTransaccion.ABONO) {
        FilaResumen(
            icono = Icons.Filled.TaskAlt,
            fondoIcono = MaterialTheme.colorScheme.primaryContainer,
            titulo = venta.descripcion,
            detalle = "Pago de fiado",
            monto = "+${venta.valor.comoMoneda()}",
            colorMonto = MaterialTheme.colorScheme.primary,
            tachado = venta.anulada,
            cuando = haceCuanto(venta.fecha?.seconds),
        )
        return
    }
    val fiada = venta.formaPago == FormaPago.FIADO
    val productos = venta.items.sumOf { it.unidades }
    val titulo = when {
        venta.anulada -> "Venta anulada"
        fiada -> venta.clienteNombre?.takeIf { it.isNotBlank() } ?: "Venta fiada"
        else -> venta.clienteNombre?.takeIf { it.isNotBlank() } ?: "Venta"
    }
    val detalle = listOf(
        if (fiada) "Fiado" else "Efectivo",
        if (productos == 1) "1 producto" else "$productos productos",
    ).joinToString(" • ")
    FilaResumen(
        icono = if (venta.anulada) Icons.Filled.Block else if (fiada) Icons.Filled.PersonOutline else Icons.Filled.Payments,
        fondoIcono = when {
            venta.anulada -> MaterialTheme.colorScheme.surfaceVariant
            fiada -> MaterialTheme.colorScheme.tertiaryContainer
            else -> MaterialTheme.colorScheme.secondaryContainer
        },
        titulo = titulo,
        detalle = detalle,
        monto = "+${venta.valor.comoMoneda()}",
        colorMonto = if (venta.anulada) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
        tachado = venta.anulada,
        cuando = haceCuanto(venta.fecha?.seconds),
    )
}

/** Un deudor: lo que debe, cuántos fiados y lo que ya abonó. */
@Composable
internal fun FilaDeudor(deudor: Deudor, onClick: (() -> Unit)? = null) {
    val detalle = buildList {
        add(if (deudor.fiados == 1) "1 fiado" else "${deudor.fiados} fiados")
        if (deudor.abonado > 0) add("Abonó ${deudor.abonado.comoMoneda()}")
    }.joinToString(" • ")
    FilaResumen(
        icono = Icons.Filled.Person,
        fondoIcono = MaterialTheme.colorScheme.tertiaryContainer,
        titulo = deudor.nombre.ifBlank { "Cliente" },
        detalle = detalle,
        monto = deudor.saldo.comoMoneda(),
        colorMonto = MaterialTheme.colorScheme.error,
        tachado = false,
        cuando = deudor.desdeSegundos?.let { "Desde ${haceCuanto(it).lowercase()}" }.orEmpty(),
        onClick = onClick,
    )
}

@Composable
private fun FilaResumen(
    icono: ImageVector,
    fondoIcono: Color,
    titulo: String,
    detalle: String,
    monto: String,
    colorMonto: Color,
    tachado: Boolean,
    cuando: String,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(40.dp).background(fondoIcono, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icono, contentDescription = null, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                detalle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                monto,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = colorMonto,
                textDecoration = if (tachado) TextDecoration.LineThrough else null
            )
            if (cuando.isNotEmpty()) {
                Text(cuando, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** "Hace 6 min", "Ayer"… según el idioma del teléfono. "Ahora" si aún no hay fecha del servidor. */
internal fun haceCuanto(segundos: Long?): String =
    segundos?.let {
        DateUtils.getRelativeTimeSpanString(it * 1000, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()
    } ?: "Ahora"

/** Todos los deudores (desde "Ver todos"). Los abonos se registran en la Fase 5. */
@Composable
fun DeudoresScreen(
    onVolver: () -> Unit,
    onAbrirCliente: (String) -> Unit,
    viewModel: VentasViewModel = viewModel(factory = VentasViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val total = uiState.deudores.sumOf { it.saldo }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Deudores") },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    "Te deben en total: ${com.josliblue.puestito.util.Dinero.redondear(total).comoMoneda()}",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            if (!uiState.cargando && uiState.deudores.isEmpty()) {
                item { Text("Nadie te debe. 🎉") }
            }
            items(uiState.deudores, key = { it.clienteId }) { d ->
                OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) { FilaDeudor(d, onClick = { onAbrirCliente(d.clienteId) }) }
            }
        }
    }
}
