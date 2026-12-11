package com.josliblue.puestito.ui.cash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.CierreTemporada
import com.josliblue.puestito.data.PuntoSeccion
import com.josliblue.puestito.data.VentaProducto
import com.josliblue.puestito.data.cierreTemporada
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.movimientosDe
import com.josliblue.puestito.data.puntosSecciones
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.data.ventasPorProducto
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ReporteUiState(
    val cargando: Boolean = true,
    val temporada: Temporada? = null,
    val puntos: List<PuntoSeccion> = emptyList(),
    /** Para una temporada abierta: el cierre si se terminara ahora. Para una cerrada: lo guardado. */
    val cierre: CierreTemporada? = null,
    val productos: List<VentaProducto> = emptyList(),
)

/**
 * Reporte de una temporada: ventas por sección, productos más vendidos y margen por producto.
 * @param temporadaId null = la temporada abierta.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReporteViewModel(
    temporadaId: String?,
    temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    productoRepository: ProductoRepository,
) : ViewModel() {

    private val temporada =
        if (temporadaId == null) temporadaRepository.observarTemporadaAbierta()
        else temporadaRepository.observarTemporada(temporadaId)

    val uiState: StateFlow<ReporteUiState> = temporada.flatMapLatest { t ->
        if (t == null) return@flatMapLatest flowOf(ReporteUiState(cargando = false))
        combine(
            temporadaRepository.observarSecciones(t.id),
            transaccionRepository.observarDeTemporada(t.id),
            productoRepository.observarTodos(),
        ) { secciones, transacciones, productos ->
            val abierta = secciones.firstOrNull { it.resumen == null }
            val movAbierta = movimientosDe(transacciones.filter { it.seccionID == abierta?.id })
            val calculado = cierreTemporada(secciones)
            val fondoFinal = t.fondoFinal
            val inventarioFinal = t.inventarioFinal
            val ganancia = t.ganancia
            ReporteUiState(
                cargando = false,
                temporada = t,
                puntos = puntosSecciones(secciones, abierta, movAbierta),
                cierre = if (fondoFinal != null && inventarioFinal != null && ganancia != null) {
                    CierreTemporada(fondoFinal, t.ahorros ?: calculado?.ahorros ?: 0.0, inventarioFinal, ganancia)
                } else calculado,
                productos = ventasPorProducto(transacciones, productos.associate { it.id to it.costoUnitario }),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReporteUiState())

    companion object {
        fun factory(temporadaId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ReporteViewModel(temporadaId, c.temporadaRepository, c.transaccionRepository, c.productoRepository)
            }
        }
    }
}

data class TemporadasUiState(val cargando: Boolean = true, val temporadas: List<Temporada> = emptyList())

/** Historial de temporadas cerradas, de la más nueva a la más vieja. */
class TemporadasViewModel(temporadaRepository: TemporadaRepository) : ViewModel() {
    val uiState: StateFlow<TemporadasUiState> = temporadaRepository.observarCerradas()
        .map { TemporadasUiState(cargando = false, temporadas = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TemporadasUiState())

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { TemporadasViewModel(appContainer().temporadaRepository) }
        }
    }
}
