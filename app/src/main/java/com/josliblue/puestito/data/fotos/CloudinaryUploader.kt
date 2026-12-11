package com.josliblue.puestito.data.fotos

import com.josliblue.puestito.util.CarpetaFoto
import com.josliblue.puestito.util.carpetaCloudinary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Cómo terminó una subida. */
sealed interface ResultadoSubida {
    data class Subida(val url: String) : ResultadoSubida
    /** Error de red o del servidor (5xx, 408, 429): conviene reintentar. */
    data class Reintentar(val motivo: String) : ResultadoSubida
    /** Error permanente (4xx, archivo malo, falta configurar): no sirve reintentar. */
    data class Fallo(val motivo: String) : ResultadoSubida
}

/**
 * Sube fotos a Cloudinary con un upload preset sin firma (unsigned), por HTTP directo
 * (POST multipart a la API de subida). Nunca usa API Key ni API Secret.
 */
class CloudinaryUploader {

    /**
     * Sube el archivo y espera la respuesta. La foto queda en puestito/{uid}/{carpeta}.
     * Se manda "folder" y "asset_folder" con el mismo valor para que funcione en cuentas
     * nuevas (dynamic folders) y antiguas (fixed folders). El uid también va como "tag".
     */
    suspend fun subir(archivo: File, uid: String, carpeta: CarpetaFoto): ResultadoSubida = withContext(Dispatchers.IO) {
        if (!CloudinaryConfig.configurado) return@withContext ResultadoSubida.Fallo("Falta configurar Cloudinary")
        if (!archivo.exists()) return@withContext ResultadoSubida.Fallo("No existe el archivo")
        val destino = carpetaCloudinary(uid, carpeta)
        val limite = "----puestito${UUID.randomUUID()}"
        val conexion = URL("https://api.cloudinary.com/v1_1/${CloudinaryConfig.CLOUD_NAME}/image/upload")
            .openConnection() as HttpURLConnection
        try {
            conexion.requestMethod = "POST"
            conexion.doOutput = true
            conexion.connectTimeout = 20_000
            conexion.readTimeout = 60_000
            conexion.setRequestProperty("Content-Type", "multipart/form-data; boundary=$limite")
            conexion.outputStream.buffered().use { out ->
                fun campo(nombre: String, valor: String) {
                    out.write("--$limite\r\nContent-Disposition: form-data; name=\"$nombre\"\r\n\r\n$valor\r\n".toByteArray())
                }
                campo("upload_preset", CloudinaryConfig.UPLOAD_PRESET)
                campo("folder", destino)
                campo("asset_folder", destino)
                campo("tags", uid)
                out.write("--$limite\r\nContent-Disposition: form-data; name=\"file\"; filename=\"${archivo.name}\"\r\nContent-Type: image/jpeg\r\n\r\n".toByteArray())
                archivo.inputStream().use { it.copyTo(out) }
                out.write("\r\n--$limite--\r\n".toByteArray())
            }
            val codigo = conexion.responseCode
            if (codigo in 200..299) {
                val cuerpo = conexion.inputStream.bufferedReader().use { it.readText() }
                val url = JSONObject(cuerpo).optString("secure_url")
                if (url.isNotBlank()) ResultadoSubida.Subida(url) else ResultadoSubida.Reintentar("Sin secure_url")
            } else {
                val error = conexion.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (codigo in 400..499 && codigo != 408 && codigo != 429) ResultadoSubida.Fallo("HTTP $codigo $error")
                else ResultadoSubida.Reintentar("HTTP $codigo $error")
            }
        } catch (e: IOException) {
            ResultadoSubida.Reintentar(e.message ?: "Error de red")
        } finally {
            conexion.disconnect()
        }
    }
}
