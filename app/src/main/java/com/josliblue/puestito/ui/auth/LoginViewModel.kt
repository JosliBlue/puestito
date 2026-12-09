package com.josliblue.puestito.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.auth.GoogleCredentialProvider
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val cargando: Boolean = false,
    val error: String? = null,
)

class LoginViewModel(
    private val googleCredentialProvider: GoogleCredentialProvider,
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    /**
     * @param activityContext contexto de la Activity: Credential Manager lo necesita para
     * mostrar la ventana de cuentas. No se guarda, solo se usa durante esta llamada.
     */
    fun iniciarSesion(activityContext: Context) {
        if (_uiState.value.cargando) return
        _uiState.update { it.copy(cargando = true, error = null) }

        viewModelScope.launch {
            try {
                val idToken = googleCredentialProvider.obtenerIdToken(activityContext)
                authRepository.iniciarSesionConGoogle(idToken)
                // SesionViewModel detecta el nuevo usuario y cambia a la pantalla principal.
                _uiState.update { it.copy(cargando = false) }
            } catch (e: GetCredentialCancellationException) {
                _uiState.update { it.copy(cargando = false) }
            } catch (e: NoCredentialException) {
                _uiState.update {
                    it.copy(cargando = false, error = "No hay cuentas de Google en este teléfono.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error al iniciar sesión", e)
                _uiState.update {
                    it.copy(cargando = false, error = "No se pudo iniciar sesión. Revisa tu internet e inténtalo otra vez.")
                }
            }
        }
    }

    companion object {
        private const val TAG = "LoginViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                LoginViewModel(c.googleCredentialProvider, c.authRepository)
            }
        }
    }
}
