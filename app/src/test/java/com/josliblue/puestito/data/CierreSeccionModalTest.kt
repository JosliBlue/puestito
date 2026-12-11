package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Seccion
import org.junit.Assert.assertEquals
import org.junit.Test

class CierreSeccionModalTest {

    @Test
    fun fondo_de_la_proxima_seccion_es_el_efectivo_real() {
        // sobrante + ventas − ahorros (el flujo NO se suma).
        assertEquals(200.0, fondoSiguienteSeccion(50.0, 250.0, 100.0), 0.0)
        assertEquals(150.0, fondoSiguienteSeccion(50.0, 300.0, 200.0), 0.0)
        assertEquals(0.3, fondoSiguienteSeccion(0.1, 0.2, 0.0), 0.0)
    }

    @Test
    fun el_flujo_se_recalcula_hasta_que_se_edita_a_mano() {
        assertEquals("-200.00", flujoAlCambiar(0.0, "450", "250", "0.00", editadoAMano = false))
        assertEquals("120.00", flujoAlCambiar(0.0, "450", "250", "120.00", editadoAMano = true))
        assertEquals("5.00", flujoAlCambiar(0.0, "450", "", "5.00", editadoAMano = false))
        // El flujo editado es el que se guarda.
        val r = resumenDesdeModal(Seccion(), ValoresCierreSeccion(450.0, 50.0, 250.0, 0.0, 0.0, flujoCajaNeto = 120.0), 0.0)
        assertEquals(120.0, r.flujoCajaNeto, 0.0)
    }

    /**
     * Las 4 secciones del Excel de juan (hoja 1, columnas C a F), con los mismos compras, ventas,
     * ahorros e inventario final. Nota: la fórmula del Excel (D4) sumaba el flujo de caja neto al
     * fondo cuando era ≥ 0; juan eligió el efectivo real (sobrante + ventas − ahorros), por eso la
     * sección 4 empieza con 150 y no con 300 como en el Excel. El flujo sí da igual que el Excel.
     */
    @Test
    fun las_cuatro_secciones_del_excel() {
        data class Fila(val compras: Double, val ventas: Double, val ahorros: Double, val invFinal: Double)
        val filas = listOf(Fila(450.0, 250.0, 100.0, 10.0), Fila(50.0, 150.0, 200.0, 20.0), Fila(50.0, 300.0, 200.0, 5.0), Fila(200.0, 350.0, 100.0, 20.0))
        val secciones = mutableListOf<Seccion>()
        val fondos = mutableListOf<Double>()
        val flujos = mutableListOf<Double>()
        filas.forEachIndexed { n, f ->
            val inicio = inicioSiguienteSeccion(secciones, fondoTemporada = 500.0, inventarioTemporada = 0.0)
            fondos += inicio.fondoInicial
            val seccion = Seccion(numero = n + 1, fondoInicial = inicio.fondoInicial, inventarioInicial = inicio.inventarioInicial)
            val sobrante = com.josliblue.puestito.util.Dinero.restar(inicio.fondoInicial, f.compras)
            val r = resumenDesdeModal(seccion, ValoresCierreSeccion(f.compras, sobrante, f.ventas, f.ahorros, f.invFinal), flujoAnterior(secciones))
            flujos += r.flujoCajaNeto
            secciones += seccion.copy(resumen = r)
        }
        assertEquals(listOf(500.0, 200.0, 100.0, 150.0), fondos)       // fila 4 (Excel: 300 en la sección 4)
        assertEquals(listOf(-200.0, -100.0, 150.0, 300.0), flujos)     // fila 15
        assertEquals(InicioSeccion(5, 200.0, 20.0), inicioSiguienteSeccion(secciones, 500.0, 0.0))
    }

    @Test
    fun el_sobrante_se_recalcula_hasta_que_se_edita_a_mano() {
        assertEquals("60.00", sobranteAlCambiarCompras(100.0, "40", "70.00", editadoAMano = false))
        assertEquals("75.00", sobranteAlCambiarCompras(100.0, "40", "75.00", editadoAMano = true))
        // Compras escrita a medias: no se toca.
        assertEquals("70.00", sobranteAlCambiarCompras(100.0, "4.0.", "70.00", editadoAMano = false))
    }

    @Test
    fun resumen_con_los_valores_del_modal() {
        val seccion = Seccion(fondoInicial = 100.0, inventarioInicial = 200.0)
        val r = resumenDesdeModal(seccion, ValoresCierreSeccion(compras = 60.0, efectivoSobrante = 40.0, ventas = 150.0, ahorros = 50.0, inventarioFinal = 180.0), flujoAnterior = 10.0)
        assertEquals(190.0, r.efectivoFinal, 0.0)
        assertEquals(190.0, r.efectivoContado, 0.0)
        assertEquals(70.0, r.ganancia, 0.0)          // 150 − 60 + 180 − 200
        assertEquals(100.0, r.flujoCajaNeto, 0.0)    // 10 + 150 − 60
        // La sección siguiente arranca con sobrante + ventas − ahorros.
        val siguiente = inicioSiguienteSeccion(listOf(seccion.copy(numero = 1, resumen = r)), 0.0, 0.0)
        assertEquals(fondoSiguienteSeccion(40.0, 150.0, 50.0), siguiente.fondoInicial, 0.0)
        assertEquals(180.0, siguiente.inventarioInicial, 0.0)
    }
}
