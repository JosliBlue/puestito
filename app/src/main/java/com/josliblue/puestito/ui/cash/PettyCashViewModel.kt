package com.josliblue.puestito.ui.cash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Se llenará en la Fase 4 con fondo, compras, ventas y efectivo esperado. */
data class PettyCashUiState(
    val correo: String = "",
)

class PettyCashViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        PettyCashUiState(correo = authRepository.usuarioActual?.email.orEmpty())
    )
    val uiState: StateFlow<PettyCashUiState> = _uiState.asStateFlow()

    /** Al cerrar sesión, SesionViewModel lo detecta y vuelve al login. */
    fun cerrarSesion() {
        viewModelScope.launch { authRepository.cerrarSesion() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { PettyCashViewModel(appContainer().authRepository) }
        }
    }
}
