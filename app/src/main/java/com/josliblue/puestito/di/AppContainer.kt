package com.josliblue.puestito.di

import com.josliblue.puestito.data.fotos.FotosPendientes
import com.josliblue.puestito.data.Preferencias
import android.content.Context
import androidx.credentials.CredentialManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.auth.GoogleCredentialProvider
import com.josliblue.puestito.data.fotos.CloudinaryUploader
import com.josliblue.puestito.data.fotos.FotoProcesador
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.data.repository.CategoriaRepository
import com.josliblue.puestito.data.repository.CompraRepository
import com.josliblue.puestito.data.repository.FiadoRepository
import com.josliblue.puestito.data.repository.ClienteRepository
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TiendaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.data.repository.UsuarioRepository
import com.josliblue.puestito.data.repository.VentaRepository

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

    /**
     * Rutas de Firestore del usuario con sesión iniciada.
     * Se llama en cada lectura o escritura, así siempre usa el uid actual.
     * @throws IllegalStateException si no hay sesión.
     */
    fun rutas(): FirestorePaths =
        FirestorePaths(firestore, checkNotNull(auth.currentUser?.uid) { "No hay sesión iniciada" })

    val tiendaRepository = TiendaRepository(::rutas)

    val categoriaRepository = CategoriaRepository(::rutas)

    val productoRepository = ProductoRepository(firestore, ::rutas)

    val transaccionRepository = TransaccionRepository(::rutas)

    val temporadaRepository = TemporadaRepository(firestore, ::rutas)

    val clienteRepository = ClienteRepository(::rutas)

    val ventaRepository = VentaRepository(firestore, ::rutas)

    val fiadoRepository = FiadoRepository(firestore, ::rutas)

    val compraRepository = CompraRepository(firestore, ::rutas)

    val fotoProcesador = FotoProcesador(context.applicationContext)

    val cloudinaryUploader = CloudinaryUploader()

    /** Fotos elegidas que aún no están en Cloudinary (vista previa local y subida con WorkManager). */
    val fotosPendientes = FotosPendientes(context.applicationContext, fotoProcesador)

    /** Ajustes locales (por ejemplo, ver productos inactivos), editables desde Perfil. */
    val preferencias = Preferencias(context.applicationContext)

    companion object {
        /**
         * Ponlo en true solo para probar contra el emulador de Firebase
         * (`firebase emulators:start`). Nunca lo subas en true.
         */
        const val USAR_EMULADOR = false
    }
}
