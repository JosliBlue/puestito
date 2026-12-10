package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.Producto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComprasTest {

    private val gaseosa = Producto(id = "g", nombre = "Gaseosa")
    private val galleta = Producto(id = "c", nombre = "Galleta")

    @Test
    fun unidades_y_total() {
        val lineas = listOf(
            LineaCompra(gaseosa, Presentacion.PACK, cantidadEnPack = 12, cantidad = 2, valorCompra = 10.0),
            LineaCompra(galleta, Presentacion.UNIDAD, cantidadEnPack = 99, cantidad = 5, valorCompra = 0.4),
        )
        assertEquals(24, lineas[0].unidades)
        assertEquals(5, lineas[1].unidades) // en UNIDAD el pack siempre es 1
        assertEquals(22.0, totalCompra(lineas), 0.0)
        assertEquals("2 pack ×12 Gaseosa, 5 Galleta", descripcionCompra(lineas))
        assertEquals(24, itemsDeCompra(lineas)[0].unidades)
    }

    @Test
    fun actualiza_el_precio_de_esa_tienda_o_crea_uno() {
        val precios = listOf(
            Precio(id = "p1", tiendaID = "t1", presentacion = Presentacion.PACK, cantidadEnPack = 12, valorCompra = 9.0),
            Precio(id = "p2", tiendaID = "t2", presentacion = Presentacion.PACK, cantidadEnPack = 12, valorCompra = 9.5),
        )
        val linea = LineaCompra(gaseosa, Presentacion.PACK, 12, 1, 10.0)

        val (lista, precio) = preciosDespuesDeComprar(precios, "t1", linea, idNuevo = "nuevo")
        assertEquals("p1", precio.id)
        assertEquals(10.0, lista.first { it.id == "p1" }.valorCompra, 0.0)
        assertEquals(2, lista.size)

        val (lista2, precio2) = preciosDespuesDeComprar(precios, "t3", linea, idNuevo = "nuevo")
        assertEquals("nuevo", precio2.id)
        assertEquals(3, lista2.size)
        assertNull(buscarPrecio(precios, "t3", Presentacion.PACK, 12))
    }
}
