package com.josliblue.puestito.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.josliblue.puestito.data.model.Categoria
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.repository.CategoriaRepository
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TiendaRepository
import com.josliblue.puestito.data.repository.TransaccionRepository
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class FiltroInventario(
    /** null = buscador cerrado; "" = abierto sin texto. */
    val busqueda: String? = null,
    val categoriaId: String = TODAS_LAS_CATEGORIAS,
    val mostrarInactivos: Boolean = false,
) {
    val buscando: Boolean get() = busqueda != null
}

data class InventoryUiState(
    val cargando: Boolean = true,
    /** true mientras se ve la rueda de "deslizar para recargar". */
    val refrescando: Boolean = false,
    val filtro: FiltroInventario = FiltroInventario(),
    /** Productos que pasan el filtro. */
    val productos: List<Producto> = emptyList(),
    /** Cuántos productos hay en total (para distinguir "no hay" de "no coincide"). */
    val totalProductos: Int = 0,
    /** Categorías activas, para los chips de filtro. */
    val categoriasActivas: List<Categoria> = emptyList(),
    /** id → nombre de todas las categorías (también inactivas). */
    val nombresCategoria: Map<String, String> = emptyMap(),
    /** id → nombre de todas las tiendas (también inactivas). */
    val nombresTienda: Map<String, String> = emptyMap(),
    /** Últimas compras y gastos, para el historial de arriba. */
    val gastosRecientes: List<Transaccion> = emptyList(),
    /** Valor de toda la mercadería activa: stock × costo unitario. */
    val valorInventario: Double = 0.0,
)

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModel(
    productoRepository: ProductoRepository,
    categoriaRepository: CategoriaRepository,
    tiendaRepository: TiendaRepository,
    transaccionRepository: TransaccionRepository,
) : ViewModel() {

    private val filtro = MutableStateFlow(FiltroInventario())

    /** Cada vez que sube, se cierran y se vuelven a abrir los listeners de Firestore. */
    private val recarga = MutableStateFlow(0)

    /** Última recarga de la que ya llegaron productos. */
    private val recargaRecibida = MutableStateFlow(0)

    private val refrescando = MutableStateFlow(false)

    private val productos = recarga.flatMapLatest { n ->
        productoRepository.observarTodos().onEach { recargaRecibida.value = n }
    }

    private val catalogos = recarga.flatMapLatest {
        combine(
            categoriaRepository.observarTodas(),
            tiendaRepository.observarTodas(),
            // El historial no debe frenar la pantalla: arranca vacío.
            transaccionRepository.observarGastosRecientes().onStart { emit(emptyList()) },
        ) { categorias, tiendas, gastos -> Triple(categorias, tiendas, gastos) }
    }

    val uiState: StateFlow<InventoryUiState> = combine(
        productos,
        catalogos,
        filtro,
        refrescando,
    ) { productos, (categorias, tiendas, gastos), f, refrescandoAhora ->
        InventoryUiState(
            cargando = false,
            refrescando = refrescandoAhora,
            filtro = f,
            productos = filtrarProductos(productos, f.busqueda.orEmpty(), f.categoriaId, f.mostrarInactivos),
            totalProductos = productos.size,
            categoriasActivas = categorias.filter { it.activo },
            nombresCategoria = categorias.associate { it.id to it.nombre },
            nombresTienda = tiendas.associate { it.id to it.nombre },
            gastosRecientes = gastos,
            valorInventario = valorInventario(productos),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState())

    /**
     * Deslizar para recargar: vuelve a abrir los listeners de Firestore.
     * La rueda se ve al menos 500 ms y como máximo 2 s (si no llegan datos, se apaga igual).
     */
    fun recargar() {
        if (refrescando.value) return
        refrescando.value = true
        viewModelScope.launch {
            val inicio = System.currentTimeMillis()
            val nueva = recarga.value + 1
            recarga.value = nueva
            withTimeoutOrNull(2_000) { recargaRecibida.first { it >= nueva } }
            val pasado = System.currentTimeMillis() - inicio
            if (pasado < 500) delay(500 - pasado)
            refrescando.value = false
        }
    }

    fun abrirBuscador() {
        filtro.value = filtro.value.copy(busqueda = "")
    }

    fun cerrarBuscador() {
        filtro.value = filtro.value.copy(busqueda = null)
    }

    fun buscar(texto: String) {
        filtro.value = filtro.value.copy(busqueda = texto)
    }

    fun filtrarCategoria(categoriaId: String) {
        filtro.value = filtro.value.copy(categoriaId = categoriaId)
    }

    fun mostrarInactivos(mostrar: Boolean) {
        filtro.value = filtro.value.copy(mostrarInactivos = mostrar)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                InventoryViewModel(
                    c.productoRepository,
                    c.categoriaRepository,
                    c.tiendaRepository,
                    c.transaccionRepository,
                )
            }
        }
    }
}
