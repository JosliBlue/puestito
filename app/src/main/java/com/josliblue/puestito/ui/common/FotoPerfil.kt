package com.josliblue.puestito.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.josliblue.puestito.PuestitoApp

/** Datos de la cuenta de Google con la que se inició sesión. */
data class Cuenta(val nombre: String, val correo: String, val fotoUrl: String?) {
    /** Inicial para cuando no hay foto: del nombre, o del correo. */
    val inicial: String get() = (nombre.ifBlank { correo }).take(1).uppercase().ifEmpty { "?" }
}

@Composable
fun rememberCuenta(): Cuenta {
    val context = LocalContext.current
    return remember {
        val auth = (context.applicationContext as PuestitoApp).container.authRepository
        Cuenta(auth.nombre.orEmpty(), auth.correo.orEmpty(), auth.fotoUrl)
    }
}

/** Foto de la cuenta en un círculo; si no hay foto, la inicial sobre primaryContainer. */
@Composable
fun Avatar(cuenta: Cuenta, tamano: Dp, modifier: Modifier = Modifier) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.size(tamano).clip(CircleShape)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                cuenta.inicial,
                style = if (tamano >= 64.dp) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (!cuenta.fotoUrl.isNullOrEmpty()) {
                AsyncImage(
                    model = cuenta.fotoUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(tamano).clip(CircleShape)
                )
            }
        }
    }
}

/** Acceso a Perfil en las barras de arriba (donde antes estaba el menú ⋮). */
@Composable
fun FotoPerfil(onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        // Al tocarla, la foto se expande hasta la pantalla Perfil.
        modifier = Modifier.expandirDesde("perfil", CircleShape)
            .then(Modifier.expresivo())
            .semantics { contentDescription = "Perfil" }
    ) {
        Avatar(rememberCuenta(), 36.dp)
    }
}
