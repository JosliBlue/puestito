package com.josliblue.puestito.data.fotos

import android.content.Context
import android.net.Uri
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Fotos que todavía no están en Cloudinary, guardadas en filesDir/fotos_pendientes:
 * - "borrador-{uuid}.jpg": elegida en un formulario que aún no se guarda (solo vista previa).
 * - "{tipo}__{id}__{uuid}.jpg": el ítem ya se guardó y la foto espera a [SubirFotoWorker].
 * Así nada se sube a Cloudinary antes de que exista el ítem, y la foto se ve aunque no haya internet.
 */
class FotosPendientes(private val context: Context, private val procesador: FotoProcesador) {

    private val carpeta: File get() = File(context.filesDir, "fotos_pendientes").apply { mkdirs() }

    private val _pendientes = MutableStateFlow<Map<String, File>>(emptyMap())

    /** clave "{tipo}__{id}" → archivo local que espera subir (el más nuevo). */
    val pendientes: StateFlow<Map<String, File>> = _pendientes.asStateFlow()

    /** Al arrancar la app: borra borradores viejos (de formularios que no se guardaron). */
    fun iniciar() {
        carpeta.listFiles()?.filter { it.name.startsWith(BORRADOR) }?.forEach { it.delete() }
        refrescar()
    }

    /** Comprime la foto elegida (galería o cámara) y la deja como borrador. Nada se sube. */
    suspend fun crearBorrador(uri: Uri): File =
        procesador.prepararParaSubir(uri, destino = File(carpeta, "$BORRADOR${UUID.randomUUID()}.jpg"))

    /** Descarta un borrador (Quitar foto, otra foto elegida, o se salió sin guardar). */
    fun descartar(ruta: String) {
        val f = File(ruta)
        if (f.parentFile == carpeta && f.name.startsWith(BORRADOR)) f.delete()
    }

    /**
     * El ítem ya se guardó: el borrador pasa a pendiente y se encola la subida
     * (con internet, reintentos con espera creciente; REPLACE: gana la última foto).
     */
    fun encolar(tipo: TipoItemFoto, id: String, uid: String, borrador: String) {
        val origen = File(borrador)
        if (!origen.exists()) return
        borrarArchivos(tipo, id)
        val destino = File(carpeta, "${claveItem(tipo, id)}$SEP${UUID.randomUUID()}.jpg")
        if (!origen.renameTo(destino)) {
            origen.copyTo(destino, overwrite = true)
            origen.delete()
        }
        val trabajo = OneTimeWorkRequestBuilder<SubirFotoWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(
                workDataOf(
                    SubirFotoWorker.RUTA to destino.absolutePath,
                    SubirFotoWorker.TIPO to tipo.clave,
                    SubirFotoWorker.ID to id,
                    SubirFotoWorker.UID to uid,
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(nombreTrabajoFoto(tipo, id), ExistingWorkPolicy.REPLACE, trabajo)
        refrescar()
    }

    /** Cancela la subida pendiente de un ítem (se quitó la foto o se eliminó el ítem) y borra su archivo. */
    fun cancelar(tipo: TipoItemFoto, id: String) {
        WorkManager.getInstance(context).cancelUniqueWork(nombreTrabajoFoto(tipo, id))
        borrarArchivos(tipo, id)
        refrescar()
    }

    /** Vuelve a leer la carpeta (lo llama el Worker al terminar). */
    fun refrescar() {
        _pendientes.value = carpeta.listFiles().orEmpty()
            .filter { !it.name.startsWith(BORRADOR) }
            .mapNotNull { f -> claveDeArchivo(f.name)?.let { it to f } }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, l) -> l.maxBy { it.lastModified() } }
    }

    private fun borrarArchivos(tipo: TipoItemFoto, id: String) {
        val prefijo = "${claveItem(tipo, id)}$SEP"
        carpeta.listFiles()?.filter { it.name.startsWith(prefijo) }?.forEach { it.delete() }
    }

    companion object {
        private const val BORRADOR = "borrador-"
        private const val SEP = "__"

        /** "{tipo}__{id}": clave de un ítem en [pendientes]. */
        fun claveItem(tipo: TipoItemFoto, id: String): String = "${tipo.clave}$SEP$id"

        /** "producto__abc__uuid.jpg" → "producto__abc"; null si no es un archivo pendiente. */
        fun claveDeArchivo(nombre: String): String? {
            val partes = nombre.split(SEP)
            return if (partes.size == 3 && partes[0].isNotEmpty() && partes[1].isNotEmpty()) "${partes[0]}$SEP${partes[1]}" else null
        }
    }
}
