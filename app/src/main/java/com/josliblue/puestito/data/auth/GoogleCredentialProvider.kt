package com.josliblue.puestito.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.josliblue.puestito.R

/**
 * Pide a Credential Manager que el usuario elija su cuenta de Google
 * y devuelve el ID token que luego se cambia por una sesión de Firebase.
 * Reemplaza al antiguo GoogleSignIn de play-services-auth (obsoleto).
 */
class GoogleCredentialProvider(private val credentialManager: CredentialManager) {

    /**
     * @param activityContext tiene que ser el contexto de la Activity (no el de la app),
     * porque Credential Manager muestra su ventana encima de ella.
     * @throws androidx.credentials.exceptions.GetCredentialCancellationException si el usuario cierra la ventana.
     * @throws androidx.credentials.exceptions.NoCredentialException si no hay cuentas de Google en el teléfono.
     */
    suspend fun obtenerIdToken(activityContext: Context): String {
        val opcionGoogle = GetGoogleIdOption.Builder()
            // false = muestra todas las cuentas del teléfono, no solo las que ya entraron antes.
            .setFilterByAuthorizedAccounts(false)
            // Lo genera el plugin google-services a partir de google-services.json.
            .setServerClientId(activityContext.getString(R.string.default_web_client_id))
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(opcionGoogle)
            .build()

        val credencial = credentialManager.getCredential(activityContext, request).credential

        if (credencial is CustomCredential &&
            credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return GoogleIdTokenCredential.createFrom(credencial.data).idToken
        }
        throw IllegalStateException("Credencial inesperada: ${credencial.type}")
    }
}
