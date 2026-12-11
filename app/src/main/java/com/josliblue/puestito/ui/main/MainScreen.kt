package com.josliblue.puestito.ui.main

import com.josliblue.puestito.ui.perfil.HistorialScreen
import com.josliblue.puestito.ui.common.pantalla
import com.josliblue.puestito.ui.common.LocalTransicionCompartida
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.SharedTransitionLayout
import com.josliblue.puestito.ui.inventory.ProductosScreen
import com.josliblue.puestito.ui.perfil.PerfilScreen
import com.josliblue.puestito.ui.common.expresivo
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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.josliblue.puestito.ui.cash.PettyCashScreen
import com.josliblue.puestito.ui.cash.ReporteTemporadaScreen
import com.josliblue.puestito.ui.cash.TemporadasScreen
import com.josliblue.puestito.ui.catalogo.CategoriasScreen
import com.josliblue.puestito.ui.catalogo.TiendasScreen
import com.josliblue.puestito.ui.clientes.ClienteScreen
import com.josliblue.puestito.ui.clientes.ClientesScreen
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
private const val HISTORIAL_ROUTE = "perfil/historial"

// Pantallas que se abren desde Inventario.
private const val PRODUCTO_ROUTE = "producto/{${ProductoViewModel.ARG_PRODUCTO_ID}}"
private const val CATEGORIAS_ROUTE = "categorias"
private const val TIENDAS_ROUTE = "tiendas"
private const val NUEVA_COMPRA_ROUTE = "compra/nueva"
private const val HISTORIAL_COMPRAS_ROUTE = "compras/historial"
private const val PRODUCTOS_ROUTE = "inventario/productos"

// Pantallas que se abren desde Ventas.
private const val NUEVA_VENTA_ROUTE = "venta/nueva"
private const val HISTORIAL_VENTAS_ROUTE = "ventas/historial"
private const val DEUDORES_ROUTE = "ventas/deudores"
private const val CLIENTES_ROUTE = "clientes"
/** soloDatos=true: desde Gestión → Clientes, sin saldo ni fiados. */
private const val CLIENTE_ROUTE = "cliente/{clienteId}?soloDatos={soloDatos}"

/** Perfil: guarda de qué pestaña se abrió para dejarla marcada abajo. */
private const val PERFIL_ROUTE = "perfil/{origen}"

private fun rutaPerfil(origen: String) = "perfil/$origen"

private fun rutaCliente(id: String, soloDatos: Boolean = false) = "cliente/$id?soloDatos=$soloDatos"

private fun rutaProducto(id: String) = "producto/$id"

/** Ir de una pestaña principal a otra (fundido rápido). */
private fun entrePestanas(desde: String?, hacia: String?): Boolean {
    val pestanas = setOf(INVENTORY_ROUTE, SALES_ROUTE, PETTY_CASH_ROUTE)
    return desde in pestanas && hacia in pestanas
}

