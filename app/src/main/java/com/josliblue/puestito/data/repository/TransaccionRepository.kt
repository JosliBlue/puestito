package com.josliblue.puestito.data.repository

import com.google.firebase.firestore.Query
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.observarLista
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Ventas, compras y gastos. Por ahora solo lee; registrar compras y gastos llega en la Fase 4.
 */
class TransaccionRepository(private val rutas: () -> FirestorePaths) {

    /**
     * Las últimas compras y gastos (sin ventas ni anuladas), de la más nueva a la más vieja.
     * Trae las últimas 30 transacciones y filtra aquí, así no hace falta otro índice en Firestore.
     */
    fun observarGastosRecientes(cantidad: Int = 3): Flow<List<Transaccion>> =
        observarLista(Transaccion::class.java) {
            rutas().transacciones().orderBy("fecha", Query.Direction.DESCENDING).limit(30)
        }.map { lista ->
            lista.filter { (it.tipo == TipoTransaccion.COMPRA || it.tipo == TipoTransaccion.GASTO) && !it.anulada }.take(cantidad)
        }

    /** Transacciones de una sección (sin índice compuesto: solo un filtro de igualdad). */
    fun observarDeSeccion(seccionId: String): Flow<List<Transaccion>> =
        observarLista(Transaccion::class.java) { rutas().transacciones().whereEqualTo("seccionID", seccionId) }

    /** Transacciones de toda una temporada (solo igualdad, sin índices nuevos). */
    fun observarDeTemporada(temporadaId: String): Flow<List<Transaccion>> =
        observarLista(Transaccion::class.java) { rutas().transacciones().whereEqualTo("temporadaID", temporadaId) }
}
