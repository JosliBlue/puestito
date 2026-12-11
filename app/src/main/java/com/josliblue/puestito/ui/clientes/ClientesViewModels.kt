package com.josliblue.puestito.ui.clientes

import com.josliblue.puestito.data.pagado
import com.josliblue.puestito.data.pendiente
import com.josliblue.puestito.data.saldosACorregir
import com.josliblue.puestito.data.saldoAFavor
import com.josliblue.puestito.data.deudaCalculada
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.model.Abono
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.repartirAbono
import com.josliblue.puestito.data.repository.ClienteRepository
import com.josliblue.puestito.data.repository.FiadoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.nombreCompleto
import com.josliblue.puestito.di.appContainer
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda
import com.josliblue.puestito.util.paraBuscar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "Clientes"

// ---------- Lista de clientes ----------

data class ClientesUiState(
    val cargando: Boolean = true,
    val busqueda: String = "",
    val mostrarInactivos: Boolean = false,
    val clientes: List<Cliente> = emptyList(),
)

class ClientesViewModel(clienteRepository: ClienteRepository) : ViewModel() {
    private val busqueda = MutableStateFlow("")
    private val inactivos = MutableStateFlow(false)

    val uiState: StateFlow<ClientesUiState> =
        combine(clienteRepository.observarTodos(), busqueda, inactivos) { todos, texto, verInactivos ->
            val filtro = texto.paraBuscar()
            val lista = todos
                .filter { verInactivos || it.activo }
                .filter { filtro.isEmpty() || it.nombreCompleto().paraBuscar().contains(filtro) || it.telefono.orEmpty().contains(texto.trim()) }
                // Por nombre (sin tildes ni mayúsculas). Las deudas se ven en Deudores.
                .sortedBy { it.nombreCompleto().paraBuscar() }
            ClientesUiState(
                cargando = false,
                busqueda = texto,
                mostrarInactivos = verInactivos,
                clientes = lista,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClientesUiState())

    fun buscar(texto: String) { busqueda.value = texto }
    fun mostrarInactivos(valor: Boolean) { inactivos.value = valor }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { ClientesViewModel(appContainer().clienteRepository) }
        }
    }
}

// ---------- Un cliente: datos, fiados y abonos ----------

enum class FiltroFiados { PENDIENTES, PAGADOS, TODOS }

data class FormCliente(val nombres: String = "", val apellidos: String = "", val telefono: String = "")

