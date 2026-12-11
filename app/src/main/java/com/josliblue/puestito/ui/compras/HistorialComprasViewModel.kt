package com.josliblue.puestito.ui.compras

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.repository.CompraRepository
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.di.appContainer
import com.josliblue.puestito.util.Dinero
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class HistorialComprasUiState(
    val cargando: Boolean = true,
    val seccion: Seccion? = null,
    /** Compras y gastos de la sección, del más nuevo al más viejo (incluye anulados). */
    val movimientos: List<Transaccion> = emptyList(),
) {
    private val validos get() = movimientos.filter { !it.anulada }
    val totalCompras: Double get() = Dinero.sumar(validos.filter { it.tipo == TipoTransaccion.COMPRA }.map { it.valor })
    val totalGastos: Double get() = Dinero.sumar(validos.filter { it.tipo == TipoTransaccion.GASTO }.map { it.valor })
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistorialComprasViewModel(
    temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    productoRepository: ProductoRepository,
    private val compraRepository: CompraRepository,
) : ViewModel() {

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private var productosPorId: Map<String, Producto> = emptyMap()

    private val seccion = temporadaRepository.observarSeccionAbierta()
    private val movimientos = seccion.flatMapLatest { s ->
        if (s == null) flowOf(emptyList())
        else transaccionRepository.observarDeSeccion(s.id).map { lista ->
            lista.filter { it.tipo == TipoTransaccion.COMPRA || it.tipo == TipoTransaccion.GASTO }
                .sortedByDescending { it.fecha?.seconds ?: Long.MAX_VALUE }
        }
    }

    val uiState: StateFlow<HistorialComprasUiState> =
        combine(seccion, movimientos, productoRepository.observarTodos()) { s, m, p ->
            productosPorId = p.associateBy { it.id }
            HistorialComprasUiState(cargando = false, seccion = s, movimientos = m)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistorialComprasUiState())

    fun anular(t: Transaccion) {
        if (t.anulada) return
        try {
            compraRepository.anular(t, productosPorId).addOnFailureListener { e ->
                Log.e("HistorialCompras", "Error anulando", e)
                _mensaje.value = "No se pudo anular."
            }
            _mensaje.value = if (t.tipo == TipoTransaccion.COMPRA) "Compra anulada. El stock bajó otra vez." else "Gasto anulado."
        } catch (e: RuntimeException) {
            Log.e("HistorialCompras", "Error anulando", e)
            _mensaje.value = "No se pudo anular."
        }
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HistorialComprasViewModel(c.temporadaRepository, c.transaccionRepository, c.productoRepository, c.compraRepository)
            }
        }
    }
}
