package com.josliblue.puestito.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.josliblue.puestito.ui.cash.PettyCashScreen
import com.josliblue.puestito.ui.cash.ReporteTemporadaScreen
import com.josliblue.puestito.ui.cash.TemporadasScreen
import com.josliblue.puestito.ui.catalogo.CategoriasScreen
import com.josliblue.puestito.ui.catalogo.TiendasScreen
import com.josliblue.puestito.ui.clientes.ClienteScreen
import com.josliblue.puestito.ui.clientes.ClientesScreen
import com.josliblue.puestito.ui.common.IndicadorSemana
import com.josliblue.puestito.ui.compras.HistorialComprasScreen
import com.josliblue.puestito.ui.compras.NuevaCompraScreen
import com.josliblue.puestito.ui.inventory.InventoryScreen
import com.josliblue.puestito.ui.producto.ProductoScreen
import com.josliblue.puestito.ui.producto.ProductoViewModel
import com.josliblue.puestito.ui.sales.DeudoresScreen
import com.josliblue.puestito.ui.sales.HistorialVentasScreen
import com.josliblue.puestito.ui.sales.NuevaVentaScreen
import com.josliblue.puestito.ui.sales.VentasScreen

private const val INVENTORY_ROUTE = "inventory"
private const val SALES_ROUTE = "sales"
private const val PETTY_CASH_ROUTE = "petty_cash"

// Pantallas que se abren desde Caja chica.
private const val REPORTE_ROUTE = "caja/reporte"
private const val TEMPORADAS_ROUTE = "caja/temporadas"
private const val TEMPORADA_ROUTE = "caja/temporadas/{temporadaId}"

// Pantallas que se abren desde Inventario.
private const val PRODUCTO_ROUTE = "producto/{${ProductoViewModel.ARG_PRODUCTO_ID}}"
private const val CATEGORIAS_ROUTE = "categorias"
private const val TIENDAS_ROUTE = "tiendas"
private const val NUEVA_COMPRA_ROUTE = "compra/nueva"
private const val HISTORIAL_COMPRAS_ROUTE = "compras/historial"

// Pantallas que se abren desde Ventas.
private const val NUEVA_VENTA_ROUTE = "venta/nueva"
private const val HISTORIAL_VENTAS_ROUTE = "ventas/historial"
private const val DEUDORES_ROUTE = "ventas/deudores"
private const val CLIENTES_ROUTE = "clientes"
private const val CLIENTE_ROUTE = "cliente/{clienteId}"

private fun rutaCliente(id: String) = "cliente/$id"

private fun rutaProducto(id: String) = "producto/$id"

/** Pestaña de la barra inferior a la que pertenece una ruta. */
private fun pestana(ruta: String?): String? = when (ruta) {
    PRODUCTO_ROUTE, CATEGORIAS_ROUTE, TIENDAS_ROUTE,
    NUEVA_COMPRA_ROUTE, HISTORIAL_COMPRAS_ROUTE -> INVENTORY_ROUTE
    NUEVA_VENTA_ROUTE, HISTORIAL_VENTAS_ROUTE, DEUDORES_ROUTE,
    CLIENTES_ROUTE, CLIENTE_ROUTE -> SALES_ROUTE
    REPORTE_ROUTE, TEMPORADAS_ROUTE, TEMPORADA_ROUTE -> PETTY_CASH_ROUTE
    else -> ruta
}

private data class MainDestination(
    val route: String,
    val label: String,
    val contentDescription: String,
    val icon: @Composable (selected: Boolean) -> Unit
)

