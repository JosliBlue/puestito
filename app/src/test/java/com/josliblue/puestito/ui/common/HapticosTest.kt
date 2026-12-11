package com.josliblue.puestito.ui.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticosTest {

    @Test
    fun los_avisos_de_exito_vibran_como_confirmacion() {
        assertTrue(esMensajeDeExito("Venta registrada: $12,50"))
        assertTrue(esMensajeDeExito("Compra anulada. El stock bajó otra vez."))
        assertTrue(esMensajeDeExito("Abono de $5,00 registrado."))
        assertTrue(esMensajeDeExito("Cliente guardado."))
        assertTrue(esMensajeDeExito("Cliente desactivado. Ya no sale al vender."))
    }

    @Test
    fun los_avisos_de_error_vibran_como_rechazo() {
        assertFalse(esMensajeDeExito("No se pudo guardar."))
        assertFalse(esMensajeDeExito("Revisa el fondo inicial: debe ser un número de 0 o más."))
        assertFalse(esMensajeDeExito("Para fiar, elige un cliente."))
        assertFalse(esMensajeDeExito("Escribe el nombre del producto."))
        assertFalse(esMensajeDeExito("Abre una sección en Caja chica para poder vender."))
    }
}
