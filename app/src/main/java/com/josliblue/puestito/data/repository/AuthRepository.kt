package com.josliblue.puestito.data.repository

import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth,
    private val credentialManager: CredentialManager,
) {
    /** Usuario con sesión iniciada en este momento, o null. */
    val usuarioActual: FirebaseUser? get() = auth.currentUser

    /** Nombre de la cuenta de Google, si lo hay. */
    val nombre: String? get() = auth.currentUser?.displayName

    val correo: String? get() = auth.currentUser?.email

    /** Foto de perfil de la cuenta de Google, si la hay. */
    val fotoUrl: String? get() = auth.currentUser?.photoUrl?.toString()

    /** Emite el usuario cada vez que se inicia o se cierra sesión. */
    val usuarioActualFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    /** Cambia el ID token de Google por una sesión de Firebase. */
    suspend fun iniciarSesionConGoogle(idToken: String): FirebaseUser {
        val credencial = GoogleAuthProvider.getCredential(idToken, null)
        val resultado = auth.signInWithCredential(credencial).await()
        return checkNotNull(resultado.user) { "Firebase no devolvió usuario" }
    }

    suspend fun cerrarSesion() {
        auth.signOut()
        // Olvida la cuenta elegida, para que la próxima vez vuelva a preguntar.
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo limpiar Credential Manager", e)
        }
    }

    private companion object {
        const val TAG = "AuthRepository"
    }
}
