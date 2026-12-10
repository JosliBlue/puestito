package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import org.junit.Assert.assertEquals
import org.junit.Test

class DeudoresTest {

    @Test
    fun agrupa_por_cliente_y_ordena_por_lo_que_debe() {
        val lista = deudores(
            listOf(
                Fiado(clienteID = "ana", clienteNombre = "Ana", valor = 50.0, saldo = 15.0),
                Fiado(clienteID = "ana", clienteNombre = "Ana", valor = 20.0, saldo = 20.0),
                Fiado(clienteID = "beto", clienteNombre = "Beto", valor = 80.0, saldo = 80.0),
                Fiado(clienteID = "beto", clienteNombre = "Beto", valor = 30.0, saldo = 0.0, estado = EstadoFiado.PAGADO),
                Fiado(clienteID = "cris", clienteNombre = "Cris", valor = 40.0, saldo = 0.0, anulado = true),
            )
        )
        assertEquals(listOf("beto", "ana"), lista.map { it.clienteId })
        val ana = lista[1]
        assertEquals(35.0, ana.saldo, 0.0)
        assertEquals(35.0, ana.abonado, 0.0)
        assertEquals(2, ana.fiados)
    }
}
