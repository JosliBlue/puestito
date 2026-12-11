package com.josliblue.puestito.ui.inventory

import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOf
import com.josliblue.puestito.data.filtrarHistorial
import com.josliblue.puestito.data.TipoHistorial
import com.josliblue.puestito.util.paraBuscar
import com.josliblue.puestito.data.model.Tienda
import com.josliblue.puestito.data.repository.TemporadaRepository
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Dispatchers
import com.josliblue.puestito.data.Preferencias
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
    /** Productos que pasan el filtro, solo los primeros [limite] (carga por partes). */
    val productos: List<Producto> = emptyList(),
    /** Cuántos pasan el filtro en total. */
    val totalFiltrados: Int = 0,
    /** Quedan productos por mostrar: al llegar al final se cargan más. */
    val hayMas: Boolean = false,
    /** Cuántos productos hay en total (para distinguir "no hay" de "no coincide"). */
    val totalProductos: Int = 0,
    /** Categorías activas, para los chips de filtro. */
    val categoriasActivas: List<Categoria> = emptyList(),
    /** id → nombre de todas las categorías (también inactivas). */
    val nombresCategoria: Map<String, String> = emptyMap(),
    /** id → nombre de todas las tiendas (también inactivas). */
    val nombresTienda: Map<String, String> = emptyMap(),
    /** Últimas compras y gastos de la sección actual, para el historial de arriba. */
    val gastosRecientes: List<Transaccion> = emptyList(),
    /** Valor de toda la mercadería activa: stock × costo unitario. */
    val valorInventario: Double = 0.0,
    /** Hay una sección abierta en Caja chica: sin ella no se puede registrar una compra. */
    val seccionAbierta: Boolean = false,
    /** Fila "Productos" de Inventario: los activos en orden alfabético, hasta [MAX_FILA_PRODUCTOS]. */
    val productosFila: List<Producto> = emptyList(),
)

/** Datos de apoyo de Inventario que cambian poco. */
private data class Catalogos(
    val categorias: List<Categoria>,
    val tiendas: List<Tienda>,
    val gastos: List<Transaccion>,
    val seccionAbierta: Boolean,
)

@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModel(
    productoRepository: ProductoRepository,
    categoriaRepository: CategoriaRepository,
    tiendaRepository: TiendaRepository,
    transaccionRepository: TransaccionRepository,
    temporadaRepository: TemporadaRepository,
    private val preferencias: Preferencias,
) : ViewModel() {

    private val filtroLocal = MutableStateFlow(FiltroInventario())

    /** "Ver inactivos" ahora se cambia en Perfil y se guarda en el teléfono. */
    private val filtro = combine(filtroLocal, preferencias.mostrarInactivos) { f, inactivos ->
        f.copy(mostrarInactivos = inactivos)
    }

    /** Cada vez que sube, se cierran y se vuelven a abrir los listeners de Firestore. */
    private val recarga = MutableStateFlow(0)

    /** Última recarga de la que ya llegaron productos. */
    private val recargaRecibida = MutableStateFlow(0)

    private val refrescando = MutableStateFlow(false)

    /** Carga por partes: cuántos productos se muestran ahora. */
    private val limite = MutableStateFlow(POR_PAGINA)

    private val productos = recarga.flatMapLatest { n ->
        productoRepository.observarTodos().onEach { recargaRecibida.value = n }
    }

    private val catalogos = recarga.flatMapLatest {
        val seccion = temporadaRepository.observarSeccionAbierta()
        // Historial de gastos: solo la sección actual (sin sección, vacío). No frena la pantalla: arranca vacío.
        val gastos = seccion.flatMapLatest { s ->
            if (s == null) flowOf(emptyList())
            else transaccionRepository.observarDeSeccion(s.id).map { lista ->
                filtrarHistorial(lista, TipoHistorial.GASTOS).filter { !it.anulada }.take(GASTOS_EN_INVENTARIO)
            }
        }.onStart { emit(emptyList()) }
        combine(
            categoriaRepository.observarTodas(),
            tiendaRepository.observarTodas(),
            gastos,
            seccion,
        ) { categorias, tiendas, g, s ->
            Catalogos(categorias, tiendas, g, s != null)
        }
    }

    val uiState: StateFlow<InventoryUiState> = combine(
        productos,
        catalogos,
        filtro,
        refrescando,
        limite,
    ) { productos, (categorias, tiendas, gastos, seccionAbierta), f, refrescandoAhora, n ->
        val filtrados = filtrarProductos(productos, f.busqueda.orEmpty(), f.categoriaId, f.mostrarInactivos)
        // Fila de Inventario: solo activos (sin importar "Ver inactivos"), sin tildes ni mayúsculas al ordenar.
        val activos = filtrarProductos(productos, "", TODAS_LAS_CATEGORIAS, mostrarInactivos = false)
            .sortedBy { it.nombre.paraBuscar() }
        InventoryUiState(
            cargando = false,
            refrescando = refrescandoAhora,
            filtro = f,
            productos = filtrados.take(n),
            totalFiltrados = filtrados.size,
            hayMas = filtrados.size > n,
            totalProductos = productos.size,
            categoriasActivas = categorias.filter { it.activo },
            nombresCategoria = categorias.associate { it.id to it.nombre },
            nombresTienda = tiendas.associate { it.id to it.nombre },
            gastosRecientes = gastos,
            valorInventario = valorInventario(productos),
            seccionAbierta = seccionAbierta,
            productosFila = activos.take(MAX_FILA_PRODUCTOS),
        )
    }
        // Filtrar y sumar el inventario fuera del hilo principal.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState())

    /** Muestra los siguientes [POR_PAGINA] productos (se llama al acercarse al final). */
    fun cargarMas() {
        if (uiState.value.hayMas) limite.value += POR_PAGINA
    }

    private fun reiniciarLimite() {
        limite.value = POR_PAGINA
    }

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
        reiniciarLimite()
        filtroLocal.value = filtroLocal.value.copy(busqueda = "")
    }

    fun cerrarBuscador() {
        reiniciarLimite()
        filtroLocal.value = filtroLocal.value.copy(busqueda = null)
    }

    fun buscar(texto: String) {
        reiniciarLimite()
        filtroLocal.value = filtroLocal.value.copy(busqueda = texto)
    }

    /** "Ver productos inactivos": se guarda en el teléfono (Preferencias). */
    fun cambiarMostrarInactivos(mostrar: Boolean) {
        reiniciarLimite()
        preferencias.cambiarMostrarInactivos(mostrar)
    }

    fun filtrarCategoria(categoriaId: String) {
        reiniciarLimite()
        filtroLocal.value = filtroLocal.value.copy(categoriaId = categoriaId)
    }

    companion object {
        /** Productos por "página" de la carga por partes. */
        const val POR_PAGINA = 10
        const val GASTOS_EN_INVENTARIO = 3

        /** Productos en la fila horizontal de Inventario. */
        const val MAX_FILA_PRODUCTOS = 10

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                InventoryViewModel(
                    c.productoRepository,
                    c.categoriaRepository,
                    c.tiendaRepository,
                    c.transaccionRepository,
                    c.temporadaRepository,
                    c.preferencias,
                )
            }
        }
    }
}
