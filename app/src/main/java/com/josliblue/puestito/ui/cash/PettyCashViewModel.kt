package com.josliblue.puestito.ui.cash

import com.josliblue.puestito.data.ventasPorProducto
import com.josliblue.puestito.data.VentaProducto
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.gastosYDeudasPorSeccion
import com.josliblue.puestito.data.GastosDeudasSeccion
import com.josliblue.puestito.data.fondoSiguienteSeccion
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.CierreTemporada
import com.josliblue.puestito.data.InicioSeccion
import com.josliblue.puestito.data.MovimientosSeccion
import com.josliblue.puestito.data.PuntoSeccion
import com.josliblue.puestito.data.ValoresCierreSeccion
import com.josliblue.puestito.data.resumenDesdeModal
import com.josliblue.puestito.data.cierreTemporada
import com.josliblue.puestito.data.efectivoEsperado
import com.josliblue.puestito.data.flujoAnterior
import com.josliblue.puestito.data.inicioSiguienteSeccion
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.movimientosDe
import com.josliblue.puestito.data.puntosSecciones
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
    val seccionAbierta: Seccion? = null,
    /** Secciones de la temporada abierta, de la más nueva a la más vieja. */
    val secciones: List<Seccion> = emptyList(),
    /** Movimientos de la sección abierta, en vivo. */
    val movimientos: MovimientosSeccion = MovimientosSeccion(),
    /** stock × costo de los productos, ahora mismo. */
    val valorInventarioActual: Double = 0.0,
    /** Sugerencia para abrir la temporada o la sección siguiente. */
    val inicio: InicioSeccion = InicioSeccion(1, 0.0, 0.0),
    val flujoAnterior: Double = 0.0,
    /** Transacciones de la temporada (para las deudas por sección). */
    val transaccionesTemporada: List<Transaccion> = emptyList(),
    /** Productos más vendidos de la temporada (ventas no anuladas), con el costo por unidad actual. */
    val productosVendidos: List<VentaProducto> = emptyList(),
) {
    val efectivoEsperado: Double
        get() = seccionAbierta?.let { efectivoEsperado(it.fondoInicial, movimientos) } ?: 0.0

    /** Secciones en orden para los gráficos; la abierta va al final con sus movimientos en vivo. */
    val puntos: List<PuntoSeccion> by lazy { puntosSecciones(secciones, seccionAbierta, movimientos) }

    /** Gastos y deudas (fiado) por sección, para el segundo gráfico. */
    val gastosDeudas: List<GastosDeudasSeccion> by lazy {
        gastosYDeudasPorSeccion(puntos, secciones + listOfNotNull(seccionAbierta), transaccionesTemporada)
    }

    /** Lo que se guardaría al terminar la temporada ahora (null si no hay secciones cerradas). */
    val cierre: CierreTemporada? by lazy { cierreTemporada(secciones) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PettyCashViewModel(
    private val temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    productoRepository: ProductoRepository,
) : ViewModel() {

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val temporada = temporadaRepository.observarTemporadaAbierta()
    private val seccionAbierta = temporadaRepository.observarSeccionAbierta()

    private val secciones = temporada.flatMapLatest { t ->
        if (t == null) flowOf(emptyList()) else temporadaRepository.observarSecciones(t.id)
    }

    private val movimientos = seccionAbierta.flatMapLatest { s ->
        if (s == null) flowOf(MovimientosSeccion())
        else transaccionRepository.observarDeSeccion(s.id).map { movimientosDe(it) }
    }

    private val productos = productoRepository.observarTodos()
    private val inventario = productos.map { valorInventario(it) }

    private val transaccionesTemporada = temporada.flatMapLatest { t ->
        if (t == null) flowOf(emptyList()) else transaccionRepository.observarDeTemporada(t.id)
    }
    private val datos = combine(inventario, transaccionesTemporada, productos) { inv, tr, p ->
        Triple(inv, tr, ventasPorProducto(tr, p.associate { it.id to it.costoUnitario }))
    }

    val uiState: StateFlow<PettyCashUiState> =
        combine(temporada, seccionAbierta, secciones, movimientos, datos) { t, s, lista, mov, (inv, tr, vendidos) ->
            PettyCashUiState(
                cargando = false,
                temporada = t,
                seccionAbierta = s,
                secciones = lista,
                movimientos = mov,
                valorInventarioActual = inv,
                inicio = if (t == null) InicioSeccion(1, 0.0, inv)
                else inicioSiguienteSeccion(lista, t.fondoInicial, t.inventarioInicial),
                flujoAnterior = flujoAnterior(lista),
                transaccionesTemporada = tr,
                productosVendidos = vendidos,
            )
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            PettyCashUiState(),
        )

    /** Abre la temporada (temporada) y su sección 1. @return true si se guardó (para cerrar el modal). */
    fun abrirTemporada(fondoTexto: String, inventarioTexto: String): Boolean {
        val estado = uiState.value
        if (estado.temporada != null) return falso("Ya hay una temporada abierta.")
        val fondo = leerMonto(fondoTexto, "fondo inicial") ?: return false
        val inventario = leerMonto(inventarioTexto, "inventario inicial") ?: return false
        return escribir("No se pudo iniciar la temporada.") { temporadaRepository.abrirTemporada(fondo, inventario) }
    }

    /** Abre la sección siguiente de la temporada abierto. @return true si se guardó. */
    fun abrirSeccion(fondoTexto: String, inventarioTexto: String): Boolean {
        val estado = uiState.value
        val temporada = estado.temporada ?: return falso("Primero inicia una temporada.")
        if (estado.seccionAbierta != null) return falso("Ya hay una sección abierta. Ciérrala primero.")
        val fondo = leerMonto(fondoTexto, "fondo inicial") ?: return false
        val inventario = leerMonto(inventarioTexto, "inventario inicial") ?: return false
        return escribir("No se pudo abrir la sección.") {
            temporadaRepository.abrirSeccion(temporada.id, estado.inicio.numero, fondo, inventario)
        }
    }

    /**
     * Cierra la sección abierta con los valores del modal (compras, sobrante, ventas, ahorros e
     * inventario final, todos editables). @return true si se guardó.
     */
    fun cerrarSeccion(
        comprasTexto: String,
        sobranteTexto: String,
        ventasTexto: String,
        flujoTexto: String,
        ahorrosTexto: String,
        inventarioTexto: String,
    ): Boolean {
        val estado = uiState.value
        val seccion = estado.seccionAbierta ?: return false
        val compras = leerMonto(comprasTexto, "compras") ?: return false
        // El sobrante puede ser negativo si las compras superaron el fondo.
        val sobrante = Dinero.parsear(sobranteTexto) ?: return falso("Revisa el efectivo sobrante.")
        val ventas = leerMonto(ventasTexto, "ventas") ?: return false
        val ahorros = if (ahorrosTexto.isBlank()) 0.0 else leerMonto(ahorrosTexto, "ahorros") ?: return false
        val inventario = leerMonto(inventarioTexto, "inventario final") ?: return false
        // El flujo puede ser negativo.
        val flujo = Dinero.parsear(flujoTexto) ?: return falso("Revisa el flujo de caja neto.")
        // Los ahorros no pueden dejar la caja en negativo (ahorros ≤ sobrante + ventas).
        if (fondoSiguienteSeccion(sobrante, ventas, ahorros) < 0) return falso("Los ahorros no pueden ser más que el sobrante más las ventas.")
        val resumen = resumenDesdeModal(seccion, ValoresCierreSeccion(compras, sobrante, ventas, ahorros, inventario, flujo), estado.flujoAnterior)
        return escribir("No se pudo cerrar la sección.") { temporadaRepository.cerrarSeccion(seccion.id, resumen) }
    }

    /** Cierra la temporada con el fondo final y el inventario final (editables). @return true si se guardó. */
    fun cerrarTemporada(fondoTexto: String, inventarioTexto: String): Boolean {
        val estado = uiState.value
        val temporada = estado.temporada ?: return false
        val abierta = estado.seccionAbierta
        if (abierta != null) return falso("Cierra la sección ${abierta.numero} antes de cerrar la temporada.")
        val cierre = estado.cierre ?: return falso("Cierra al menos una sección antes de cerrar la temporada.")
        val fondo = leerMonto(fondoTexto, "fondo final") ?: return false
        val inventario = leerMonto(inventarioTexto, "inventario final") ?: return false
        return escribir("No se pudo cerrar la temporada.") {
            temporadaRepository.cerrarTemporada(temporada.id, cierre.copy(fondoFinal = fondo, inventarioFinal = inventario))
        }
    }

    fun mensajeMostrado() {
        _mensaje.value = null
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
    private fun escribir(error: String, accion: () -> Task<Void>): Boolean =
        try {
            accion().addOnFailureListener { e ->
                Log.e(TAG, error, e)
                avisar(error)
            }
            true
        } catch (e: IllegalStateException) {
            Log.e(TAG, error, e)
            avisar(error)
            false
        }

    private fun falso(texto: String): Boolean {
        avisar(texto)
        return false
    }

    private fun avisar(texto: String) {
        _mensaje.value = texto
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                PettyCashViewModel(c.temporadaRepository, c.transaccionRepository, c.productoRepository)
            }
        }
    }
}
