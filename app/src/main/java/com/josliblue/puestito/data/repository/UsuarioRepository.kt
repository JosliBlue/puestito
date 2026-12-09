package com.josliblue.puestito.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.josliblue.puestito.data.FirestorePaths
import kotlinx.coroutines.tasks.await

class UsuarioRepository(private val db: FirebaseFirestore) {

    fun rutas(uid: String) = FirestorePaths(db, uid)

    /**
     * Crea usuarios/{uid} la primera vez que alguien entra.
     * Si ya existe no toca nada, así fechaRegistro no se sobrescribe.
     * Usa una transacción, así que necesita internet: si falla, se reintenta al abrir la app otra vez.
     */
    suspend fun crearSiNoExiste(uid: String, correo: String) {
        val ref = rutas(uid).usuario()
        db.runTransaction { tx ->
            if (!tx.get(ref).exists()) {
                tx.set(
                    ref,
                    mapOf(
                        "correo" to correo,
                        "fechaRegistro" to FieldValue.serverTimestamp(),
                    )
                )
            }
        }.await()
    }
}
