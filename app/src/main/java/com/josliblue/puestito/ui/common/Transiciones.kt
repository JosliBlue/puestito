package com.josliblue.puestito.ui.common

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

/*
 * "Expandir desde el botón" (container transform de Material): la tarjeta o el botón que se
 * toca crece hasta convertirse en la pantalla que abre, y al volver se encoge de regreso.
 * Se hace con SharedTransitionLayout + Modifier.sharedBounds (API nativa de Compose): el origen
 * y el destino llevan la misma clave (por ejemplo "nueva-venta" o "producto-{id}").
 * Los tiempos salen solo del motionScheme de Material 3 Expressive del tema.
 */

/** El SharedTransitionLayout que envuelve al NavHost (null fuera de él, por ejemplo en previews). */
val LocalTransicionCompartida = staticCompositionLocalOf<SharedTransitionScope?> { null }

/** La animación de entrada/salida del destino de navegación actual. */
val LocalAlcanceAnimado = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * Marca este elemento como origen o destino de una expansión con la [clave] dada.
 * [forma]: la forma con la que se recorta mientras se transforma (la de la tarjeta de origen).
 * Fuera del NavHost (sin SharedTransitionLayout) o con clave null no hace nada.
 */
@Composable
fun Modifier.expandirDesde(clave: String?, forma: Shape = RoundedCornerShape(24.dp)): Modifier {
    if (clave == null) return this
    val compartida = LocalTransicionCompartida.current ?: return this
    val alcance = LocalAlcanceAnimado.current ?: return this
    // Solo el sistema de movimiento de Material 3 Expressive (sin duraciones propias):
    // los bordes con el "spatial" por defecto y el contenido con el fundido rápido.
    val movimiento = MaterialTheme.motionScheme
    return with(compartida) {
        this@expandirDesde.sharedBounds(
            sharedContentState = rememberSharedContentState(clave),
            animatedVisibilityScope = alcance,
            enter = fadeIn(movimiento.fastEffectsSpec()),
            exit = fadeOut(movimiento.fastEffectsSpec()),
            boundsTransform = BoundsTransform { _, _ -> movimiento.defaultSpatialSpec() },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            clipInOverlayDuringTransition = OverlayClip(forma),
        )
    }
}

/**
 * Igual que `composable(...)` de Navigation, pero deja disponible la animación del destino
 * (para [expandirDesde]) y, si hay [clave], hace que toda la pantalla sea el destino de la
 * expansión: con fondo, para que se vea crecer desde la tarjeta.
 */
fun NavGraphBuilder.pantalla(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    clave: ((NavBackStackEntry) -> String)? = null,
    content: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    composable(route = route, arguments = arguments) { entrada ->
        val alcance = this
        CompositionLocalProvider(LocalAlcanceAnimado provides alcance) {
            val k = clave?.invoke(entrada)
            if (k == null) {
                alcance.content(entrada)
            } else {
                Box(
                    Modifier
                        .fillMaxSize()
                        .expandirDesde(k)
                        .background(MaterialTheme.colorScheme.background)
                ) { alcance.content(entrada) }
            }
        }
    }
}
