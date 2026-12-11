package com.josliblue.puestito.ui.common

import androidx.compose.runtime.Composable

/**
 * Vibraciones que avisan el RESULTADO de una acción (listo, error, mantener presionado, recargar).
 * La vibración al tocar cualquier elemento la ponen IndicacionExpressive y Modifier.expresivo().
 * Usa Vibracion (fuerza ajustable en Vibracion.kt). Si la "vibración al tocar" del teléfono está apagada, no vibra.
 */
class Hapticos(private val v: Vibracion) {
    /** Pulsación larga: quitar del carrito, eliminar o anular. */
    fun largo() = v.largo()

    /** Acción completada: vender, guardar, cerrar sección… */
    fun confirmar() = v.confirmar()

    /** Algo no se pudo hacer o falta algo. */
    fun rechazar() = v.rechazar()

    /** El gesto de deslizar para recargar pasó el umbral. */
    fun umbral() = v.umbral()

    /**
     * Vibra según el aviso del snackbar: "registrado/anulado/guardado" → confirmar();
     * cualquier otro aviso ("No se pudo…", "Revisa…", "Escribe…", "Abre una sección…") → rechazar().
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
fun rememberHapticos(): Hapticos = Hapticos(rememberVibracion())
