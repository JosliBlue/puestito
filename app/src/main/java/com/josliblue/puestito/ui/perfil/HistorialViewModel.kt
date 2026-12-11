package com.josliblue.puestito.ui.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.TipoHistorial
import com.josliblue.puestito.data.filtrarHistorial
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.data.totalHistorial
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn

data class HistorialUiState(
    val cargando: Boolean = true,
    /** Todas las temporadas, de la más nueva a la más vieja (la abierta primero). */
    val temporadas: List<Temporada> = emptyList(),
    val temporada: Temporada? = null,
    /** Secciones de la temporada elegida, en orden (S1, S2…). */
    val secciones: List<Seccion> = emptyList(),
    /** null = todas las secciones. */
    val seccionId: String? = null,
    val tipo: TipoHistorial = TipoHistorial.VENTAS,
    /** Los movimientos que se muestran ahora (por partes de [HistorialViewModel.POR_PAGINA]). */
    val movimientos: List<Transaccion> = emptyList(),
    val cantidad: Int = 0,
    val total: Double = 0.0,
    val cargandoMovimientos: Boolean = true,
) {
    val hayMas: Boolean get() = movimientos.size < cantidad
}

private data class Filtros(val temporadaId: String?, val seccionId: String?, val tipo: TipoHistorial)

/**
 * Historial completo de Perfil: todas las ventas, gastos y abonos por temporada y sección.
 * Lee por temporadaID (todas las secciones) o por seccionID: un solo filtro, sin índices nuevos.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HistorialViewModel(
    temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
) : ViewModel() {

    private val temporadaElegida = MutableStateFlow<String?>(null)
    private val seccionElegida = MutableStateFlow<String?>(null)
    private val tipo = MutableStateFlow(TipoHistorial.VENTAS)
    private val limite = MutableStateFlow(POR_PAGINA)

    private val temporadas = combine(
        temporadaRepository.observarTemporadaAbierta(),
        temporadaRepository.observarCerradas(),
    ) { abierta, cerradas -> listOfNotNull(abierta) + cerradas.filter { it.id != abierta?.id } }

    /** La temporada elegida; si no se eligió (o ya no existe), la más nueva. */
    private val temporada = combine(temporadas, temporadaElegida) { lista, id ->
        lista to (lista.firstOrNull { it.id == id } ?: lista.firstOrNull())
    }

    private val secciones = temporada.flatMapLatest { (_, t) ->
        if (t == null) flowOf(emptyList())
        else temporadaRepository.observarSecciones(t.id).map { it.sortedBy { s -> s.numero } }
    }

    private val filtros = combine(temporada, seccionElegida, tipo) { (_, t), s, tp -> Filtros(t?.id, s, tp) }

    /** null mientras llegan los movimientos de los filtros nuevos. */
    private val movimientos = filtros.flatMapLatest { f ->
        when {
            f.temporadaId == null -> flowOf(emptyList())
            f.seccionId == null -> transaccionRepository.observarDeTemporada(f.temporadaId)
            else -> transaccionRepository.observarDeSeccion(f.seccionId)
        }.map<List<Transaccion>, List<Transaccion>?> { filtrarHistorial(it, f.tipo, f.seccionId) }.onStart { emit(null) }
    }

    val uiState: StateFlow<HistorialUiState> =
        combine(temporada, secciones, filtros, movimientos, limite) { (lista, t), secs, f, movs, n ->
            val todos = movs.orEmpty()
            HistorialUiState(
                cargando = false,
                temporadas = lista,
                temporada = t,
                secciones = secs,
                seccionId = f.seccionId,
                tipo = f.tipo,
                movimientos = todos.take(n),
                cantidad = todos.size,
                total = totalHistorial(todos),
                cargandoMovimientos = movs == null,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistorialUiState())

    fun elegirTemporada(id: String) {
        temporadaElegida.value = id
        seccionElegida.value = null
        limite.value = POR_PAGINA
    }

    /** @param id null = todas las secciones. */
    fun elegirSeccion(id: String?) {
        seccionElegida.value = id
        limite.value = POR_PAGINA
    }

    fun elegirTipo(t: TipoHistorial) {
        tipo.value = t
        limite.value = POR_PAGINA
    }

    /** Muestra los siguientes [POR_PAGINA] movimientos (se llama al acercarse al final). */
    fun cargarMas() {
        if (uiState.value.hayMas) limite.value += POR_PAGINA
    }

    companion object {
        const val POR_PAGINA = 10

        val Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                HistorialViewModel(c.temporadaRepository, c.transaccionRepository)
            }
        }
    }
}
