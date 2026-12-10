package com.josliblue.puestito.ui.common

import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.di.appContainer
import com.josliblue.puestito.ui.cash.corta
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Estado del indicador: null mientras carga. */
data class EstadoSemana(val semana: Seccion?)

class SemanaActivaViewModel(temporadaRepository: TemporadaRepository) : ViewModel() {
    val estado: StateFlow<EstadoSemana?> = temporadaRepository.observarSeccionAbierta()
        .map { EstadoSemana(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { SemanaActivaViewModel(appContainer().temporadaRepository) }
        }
    }
}

/**
 * Chip con la semana abierta ("Semana 3 · desde 2 dic").
 * Si no hay ninguna, dice "Sin semana abierta" en color de error. Al tocarlo lleva a Caja chica.
 */
@Composable
fun IndicadorSemana(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SemanaActivaViewModel = viewModel(factory = SemanaActivaViewModel.Factory),
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val actual = estado ?: return
    val semana = actual.semana
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                if (semana != null) "Semana ${semana.numero} · desde ${semana.fechaInicio.corta()}"
                else "Sin semana abierta"
            )
        },
        colors = if (semana == null) {
            AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.error)
        } else AssistChipDefaults.assistChipColors(),
        modifier = modifier,
    )
}
