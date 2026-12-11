package com.josliblue.puestito.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Ajustes locales de la app (se guardan en el teléfono), editables desde Perfil. */
class Preferencias(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    private val _mostrarInactivos = MutableStateFlow(prefs.getBoolean(MOSTRAR_INACTIVOS, false))

    /** Si Inventario muestra también los productos desactivados. */
    val mostrarInactivos: StateFlow<Boolean> = _mostrarInactivos.asStateFlow()

    fun cambiarMostrarInactivos(mostrar: Boolean) {
        _mostrarInactivos.value = mostrar
        prefs.edit { putBoolean(MOSTRAR_INACTIVOS, mostrar) }
    }

    private companion object {
        const val MOSTRAR_INACTIVOS = "mostrar_inactivos"
    }
}
