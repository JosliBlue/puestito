package com.josliblue.puestito.data

import com.google.firebase.firestore.MetadataChanges
import java.util.concurrent.Executors
import java.util.concurrent.Executor
import android.util.Log
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private const val TAG = "FirestoreFlows"

/**
 * Hilo de fondo para convertir los documentos (toObjects usa reflexión y es lento con muchos):
 * por defecto Firestore llama al listener en el hilo principal y eso trababa las listas.
 */
private val hiloFirestore: Executor = Executors.newSingleThreadExecutor { r ->
    Thread(r, "firestore-listener").apply { isDaemon = true }
}

/**
 * Escucha una consulta en tiempo real y emite la lista convertida a [T].
 * Funciona sin internet: Firestore emite primero lo que tiene en caché
 * y después lo del servidor.
 *
 * Si Firestore da error (por ejemplo, al cerrar sesión las reglas niegan el acceso),
 * se registra en Logcat y el flujo termina sin hacer caer la app.
 */
fun <T : Any> observarLista(clase: Class<T>, consulta: () -> Query): Flow<List<T>> = callbackFlow {
    val query = try {
        consulta()
    } catch (e: IllegalStateException) {
        // No hay sesión iniciada.
        Log.w(TAG, "No se pudo armar la consulta de ${clase.simpleName}", e)
        close()
        return@callbackFlow
    }
    val registro = query.addSnapshotListener(hiloFirestore) { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "Error escuchando ${clase.simpleName}", error)
            close()
            return@addSnapshotListener
        }
        if (snapshot != null) trySend(snapshot.toObjects(clase))
    }
    awaitClose { registro.remove() }
}

/**
 * Como [observarLista], pero dice si la lista vino del servidor (true) o solo de la caché (false).
 * Sirve para decisiones que no se pueden tomar con datos posiblemente incompletos,
 * como corregir un saldo guardado.
 */
fun <T : Any> observarListaConOrigen(clase: Class<T>, consulta: () -> Query): Flow<Pair<List<T>, Boolean>> = callbackFlow {
    val query = try {
        consulta()
    } catch (e: IllegalStateException) {
        Log.w(TAG, "No se pudo armar la consulta de ${clase.simpleName}", e)
        close()
        return@callbackFlow
    }
    val registro = query.addSnapshotListener(hiloFirestore, MetadataChanges.INCLUDE) { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "Error escuchando ${clase.simpleName}", error)
            close()
            return@addSnapshotListener
        }
        if (snapshot != null) trySend(snapshot.toObjects(clase) to !snapshot.metadata.isFromCache)
    }
    awaitClose { registro.remove() }
}

/** Igual que [observarLista], pero para un solo documento. Emite null si no existe. */
fun <T : Any> observarDocumento(clase: Class<T>, documento: () -> DocumentReference): Flow<T?> = callbackFlow {
    val ref = try {
        documento()
    } catch (e: IllegalStateException) {
        Log.w(TAG, "No se pudo armar la referencia de ${clase.simpleName}", e)
        close()
        return@callbackFlow
    }
    val registro = ref.addSnapshotListener(hiloFirestore) { snapshot, error ->
        if (error != null) {
            Log.w(TAG, "Error escuchando ${clase.simpleName}", error)
            close()
            return@addSnapshotListener
        }
        trySend(snapshot?.toObject(clase))
    }
    awaitClose { registro.remove() }
}
