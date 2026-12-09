package com.josliblue.puestito.ui.main

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.firebase.auth.FirebaseUser
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.data.repository.UsuarioRepository
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SesionUiState {
    data object SinSesion : SesionUiState
    data class ConSesion(val uid: String, val correo: String) : SesionUiState
}

/**
 * Decide si se ve el login o la app, escuchando a FirebaseAuth.
 * Cuando alguien entra, se asegura de que exista usuarios/{uid}.
 */
class SesionViewModel(
    private val authRepository: AuthRepository,
    private val usuarioRepository: UsuarioRepository,
) : ViewModel() {

    val uiState: StateFlow<SesionUiState> = authRepository.usuarioActualFlow
        .map { it.aEstado() }
        .distinctUntilChanged()
        .onEach { estado ->
            if (estado is SesionUiState.ConSesion) asegurarUsuario(estado)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = authRepository.usuarioActual.aEstado(),
        )

    private fun asegurarUsuario(sesion: SesionUiState.ConSesion) {
        viewModelScope.launch {
            try {
                usuarioRepository.crearSiNoExiste(sesion.uid, sesion.correo)
            } catch (e: Exception) {
                // Sin internet, por ejemplo. Se reintenta la próxima vez que abras la app.
                Log.w(TAG, "No se pudo crear usuarios/${sesion.uid}", e)
            }
        }
    }

    private fun FirebaseUser?.aEstado(): SesionUiState =
        if (this == null) SesionUiState.SinSesion
        else SesionUiState.ConSesion(uid = uid, correo = email.orEmpty())

    companion object {
        private const val TAG = "SesionViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                SesionViewModel(c.authRepository, c.usuarioRepository)
            }
        }
    }
}
