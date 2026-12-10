package com.josliblue.puestito.ui.sales

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.Deudor
import com.josliblue.puestito.data.TotalesVentas
import com.josliblue.puestito.data.deudores
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.repository.FiadoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.data.totalesVentas
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class VentasUiState(
    val cargando: Boolean = true,
    val semana: Seccion? = null,
    /** Ventas de la semana abierta, de la más nueva a la más vieja (incluye anuladas). */
    val ventas: List<Transaccion> = emptyList(),
    val totales: TotalesVentas = TotalesVentas(),
    /** Clientes con fiados pendientes, del que más debe al que menos. */
    val deudores: List<Deudor> = emptyList(),
)

/** Pantalla principal de Ventas: resumen de la semana, últimas ventas y deudores. */
@OptIn(ExperimentalCoroutinesApi::class)
class VentasViewModel(
    temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    fiadoRepository: FiadoRepository,
) : ViewModel() {

    private val semana = temporadaRepository.observarSeccionAbierta()

    private val ventas = semana.flatMapLatest { s ->
        if (s == null) flowOf(emptyList())
        else transaccionRepository.observarDeSeccion(s.id).map { lista ->
            lista.filter { it.tipo == TipoTransaccion.VENTA || it.tipo == TipoTransaccion.ABONO }
                .sortedByDescending { it.fecha?.seconds ?: Long.MAX_VALUE }
        }
    }

    val uiState: StateFlow<VentasUiState> =
        combine(semana, ventas, fiadoRepository.observarPendientes()) { s, v, f ->
            VentasUiState(
                cargando = false,
                semana = s,
                ventas = v,
                totales = totalesVentas(v),
                deudores = deudores(f),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VentasUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                VentasViewModel(c.temporadaRepository, c.transaccionRepository, c.fiadoRepository)
            }
        }
    }
}
