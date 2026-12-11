package com.josliblue.puestito.ui.sales

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.josliblue.puestito.data.repository.nombreCompleto
import com.josliblue.puestito.data.repository.ClienteRepository
import com.josliblue.puestito.data.saldosACorregir
import android.util.Log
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

private const val TAG = "Ventas"

data class VentasUiState(
    val cargando: Boolean = true,
    val seccion: Seccion? = null,
    /** Ventas de la sección abierta, de la más nueva a la más vieja (incluye anuladas). */
    val ventas: List<Transaccion> = emptyList(),
    val totales: TotalesVentas = TotalesVentas(),
    /** Clientes con fiados pendientes, del que más debe al que menos. */
    val deudores: List<Deudor> = emptyList(),
)

/** Pantalla principal de Ventas: resumen de la sección, últimas ventas y deudores. */
@OptIn(ExperimentalCoroutinesApi::class)
class VentasViewModel(
    temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    private val fiadoRepository: FiadoRepository,
    clienteRepository: ClienteRepository,
) : ViewModel() {

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    /** Clientes cuyo saldoFiado ya se revisó en este ViewModel (para no corregir en bucle). */
    private val revisados = mutableSetOf<String>()

    init {
        // Si el saldoFiado guardado de un cliente no cuadra con sus fiados pendientes
        // (ya leídos del servidor), se corrige una vez.
        viewModelScope.launch {
            combine(clienteRepository.observarTodos(), fiadoRepository.observarPendientesConOrigen()) { c, (f, delServidor) ->
                if (delServidor) saldosACorregir(c.filter { it.id !in revisados }, f) else emptyList()
            }.collect { lista ->
                lista.forEach { (cliente, valor) ->
                    revisados += cliente.id
                    try {
                        fiadoRepository.corregirSaldoCliente(cliente.id, valor)
                            .addOnFailureListener { e -> Log.e(TAG, "No se pudo corregir la deuda", e) }
                        _mensaje.value = "Corregí la deuda de ${cliente.nombreCompleto()}"
                    } catch (e: RuntimeException) {
                        Log.e(TAG, "No se pudo corregir la deuda", e)
                    }
                }
            }
        }
    }

    fun mensajeMostrado() { _mensaje.value = null }

    private val seccion = temporadaRepository.observarSeccionAbierta()

    private val ventas = seccion.flatMapLatest { s ->
        if (s == null) flowOf(emptyList())
        else transaccionRepository.observarDeSeccion(s.id).map { lista ->
            lista.filter { it.tipo == TipoTransaccion.VENTA || it.tipo == TipoTransaccion.ABONO }
                .sortedByDescending { it.fecha?.seconds ?: Long.MAX_VALUE }
        }
    }

    val uiState: StateFlow<VentasUiState> =
        combine(seccion, ventas, fiadoRepository.observarPendientes()) { s, v, f ->
            VentasUiState(
                cargando = false,
                seccion = s,
                ventas = v,
                totales = totalesVentas(v),
                deudores = deudores(f),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), VentasUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                VentasViewModel(c.temporadaRepository, c.transaccionRepository, c.fiadoRepository, c.clienteRepository)
            }
        }
    }
}
