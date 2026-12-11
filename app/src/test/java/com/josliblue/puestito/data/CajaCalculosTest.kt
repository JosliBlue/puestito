package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.ResumenSeccion
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import org.junit.Assert.assertEquals
import org.junit.Test

class CajaCalculosTest {

    private fun t(tipo: TipoTransaccion, valor: Double, forma: FormaPago? = null, anulada: Boolean = false) =
        Transaccion(tipo = tipo, valor = valor, formaPago = forma, anulada = anulada)

    @Test
    fun suma_movimientos_sin_anuladas_ni_fiados() {
        val mov = movimientosDe(
            listOf(
                t(TipoTransaccion.COMPRA, 100.0),
                t(TipoTransaccion.GASTO, 20.5),
                t(TipoTransaccion.VENTA, 50.0, FormaPago.EFECTIVO),
                t(TipoTransaccion.VENTA, 30.0, FormaPago.FIADO),
                t(TipoTransaccion.VENTA, 99.0, FormaPago.EFECTIVO, anulada = true),
            ),
            abonosCobrados = 10.0,
        )
        assertEquals(120.5, mov.compras, 0.0)
        assertEquals(60.0, mov.ventas, 0.0)
    }

    @Test
    fun resumen_de_la_seccion() {
        val seccion = Seccion(fondoInicial = 500.0, inventarioInicial = 200.0)
        val r = calcularResumen(
            seccion, MovimientosSeccion(compras = 300.0, ventas = 250.0),
            efectivoContado = 445.0, ahorros = 100.0, inventarioFinal = 260.0, flujoAnterior = 40.0,
        )
        assertEquals(200.0, r.efectivoSobrante, 0.0)
        assertEquals(450.0, r.efectivoFinal, 0.0)
        assertEquals(10.0, r.ganancia, 0.0)       // 250 − 300 + 260 − 200
        assertEquals(-10.0, r.flujoCajaNeto, 0.0) // 40 + 250 − 300
    }

    @Test
    fun la_seccion_siguiente_parte_de_lo_contado_menos_ahorros() {
        val cerrada = Seccion(numero = 1, resumen = ResumenSeccion(efectivoContado = 445.0, ahorros = 100.0, inventarioFinal = 260.0))
        val inicio = inicioSiguienteSeccion(listOf(cerrada), fondoTemporada = 500.0, inventarioTemporada = 200.0)
        assertEquals(InicioSeccion(2, 345.0, 260.0), inicio)
    }

    @Test
    fun sin_secciones_cerradas_usa_lo_de_la_temporada() {
        assertEquals(InicioSeccion(1, 500.0, 200.0), inicioSiguienteSeccion(emptyList(), 500.0, 200.0))
    }

    @Test
    fun un_abono_cuenta_como_ingreso() {
        val mov = movimientosDe(listOf(Transaccion(tipo = TipoTransaccion.ABONO, valor = 15.0)))
        assertEquals(15.0, mov.ventas, 0.0)
        assertEquals(0.0, mov.compras, 0.0)
    }
}
