package com.josliblue.puestito

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.josliblue.puestito.features.AppRoot
import com.josliblue.puestito.ui.theme.PuestitoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dice "dejame ocupar T0D0 el espacio disponible, hasta debajo de las barras de estado"
        enableEdgeToEdge()
        // Nuevo comando que le dice a android que t0d0 sera un composable
        setContent {
            // el que da los colores, tamaños, tipos de letra a cualquier componente q se llegue a llamar
            // desde cualquier lado de mis componentes hijas
            PuestitoTheme {
                AppRoot()
            }
        }
    }
}
