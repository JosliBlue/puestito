package com.josliblue.puestito.data.fotos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Achica y comprime la foto antes de subirla, para gastar menos datos y espacio en Cloudinary.
 * Una foto de cámara de 4 MB queda en unos 150–300 KB.
 */
class FotoProcesador(private val context: Context) {

    /** @return un archivo JPEG (en [destino], o temporal en la caché), listo para subir. */
    suspend fun prepararParaSubir(uri: Uri, ladoMaximo: Int = 1280, calidad: Int = 80, destino: File? = null): File =
        withContext(Dispatchers.IO) {
            val fuente = ImageDecoder.createSource(context.contentResolver, uri)
            // ImageDecoder ya corrige la rotación de la foto (EXIF).
            val bitmap = ImageDecoder.decodeBitmap(fuente) { decoder, info, _ ->
                val ancho = info.size.width
                val alto = info.size.height
                val mayor = max(ancho, alto)
                if (mayor > ladoMaximo) {
                    val escala = ladoMaximo.toFloat() / mayor
                    decoder.setTargetSize((ancho * escala).toInt(), (alto * escala).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val archivo = destino ?: File(carpetaTemporal(context), "subir_${System.currentTimeMillis()}.jpg")
            archivo.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, it) }
            bitmap.recycle()
            archivo
        }

    companion object {
        /** Carpeta en la caché para fotos de cámara y archivos por subir (ver res/xml/file_paths.xml). */
        fun carpetaTemporal(context: Context): File =
            File(context.cacheDir, "fotos").apply { mkdirs() }
    }
}
