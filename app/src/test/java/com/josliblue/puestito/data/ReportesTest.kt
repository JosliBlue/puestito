package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.ItemTransaccion
import com.josliblue.puestito.data.model.ResumenSeccion
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportesTest {

    private val s1 = Seccion(id = "s1", numero = 1, resumen = ResumenSeccion(
        compras = 300.0, ventas = 250.0, efectivoContado = 450.0, ahorros = 100.0,
        inventarioFinal = 260.0, ganancia = 10.0, flujoCajaNeto = -50.0,
    ))
    private val s2 = Seccion(id = "s2", numero = 2, resumen = ResumenSeccion(
        compras = 100.0, ventas = 400.0, efectivoContado = 650.0, ahorros = 200.0,
        inventarioFinal = 150.0, ganancia = 190.0, flujoCajaNeto = 250.0,
    ))

    @Test
    fun puntos_con_la_seccion_abierta_al_final() {
        val abierta = Seccion(id = "s3", numero = 3)
        val p = puntosSecciones(listOf(s2, s1, abierta), abierta, MovimientosSeccion(compras = 50.0, ventas = 120.0))
        assertEquals(listOf(1, 2, 3), p.map { it.numero })
        assertEquals(320.0, p[2].flujo, 0.0) // 250 + 120 − 50
        assertEquals(70.0, p[2].neto, 0.0)
        assertEquals(true, p[2].enCurso)
    }

    @Test
    fun cierre_de_temporada() {
        val c = cierreTemporada(listOf(s1, s2))!!
        assertEquals(450.0, c.fondoFinal, 0.0)     // 650 − 200
        assertEquals(300.0, c.ahorros, 0.0)
        assertEquals(150.0, c.inventarioFinal, 0.0)
        assertEquals(200.0, c.ganancia, 0.0)
        // Empezó con 500 de fondo y 200 de inventario: 450 + 300 + 150 − 700 = 200.
        assertEquals(200.0, c.crecimiento(Temporada(fondoInicial = 500.0, inventarioInicial = 200.0)), 0.0)
        assertNull(cierreTemporada(listOf(Seccion(numero = 1))))
    }

    @Test
    fun productos_mas_vendidos_con_margen() {
        fun venta(vararg items: ItemTransaccion, anulada: Boolean = false) =
            Transaccion(tipo = TipoTransaccion.VENTA, items = items.toList(), anulada = anulada)
        val lista = ventasPorProducto(
            listOf(
                venta(ItemTransaccion(productoID = "g", nombre = "Gaseosa", unidades = 3, subtotal = 7.5)),
                venta(ItemTransaccion(productoID = "g", nombre = "Gaseosa", unidades = 2, subtotal = 5.0),
                      ItemTransaccion(productoID = "c", nombre = "Galleta", unidades = 1, subtotal = 0.7)),
                venta(ItemTransaccion(productoID = "c", nombre = "Galleta", unidades = 50, subtotal = 35.0), anulada = true),
            ),
            costos = mapOf("g" to 1.5),
        )
        assertEquals(listOf("g", "c"), lista.map { it.productoId })
        assertEquals(5, lista[0].unidades)
        assertEquals(12.5, lista[0].ingresos, 0.0)
        assertEquals(5.0, lista[0].margen, 0.0) // 12.5 − 5 × 1.5
        assertEquals(40.0, lista[0].margenPorcentaje!!, 0.001)
    }

    @Test
    fun variacion() {
        assertEquals(50.0, variacionPorcentual(200.0, 300.0)!!, 0.0)
        assertNull(variacionPorcentual(0.0, 10.0))
    }
}
