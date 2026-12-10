package com.josliblue.puestito.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Vibraciones cortas (háptica) para las acciones importantes.
 * Android solo vibra si el teléfono tiene activada la "vibración al tocar".
 */
class Hapticos(private val h: HapticFeedback) {
    /** Toque suave: botones secundarios (−, cancelar). */
    fun toque() = h.performHapticFeedback(HapticFeedbackType.ContextClick)

    /** Tic muy corto: sumar un producto, repetido muchas veces. */
    fun sumar() = h.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)

    /** Tic de selección: chips, segmented buttons, pestañas. */
    fun seleccionar() = h.performHapticFeedback(HapticFeedbackType.SegmentTick)

    /** Pulsación larga: quitar del carrito, eliminar o anular. */
    fun largo() = h.performHapticFeedback(HapticFeedbackType.LongPress)

    /** Acción completada: vender, guardar, cerrar semana… */
    fun confirmar() = h.performHapticFeedback(HapticFeedbackType.Confirm)

    /** Algo no se pudo hacer o falta algo. */
    fun rechazar() = h.performHapticFeedback(HapticFeedbackType.Reject)

    /** El gesto de deslizar para recargar pasó el umbral. */
    fun umbral() = h.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)

    /**
     * Vibra según el aviso del snackbar: "registrado/anulado/guardado" → confirmar();
     * cualquier otro aviso ("No se pudo…", "Revisa…", "Escribe…", "Abre una semana…") → rechazar().
     */
    fun segunMensaje(texto: String) {
        if (esMensajeDeExito(texto)) confirmar() else rechazar()
    }
}

/** Los avisos de éxito de la app dicen "registrada", "anulado", "guardado", "desactivado", etc. */
fun esMensajeDeExito(texto: String): Boolean {
    val t = texto.lowercase()
    return listOf("registrad", "anulad", "guardad", "activad").any { it in t }
}

@Composable
fun rememberHapticos(): Hapticos {
    val h = LocalHapticFeedback.current
    return remember(h) { Hapticos(h) }
}
