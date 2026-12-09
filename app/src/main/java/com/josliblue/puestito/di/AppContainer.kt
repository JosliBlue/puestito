package com.josliblue.puestito.di

import android.content.Context
import androidx.credentials.CredentialManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.josliblue.puestito.data.auth.GoogleCredentialProvider
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.data.repository.UsuarioRepository

/**
 * Inyección de dependencias manual (sin Hilt).
 * Crea una sola vez cada dependencia y la comparte en toda la app.
 * Los ViewModels la obtienen con `puestitoApp().container` dentro de su factory.
 */
class AppContainer(context: Context) {

    val auth: FirebaseAuth = FirebaseAuth.getInstance()

    val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().also { db ->
        if (USAR_EMULADOR) {
            // 10.0.2.2 es la IP de tu PC vista desde el emulador de Android.
            db.useEmulator("10.0.2.2", 8080)
            auth.useEmulator("10.0.2.2", 9099)
        }
    }

    val credentialManager: CredentialManager = CredentialManager.create(context.applicationContext)

    val googleCredentialProvider = GoogleCredentialProvider(credentialManager)

    val usuarioRepository = UsuarioRepository(firestore)

    val authRepository = AuthRepository(auth, credentialManager)

    companion object {
        /**
         * Ponlo en true solo para probar contra el emulador de Firebase
         * (`firebase emulators:start`). Nunca lo subas en true.
         */
        const val USAR_EMULADOR = false
    }
}