@Composable
fun MainScreen() {
    val navController = rememberNavController()
    val destinations = listOf(
        MainDestination(
            route = INVENTORY_ROUTE,
            label = "Inventario",
            contentDescription = "Inventario",
            icon = { selected ->
                Icon(
                    imageVector = if (selected) {
                        Icons.Filled.Inventory2
                    } else {
                        Icons.Outlined.Inventory2
                    },
                    contentDescription = "Inventario"
                )
            }
        ),
        MainDestination(
            route = SALES_ROUTE,
            label = "Ventas",
            contentDescription = "Ventas",
            icon = { selected ->
                Icon(
                    imageVector = if (selected) {
                        Icons.Filled.Storefront
                    } else {
                        Icons.Outlined.Storefront
                    },
                    contentDescription = "Ventas"
                )
            }
        ),
        MainDestination(
            route = PETTY_CASH_ROUTE,
            label = "Caja chica",
            contentDescription = "Caja chica",
            icon = { selected ->
                Icon(
                    imageVector = if (selected) {
                        Icons.Filled.Payments
                    } else {
                        Icons.Outlined.Payments
                    },
                    contentDescription = "Caja chica"
                )
            }
        )
    )
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val rutaReal = currentBackStackEntry?.destination?.route
    val currentRoute = pestana(rutaReal)

    /** Cambia de pestaña igual que la barra inferior (guarda y restaura el estado de cada una). */
    fun irAPestana(ruta: String) {
        navController.navigate(ruta) {
            popUpTo(INVENTORY_ROUTE) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        // Franja fina compartida con la semana abierta, solo en las 3 pestañas principales
        // (no en Producto, Categorías ni Tiendas). Va encima de la barra de cada pestaña.
        topBar = {
            if (rutaReal in destinations.map { it.route }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    IndicadorSemana(onClick = { irAPestana(PETTY_CASH_ROUTE) })
                }
            }
        },
        bottomBar = {
            if (rutaReal != NUEVA_VENTA_ROUTE) NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = { irAPestana(destination.route) },
                        icon = { destination.icon(currentRoute == destination.route) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = INVENTORY_ROUTE,
            modifier = Modifier
        ) {
            composable(INVENTORY_ROUTE) {
                InventoryScreen(
                    contentPadding = innerPadding,
                    onAbrirProducto = { id -> navController.navigate(rutaProducto(id)) },
                    onNuevoProducto = { navController.navigate(rutaProducto(ProductoViewModel.NUEVO)) },
                    onAbrirCategorias = { navController.navigate(CATEGORIAS_ROUTE) },
                    onAbrirTiendas = { navController.navigate(TIENDAS_ROUTE) },
                    onNuevaCompra = { navController.navigate(NUEVA_COMPRA_ROUTE) },
                    onVerCompras = { navController.navigate(HISTORIAL_COMPRAS_ROUTE) },
                )
            }
            composable(
                route = PRODUCTO_ROUTE,
                arguments = listOf(navArgument(ProductoViewModel.ARG_PRODUCTO_ID) { type = NavType.StringType })
            ) {
                ProductoScreen(
                    contentPadding = innerPadding,
                    onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) }
                )
            }
            composable(CATEGORIAS_ROUTE) {
                CategoriasScreen(
                    contentPadding = innerPadding,
                    onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) }
                )
            }
            composable(TIENDAS_ROUTE) {
                TiendasScreen(
                    contentPadding = innerPadding,
                    onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) }
                )
            }
            composable(NUEVA_COMPRA_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    NuevaCompraScreen(onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) })
                }
            }
            composable(HISTORIAL_COMPRAS_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    HistorialComprasScreen(onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) })
                }
            }
            composable(SALES_ROUTE) {
                VentasScreen(
                    contentPadding = innerPadding,
                    onNuevaVenta = { navController.navigate(NUEVA_VENTA_ROUTE) },
                    onVerVentas = { navController.navigate(HISTORIAL_VENTAS_ROUTE) },
                    onVerDeudores = { navController.navigate(DEUDORES_ROUTE) },
                    onVerClientes = { navController.navigate(CLIENTES_ROUTE) },
                    onAbrirCliente = { id -> navController.navigate(rutaCliente(id)) },
                )
            }
            // Estas pantallas traen su propio Scaffold con los insets normales: se les quita
            // el espacio de la barra inferior y la barra de estado que ya da este Scaffold.
            // Nueva venta ocupa toda la pantalla (sin barra de abajo); se sale con "atrás" del sistema.
            composable(NUEVA_VENTA_ROUTE) {
                NuevaVentaScreen()
            }
            composable(HISTORIAL_VENTAS_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    HistorialVentasScreen(onVolver = { navController.popBackStack(SALES_ROUTE, inclusive = false) })
                }
            }
            composable(DEUDORES_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    DeudoresScreen(
                        onVolver = { navController.popBackStack() },
                        onAbrirCliente = { id -> navController.navigate(rutaCliente(id)) },
                    )
                }
            }
            composable(CLIENTES_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ClientesScreen(
                        onVolver = { navController.popBackStack() },
                        onAbrirCliente = { id -> navController.navigate(rutaCliente(id)) },
                        onNuevoCliente = { navController.navigate(rutaCliente("nuevo")) },
                    )
                }
            }
            composable(
                route = CLIENTE_ROUTE,
                arguments = listOf(navArgument("clienteId") { type = NavType.StringType })
            ) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ClienteScreen(onVolver = { navController.popBackStack() })
                }
            }
            composable(PETTY_CASH_ROUTE) {
                PettyCashScreen(
                    contentPadding = innerPadding,
                    onReportes = { navController.navigate(REPORTE_ROUTE) },
                    onTemporadas = { navController.navigate(TEMPORADAS_ROUTE) },
                )
            }
            composable(REPORTE_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ReporteTemporadaScreen(temporadaId = null, onVolver = { navController.popBackStack() })
                }
            }
            composable(TEMPORADAS_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    TemporadasScreen(
                        onVolver = { navController.popBackStack() },
                        onAbrirTemporada = { id -> navController.navigate("caja/temporadas/$id") },
                    )
                }
            }
            composable(
                route = TEMPORADA_ROUTE,
                arguments = listOf(navArgument("temporadaId") { type = NavType.StringType })
            ) { entrada ->
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ReporteTemporadaScreen(
                        temporadaId = entrada.arguments?.getString("temporadaId"),
                        onVolver = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
