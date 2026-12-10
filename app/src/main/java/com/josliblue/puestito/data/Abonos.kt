package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.util.Dinero

/**
 * Reparte un pago del cliente entre sus fiados pendientes, del más antiguo al más nuevo.
 * Ejemplo: debe 30 (antiguo) + 50 y paga 40 → 30 al primero (queda PAGADO) y 10 al segundo.
 * @return cada fiado con lo que se le abona. Si el pago supera la deuda, el sobrante no se reparte.
 */
fun repartirAbono(fiados: List<Fiado>, monto: Double): List<Pair<Fiado, Double>> {
    var resta = Dinero.redondear(monto)
    val pendientes = fiados
        .filter { !it.anulado && it.estado == EstadoFiado.PENDIENTE && it.saldo > 0 }
        .sortedBy { it.fecha?.seconds ?: Long.MAX_VALUE }
    val reparto = mutableListOf<Pair<Fiado, Double>>()
    for (f in pendientes) {
        if (resta <= 0) break
        val parte = minOf(resta, f.saldo)
        reparto += f to Dinero.redondear(parte)
        resta = Dinero.restar(resta, parte)
    }
    return reparto
}

/** Saldo pendiente total de una lista de fiados (sin anulados ni pagados). */
fun saldoPendiente(fiados: List<Fiado>): Double =
    Dinero.sumar(fiados.filter { !it.anulado && it.estado == EstadoFiado.PENDIENTE }.map { it.saldo })

/** El saldo y el estado de un fiado después de abonarle [valor]. */
fun despuesDeAbonar(fiado: Fiado, valor: Double): Pair<Double, EstadoFiado> {
    val saldo = Dinero.restar(fiado.saldo, valor).coerceAtLeast(0.0)
    return saldo to if (saldo <= 0.0) EstadoFiado.PAGADO else EstadoFiado.PENDIENTE
}
