package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.util.Dinero

/** Un cliente con fiados pendientes, sumados. */
data class Deudor(
    val clienteId: String,
    val nombre: String,
    /** Lo que todavía debe. */
    val saldo: Double,
    /** Lo que ya abonó de esos fiados (valor − saldo). */
    val abonado: Double,
    /** Cuántos fiados tiene pendientes. */
    val fiados: Int,
    /** Fecha (en segundos) del fiado pendiente más antiguo; null si aún no la puso el servidor. */
    val desdeSegundos: Long?,
)

/**
 * Agrupa los fiados pendientes por cliente, del que más debe al que menos.
 * No cuenta los anulados ni los que ya no tienen saldo.
 */
fun deudores(fiados: List<Fiado>): List<Deudor> =
    fiados
        .filter { !it.anulado && it.estado == EstadoFiado.PENDIENTE && it.saldo > 0 }
        .groupBy { it.clienteID }
        .map { (clienteId, lista) ->
            Deudor(
                clienteId = clienteId,
                nombre = lista.first().clienteNombre,
                saldo = Dinero.sumar(lista.map { it.saldo }),
                abonado = Dinero.sumar(lista.map { Dinero.restar(it.valor, it.saldo) }),
                fiados = lista.size,
                desdeSegundos = lista.mapNotNull { it.fecha?.seconds }.minOrNull(),
            )
        }
        .sortedByDescending { it.saldo }
