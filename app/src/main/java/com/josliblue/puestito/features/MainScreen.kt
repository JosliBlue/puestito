package com.josliblue.puestito.features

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
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.josliblue.puestito.features.cash.PettyCashScreen
import com.josliblue.puestito.features.inventory.InventoryScreen
import com.josliblue.puestito.features.sales.SalesScreen
import com.josliblue.puestito.ui.theme.PuestitoTheme

private const val INVENTORY_ROUTE = "inventory"
private const val SALES_ROUTE = "sales"
private const val PETTY_CASH_ROUTE = "petty_cash"

private data class MainDestination(
    val route: String,
    val label: String,
    val contentDescription: String,
    val icon: @Composable (selected: Boolean) -> Unit
)

@Composable
fun MainScreen(
    onSignOut: () -> Unit
) {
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
    val currentRoute = currentBackStackEntry?.destination?.route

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
                InventoryScreen(contentPadding = innerPadding)
            }
            composable(SALES_ROUTE) {
                SalesScreen(contentPadding = innerPadding)
            }
            composable(PETTY_CASH_ROUTE) {
                PettyCashScreen(
                    contentPadding = innerPadding,
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Preview(
    showBackground = true,
)
//@Preview(
//    showBackground = true,
//    uiMode = Configuration.UI_MODE_NIGHT_YES
//)
@Composable
fun MainScreenPreview() {
    PuestitoTheme {
        MainScreen(onSignOut = {})
    }
}
