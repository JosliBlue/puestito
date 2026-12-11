package com.josliblue.puestito.data

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Nombres de colecciones y rutas en un solo lugar.
 * Todo cuelga de usuarios/{uid}, así cada usuario solo ve sus datos
 * (las reglas de seguridad exigen lo mismo).
 */
object Colecciones {
    const val USUARIOS = "usuarios"
    const val TIENDAS = "tiendas"
    const val CATEGORIAS = "categorias"
    const val PRODUCTOS = "productos"
    const val PRECIOS = "precios"
    const val CLIENTES = "clientes"
    const val TEMPORADAS = "temporadas"
    const val SECCIONES = "secciones"
    const val TRANSACCIONES = "transacciones"
    const val FIADOS = "fiados"
    const val ABONOS = "abonos"
    /**
     * productos/{id}/historialFotos/{autoId}: fotos que se reemplazaron o quitaron, o el producto
     * se eliminó con su foto. Solo para revisarlas a mano en la consola, buscar el archivo en
     * Cloudinary (publicId), borrarlo y luego borrar estos registros. La app NUNCA los lee.
     * Campos: url, publicId, carpeta, motivo (REEMPLAZADA | ELIMINADA | PRODUCTO_ELIMINADO),
     * fecha (serverTimestamp), nombreItem.
     */
    const val HISTORIAL_FOTOS = "historialFotos"
}

class FirestorePaths(private val db: FirebaseFirestore, private val uid: String) {
    fun usuario(): DocumentReference = db.collection(Colecciones.USUARIOS).document(uid)

    fun tiendas(): CollectionReference = usuario().collection(Colecciones.TIENDAS)
    fun categorias(): CollectionReference = usuario().collection(Colecciones.CATEGORIAS)
    fun productos(): CollectionReference = usuario().collection(Colecciones.PRODUCTOS)
    fun precios(productoId: String): CollectionReference =
        productos().document(productoId).collection(Colecciones.PRECIOS)
    fun historialFotos(productoId: String): CollectionReference =
        productos().document(productoId).collection(Colecciones.HISTORIAL_FOTOS)
    fun clientes(): CollectionReference = usuario().collection(Colecciones.CLIENTES)
    fun temporadas(): CollectionReference = usuario().collection(Colecciones.TEMPORADAS)
    fun secciones(): CollectionReference = usuario().collection(Colecciones.SECCIONES)
    fun transacciones(): CollectionReference = usuario().collection(Colecciones.TRANSACCIONES)
    fun fiados(): CollectionReference = usuario().collection(Colecciones.FIADOS)
    fun abonos(fiadoId: String): CollectionReference =
        fiados().document(fiadoId).collection(Colecciones.ABONOS)
}
