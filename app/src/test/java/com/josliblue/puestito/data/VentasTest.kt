package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import org.junit.Assert.assertEquals
import org.junit.Test

class VentasTest {

    private val gaseosa = Producto(id = "g", nombre = "Gaseosa", precioVentaUnitario = 2.5, stock = 3)
    private val galleta = Producto(id = "c", nombre = "Galleta", precioVentaUnitario = 0.7, stock = 10)
    private val tecito = Producto(id = "t", nombre = "Té", precioVentaUnitario = 1.0, stockeable = false)

    @Test
    fun total_e_items() {
        val lineas = listOf(LineaVenta(gaseosa, 2), LineaVenta(galleta, 3), LineaVenta(tecito, 0))
        assertEquals(7.1, totalVenta(lineas), 0.0)
        val items = itemsDeVenta(lineas)
        assertEquals(2, items.size)
        assertEquals(2.1, items[1].subtotal, 0.0)
        assertEquals(3, items[1].unidades)
    }

    @Test
    fun avisa_cuando_no_alcanza_el_stock() {
        val lineas = listOf(LineaVenta(gaseosa, 4), LineaVenta(galleta, 10), LineaVenta(tecito, 50))
        assertEquals(listOf("g"), sinStockSuficiente(lineas).map { it.producto.id })
    }

    @Test
    fun descripcion_corta() {
        assertEquals("2 × Gaseosa, 1 × Galleta", descripcionVenta(listOf(LineaVenta(gaseosa, 2), LineaVenta(galleta, 1))))
    }

    @Test
    fun totales_sin_anuladas() {
        val t = totalesVentas(
            listOf(
                Transaccion(tipo = TipoTransaccion.VENTA, valor = 10.0, formaPago = FormaPago.EFECTIVO),
                Transaccion(tipo = TipoTransaccion.VENTA, valor = 5.5, formaPago = FormaPago.FIADO),
                Transaccion(tipo = TipoTransaccion.VENTA, valor = 99.0, formaPago = FormaPago.EFECTIVO, anulada = true),
                Transaccion(tipo = TipoTransaccion.COMPRA, valor = 50.0),
            )
        )
        assertEquals(TotalesVentas(efectivo = 10.0, fiado = 5.5, cantidad = 2), t)
        assertEquals(15.5, t.total, 0.0)
    }
}
