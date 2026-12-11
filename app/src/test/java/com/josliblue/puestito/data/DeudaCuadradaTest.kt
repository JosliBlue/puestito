package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.util.Dinero
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Que la deuda cuadre aunque haya residuos de decimales o saldos negativos (dos teléfonos). */
class DeudaCuadradaTest {

    @Test
    fun esCero_con_medio_centavo() {
        assertTrue(Dinero.esCero(0.004))
        assertTrue(Dinero.esCero(-0.004))
        assertTrue(Dinero.esCero(0.0000001))
        assertFalse(Dinero.esCero(0.005))
        assertFalse(Dinero.esCero(-0.01))
    }

    @Test
    fun pagado_se_decide_por_el_saldo_no_por_el_estado() {
        assertTrue(Fiado(saldo = 0.004).pagado)
        assertFalse(Fiado(saldo = 0.005).pagado)
        assertTrue(Fiado(saldo = -0.01).pagado)
        // Aunque el campo estado diga PENDIENTE, sin saldo está pagado.
        assertTrue(Fiado(saldo = 0.0, estado = EstadoFiado.PENDIENTE).pagado)
        // Y con saldo sigue pendiente aunque diga PAGADO.
        assertTrue(Fiado(saldo = 5.0, estado = EstadoFiado.PAGADO).pendiente)
    }

    @Test
    fun deuda_calculada_ignora_anulados_pagados_y_residuos() {
        val fiados = listOf(
            Fiado(id = "a", valor = 10.0, saldo = 10.0),
            Fiado(id = "b", valor = 5.0, saldo = 5.0, anulado = true),
            Fiado(id = "c", valor = 8.0, saldo = 0.0, estado = EstadoFiado.PAGADO),
            Fiado(id = "d", valor = 3.0, saldo = 0.0000001),
            Fiado(id = "e", valor = 4.0, saldo = 2.300000000004),
            Fiado(id = "f", valor = 6.0, saldo = -1.5),
        )
        assertEquals(12.3, deudaCalculada(fiados), 0.0)
        assertEquals(1.5, saldoAFavor(fiados), 0.0)
    }

    @Test
    fun reparto_no_abona_a_saldos_con_residuo() {
        val residuo = Fiado(id = "r", valor = 3.0, saldo = 0.0000001)
        val real = Fiado(id = "a", valor = 30.0, saldo = 30.0)
        val r = repartirAbono(listOf(residuo, real), 10.0)
        assertEquals(listOf("a" to 10.0), r.map { it.first.id to it.second })
    }

    @Test
    fun corrige_solo_los_saldos_descuadrados() {
        val fiados = listOf(
            Fiado(id = "1", clienteID = "ana", valor = 10.0, saldo = 10.0),
            Fiado(id = "2", clienteID = "luis", valor = 4.0, saldo = 4.0),
        )
        val clientes = listOf(
            Cliente(id = "ana", saldoFiado = 10.000000000001), // residuo: no se corrige
            Cliente(id = "luis", saldoFiado = 7.0),            // descuadrado: pasa a 4
            Cliente(id = "eva", saldoFiado = 0.01),            // deuda fantasma: pasa a 0
            Cliente(id = "sin", saldoFiado = 0.0),
        )
        assertEquals(
            listOf("luis" to 4.0, "eva" to 0.0),
            saldosACorregir(clientes, fiados).map { it.first.id to it.second }
        )
    }
}
