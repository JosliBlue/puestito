package com.josliblue.puestito.data.fotos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FotosTest {

    @Test
    fun nombre_unico_del_trabajo_por_item() {
        assertEquals("foto-producto-abc123", nombreTrabajoFoto(TipoItemFoto.PRODUCTO, "abc123"))
    }

    @Test
    fun que_anotar_en_el_historial() {
        val a = "https://res.cloudinary.com/x/image/upload/v1/puestito/u/productos/a.jpg"
        val b = "https://res.cloudinary.com/x/image/upload/v2/puestito/u/productos/b.jpg"
        assertEquals(MotivoFoto.REEMPLAZADA, motivoAlCambiarFoto(a, b))
        assertEquals(MotivoFoto.ELIMINADA, motivoAlCambiarFoto(a, ""))
        assertNull(motivoAlCambiarFoto("", b))   // no había foto
        assertNull(motivoAlCambiarFoto(a, a))    // no cambió
        assertNull(motivoAlCambiarFoto("", ""))
    }

    @Test
    fun clave_del_archivo_pendiente() {
        assertEquals("producto__abc", FotosPendientes.claveItem(TipoItemFoto.PRODUCTO, "abc"))
        assertEquals("producto__abc", FotosPendientes.claveDeArchivo("producto__abc__1b2c-uuid.jpg"))
        assertNull(FotosPendientes.claveDeArchivo("borrador-1b2c.jpg"))
    }
}
