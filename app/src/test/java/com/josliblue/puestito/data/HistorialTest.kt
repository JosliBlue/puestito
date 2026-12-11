package com.josliblue.puestito.data

import com.google.firebase.Timestamp
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import org.junit.Assert.assertEquals
import org.junit.Test

class HistorialTest {

    private fun t(id: String, tipo: TipoTransaccion, sec: String, seg: Long?, valor: Double, anulada: Boolean = false) =
        Transaccion(id = id, seccionID = sec, tipo = tipo, valor = valor, anulada = anulada, fecha = seg?.let { Timestamp(it, 0) })

    private val lista = listOf(
        t("v1", TipoTransaccion.VENTA, "s1", 100, 10.0),
        t("v2", TipoTransaccion.VENTA, "s2", 300, 5.5),
        t("v3", TipoTransaccion.VENTA, "s2", 200, 99.0, anulada = true),
        t("v4", TipoTransaccion.VENTA, "s2", null, 1.0),      // sin fecha aún: va primero
        t("c1", TipoTransaccion.COMPRA, "s1", 150, 40.0),
        t("g1", TipoTransaccion.GASTO, "s2", 250, 3.0),
        t("a1", TipoTransaccion.ABONO, "s1", 120, 7.25),
    )

    @Test
    fun filtra_por_tipo_y_seccion_del_mas_nuevo_al_mas_viejo() {
        assertEquals(listOf("v4", "v2", "v3", "v1"), filtrarHistorial(lista, TipoHistorial.VENTAS).map { it.id })
        assertEquals(listOf("v4", "v2", "v3"), filtrarHistorial(lista, TipoHistorial.VENTAS, "s2").map { it.id })
        assertEquals(listOf("g1", "c1"), filtrarHistorial(lista, TipoHistorial.GASTOS).map { it.id })
        assertEquals(listOf("a1"), filtrarHistorial(lista, TipoHistorial.ABONOS).map { it.id })
        assertEquals(emptyList<String>(), filtrarHistorial(lista, TipoHistorial.ABONOS, "s2").map { it.id })
    }

    @Test
    fun el_total_no_suma_las_anuladas() {
        assertEquals(16.5, totalHistorial(filtrarHistorial(lista, TipoHistorial.VENTAS)), 0.0)
        assertEquals(43.0, totalHistorial(filtrarHistorial(lista, TipoHistorial.GASTOS)), 0.0)
    }
}
