package com.josliblue.puestito.data.repository

import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.data.observarLista
import kotlinx.coroutines.flow.Flow

/** Fiados. Por ahora solo lectura; los abonos llegan en la Fase 5. */
class FiadoRepository(private val rutas: () -> FirestorePaths) {

    /** Fiados con estado PENDIENTE (incluye anulados; se filtran en [com.josliblue.puestito.data.deudores]). */
    fun observarPendientes(): Flow<List<Fiado>> =
        observarLista(Fiado::class.java) {
            rutas().fiados().whereEqualTo("estado", EstadoFiado.PENDIENTE.name)
        }
}
