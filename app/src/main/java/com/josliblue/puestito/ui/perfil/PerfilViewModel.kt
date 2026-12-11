package com.josliblue.puestito.ui.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.launch

class PerfilViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    /** Al cerrar sesión, SesionViewModel lo detecta y vuelve al login. */
    fun cerrarSesion() {
        viewModelScope.launch { authRepository.cerrarSesion() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PerfilViewModel(c.authRepository)
            }
        }
    }
}