data class ClienteUiState(
    val esNuevo: Boolean = true,
    val cargando: Boolean = false,
    val form: FormCliente = FormCliente(),
    val cliente: Cliente? = null,
    val seccion: Seccion? = null,
    val filtro: FiltroFiados = FiltroFiados.PENDIENTES,
    /** Fiados del cliente según el filtro, del más nuevo al más viejo. */
    val fiados: List<Fiado> = emptyList(),
    /** Lo que debe, calculado desde sus fiados pendientes (es lo que se muestra, no saldoFiado). */
    val saldo: Double = 0.0,
    /** Saldo a favor (solo si dos teléfonos cobraron de más el mismo fiado). */
    val aFavor: Double = 0.0,
    /** true mientras se registra un abono: el botón Registrar del diálogo queda deshabilitado. */
    val registrando: Boolean = false,
    val fiadoAbierto: String? = null,
    val abonosAbiertos: List<Abono> = emptyList(),
    /** true cuando hay que volver atrás (cliente nuevo guardado). */
    val listo: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ClienteViewModel(
    savedStateHandle: SavedStateHandle,
    private val clienteRepository: ClienteRepository,
    private val fiadoRepository: FiadoRepository,
    temporadaRepository: TemporadaRepository,
) : ViewModel() {

    private val clienteId: String = savedStateHandle.get<String>("clienteId").orEmpty().let { if (it == "nuevo") "" else it }
    private val esNuevo = clienteId.isEmpty()

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val form = MutableStateFlow(FormCliente())
    private val filtro = MutableStateFlow(FiltroFiados.PENDIENTES)
    private val abierto = MutableStateFlow<String?>(null)
    private val listo = MutableStateFlow(false)
    private val registrando = MutableStateFlow(false)

    /** Id de la transacción ABONO del diálogo abierto; null = no hay pago por registrar. */
    private var idAbono: String? = null

    /** El saldoFiado de este cliente ya se revisó en esta pantalla (para no corregir en bucle). */
    private var saldoRevisado = false

    private val cliente = if (esNuevo) flowOf(null) else clienteRepository.observar(clienteId)
    private val todosLosFiados = if (esNuevo) flowOf(emptyList()) else fiadoRepository.observarDeCliente(clienteId)
    private val abonos = abierto.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else fiadoRepository.observarAbonos(id) }
    private val seccion = temporadaRepository.observarSeccionAbierta()

    /** Fiados completos (sin filtrar), para repartir abonos. */
    private var fiadosActuales: List<Fiado> = emptyList()

    init {
        // Llena el formulario una sola vez con los datos guardados.
        if (!esNuevo) {
            // Si el saldoFiado guardado no cuadra con sus fiados (ya leídos del servidor), se corrige.
            // Una sola vez por pantalla, para no entrar en bucle con el listener.
            viewModelScope.launch {
                combine(cliente, fiadoRepository.observarDeClienteConOrigen(clienteId)) { c, (f, delServidor) -> Triple(c, f, delServidor) }
                    .collect { (c, f, delServidor) ->
                        if (saldoRevisado || c == null || !delServidor) return@collect
                        saldoRevisado = true
                        saldosACorregir(listOf(c), f).forEach { (cl, valor) ->
                            escribir("No se pudo corregir la deuda.") { fiadoRepository.corregirSaldoCliente(cl.id, valor) } ?: return@forEach
                            avisar("Corregí la deuda de ${cl.nombreCompleto()}")
                        }
                    }
            }
            viewModelScope.launch {
                cliente.collect { c ->
                    if (c != null && form.value == FormCliente()) {
                        form.value = FormCliente(c.nombres, c.apellidos, c.telefono.orEmpty())
                    }
                }
            }
        }
    }

    private val datos = combine(cliente, todosLosFiados, seccion, abonos) { c, f, s, a -> Datos(c, f, s, a) }
    private val datosYRegistrando = combine(datos, registrando) { d, r -> d to r }

    val uiState: StateFlow<ClienteUiState> = combine(datosYRegistrando, form, filtro, abierto, listo) { (d, reg), f, fil, ab, ok ->
        fiadosActuales = d.fiados
        ClienteUiState(
            esNuevo = esNuevo,
            cargando = !esNuevo && d.cliente == null,
            form = f,
            cliente = d.cliente,
            seccion = d.seccion,
            filtro = fil,
            fiados = d.fiados.filter {
                when (fil) {
                    FiltroFiados.PENDIENTES -> it.pendiente
                    FiltroFiados.PAGADOS -> !it.anulado && it.pagado
                    FiltroFiados.TODOS -> true
                }
            },
            saldo = deudaCalculada(d.fiados),
            aFavor = saldoAFavor(d.fiados),
            registrando = reg,
            fiadoAbierto = ab,
            abonosAbiertos = if (ab == null) emptyList() else d.abonos,
            listo = ok,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ClienteUiState(esNuevo = esNuevo, cargando = !esNuevo))

    fun cambiarForm(nuevo: FormCliente) { form.value = nuevo }
    fun elegirFiltro(f: FiltroFiados) { filtro.value = f }
    fun abrirFiado(id: String) = abierto.update { if (it == id) null else id }

    fun guardar() {
        val f = form.value
        if (f.nombres.isBlank()) return avisar("Escribe el nombre del cliente.")
        if (esNuevo) {
            escribir("No se pudo crear el cliente.") { clienteRepository.crear(f.nombres, f.apellidos, f.telefono).second } ?: return
            listo.value = true
        } else {
            escribir("No se pudo guardar.") { clienteRepository.actualizar(clienteId, f.nombres, f.apellidos, f.telefono) } ?: return
            avisar("Cliente guardado.")
        }
    }

    fun cambiarActivo(activo: Boolean) {
        escribir("No se pudo cambiar.") { clienteRepository.cambiarActivo(clienteId, activo) } ?: return
        avisar(if (activo) "Cliente reactivado." else "Cliente desactivado. Ya no sale al vender.")
    }

    /** Lo que se le abonaría a cada fiado si paga [montoTexto]. Vacío si el monto no es válido. */
    fun vistaPreviaAbono(montoTexto: String): List<Pair<Fiado, Double>> {
        val monto = Dinero.parsear(montoTexto) ?: return emptyList()
        return if (monto <= 0) emptyList() else repartirAbono(fiadosActuales, monto)
    }

    /** Se llama al abrir el diálogo de abono: prepara un id nuevo para ese pago. */
    fun prepararAbono() {
        idAbono = fiadoRepository.nuevoIdAbono()
        registrando.value = false
    }

    /**
     * Registra el pago del cliente, repartido entre sus fiados pendientes. Devuelve true si se registró.
     * Contra el doble toque: mientras se registra no hace nada, y el id del pago se usa una sola vez.
     */
    fun registrarAbono(montoTexto: String): Boolean {
        if (registrando.value) return false
        val id = idAbono ?: return false
        val estado = uiState.value
        val seccion = estado.seccion ?: return falso("Abre una sección en Caja chica para cobrar abonos.")
        val c = estado.cliente ?: return false
        val monto = Dinero.parsear(montoTexto)
        if (monto == null || monto <= 0) return falso("Revisa el monto.")
        if (Dinero.restar(monto, estado.saldo) >= Dinero.CENTAVO_MEDIO) return falso("El abono es más de lo que debe (${estado.saldo.comoMoneda()}).")
        val reparto = repartirAbono(fiadosActuales, monto)
        if (reparto.isEmpty()) return falso("No tiene fiados pendientes.")
        registrando.value = true
        val armado = escribir("No se pudo registrar el abono.") { fiadoRepository.registrarAbono(id, seccion, c, reparto) }
        registrando.value = false
        armado ?: return false
        idAbono = null
        avisar("Abono de ${monto.comoMoneda()} registrado.")
        return true
    }

    fun mensajeMostrado() { _mensaje.value = null }

    private fun escribir(error: String, accion: () -> Task<Void>): Unit? =
        try {
            accion().addOnFailureListener { e -> Log.e(TAG, error, e); avisar(error) }
            Unit
        } catch (e: RuntimeException) {
            Log.e(TAG, error, e)
            avisar(error)
            null
        }

    private fun avisar(texto: String) { _mensaje.value = texto }
    private fun falso(texto: String): Boolean { avisar(texto); return false }

    private data class Datos(val cliente: Cliente?, val fiados: List<Fiado>, val seccion: Seccion?, val abonos: List<Abono>)

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ClienteViewModel(createSavedStateHandle(), c.clienteRepository, c.fiadoRepository, c.temporadaRepository)
            }
        }
    }
}
