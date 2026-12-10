package com.josliblue.puestito.ui.common

import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/** Una opción de un [Selector]: el valor que se guarda y el texto que se muestra. */
data class Opcion(val valor: String, val texto: String)

/**
 * Campo de solo lectura que al tocarlo abre una lista para elegir una opción.
 * Se usa para elegir categoría o tienda.
 */
@Composable
fun Selector(
    etiqueta: String,
    opciones: List<Opcion>,
    seleccionado: String,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier,
    textoVacio: String = "Elegir…",
) {
    var abierto by remember { mutableStateOf(false) }
    val texto = opciones.firstOrNull { it.valor == seleccionado }?.texto ?: textoVacio

    Box(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = texto,
            onValueChange = {},
            readOnly = true,
            label = { Text(etiqueta) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth()
        )
        // Capa transparente encima del campo para que todo el campo abra el menú.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { abierto = true }
        )
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(
                    text = { Text(opcion.texto) },
                    onClick = {
                        onSeleccionar(opcion.valor)
                        abierto = false
                    }, modifier = Modifier.expresivo()
                )
            }
        }
    }
}
