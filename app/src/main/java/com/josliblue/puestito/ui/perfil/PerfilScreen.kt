@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.perfil

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.ui.common.Avatar
import com.josliblue.puestito.ui.common.expresivo
import com.josliblue.puestito.ui.common.rememberCuenta

/**
 * Perfil: la cuenta, todas las opciones que antes estaban en los menús ⋮,
 * cómo se calculan los números y cerrar sesión.
 */
@Composable
fun PerfilScreen(
    onVolver: () -> Unit,
    onNuevoProducto: () -> Unit,
    onCategorias: () -> Unit,
    onTiendas: () -> Unit,
    onVentasSemana: () -> Unit,
    onDeudores: () -> Unit,
    onClientes: () -> Unit,
    onReporteTemporada: () -> Unit,
    onTemporadasAnteriores: () -> Unit,
    viewModel: PerfilViewModel = viewModel(factory = PerfilViewModel.Factory)
) {
    val cuenta = rememberCuenta()
    val mostrarInactivos by viewModel.mostrarInactivos.collectAsStateWithLifecycle()
    var confirmarSalir by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Perfil") },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            // Cabecera: foto, nombre y correo.
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Avatar(cuenta, 88.dp)
                    if (cuenta.nombre.isNotBlank()) {
                        Text(cuenta.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    if (cuenta.correo.isNotBlank()) {
                        Text(cuenta.correo, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            item { Seccion("Gestión") }
            item { Opcion(Icons.Filled.AddBox, "Nuevo producto", onNuevoProducto) }
            item { Opcion(Icons.Filled.Category, "Categorías", onCategorias) }
            item { Opcion(Icons.Filled.Store, "Tiendas", onTiendas) }
            item { Opcion(Icons.Filled.People, "Clientes", onClientes) }

            item { Seccion("Inventario") }
            item {
                ListItem(
                    headlineContent = { Text("Ver productos inactivos") },
                    supportingContent = { Text("Muestra en Inventario los productos desactivados") },
                    leadingContent = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                    trailingContent = {
                        Switch(checked = mostrarInactivos, onCheckedChange = null)
                    },
                    modifier = Modifier.clickable { viewModel.cambiarMostrarInactivos(!mostrarInactivos) }
                )
            }

            item { Seccion("Ventas") }
            item { Opcion(Icons.AutoMirrored.Filled.ReceiptLong, "Ventas de la semana", onVentasSemana) }
            item { Opcion(Icons.Filled.MoneyOff, "Deudores", onDeudores) }

            item { Seccion("Caja chica") }
            item { Opcion(Icons.Filled.Assessment, "Reporte de la temporada", onReporteTemporada) }
            item { Opcion(Icons.Filled.History, "Temporadas anteriores", onTemporadasAnteriores) }

            item { Seccion("Cómo se calculan") }
            item { TarjetaFormulas(Modifier.padding(horizontal = 16.dp)) }

            item { HorizontalDivider(Modifier.padding(top = 24.dp, bottom = 8.dp)) }
            item {
                Opcion(
                    Icons.AutoMirrored.Filled.Logout,
                    "Cerrar sesión",
                    onClick = { confirmarSalir = true },
                    color = MaterialTheme.colorScheme.error,
                    flecha = false
                )
            }
        }
    }

    if (confirmarSalir) {
        AlertDialog(
            onDismissRequest = { confirmarSalir = false },
            title = { Text("¿Cerrar sesión?") },
            text = { Text("Tendrás que volver a entrar con tu cuenta de Google.") },
            confirmButton = {
                TextButton(
                    onClick = { confirmarSalir = false; viewModel.cerrarSesion() },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.expresivo(escalar = false)
                ) { Text("Cerrar sesión", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSalir = false }, modifier = Modifier.expresivo()) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun Seccion(titulo: String) {
    Text(
        titulo,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
    )
}

@Composable
private fun Opcion(
    icono: ImageVector,
    texto: String,
    onClick: () -> Unit,
    color: Color = Color.Unspecified,
    flecha: Boolean = true,
) {
    ListItem(
        headlineContent = { Text(texto, color = color) },
        leadingContent = { Icon(icono, contentDescription = null, tint = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color) },
        trailingContent = if (flecha) {
            { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) }
        } else null,
        colors = ListItemDefaults.colors(),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

/** Movida desde Caja chica, con el mismo texto. */
@Composable
private fun TarjetaFormulas(modifier: Modifier = Modifier) {
    val formulas = listOf(
        "Efectivo sobrante" to "Fondo inicial − compras y gastos",
        "Efectivo esperado" to "Efectivo sobrante + ventas en efectivo y abonos",
        "Ganancia" to "Ventas − compras + inventario final − inventario inicial",
        "Flujo de caja neto" to "Flujo de la semana anterior + ventas − compras",
        "Fondo de la semana siguiente" to "Efectivo contado − ahorros",
        "Inventario" to "Σ stock × costo por unidad",
    )
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fórmulas", style = MaterialTheme.typography.titleMedium)
            formulas.forEach { (nombre, formula) ->
                Column {
                    Text(nombre, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(formula, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
