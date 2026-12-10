@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.auth

import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.R
import com.josliblue.puestito.ui.theme.PuestitoTheme

import androidx.compose.ui.platform.LocalContext

@Composable
fun LoginScreen(
    viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory)
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LoginContent(
        uiState = uiState,
        // context aquí es la Activity, que es lo que pide Credential Manager.
        onIniciarSesion = { viewModel.iniciarSesion(context) }
    )
}

/** Parte visual del login, sin ViewModel, para poder verla en el Preview. */
@Composable
fun LoginContent(
    uiState: LoginUiState,
    onIniciarSesion: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    // Esqueleto de mi app
    // como con ENABLEEDGETOEDGE ocupamos t0d0 hasta debajo de las barras
    // Scaffold calcula mis padding de las barras y me devuelve ese objeto(left, right, top, bottom)
    // ademas que tambien tiene espacios listos para mi topbar, bottom bar, etc
    Scaffold(Modifier.fillMaxSize()) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .background(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(100.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_monochrome),
                    contentDescription = "Logo puestito",
                    modifier = Modifier.requiredSize(190.dp),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer)
                )

            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "PUESTITO",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 4.sp,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Bienvenido a tu punto de venta",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(56.dp))

            Button(
                modifier = Modifier.expresivo(enabled = !uiState.cargando).then(Modifier
                    .fillMaxWidth()
                    .height(56.dp)),
                shape = RoundedCornerShape(16.dp),
                enabled = !uiState.cargando,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onIniciarSesion()
                }
            ) {
                if (uiState.cargando) {
                    LoadingIndicator(
                        modifier = Modifier.size(24.dp),
                        color = LocalContentColor.current
                    )
                } else {
                    Text(
                        text = "Iniciar sesión con Google",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            uiState.error?.let { mensaje ->
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = mensaje,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

        }

    }
}

@Preview(
    showBackground = true,
)
//@Preview(
//    showBackground = true,
//    uiMode = Configuration.UI_MODE_NIGHT_YES
//)
@Composable
fun LoginScreenPreview() {
    PuestitoTheme {
        LoginContent(uiState = LoginUiState(), onIniciarSesion = {})
    }
}
