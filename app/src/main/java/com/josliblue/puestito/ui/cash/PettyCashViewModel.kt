package com.josliblue.puestito.ui.cash

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.CierreTemporada
import com.josliblue.puestito.data.InicioSemana
import com.josliblue.puestito.data.MovimientosSemana
import com.josliblue.puestito.data.PuntoSemana
import com.josliblue.puestito.data.calcularResumen
import com.josliblue.puestito.data.cierreTemporada
import com.josliblue.puestito.data.efectivoEsperado
import com.josliblue.puestito.data.flujoAnterior
import com.josliblue.puestito.data.inicioSiguienteSemana
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.movimientosDe
import com.josliblue.puestito.data.puntosSemanas
import com.josliblue.puestito.data.repository.AuthRepository
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.di.appContainer
import com.josliblue.puestito.ui.inventory.valorInventario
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
import kotlinx.coroutines.launch

private const val TAG = "PettyCashViewModel"

data class PettyCashUiState(
    val cargando: Boolean = true,
    val temporada: Temporada? = null,
    val semanaAbierta: Seccion? = null,
    /** Semanas de la temporada abierta, de la más nueva a la más vieja. */
    val semanas: List<Seccion> = emptyList(),
    /** Movimientos de la semana abierta, en vivo. */
    val movimientos: MovimientosSemana = MovimientosSemana(),
    /** stock × costo de los productos, ahora mismo. */
    val valorInventarioActual: Double = 0.0,
    /** Sugerencia para abrir la temporada o la semana siguiente. */
    val inicio: InicioSemana = InicioSemana(1, 0.0, 0.0),
    val flujoAnterior: Double = 0.0,
    val correo: String = "",
) {
    val efectivoEsperado: Double
        get() = semanaAbierta?.let { efectivoEsperado(it.fondoInicial, movimientos) } ?: 0.0

    /** Semanas en orden para los gráficos; la abierta va al final con sus movimientos en vivo. */
    val puntos: List<PuntoSemana> by lazy { puntosSemanas(semanas, semanaAbierta, movimientos) }

    /** Lo que se guardaría al terminar la temporada ahora (null si no hay semanas cerradas). */
    val cierre: CierreTemporada? by lazy { cierreTemporada(semanas) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PettyCashViewModel(
    private val authRepository: AuthRepository,
    private val temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    productoRepository: ProductoRepository,
) : ViewModel() {

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val temporada = temporadaRepository.observarTemporadaAbierta()
    private val semanaAbierta = temporadaRepository.observarSeccionAbierta()

    private val semanas = temporada.flatMapLatest { t ->
        if (t == null) flowOf(emptyList()) else temporadaRepository.observarSecciones(t.id)
    }

    private val movimientos = semanaAbierta.flatMapLatest { s ->
        if (s == null) flowOf(MovimientosSemana())
        else transaccionRepository.observarDeSeccion(s.id).map { movimientosDe(it) }
    }

    private val inventario = productoRepository.observarTodos().map { valorInventario(it) }

    val uiState: StateFlow<PettyCashUiState> =
        combine(temporada, semanaAbierta, semanas, movimientos, inventario) { t, s, lista, mov, inv ->
            PettyCashUiState(
                cargando = false,
                temporada = t,
                semanaAbierta = s,
                semanas = lista,
                movimientos = mov,
                valorInventarioActual = inv,
                inicio = if (t == null) InicioSemana(1, 0.0, inv)
                else inicioSiguienteSemana(lista, t.fondoInicial, t.inventarioInicial),
                flujoAnterior = flujoAnterior(lista),
                correo = authRepository.usuarioActual?.email.orEmpty(),
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PettyCashUiState(correo = authRepository.usuarioActual?.email.orEmpty()),
        )

    /** Abre la temporada y su semana 1. */
    fun abrirTemporada(fondoTexto: String, inventarioTexto: String) {
        val estado = uiState.value
        if (estado.temporada != null) return avisar("Ya hay una temporada abierta.")
        val fondo = leerMonto(fondoTexto, "fondo inicial") ?: return
        val inventario = leerMonto(inventarioTexto, "inventario inicial") ?: return
        escribir("No se pudo abrir la temporada.") { temporadaRepository.abrirTemporada(fondo, inventario) }
    }

    /** Abre la semana siguiente de la temporada abierta. */
    fun abrirSemana(fondoTexto: String, inventarioTexto: String) {
        val estado = uiState.value
        val temporada = estado.temporada ?: return avisar("Primero abre una temporada.")
        if (estado.semanaAbierta != null) return avisar("Ya hay una semana abierta. Ciérrala primero.")
        val fondo = leerMonto(fondoTexto, "fondo inicial") ?: return
        val inventario = leerMonto(inventarioTexto, "inventario inicial") ?: return
        escribir("No se pudo abrir la semana.") {
            temporadaRepository.abrirSeccion(temporada.id, estado.inicio.numero, fondo, inventario)
        }
    }

    /** Cierra la semana abierta con lo contado, los ahorros y el inventario final. */
    fun cerrarSemana(contadoTexto: String, ahorrosTexto: String, inventarioTexto: String) {
        val estado = uiState.value
        val semana = estado.semanaAbierta ?: return
        val contado = leerMonto(contadoTexto, "efectivo contado") ?: return
        val ahorros = leerMonto(ahorrosTexto, "ahorros") ?: return
        val inventario = leerMonto(inventarioTexto, "inventario final") ?: return
        if (ahorros > contado) return avisar("Los ahorros no pueden ser más que el efectivo contado.")
        val resumen = calcularResumen(semana, estado.movimientos, contado, ahorros, inventario, estado.flujoAnterior)
        escribir("No se pudo cerrar la semana.") { temporadaRepository.cerrarSeccion(semana.id, resumen) }
    }

    /** Cierra la temporada con el fondo final, el inventario final y la ganancia total. */
    fun terminarTemporada() {
        val estado = uiState.value
        val temporada = estado.temporada ?: return
        val abierta = estado.semanaAbierta
        if (abierta != null) return avisar("Cierra la semana ${abierta.numero} antes de terminar la temporada.")
        val cierre = estado.cierre ?: return avisar("Cierra al menos una semana antes de terminar la temporada.")
        escribir("No se pudo terminar la temporada.") { temporadaRepository.cerrarTemporada(temporada.id, cierre) }
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    /** Al cerrar sesión, SesionViewModel lo detecta y vuelve al login. */
    fun cerrarSesion() {
        viewModelScope.launch { authRepository.cerrarSesion() }
    }

    private fun leerMonto(texto: String, campo: String): Double? {
        val valor = Dinero.parsear(texto)
        if (valor == null || valor < 0) {
            avisar("Revisa el $campo: debe ser un número de 0 o más.")
            return null
        }
        return valor
    }

    /** Escritura "dispara y olvida": sin internet queda en cola y se sube sola después. */
    private fun escribir(error: String, accion: () -> Task<Void>) {
        try {
            accion().addOnFailureListener { e ->
                Log.e(TAG, error, e)
                avisar(error)
            }
        } catch (e: IllegalStateException) {
            Log.e(TAG, error, e)
            avisar(error)
        }
    }

    private fun avisar(texto: String) {
        _mensaje.value = texto
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PettyCashViewModel(c.authRepository, c.temporadaRepository, c.transaccionRepository, c.productoRepository)
            }
        }
    }
}
