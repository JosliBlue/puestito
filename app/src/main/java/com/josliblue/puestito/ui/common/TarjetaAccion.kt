package com.josliblue.puestito.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Tarjeta grande de acción principal ("Nueva venta", "Nueva compra").
 * Sin sección abierta queda deshabilitada (no responde ni vibra) y lo explica.
 */
@Composable
fun TarjetaAccion(
    titulo: String,
    habilitada: Boolean,
    onClick: () -> Unit,
    icono: ImageVector = Icons.Filled.Add,
    avisoDeshabilitada: String = "Abre una sección en Caja chica",
    /** Clave de la expansión hacia la pantalla que abre (ver [expandirDesde]). */
    clave: String? = null,
) {
    Card(
        onClick = onClick,
        enabled = habilitada,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.expandirDesde(clave, RoundedCornerShape(24.dp))
            .then(Modifier.expresivo(enabled = habilitada))
            .then(Modifier.fillMaxWidth().height(160.dp))
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icono, contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.height(8.dp))
            Text(titulo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (!habilitada) {
                Text(avisoDeshabilitada, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
