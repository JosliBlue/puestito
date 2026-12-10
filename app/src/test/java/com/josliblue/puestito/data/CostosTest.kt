package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CostosTest {

    private val packMayorista = Precio(id = "a", tiendaID = "mayorista", presentacion = Presentacion.PACK, cantidadEnPack = 24, valorCompra = 10.0)
    private val unidadBarrio = Precio(id = "b", tiendaID = "barrio", presentacion = Presentacion.UNIDAD, cantidadEnPack = 1, valorCompra = 0.50)

    @Test
    fun costo_por_unidad_divide_el_pack() {
        assertEquals(0.4167, costoPorUnidad(packMayorista), 0.0)
        assertEquals(0.5, costoPorUnidad(unidadBarrio), 0.0)
    }

    @Test
    fun mejor_precio_es_el_mas_barato_por_unidad() {
        assertEquals("mayorista", mejorPrecio(listOf(unidadBarrio, packMayorista))?.tiendaID)
        assertNull(mejorPrecio(emptyList()))
    }
}
