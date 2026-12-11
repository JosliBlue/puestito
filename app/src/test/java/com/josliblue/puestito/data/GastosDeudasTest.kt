package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import org.junit.Assert.assertEquals
import org.junit.Test

class GastosDeudasTest {

    @Test
    fun gastos_del_resumen_y_deudas_vendidas_al_fiado_por_seccion() {
        val secciones = listOf(Seccion(id = "s1", numero = 1), Seccion(id = "s2", numero = 2))
        val puntos = listOf(
            PuntoSeccion(2, ventas = 0.0, compras = 30.0, flujo = 0.0, enCurso = true),
            PuntoSeccion(1, ventas = 0.0, compras = 120.0, flujo = 0.0, enCurso = false),
        )
        fun venta(sec: String, valor: Double, forma: FormaPago, anulada: Boolean = false) =
            Transaccion(seccionID = sec, tipo = TipoTransaccion.VENTA, valor = valor, formaPago = forma, anulada = anulada)
        val transacciones = listOf(
            venta("s1", 10.0, FormaPago.FIADO),
            venta("s1", 5.5, FormaPago.FIADO),
            venta("s1", 99.0, FormaPago.EFECTIVO),           // en efectivo: no es deuda
            venta("s1", 40.0, FormaPago.FIADO, anulada = true), // anulada: no cuenta
            venta("s2", 7.25, FormaPago.FIADO),
            Transaccion(seccionID = "s2", tipo = TipoTransaccion.ABONO, valor = 7.25), // un abono no baja la deuda vendida
        )
        assertEquals(
            listOf(GastosDeudasSeccion(1, 120.0, 15.5), GastosDeudasSeccion(2, 30.0, 7.25)),
            gastosYDeudasPorSeccion(puntos, secciones, transacciones)
        )
    }
}
