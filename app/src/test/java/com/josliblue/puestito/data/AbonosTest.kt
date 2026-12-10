package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import org.junit.Assert.assertEquals
import org.junit.Test

class AbonosTest {

    private val viejo = Fiado(id = "a", valor = 30.0, saldo = 30.0)
    private val nuevo = Fiado(id = "b", valor = 50.0, saldo = 50.0)

    @Test
    fun reparte_del_mas_antiguo_al_mas_nuevo() {
        // Sin fecha del servidor, se respeta el orden de la lista.
        val r = repartirAbono(listOf(viejo, nuevo), 40.0)
        assertEquals(listOf("a" to 30.0, "b" to 10.0), r.map { it.first.id to it.second })
    }

    @Test
    fun no_reparte_mas_de_lo_que_se_debe_ni_a_anulados() {
        val anulado = Fiado(id = "x", valor = 20.0, saldo = 20.0, anulado = true)
        val r = repartirAbono(listOf(anulado, viejo), 100.0)
        assertEquals(listOf("a" to 30.0), r.map { it.first.id to it.second })
        assertEquals(30.0, saldoPendiente(listOf(anulado, viejo)), 0.0)
    }

    @Test
    fun pasa_a_pagado_cuando_el_saldo_llega_a_cero() {
        assertEquals(20.0 to EstadoFiado.PENDIENTE, despuesDeAbonar(nuevo, 30.0))
        assertEquals(0.0 to EstadoFiado.PAGADO, despuesDeAbonar(viejo, 30.0))
    }
}
