package com.josliblue.puestito.ui.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.Preferencias
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class PerfilViewModel(
    private val authRepository: AuthRepository,
    private val preferencias: Preferencias,
) : ViewModel() {

    /** Ver productos inactivos en Inventario (antes estaba en el menú ⋮ de Inventario). */
    val mostrarInactivos: StateFlow<Boolean> = preferencias.mostrarInactivos

    fun cambiarMostrarInactivos(mostrar: Boolean) = preferencias.cambiarMostrarInactivos(mostrar)

    /** Al cerrar sesión, SesionViewModel lo detecta y vuelve al login. */
    fun cerrarSesion() {
        viewModelScope.launch { authRepository.cerrarSesion() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PerfilViewModel(c.authRepository, c.preferencias)
            }
        }
    }
}
