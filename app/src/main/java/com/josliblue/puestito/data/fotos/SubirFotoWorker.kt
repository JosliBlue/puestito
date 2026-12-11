package com.josliblue.puestito.data.fotos

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestoreException
import com.josliblue.puestito.PuestitoApp
import com.josliblue.puestito.data.FirestorePaths
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * Sube a Cloudinary la foto de un ítem que YA está guardado en Firestore y después pone su fotoUrl.
 * Lo encola [FotosPendientes.encolar]; WorkManager lo corre cuando hay internet, aunque la app
 * esté cerrada, y lo reintenta con espera creciente si falla la red.
 */
class SubirFotoWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ruta = inputData.getString(RUTA) ?: return Result.failure()
        val tipo = TipoItemFoto.deClave(inputData.getString(TIPO).orEmpty()) ?: return terminar(ruta, Result.failure())
        val id = inputData.getString(ID) ?: return terminar(ruta, Result.failure())
        val uid = inputData.getString(UID) ?: return terminar(ruta, Result.failure())
        val archivo = File(ruta)
        if (!archivo.exists()) return terminar(ruta, Result.failure())

        val container = (applicationContext as PuestitoApp).container

        // 1) Subir (preset unsigned, sin API Key ni Secret).
        val url = when (val r = container.cloudinaryUploader.subir(archivo, uid, tipo.carpeta)) {
            is ResultadoSubida.Subida -> r.url
            is ResultadoSubida.Reintentar -> {
                Log.w(TAG, "Subida fallida, se reintenta: ${r.motivo}")
                return if (runAttemptCount >= MAX_INTENTOS) terminar(ruta, Result.failure()) else Result.retry()
            }
            is ResultadoSubida.Fallo -> {
                Log.e(TAG, "Subida rechazada: ${r.motivo}")
                return terminar(ruta, Result.failure())
            }
        }

        // 2) Poner la fotoUrl en el ítem (y anotar la anterior en historialFotos).
        return try {
            val db = container.firestore
            val doc = tipo.documento(FirestorePaths(db, uid), id)
            val snap = doc.get().await()
            val batch = db.batch()
            if (!snap.exists()) {
                // Se eliminó mientras tanto: no se recrea; se anota la foto para limpiarla a mano.
                batch.registrarFotoEnHistorial(doc, url, MotivoFoto.PRODUCTO_ELIMINADO, "")
            } else {
                val anterior = snap.getString("fotoUrl").orEmpty()
                batch.update(doc, "fotoUrl", url)
                motivoAlCambiarFoto(anterior, url)?.let {
                    batch.registrarFotoEnHistorial(doc, anterior, it, snap.getString("nombre").orEmpty())
                }
            }
            batch.commit().await()
            terminar(ruta, Result.success())
        } catch (e: FirebaseFirestoreException) {
            Log.e(TAG, "No se pudo guardar la fotoUrl", e)
            // La foto ya está en Cloudinary; si se reintenta se subiría otra copia. Pero sin la fotoUrl
            // el producto queda sin foto: se reintenta salvo que las reglas lo rechacen (sesión cerrada).
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || runAttemptCount >= MAX_INTENTOS) {
                terminar(ruta, Result.failure())
            } else Result.retry()
        }
    }

    /** Borra el archivo local y avisa a la app que ya no está pendiente. */
    private fun terminar(ruta: String, resultado: Result): Result {
        File(ruta).delete()
        (applicationContext as? PuestitoApp)?.container?.fotosPendientes?.refrescar()
        return resultado
    }

    companion object {
        private const val TAG = "SubirFotoWorker"
        private const val MAX_INTENTOS = 10
        const val RUTA = "ruta"
        const val TIPO = "tipo"
        const val ID = "id"
        const val UID = "uid"
    }
}
