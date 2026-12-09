package com.josliblue.puestito.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.ui.auth.LoginScreen

@Composable
fun AppRoot(
    sesionViewModel: SesionViewModel = viewModel(factory = SesionViewModel.Factory)
) {
    val estado by sesionViewModel.uiState.collectAsStateWithLifecycle()

    when (estado) {
        is SesionUiState.ConSesion -> MainScreen()
        SesionUiState.SinSesion -> LoginScreen()
    }
}
