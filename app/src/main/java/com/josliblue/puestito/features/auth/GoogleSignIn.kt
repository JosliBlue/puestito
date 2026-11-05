package com.josliblue.puestito.features.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.josliblue.puestito.R

@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun GoogleSignIn(
    onSignInSuccess: () -> Unit,
    onSignInFailed: (Exception) -> Unit,
    content: @Composable (onClick: () -> Unit) -> Unit
) {
    val context = LocalContext.current

    // 1. Configuramos el launcher para recibir el resultado del intento de Google
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                // Obtenemos la cuenta de Google
                val account = task.getResult(ApiException::class.java)!!
                // Google devuelve aquí los datos básicos de la cuenta:
                // account.displayName, account.email, account.photoUrl y account.id.

                // Creamos la credencial para Firebase usando el Token de Google
                val credential = GoogleAuthProvider.getCredential(account.idToken, null)

                // 2. Autenticamos en Firebase
                FirebaseAuth.getInstance().signInWithCredential(credential)
                    .addOnCompleteListener { authTask ->
                        if (authTask.isSuccessful) {
                            // Firebase devuelve el usuario autenticado en FirebaseAuth.currentUser:
                            // uid, displayName, email, photoUrl, isEmailVerified y metadata.
                            Log.d(
                                "Auth",
                                "Inicio de sesión exitoso: ${FirebaseAuth.getInstance().currentUser?.email}"
                            )
                            onSignInSuccess()
                        } else {
                            Log.e("Auth", "Error en Firebase: ${authTask.exception}")
                            onSignInFailed(authTask.exception ?: Exception("Error desconocido"))
                        }
                    }
            } catch (e: ApiException) {
                Log.e("Auth", "Error de Google Sign-In: ${e.message}")
                onSignInFailed(e)
            }
        }
    }

    content {
        // Configuramos las opciones de Google Sign In
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            // IMPORTANTE: R.string.default_web_client_id se genera automáticamente
            // por el plugin de google-services a partir de tu google-services.json
            .requestIdToken(context.getString(R.string.default_web_client_id)).requestEmail()
            .build()

        val googleSignInClient = GoogleSignIn.getClient(context, gso)

        // Forzamos a que siempre pida seleccionar cuenta (opcional)
        googleSignInClient.signOut()

        // Lanzamos la ventana de Google
        launcher.launch(googleSignInClient.signInIntent)
    }
}