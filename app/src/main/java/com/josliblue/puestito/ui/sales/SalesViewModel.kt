package com.josliblue.puestito.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Se llenará en la Fase 3 con el carrito, el total y las ventas de la semana. */
data class SalesUiState(
    val mensaje: String = "Aquí podrás registrar y consultar tus ventas.",
)

class SalesViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(SalesUiState())
    val uiState: StateFlow<SalesUiState> = _uiState.asStateFlow()

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { SalesViewModel() }
        }
    }
}
