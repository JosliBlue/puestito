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
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.josliblue.puestito.ui.cash.PettyCashScreen
import com.josliblue.puestito.ui.catalogo.CategoriasScreen
import com.josliblue.puestito.ui.catalogo.TiendasScreen
import com.josliblue.puestito.ui.inventory.InventoryScreen
import com.josliblue.puestito.ui.producto.ProductoScreen
import com.josliblue.puestito.ui.producto.ProductoViewModel
import com.josliblue.puestito.ui.sales.SalesScreen

private const val INVENTORY_ROUTE = "inventory"
private const val SALES_ROUTE = "sales"
private const val PETTY_CASH_ROUTE = "petty_cash"

// Pantallas que se abren desde Inventario.
private const val PRODUCTO_ROUTE = "producto/{${ProductoViewModel.ARG_PRODUCTO_ID}}"
private const val CATEGORIAS_ROUTE = "categorias"
private const val TIENDAS_ROUTE = "tiendas"

private fun rutaProducto(id: String) = "producto/$id"

/** Pestaña de la barra inferior a la que pertenece una ruta. */
private fun pestana(ruta: String?): String? = when (ruta) {
    PRODUCTO_ROUTE, CATEGORIAS_ROUTE, TIENDAS_ROUTE -> INVENTORY_ROUTE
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
    val currentRoute = pestana(currentBackStackEntry?.destination?.route)

    Scaffold(
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(INVENTORY_ROUTE) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
            composable(SALES_ROUTE) {
                SalesScreen(contentPadding = innerPadding)
            }
            composable(PETTY_CASH_ROUTE) {
                PettyCashScreen(contentPadding = innerPadding)
            }
        }
    }
}
