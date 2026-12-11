package com.josliblue.puestito.ui.sales

import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.data.pagado
import com.josliblue.puestito.data.deudaPorCliente
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.LineaVenta
import com.josliblue.puestito.data.TotalesVentas
import com.josliblue.puestito.data.model.Categoria
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.repository.CategoriaRepository
import com.josliblue.puestito.data.repository.ClienteRepository
import com.josliblue.puestito.data.repository.FiadoRepository
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.data.repository.VentaRepository
import com.josliblue.puestito.data.sinStockSuficiente
import com.josliblue.puestito.data.totalVenta
import com.josliblue.puestito.data.totalesVentas
import com.josliblue.puestito.di.appContainer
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

private const val TAG = "SalesViewModel"

/** Lo que el usuario va armando antes de cobrar. */
data class Carrito(
    /** productoId → cantidad en unidades */
    val cantidades: Map<String, Int> = emptyMap(),
    val formaPago: FormaPago = FormaPago.EFECTIVO,
    val clienteId: String = "",
    /** Nombres de productos sin stock suficiente: si no está vacío, la pantalla pide confirmar. */
    val confirmarSinStock: List<String> = emptyList(),
)

data class SalesUiState(
    val cargando: Boolean = true,
    val seccion: Seccion? = null,
    val busqueda: String = "",
    /** Productos vendibles y activos que coinciden con la búsqueda. */
    val productos: List<Producto> = emptyList(),
    val carrito: Carrito = Carrito(),
    val lineas: List<LineaVenta> = emptyList(),
    val total: Double = 0.0,
    val clientes: List<Cliente> = emptyList(),
    /** Ventas de la sección abierta, de la más nueva a la más vieja (incluye anuladas). */
    val ventas: List<Transaccion> = emptyList(),
    val totales: TotalesVentas = TotalesVentas(),
    /** Categorías con al menos un producto vendible y activo, ordenadas por nombre. */
    val categorias: List<Categoria> = emptyList(),
    /** Categoría elegida en Nueva venta; "" = todas. */
    val categoriaId: String = "",
    /** clienteId → lo que debe, calculado desde sus fiados (no desde saldoFiado). */
    val deudas: Map<String, Double> = emptyMap(),
) {
    val unidadesEnCarrito: Int get() = lineas.sumOf { it.cantidad }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SalesViewModel(
    productoRepository: ProductoRepository,
    temporadaRepository: TemporadaRepository,
    transaccionRepository: TransaccionRepository,
    private val clienteRepository: ClienteRepository,
    private val ventaRepository: VentaRepository,
    fiadoRepository: FiadoRepository,
    categoriaRepository: CategoriaRepository,
) : ViewModel() {

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val busqueda = MutableStateFlow("")
    private val carrito = MutableStateFlow(Carrito())

    /** Categoría elegida en Nueva venta; "" = todas. */
    private val categoria = MutableStateFlow("")

    private val productos = productoRepository.observarTodos()
    private val categorias = categoriaRepository.observarTodas()
    private val catalogo = combine(productos, categorias) { p, c -> p to c }
    private val seccion = temporadaRepository.observarSeccionAbierta()
    private val clientes = clienteRepository.observarActivos()
    private val ventas = seccion.flatMapLatest { s ->
        if (s == null) flowOf(emptyList())
        else transaccionRepository.observarDeSeccion(s.id).map { lista ->
            lista.filter { it.tipo == TipoTransaccion.VENTA || it.tipo == TipoTransaccion.ABONO }
                // Las que aún no tienen fecha del servidor (recién hechas o sin internet) van primero.
                .sortedByDescending { it.fecha?.seconds ?: Long.MAX_VALUE }
        }
    }

    /** Cliente recién creado, hasta que llegue en la lista de Firestore. */
    private var clienteNuevo: Cliente? = null

    /** Para anular: todos los productos por id, aunque estén inactivos. */
    private var productosPorId: Map<String, Producto> = emptyMap()

    /** Fiados pendientes por id (el fiado de una venta tiene el mismo id que la venta). */
    private var fiadosPorId: Map<String, Fiado> = emptyMap()

    private val datos = combine(catalogo, seccion, clientes, ventas, fiadoRepository.observarPendientes()) { (p, cats), s, c, v, f ->
        fiadosPorId = f.associateBy { it.id }
        Datos(p, s, c, v, cats, deudaPorCliente(f))
    }

    val uiState: StateFlow<SalesUiState> = combine(datos, busqueda, carrito, categoria) { d, texto, car, catElegida ->
        productosPorId = d.productos.associateBy { it.id }
        val vendibles = d.productos.filter { it.vendible && it.activo }
        val filtro = texto.paraBuscar()
        val conVendibles = vendibles.map { it.categoriaID }.toSet()
        val categoriasVisibles = d.categorias.filter { it.id in conVendibles && it.activo }.sortedBy { it.nombre.lowercase() }
        // Si la categoría elegida ya no tiene productos vendibles, se vuelve a "todas".
        val cat = catElegida.takeIf { id -> categoriasVisibles.any { it.id == id } }.orEmpty()
        val lineas = car.cantidades.mapNotNull { (id, n) ->
            productosPorId[id]?.let { LineaVenta(it, n) }
        }.sortedBy { it.producto.nombre.lowercase() }
        SalesUiState(
            cargando = false,
            seccion = d.seccion,
            busqueda = texto,
            productos = vendibles
                .filter { filtro.isEmpty() || it.nombre.paraBuscar().contains(filtro) }
                .filter { cat.isEmpty() || it.categoriaID == cat }
                .sortedBy { it.nombre.lowercase() },
            carrito = car,
            lineas = lineas,
            total = totalVenta(lineas),
            clientes = d.clientes,
            ventas = d.ventas,
            totales = totalesVentas(d.ventas),
            categorias = categoriasVisibles,
            categoriaId = cat,
            deudas = d.deudas,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SalesUiState())

    fun buscar(texto: String) {
        busqueda.value = texto
    }

    fun elegirCategoria(id: String) {
        categoria.value = id
    }

    fun agregar(productoId: String) = cambiarCantidad(productoId, +1)

    fun quitar(productoId: String) = cambiarCantidad(productoId, -1)

    fun cambiarCantidad(productoId: String, delta: Int) {
        carrito.update { c ->
            val nueva = (c.cantidades[productoId] ?: 0) + delta
            c.copy(cantidades = if (nueva <= 0) c.cantidades - productoId else c.cantidades + (productoId to nueva))
        }
    }

    fun vaciar() {
        carrito.value = Carrito()
    }

    fun elegirFormaPago(forma: FormaPago) {
        carrito.update { it.copy(formaPago = forma) }
    }

    fun elegirCliente(clienteId: String) {
        carrito.update { it.copy(clienteId = clienteId) }
    }

    /** Crea un cliente rápido y lo deja elegido en la venta. */
    fun crearCliente(nombres: String, apellidos: String, telefono: String): String? {
        if (nombres.isBlank()) {
            avisar("Escribe el nombre del cliente.")
            return null
        }
        try {
            val (id, tarea) = clienteRepository.crear(nombres, apellidos, telefono)
            tarea.addOnFailureListener { e -> Log.e(TAG, "Error creando cliente", e); avisar("No se pudo crear el cliente.") }
            clienteNuevo = Cliente(id = id, nombres = nombres.trim(), apellidos = apellidos.trim())
            elegirCliente(id)
            return id
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Error creando cliente", e)
            avisar("No se pudo crear el cliente.")
            return null
        }
    }

    fun cancelarConfirmacion() {
        carrito.update { it.copy(confirmarSinStock = emptyList()) }
    }

    /**
     * Registra la venta.
     * @param aunqueFalteStock true cuando el usuario ya confirmó vender sin stock suficiente.
     */
    fun cobrar(aunqueFalteStock: Boolean = false) {
        val estado = uiState.value
        val seccion = estado.seccion ?: return avisar("Abre una sección en Caja chica para poder vender.")
        val lineas = estado.lineas.filter { it.cantidad > 0 }
        if (lineas.isEmpty()) return avisar("Agrega al menos un producto.")
        val car = carrito.value
        val cliente = estado.clientes.firstOrNull { it.id == car.clienteId }
            ?: clienteNuevo?.takeIf { it.id == car.clienteId }
        if (car.formaPago == FormaPago.FIADO && cliente == null) return avisar("Para fiar, elige un cliente.")

        val faltan = sinStockSuficiente(lineas)
        if (faltan.isNotEmpty() && !aunqueFalteStock) {
            carrito.update { it.copy(confirmarSinStock = faltan.map { l -> "${l.producto.nombre} (hay ${l.producto.stock})" }) }
            return
        }

        val total = estado.total
        escribir("No se pudo registrar la venta.") {
            ventaRepository.registrar(seccion.temporadaID, seccion.id, lineas, car.formaPago, cliente)
        } ?: return
        carrito.value = Carrito()
        busqueda.value = ""
        avisar("Venta registrada: ${total.comoMoneda()}")
    }

    /** Cobra en una sola acción: en efectivo, o fiado a [clienteId]. */
    fun cobrarCon(forma: FormaPago, clienteId: String = "") {
        carrito.update { it.copy(formaPago = forma, clienteId = clienteId) }
        cobrar()
    }

    fun anular(venta: Transaccion) {
        if (venta.anulada) return
        if (venta.formaPago == FormaPago.FIADO) {
            val f = fiadosPorId[venta.id]
            // Solo se anula si no tiene abonos: su saldo sigue siendo el valor completo.
            if (f == null || f.pagado || Dinero.restar(venta.valor, f.saldo) >= Dinero.CENTAVO_MEDIO) {
                return avisar("Esta venta fiada ya tiene abonos o ya está pagada; no se puede anular.")
            }
        }
        escribir("No se pudo anular la venta.") { ventaRepository.anular(venta, productosPorId, fiadosPorId[venta.id]?.saldo ?: venta.valor) } ?: return
        avisar("Venta anulada. El stock se devolvió.")
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

    /** Escritura "dispara y olvida". Devuelve null si ni siquiera se pudo armar. */
    private fun escribir(error: String, accion: () -> Task<Void>): Unit? =
        try {
            accion().addOnFailureListener { e -> Log.e(TAG, error, e); avisar(error) }
            Unit
        } catch (e: RuntimeException) {
            Log.e(TAG, error, e)
            avisar(error)
            null
        }

    private fun avisar(texto: String) {
        _mensaje.value = texto
    }

    private data class Datos(
        val productos: List<Producto>,
        val seccion: Seccion?,
        val clientes: List<Cliente>,
        val ventas: List<Transaccion>,
        val categorias: List<Categoria>,
        val deudas: Map<String, Double>,
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                SalesViewModel(
                    c.productoRepository,
                    c.temporadaRepository,
                    c.transaccionRepository,
                    c.clienteRepository,
                    c.ventaRepository,
                    c.fiadoRepository,
                    c.categoriaRepository,
                )
            }
        }
    }
}
