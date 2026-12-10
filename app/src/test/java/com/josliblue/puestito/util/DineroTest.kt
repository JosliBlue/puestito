package com.josliblue.puestito.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DineroTest {

    @Test
    fun redondea_a_dos_decimales_mitad_hacia_arriba() {
        assertEquals(2.35, Dinero.redondear(2.345), 0.0)
        assertEquals(2.34, Dinero.redondear(2.344), 0.0)
        assertEquals(1.01, Dinero.redondear(1.005), 0.0)
        assertEquals(-2.35, Dinero.redondear(-2.345), 0.0)
    }

    @Test
    fun suma_sin_errores_de_coma_flotante() {
        assertEquals(0.3, Dinero.sumar(0.1, 0.2), 0.0)
        assertEquals(10.0, Dinero.sumar(List(100) { 0.1 }), 0.0)
    }

    @Test
    fun resta_multiplica_y_divide() {
        assertEquals(0.1, Dinero.restar(0.3, 0.2), 0.0)
        assertEquals(7.5, Dinero.multiplicar(2.5, 3), 0.0)
        // pack de 24 a 10.00 -> 0.4166... -> 0.42 por unidad
        assertEquals(0.42, Dinero.dividir(10.0, 24), 0.0)
    }

    @Test
    fun costo_por_unidad_con_cuatro_decimales() {
        // pack de 12 a 10.00 -> 0.8333 por unidad (con 2 decimales serían 0.83)
        assertEquals(0.8333, Dinero.dividirCosto(10.0, 12), 0.0)
    }

    @Test
    fun parsea_lo_que_escribe_el_usuario() {
        assertEquals(12.5, Dinero.parsear("12.5")!!, 0.0)
        assertEquals(12.5, Dinero.parsear(" 12,50 ")!!, 0.0)
        assertEquals(3.33, Dinero.parsear("3.333")!!, 0.0)
        assertNull(Dinero.parsear(""))
        assertNull(Dinero.parsear("abc"))
        assertNull(Dinero.parsear("1.2.3"))
    }

    @Test
    fun formatea_como_moneda() {
        assertEquals("$1,234.50", Dinero.formatear(1234.5, Locale.US))
    }

    @Test
    fun la_moneda_es_el_dolar() {
        assertEquals("$1.234,50", 1234.5.comoMoneda())
        assertEquals("$12,50", 12.5.comoMoneda())
        assertEquals("-$3,00", (-3.0).comoMoneda())
        val texto = 12.5.comoMoneda()
        assertTrue(texto.contains("$") && !texto.contains("€"))
    }
}
