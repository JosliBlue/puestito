@file:OptIn(ExperimentalMaterial3Api::class)

package com.josliblue.puestito.ui.common

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight

/**
 * Barra de arriba de las 3 pestañas principales (Inventario, Ventas y Caja chica):
 * título en negrita y la foto de perfil a la derecha. Úsala en las tres para que se vean iguales.
 *
 * @param acciones botones extra antes de la foto (por ejemplo, la lupa de Inventario).
 */
@Composable
fun BarraPrincipal(
    titulo: String,
    onPerfil: () -> Unit,
    acciones: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(titulo, fontWeight = FontWeight.Bold) },
        actions = {
            acciones()
            FotoPerfil(onClick = onPerfil)
        },
        // El Scaffold de MainScreen ya deja el espacio de la barra de estado.
        windowInsets = WindowInsets(0),
    )
}

/**
 * Barra de las pantallas que se abren desde Perfil u otra pestaña (gestión, reportes, listas):
 * la misma que [BarraPrincipal] (título en negrita, mismos insets), con flecha atrás a la izquierda.
 *
 * @param acciones botones a la derecha (por ejemplo, buscar o eliminar).
 */
@Composable
fun BarraSecundaria(
    titulo: String,
    onVolver: () -> Unit,
    acciones: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(titulo, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onVolver, modifier = Modifier.expresivo()) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
            }
        },
        actions = acciones,
        windowInsets = WindowInsets(0),
    )
}
