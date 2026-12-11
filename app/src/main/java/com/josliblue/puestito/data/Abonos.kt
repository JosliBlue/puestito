package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.util.Dinero

/*
 * Regla de verdad de un fiado: su SALDO (no el campo estado).
 * El saldo se baja con FieldValue.increment, así dos teléfonos no se pisan; el campo estado
 * es solo una ayuda (y sirve para la consulta de pendientes).
 */

/** Pagado: el saldo es cero (o negativo si dos teléfonos cobraron de más). */
val Fiado.pagado: Boolean get() = Dinero.esCero(saldo) || saldo < 0

/** Pendiente: no anulado y con saldo por cobrar. */
val Fiado.pendiente: Boolean get() = !anulado && !pagado

/**
 * Reparte un pago del cliente entre sus fiados pendientes, del más antiguo al más nuevo.
 * Ejemplo: debe 30 (antiguo) + 50 y paga 40 → 30 al primero (queda PAGADO) y 10 al segundo.
 * @return cada fiado con lo que se le abona. Si el pago supera la deuda, el sobrante no se reparte.
 */
fun repartirAbono(fiados: List<Fiado>, monto: Double): List<Pair<Fiado, Double>> {
    var resta = Dinero.redondear(monto)
    val pendientes = fiados
        .filter { it.pendiente }
        .sortedBy { it.fecha?.seconds ?: Long.MAX_VALUE }
    val reparto = mutableListOf<Pair<Fiado, Double>>()
    for (f in pendientes) {
        if (Dinero.esCero(resta) || resta < 0) break
        val parte = Dinero.redondear(minOf(resta, f.saldo))
        reparto += f to parte
        resta = Dinero.restar(resta, parte)
    }
    return reparto
}

/** Lo que de verdad debe: suma de saldos de los fiados no anulados y no pagados, a 2 decimales. */
fun deudaCalculada(fiados: List<Fiado>): Double =
    Dinero.sumar(fiados.filter { it.pendiente }.map { it.saldo })

/** Igual que [deudaCalculada] (nombre anterior). */
fun saldoPendiente(fiados: List<Fiado>): Double = deudaCalculada(fiados)

/**
 * Saldo a favor del cliente: solo aparece si dos teléfonos cobraron el mismo fiado a la vez
 * y el saldo quedó negativo. Se muestra en vez de esconderlo; no cuenta como deuda.
 */
fun saldoAFavor(fiados: List<Fiado>): Double =
    Dinero.sumar(fiados.filter { !it.anulado && it.saldo < 0 && !Dinero.esCero(it.saldo) }.map { -it.saldo })

/** El saldo y el estado de un fiado después de abonarle [valor] (según el saldo que se conoce). */
fun despuesDeAbonar(fiado: Fiado, valor: Double): Pair<Double, EstadoFiado> {
    val saldo = Dinero.restar(fiado.saldo, valor)
    return if (Dinero.esCero(saldo) || saldo < 0) 0.0 to EstadoFiado.PAGADO else saldo to EstadoFiado.PENDIENTE
}

/** Deuda de cada cliente (clienteId → deuda), calculada desde sus fiados. */
fun deudaPorCliente(fiados: List<Fiado>): Map<String, Double> =
    fiados.filter { it.pendiente }.groupBy { it.clienteID }.mapValues { (_, l) -> deudaCalculada(l) }

/**
 * Clientes cuyo saldoFiado guardado no coincide con la deuda calculada desde sus fiados
 * (diferencia de medio centavo o más): cliente → valor correcto.
 */
fun saldosACorregir(clientes: List<Cliente>, fiados: List<Fiado>): List<Pair<Cliente, Double>> {
    val deudas = deudaPorCliente(fiados)
    return clientes.mapNotNull { c ->
        val correcto = deudas[c.id] ?: 0.0
        if (Dinero.esCero(Dinero.restar(c.saldoFiado, correcto))) null else c to correcto
    }
}
