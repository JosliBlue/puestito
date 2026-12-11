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

/**
 * public_id de Cloudinary sacado de la URL de una foto, para buscarla en Media Library.
 * Ejemplos:
 * - .../image/upload/v1712345678/puestito/uid/productos/abc123.jpg → "puestito/uid/productos/abc123"
 * - .../image/upload/puestito/uid/productos/abc123.jpg (sin versión) → lo mismo
 * - .../image/upload/f_auto,q_auto,w_400/v1712/puestito/uid/productos/abc123.webp → lo mismo
 * @return null si la URL no es de Cloudinary.
 */
fun publicIdCloudinary(url: String): String? {
    val marca = "/upload/"
    val i = url.indexOf(marca)
    if (i < 0) return null
    val segmentos = url.substring(i + marca.length).substringBefore('?').substringBefore('#')
        .split('/').filter { it.isNotEmpty() }
    val version = segmentos.indexOfFirst { Regex("v\\d+").matches(it) }
    val resto = if (version >= 0) {
        segmentos.drop(version + 1)
    } else {
        // Sin versión: se saltan los segmentos de transformaciones (w_400, f_auto,q_auto, …).
        segmentos.dropWhile { s -> s.split(',').all { Regex("[a-z]{1,3}_[^/]+").matches(it) } }
    }
    if (resto.isEmpty()) return null
    val ultimo = resto.last().let { n -> if ('.' in n) n.substringBeforeLast('.') else n }
    return (resto.dropLast(1) + ultimo).joinToString("/")
}

/** Carpeta de un public_id: "puestito/uid/productos/abc123" → "puestito/uid/productos". */
fun carpetaDePublicId(publicId: String): String = publicId.substringBeforeLast('/', "")
