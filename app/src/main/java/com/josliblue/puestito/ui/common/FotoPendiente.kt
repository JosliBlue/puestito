package com.josliblue.puestito.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.josliblue.puestito.PuestitoApp
import com.josliblue.puestito.data.fotos.FotosPendientes
import com.josliblue.puestito.data.fotos.TipoItemFoto
import java.io.File

/**
 * La foto de un ítem que ya se guardó pero todavía no sube a Cloudinary (archivo local),
 * o null si no hay. Sirve para mostrarla aunque no haya internet.
 */
@Composable
fun fotoPendiente(tipo: TipoItemFoto, id: String?): File? {
    val app = LocalContext.current.applicationContext as? PuestitoApp ?: return null
    val pendientes by app.container.fotosPendientes.pendientes.collectAsState()
    if (id.isNullOrBlank()) return null
    return pendientes[FotosPendientes.claveItem(tipo, id)]
}

/** Iconito de nube: "esta foto todavía se está subiendo". */
@Composable
fun MarcaSubiendo(modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
            .padding(4.dp)
    ) {
        Icon(
            Icons.Filled.CloudUpload,
            contentDescription = "Subiendo foto",
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(16.dp)
        )
    }
}
