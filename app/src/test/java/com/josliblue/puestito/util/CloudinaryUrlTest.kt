package com.josliblue.puestito.util

import org.junit.Assert.assertEquals
import org.junit.Test

class CloudinaryUrlTest {
    @Test
    fun agrega_la_transformacion_despues_de_upload() {
        assertEquals(
            "https://res.cloudinary.com/demo/image/upload/f_auto,q_auto,c_fill,w_400,h_400/v1/puestito/abc.jpg",
            miniaturaCloudinary("https://res.cloudinary.com/demo/image/upload/v1/puestito/abc.jpg")
        )
    }

    @Test
    fun deja_igual_las_urls_que_no_son_de_cloudinary() {
        assertEquals("https://ejemplo.com/foto.jpg", miniaturaCloudinary("https://ejemplo.com/foto.jpg"))
    }

    @Test
    fun arma_la_carpeta_del_usuario() {
        assertEquals("puestito/uid123/productos", carpetaCloudinary("uid123", CarpetaFoto.PRODUCTOS))
        assertEquals("puestito/uid123/tiendas", carpetaCloudinary("uid123", CarpetaFoto.TIENDAS))
    }
}
