package com.josliblue.puestito.util

/**
 * Pide a Cloudinary una versión cuadrada y liviana de la foto, para listas y tarjetas.
 * Agrega la transformación justo después de "/upload/" en la URL:
 * f_auto = mejor formato para el teléfono, q_auto = calidad automática,
 * c_fill = recorta para llenar el cuadrado sin deformar.
 * Si la URL no es de Cloudinary, la devuelve igual.
 */
fun miniaturaCloudinary(url: String, lado: Int = 400): String {
    val marca = "/image/upload/"
    val i = url.indexOf(marca)
    if (i < 0) return url
    val corte = i + marca.length
    return url.substring(0, corte) + "f_auto,q_auto,c_fill,w_$lado,h_$lado/" + url.substring(corte)
}

/** Subcarpetas de fotos dentro de la carpeta de cada usuario en Cloudinary. */
enum class CarpetaFoto(val nombre: String) {
    PRODUCTOS("productos"),
    TIENDAS("tiendas"),
    CATEGORIAS("categorias"),
    CLIENTES("clientes"),
}

/** Carpeta raíz de la app en Cloudinary. */
const val CARPETA_APP = "puestito"

/** Carpeta donde va una foto: puestito/{uid}/productos, puestito/{uid}/tiendas, etc. */
fun carpetaCloudinary(uid: String, carpeta: CarpetaFoto): String {
    require(uid.isNotBlank()) { "No hay usuario con sesión iniciada" }
    return "$CARPETA_APP/$uid/${carpeta.nombre}"
}
