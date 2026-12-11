package com.josliblue.puestito.data.fotos

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.WriteBatch
import com.josliblue.puestito.data.Colecciones
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.util.CarpetaFoto
import com.josliblue.puestito.util.carpetaDePublicId
import com.josliblue.puestito.util.publicIdCloudinary

/** Por qué una foto dejó de usarse (campo motivo de historialFotos). */
enum class MotivoFoto { REEMPLAZADA, ELIMINADA, PRODUCTO_ELIMINADO }

/**
 * Ítems que pueden tener foto. Todos usan el mismo flujo: vista previa local, se guarda el
 * documento y después [SubirFotoWorker] sube la foto y pone la fotoUrl.
 * Para agregar otro (tiendas, clientes…): un valor aquí con su colección y carpeta.
 */
enum class TipoItemFoto(val clave: String, val coleccion: String, val carpeta: CarpetaFoto) {
    PRODUCTO("producto", Colecciones.PRODUCTOS, CarpetaFoto.PRODUCTOS);

    /** Documento del ítem. */
    fun documento(rutas: FirestorePaths, id: String): DocumentReference =
        rutas.usuario().collection(coleccion).document(id)

    companion object {
        fun deClave(clave: String): TipoItemFoto? = entries.firstOrNull { it.clave == clave }
    }
}

/** Nombre único del trabajo de subida: si se cambia la foto otra vez antes de subir, gana la última. */
fun nombreTrabajoFoto(tipo: TipoItemFoto, id: String): String = "foto-${tipo.clave}-$id"

/**
 * Qué anotar en historialFotos cuando la fotoUrl de un ítem pasa de [anterior] a [nueva].
 * null = nada (no había foto, o no cambió).
 */
fun motivoAlCambiarFoto(anterior: String, nueva: String): MotivoFoto? = when {
    anterior.isBlank() || anterior == nueva -> null
    nueva.isBlank() -> MotivoFoto.ELIMINADA
    else -> MotivoFoto.REEMPLAZADA
}

/**
 * Anota una foto que dejó de usarse en {item}/historialFotos (si no está vacía).
 * Ver [Colecciones.HISTORIAL_FOTOS]. La app nunca lee estos registros.
 */
fun WriteBatch.registrarFotoEnHistorial(item: DocumentReference, url: String, motivo: MotivoFoto, nombre: String) {
    if (url.isBlank()) return
    val publicId = publicIdCloudinary(url).orEmpty()
    set(
        item.collection(Colecciones.HISTORIAL_FOTOS).document(),
        mapOf(
            "url" to url,
            "publicId" to publicId,
            "carpeta" to carpetaDePublicId(publicId),
            "motivo" to motivo.name,
            "fecha" to FieldValue.serverTimestamp(),
            "nombreItem" to nombre,
        )
    )
}
