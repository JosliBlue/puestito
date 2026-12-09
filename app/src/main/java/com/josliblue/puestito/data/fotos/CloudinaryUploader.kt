package com.josliblue.puestito.data.fotos

import android.content.Context
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.josliblue.puestito.util.CarpetaFoto
import com.josliblue.puestito.util.carpetaCloudinary
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Sube fotos a Cloudinary con un upload preset sin firma (unsigned).
 * Devuelve la URL https de la foto, que es lo que se guarda en Firestore.
 */
class CloudinaryUploader {

    /** Se llama una sola vez, en PuestitoApp.onCreate. */
    fun iniciar(context: Context) {
        if (!CloudinaryConfig.configurado) return
        MediaManager.init(context, mapOf("cloud_name" to CloudinaryConfig.CLOUD_NAME, "secure" to true))
    }

    /**
     * Sube el archivo y espera a que termine.
     * La foto queda en la carpeta puestito/{uid}/{carpeta} (por ejemplo puestito/abc123/productos).
     * Se manda "folder" y "asset_folder" con el mismo valor para que funcione en cuentas
     * nuevas (dynamic folders) y antiguas (fixed folders). El uid también va como "tag".
     * @return la secure_url de la foto.
     */
    suspend fun subir(archivo: File, uid: String, carpeta: CarpetaFoto): String {
        check(CloudinaryConfig.configurado) {
            "Falta configurar Cloudinary en CloudinaryConfig.kt"
        }
        val destino = carpetaCloudinary(uid, carpeta)
        return suspendCancellableCoroutine { cont ->
            MediaManager.get().upload(archivo.absolutePath)
                .unsigned(CloudinaryConfig.UPLOAD_PRESET)
                .option("folder", destino)
                .option("asset_folder", destino)
                .option("tags", uid)
                .callback(object : UploadCallback {
                    override fun onStart(requestId: String?) {}
                    override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}

                    override fun onSuccess(requestId: String?, resultData: MutableMap<Any?, Any?>?) {
                        archivo.delete()
                        if (!cont.isActive) return
                        val url = resultData?.get("secure_url") as? String
                        if (url != null) {
                            cont.resume(url)
                        } else {
                            cont.resumeWithException(IllegalStateException("Cloudinary no devolvió secure_url"))
                        }
                    }

                    override fun onError(requestId: String?, error: ErrorInfo?) {
                        archivo.delete()
                        if (!cont.isActive) return
                        cont.resumeWithException(IllegalStateException("Cloudinary: ${error?.description} (${error?.code})"))
                    }

                    // Sin internet el SDK reintenta más tarde; aquí lo tratamos como error para no dejar
                    // la pantalla esperando. El usuario puede volver a intentarlo.
                    override fun onReschedule(requestId: String?, error: ErrorInfo?) {
                        if (cont.isActive) {
                            cont.resumeWithException(IllegalStateException("Sin conexión: ${error?.description}"))
                        }
                    }
                })
                .dispatch()
        }
    }
}
