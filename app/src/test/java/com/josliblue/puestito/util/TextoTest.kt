package com.josliblue.puestito.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TextoTest {
    @Test
    fun quita_tildes_espacios_y_mayusculas() {
        assertEquals("azucar", " Azúcar ".paraBuscar())
        assertEquals("pina colada", "PIÑA Colada".paraBuscar())
        assertEquals("cafe", "Café".paraBuscar())
    }
}
