package com.josliblue.puestito.ui.common

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Un botón de la sección "GESTIÓN". */
data class OpcionGestion(
    val titulo: String,
    val icono: ImageVector,
    val onClick: () -> Unit,
    /** Clave de la expansión hacia la pantalla que abre (ver [expandirDesde]). */
    val clave: String? = null,
)

/** Columnas de la fila de Gestión: con menos opciones, el resto queda vacío y los cuadros no se estiran. */
private const val COLUMNAS_GESTION = 3

/**
 * Sección "GESTIÓN" (Inventario y Ventas): encabezado y una fila de cuadros iguales,
 * siempre habilitados. [margenLateral]: 16dp de pantalla, o 0 si la lista ya los pone.
 */
@Composable
fun SeccionGestion(
    opciones: List<OpcionGestion>,
    modifier: Modifier = Modifier,
    margenLateral: Dp = 16.dp,
) {
    Column(modifier.padding(horizontal = margenLateral), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("GESTIÓN", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        opciones.chunked(COLUMNAS_GESTION).forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                fila.forEach { CuadroGestion(it, Modifier.weight(1f)) }
                repeat(COLUMNAS_GESTION - fila.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Cuadro de Gestión: ícono grande arriba y el texto debajo. */
@Composable
fun CuadroGestion(opcion: OpcionGestion, modifier: Modifier = Modifier) {
    Card(
        onClick = opcion.onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = modifier.expandirDesde(opcion.clave, RoundedCornerShape(20.dp))
            .then(Modifier.expresivo())
            .then(Modifier.aspectRatio(1f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(opcion.icono, contentDescription = null, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                opcion.titulo,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}
