package com.josliblue.puestito.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PublicIdCloudinaryTest {
    private val base = "https://res.cloudinary.com/dy6iqj605/image/upload"
    private val id = "puestito/uid123/productos/abc123"

    @Test
    fun con_version() {
        assertEquals(id, publicIdCloudinary("$base/v1712345678/$id.jpg"))
    }

    @Test
    fun sin_version() {
        assertEquals(id, publicIdCloudinary("$base/$id.jpg"))
    }

    @Test
    fun con_transformaciones_con_y_sin_version() {
        assertEquals(id, publicIdCloudinary("$base/f_auto,q_auto,c_fill,w_400,h_400/v1712/$id.webp"))
        assertEquals(id, publicIdCloudinary("$base/f_auto,q_auto,c_fill,w_400,h_400/$id.webp"))
        assertEquals(id, publicIdCloudinary(miniaturaCloudinary("$base/v99/$id.png")))
    }

    @Test
    fun carpeta_y_url_que_no_es_de_cloudinary() {
        assertEquals("puestito/uid123/productos", carpetaDePublicId(id))
        assertNull(publicIdCloudinary("https://ejemplo.com/foto.jpg"))
    }
}
