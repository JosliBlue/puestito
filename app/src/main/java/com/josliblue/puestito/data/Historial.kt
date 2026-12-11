package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.util.Dinero

/** Pestañas del historial de Perfil. */
enum class TipoHistorial(val titulo: String) {
    VENTAS("Ventas"),
    GASTOS("Gastos"),
    ABONOS("Abonos");

    fun incluye(tipo: TipoTransaccion): Boolean = when (this) {
        VENTAS -> tipo == TipoTransaccion.VENTA
        GASTOS -> tipo == TipoTransaccion.COMPRA || tipo == TipoTransaccion.GASTO
        ABONOS -> tipo == TipoTransaccion.ABONO
    }
}

/**
 * Movimientos de un [tipo], opcionalmente de una sola sección, del más nuevo al más viejo.
 * Los que todavía no tienen fecha (recién escritos sin conexión) van primero. Incluye las anuladas.
 * @param seccionId null = todas las secciones.
 */
fun filtrarHistorial(transacciones: List<Transaccion>, tipo: TipoHistorial, seccionId: String? = null): List<Transaccion> =
    transacciones
        .filter { tipo.incluye(it.tipo) && (seccionId == null || it.seccionID == seccionId) }
        .sortedWith(compareByDescending<Transaccion> { it.fecha?.seconds ?: Long.MAX_VALUE }.thenByDescending { it.fecha?.nanoseconds ?: 0 })

/** Total de los movimientos, sin las anuladas. */
fun totalHistorial(movimientos: List<Transaccion>): Double =
    Dinero.sumar(movimientos.filter { !it.anulada }.map { it.valor })
