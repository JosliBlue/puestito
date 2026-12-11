package com.josliblue.puestito.data.repository

import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.observarLista
import kotlinx.coroutines.flow.Flow

/**
 * Ventas, compras y gastos. Por ahora solo lee; registrar compras y gastos llega en la Fase 4.
 */
class TransaccionRepository(private val rutas: () -> FirestorePaths) {

    /** Transacciones de una sección (sin índice compuesto: solo un filtro de igualdad). */
    fun observarDeSeccion(seccionId: String): Flow<List<Transaccion>> =
        observarLista(Transaccion::class.java) { rutas().transacciones().whereEqualTo("seccionID", seccionId) }

    /** Transacciones de toda una temporada (solo igualdad, sin índices nuevos). */
    fun observarDeTemporada(temporadaId: String): Flow<List<Transaccion>> =
        observarLista(Transaccion::class.java) { rutas().transacciones().whereEqualTo("temporadaID", temporadaId) }
}
