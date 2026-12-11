package com.josliblue.puestito.ui.compras

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.LineaCompra
import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Tienda
import com.josliblue.puestito.data.repository.CompraRepository
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TemporadaRepository
import com.josliblue.puestito.data.repository.TiendaRepository
import com.josliblue.puestito.data.totalCompra
import com.josliblue.puestito.di.appContainer
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda
import com.josliblue.puestito.util.paraBuscar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "NuevaCompraViewModel"

enum class ModoCompra { COMPRA, GASTO }

/** El producto que se está agregando, con sus precios guardados (para sugerir el valor). */
data class ProductoEnEdicion(val producto: Producto, val precios: List<Precio>?)

data class Borrador(
    val modo: ModoCompra = ModoCompra.COMPRA,
    val tiendaId: String = "",
    val busqueda: String = "",
    val lineas: List<LineaCompra> = emptyList(),
    val editando: ProductoEnEdicion? = null,
)

data class NuevaCompraUiState(
    val cargando: Boolean = true,
    val seccion: Seccion? = null,
    val tiendas: List<Tienda> = emptyList(),
    /** Productos comprables y activos que coinciden con la búsqueda. */
    val productos: List<Producto> = emptyList(),
    val borrador: Borrador = Borrador(),
) {
    val total: Double get() = totalCompra(borrador.lineas)
    val tienda: Tienda? get() = tiendas.firstOrNull { it.id == borrador.tiendaId }
}

class NuevaCompraViewModel(
    private val productoRepository: ProductoRepository,
    tiendaRepository: TiendaRepository,
    temporadaRepository: TemporadaRepository,
    private val compraRepository: CompraRepository,
) : ViewModel() {

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val borrador = MutableStateFlow(Borrador())

    /** Precios ya leídos de cada producto agregado, para recalcular el mejor costo al guardar. */
    private val preciosPorProducto = mutableMapOf<String, List<Precio>>()

    val uiState: StateFlow<NuevaCompraUiState> = combine(
        productoRepository.observarTodos(),
        tiendaRepository.observarTodas().map { lista -> lista.filter { it.activo }.sortedBy { it.nombre.lowercase() } },
        temporadaRepository.observarSeccionAbierta(),
        borrador,
    ) { productos, tiendas, seccion, b ->
        val filtro = b.busqueda.paraBuscar()
        NuevaCompraUiState(
            cargando = false,
            seccion = seccion,
            tiendas = tiendas,
            productos = productos
                .filter { it.comprable && it.activo }
                .filter { filtro.isEmpty() || it.nombre.paraBuscar().contains(filtro) }
                .sortedBy { it.nombre.lowercase() },
            borrador = b,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NuevaCompraUiState())

    fun elegirModo(modo: ModoCompra) = borrador.update { it.copy(modo = modo) }

    fun elegirTienda(id: String) = borrador.update { it.copy(tiendaId = id) }

    fun buscar(texto: String) = borrador.update { it.copy(busqueda = texto) }

    /** Abre el diálogo para agregar el producto y lee sus precios guardados. */
    fun abrirProducto(producto: Producto) {
        if (borrador.value.tiendaId.isEmpty()) return avisar("Primero elige la tienda.")
        borrador.update { it.copy(editando = ProductoEnEdicion(producto, preciosPorProducto[producto.id])) }
        if (preciosPorProducto.containsKey(producto.id)) return
        viewModelScope.launch {
            val precios = try {
                productoRepository.observarPrecios(producto.id).first()
            } catch (e: NoSuchElementException) {
                emptyList()
            }
            preciosPorProducto[producto.id] = precios
            borrador.update { b ->
                if (b.editando?.producto?.id == producto.id) b.copy(editando = ProductoEnEdicion(producto, precios)) else b
            }
        }
    }

    fun cerrarEdicion() = borrador.update { it.copy(editando = null) }

    /** Agrega la línea del producto que se está editando. Devuelve false si algún dato no es válido. */
    fun agregarLinea(presentacion: Presentacion, packTexto: String, cantidadTexto: String, valorTexto: String): Boolean {
        val producto = borrador.value.editando?.producto ?: return false
        val pack = if (presentacion == Presentacion.UNIDAD) 1 else packTexto.trim().toIntOrNull()
        val cantidad = cantidadTexto.trim().toIntOrNull()
        val valor = Dinero.parsear(valorTexto)
        when {
            pack == null || (presentacion == Presentacion.PACK && pack < 2) -> return falso("Un pack debe tener 2 unidades o más.")
            cantidad == null || cantidad <= 0 -> return falso("La cantidad debe ser 1 o más.")
            valor == null || valor < 0 -> return falso("Revisa el precio.")
        }
        val linea = LineaCompra(producto, presentacion, pack!!, cantidad!!, valor!!)
        borrador.update { it.copy(lineas = it.lineas + linea, editando = null) }
        return true
    }

    fun quitarLinea(indice: Int) = borrador.update { b ->
        b.copy(lineas = b.lineas.filterIndexed { i, _ -> i != indice })
    }

    fun registrarCompra() {
        val estado = uiState.value
        val seccion = estado.seccion ?: return avisar("Abre una sección en Caja chica para registrar compras.")
        val tienda = estado.tienda ?: return avisar("Elige la tienda.")
        val lineas = estado.borrador.lineas
        if (lineas.isEmpty()) return avisar("Agrega al menos un producto.")
        val total = estado.total
        escribir("No se pudo registrar la compra.") {
            compraRepository.registrarCompra(seccion.temporadaID, seccion.id, tienda, lineas, preciosPorProducto.toMap())
        } ?: return
        // Los precios cambiaron: se vuelven a leer la próxima vez.
        lineas.forEach { preciosPorProducto.remove(it.producto.id) }
        borrador.update { Borrador(modo = it.modo, tiendaId = it.tiendaId) }
        avisar("Compra registrada: ${total.comoMoneda()}. El stock ya subió.")
    }

    fun registrarGasto(descripcion: String, valorTexto: String): Boolean {
        val estado = uiState.value
        val seccion = estado.seccion ?: return falso("Abre una sección en Caja chica para registrar gastos.")
        if (descripcion.isBlank()) return falso("Escribe en qué fue el gasto.")
        val valor = Dinero.parsear(valorTexto)
        if (valor == null || valor <= 0) return falso("Revisa el monto.")
        escribir("No se pudo registrar el gasto.") {
            compraRepository.registrarGasto(seccion.temporadaID, seccion.id, descripcion, valor, estado.tienda)
        } ?: return false
        avisar("Gasto registrado: ${valor.comoMoneda()}")
        return true
    }

    fun mensajeMostrado() {
        _mensaje.value = null
    }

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

    private fun falso(texto: String): Boolean {
        avisar(texto)
        return false
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                NuevaCompraViewModel(
                    c.productoRepository,
                    c.tiendaRepository,
                    c.temporadaRepository,
                    c.compraRepository,
                )
            }
        }
    }
}