/** Pestaña de la barra inferior a la que pertenece una ruta. */
private fun pestana(ruta: String?): String? = when (ruta) {
    PRODUCTO_ROUTE, CATEGORIAS_ROUTE, TIENDAS_ROUTE,
    NUEVA_COMPRA_ROUTE, HISTORIAL_COMPRAS_ROUTE, PRODUCTOS_ROUTE -> INVENTORY_ROUTE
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
    val currentRoute = if (rutaReal == PERFIL_ROUTE) {
        currentBackStackEntry?.arguments?.getString("origen")
    } else pestana(rutaReal)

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
        bottomBar = {
            if (rutaReal != NUEVA_VENTA_ROUTE) NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = { irAPestana(destination.route) },
                        icon = { destination.icon(currentRoute == destination.route) },
                        label = { Text(destination.label) }, modifier = Modifier.expresivo()
                    )
                }
            }
        }
    ) { innerPadding ->
        // Transiciones del motionScheme de Material 3 Expressive: entre pestañas un fundido rápido;
        // al abrir o cerrar una subpantalla, el fundido por defecto (la expansión la hace sharedBounds).
        val movimiento = MaterialTheme.motionScheme
        SharedTransitionLayout {
        CompositionLocalProvider(LocalTransicionCompartida provides this) {
        NavHost(
            navController = navController,
            startDestination = INVENTORY_ROUTE,
            modifier = Modifier,
            enterTransition = {
                if (entrePestanas(initialState.destination.route, targetState.destination.route)) {
                    fadeIn(movimiento.fastEffectsSpec())
                } else {
                    fadeIn(movimiento.defaultEffectsSpec())
                }
            },
            exitTransition = { fadeOut(movimiento.fastEffectsSpec()) },
            popEnterTransition = { fadeIn(movimiento.defaultEffectsSpec()) },
            popExitTransition = { fadeOut(movimiento.fastEffectsSpec()) },
        ) {
            pantalla(INVENTORY_ROUTE) {
                InventoryScreen(
                    contentPadding = innerPadding,
                    onAbrirProducto = { id -> navController.navigate(rutaProducto(id)) },
                    onPerfil = { navController.navigate(rutaPerfil(INVENTORY_ROUTE)) },
                    onNuevaCompra = { navController.navigate(NUEVA_COMPRA_ROUTE) },
                    onVerCompras = { navController.navigate(HISTORIAL_COMPRAS_ROUTE) },
                    onVerProductos = { navController.navigate(PRODUCTOS_ROUTE) },
                    onCategorias = { navController.navigate(CATEGORIAS_ROUTE) },
                    onTiendas = { navController.navigate(TIENDAS_ROUTE) },
                    onNuevoProducto = { navController.navigate(rutaProducto(ProductoViewModel.NUEVO)) },
                )
            }
            pantalla(PRODUCTOS_ROUTE) {
                ProductosScreen(
                    contentPadding = innerPadding,
                    onAbrirProducto = { id -> navController.navigate(rutaProducto(id)) },
                    onVolver = { navController.popBackStack() },
                )
            }
            pantalla(
                route = PRODUCTO_ROUTE,
                clave = { "producto-" + it.arguments?.getString(ProductoViewModel.ARG_PRODUCTO_ID) },
                arguments = listOf(navArgument(ProductoViewModel.ARG_PRODUCTO_ID) { type = NavType.StringType })
            ) {
                ProductoScreen(
                    contentPadding = innerPadding,
                    // Vuelve a donde se abrió: Inventario, Todos los productos o Perfil.
                    onVolver = { navController.popBackStack() }
                )
            }
            pantalla(CATEGORIAS_ROUTE, clave = { "gestion-categorias" }) {
                CategoriasScreen(
                    contentPadding = innerPadding,
                    // Se abre desde Inventario: vuelve ahí.
                    onVolver = { navController.popBackStack() }
                )
            }
            pantalla(TIENDAS_ROUTE, clave = { "gestion-tiendas" }) {
                TiendasScreen(
                    contentPadding = innerPadding,
                    onVolver = { navController.popBackStack() }
                )
            }
            pantalla(NUEVA_COMPRA_ROUTE, clave = { "nueva-compra" }) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    NuevaCompraScreen(onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) })
                }
            }
            pantalla(HISTORIAL_COMPRAS_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    HistorialComprasScreen(onVolver = { navController.popBackStack(INVENTORY_ROUTE, inclusive = false) })
                }
            }
            pantalla(SALES_ROUTE) {
                VentasScreen(
                    contentPadding = innerPadding,
                    onNuevaVenta = { navController.navigate(NUEVA_VENTA_ROUTE) },
                    onVerVentas = { navController.navigate(HISTORIAL_VENTAS_ROUTE) },
                    onVerDeudores = { navController.navigate(DEUDORES_ROUTE) },
                    onAbrirCliente = { id -> navController.navigate(rutaCliente(id)) },
                    onPerfil = { navController.navigate(rutaPerfil(SALES_ROUTE)) },
                    onClientes = { navController.navigate(CLIENTES_ROUTE) },
                )
            }
            // Estas pantallas traen su propio Scaffold con los insets normales: se les quita
            // el espacio de la barra inferior y la barra de estado que ya da este Scaffold.
            // Nueva venta ocupa toda la pantalla (sin barra de abajo); se sale con "atrás" del sistema.
            pantalla(NUEVA_VENTA_ROUTE, clave = { "nueva-venta" }) {
                NuevaVentaScreen()
            }
            pantalla(HISTORIAL_VENTAS_ROUTE, clave = { "ventas-seccion" }) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    HistorialVentasScreen(onVolver = { navController.popBackStack() })
                }
            }
            pantalla(DEUDORES_ROUTE) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    DeudoresScreen(
                        onVolver = { navController.popBackStack() },
                        onAbrirCliente = { id -> navController.navigate(rutaCliente(id)) },
                    )
                }
            }
            pantalla(CLIENTES_ROUTE, clave = { "gestion-clientes" }) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ClientesScreen(
                        onVolver = { navController.popBackStack() },
                        // Gestión: solo los datos del cliente, sin deudas.
                        onAbrirCliente = { id -> navController.navigate(rutaCliente(id, soloDatos = true)) },
                        onNuevoCliente = { navController.navigate(rutaCliente("nuevo", soloDatos = true)) },
                    )
                }
            }
            pantalla(
                route = CLIENTE_ROUTE,
                clave = { "cliente-" + it.arguments?.getString("clienteId") },
                arguments = listOf(
                    navArgument("clienteId") { type = NavType.StringType },
                    navArgument("soloDatos") { type = NavType.BoolType; defaultValue = false },
                )
            ) { entrada ->
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ClienteScreen(
                        onVolver = { navController.popBackStack() },
                        soloDatos = entrada.arguments?.getBoolean("soloDatos") ?: false,
                    )
                }
            }
            pantalla(PETTY_CASH_ROUTE) {
                PettyCashScreen(
                    contentPadding = innerPadding,
                    onPerfil = { navController.navigate(rutaPerfil(PETTY_CASH_ROUTE)) },
                )
            }
            pantalla(
                route = PERFIL_ROUTE,
                clave = { "perfil" },
                arguments = listOf(navArgument("origen") { type = NavType.StringType })
            ) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    PerfilScreen(
                        onVolver = { navController.popBackStack() },
                        onVentasSeccion = { navController.navigate(HISTORIAL_VENTAS_ROUTE) },
                        onReporteTemporada = { navController.navigate(REPORTE_ROUTE) },
                        onTemporadasAnteriores = { navController.navigate(TEMPORADAS_ROUTE) },
                        onHistorial = { navController.navigate(HISTORIAL_ROUTE) },
                    )
                }
            }
            pantalla(HISTORIAL_ROUTE, clave = { "historial" }) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    HistorialScreen(onVolver = { navController.popBackStack() })
                }
            }
            pantalla(REPORTE_ROUTE, clave = { "reporte-temporada" }) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    ReporteTemporadaScreen(temporadaId = null, onVolver = { navController.popBackStack() })
                }
            }
            pantalla(TEMPORADAS_ROUTE, clave = { "temporadas" }) {
                Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)) {
                    TemporadasScreen(
                        onVolver = { navController.popBackStack() },
                        onAbrirTemporada = { id -> navController.navigate("caja/temporadas/$id") },
                    )
                }
            }
            pantalla(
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
    }
}
