package com.josliblue.puestito.ui.producto

import com.josliblue.puestito.data.fotos.TipoItemFoto
import com.josliblue.puestito.data.fotos.FotosPendientes
import android.net.Uri
import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.model.Categoria
import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.Tienda
import com.josliblue.puestito.data.repository.CategoriaRepository
import com.josliblue.puestito.data.repository.DatosPrecio
import com.josliblue.puestito.data.repository.DatosProducto
import com.josliblue.puestito.data.repository.ProductoRepository
import com.josliblue.puestito.data.repository.TiendaRepository
import com.josliblue.puestito.di.appContainer
import com.josliblue.puestito.util.Dinero
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que el usuario está escribiendo en el formulario (texto tal cual). */
data class FormProducto(
    val nombre: String = "",
    val categoriaID: String = "",
    val vendible: Boolean = true,
    val precioVenta: String = "",
    val comprable: Boolean = true,
    val stockeable: Boolean = true,
    /** Solo al crear. Después el stock se cambia con "Ajustar stock". */
    val stockInicial: String = "",
    /** URL de la foto guardada en Cloudinary ("" = sin foto). */
    val fotoUrl: String = "",
    /** Foto elegida que todavía no se guarda (archivo local; se sube después de guardar). */
    val fotoLocal: String = "",
    /** true si el usuario quitó la foto (también cancela una subida pendiente). */
    val fotoQuitada: Boolean = false,
)

data class ProductoUiState(
    val esNuevo: Boolean = true,
    val cargando: Boolean = false,
    val form: FormProducto = FormProducto(),
    /** El producto guardado (null si es nuevo o todavía no carga). */
    val producto: Producto? = null,
    val categorias: List<Categoria> = emptyList(),
    val tiendas: List<Tienda> = emptyList(),
    val precios: List<Precio> = emptyList(),
    val mensaje: String? = null,
    /** true cuando ya se guardó y la pantalla debe cerrarse. */
    val listo: Boolean = false,
    /** true mientras la foto elegida se comprime (no se sube aquí). */
    val subiendoFoto: Boolean = false,
)

private data class Extra(val mensaje: String? = null, val listo: Boolean = false, val subiendoFoto: Boolean = false)

class ProductoViewModel(
    savedStateHandle: SavedStateHandle,
    private val productoRepository: ProductoRepository,
    categoriaRepository: CategoriaRepository,
    tiendaRepository: TiendaRepository,
    private val fotosPendientes: FotosPendientes,
    /** uid del usuario, para etiquetar sus fotos en Cloudinary. */
    private val uid: String,
) : ViewModel() {

    private val productoId: String =
        savedStateHandle.get<String>(ARG_PRODUCTO_ID).takeUnless { it == NUEVO } ?: ""
    private val esNuevo = productoId.isEmpty()

    private val form = MutableStateFlow(FormProducto())
    private val extra = MutableStateFlow(Extra())

    private val producto = if (esNuevo) flowOf(null) else productoRepository.observar(productoId)
    /** Al crear: precios por tienda que se guardarán junto con el producto (aún sin id en Firestore). */
    private val preciosNuevos = MutableStateFlow<List<Precio>>(emptyList())

    private val precios = if (esNuevo) preciosNuevos else productoRepository.observarPrecios(productoId)
    private val catalogos = combine(categoriaRepository.observarTodas(), tiendaRepository.observarTodas()) { c, t -> c to t }

    val uiState: StateFlow<ProductoUiState> = combine(form, producto, precios, catalogos, extra) { f, p, pr, (cats, tiendas), e ->
        ProductoUiState(
            esNuevo = esNuevo,
            // Si ya se eliminó (listo), el documento desaparece y p queda null: no mostrar "cargando".
            cargando = !esNuevo && p == null && !e.listo,
            form = f,
            producto = p,
            categorias = cats,
            tiendas = tiendas,
            precios = pr,
            mensaje = e.mensaje,
            listo = e.listo,
            subiendoFoto = e.subiendoFoto,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductoUiState(esNuevo = esNuevo, cargando = !esNuevo))

    init {
        if (!esNuevo) {
            // Llena el formulario una sola vez con lo guardado.
            viewModelScope.launch {
                val p = productoRepository.observar(productoId).filterNotNull().first()
                form.value = FormProducto(
                    nombre = p.nombre,
                    categoriaID = p.categoriaID,
                    vendible = p.vendible,
                    precioVenta = if (p.precioVentaUnitario == 0.0) "" else p.precioVentaUnitario.toString(),
                    comprable = p.comprable,
                    stockeable = p.stockeable,
                    fotoUrl = p.fotoUrl,
                )
            }
        }
    }

    fun editar(cambio: (FormProducto) -> FormProducto) {
        form.value = cambio(form.value)
    }

    fun guardar() {
        val f = form.value
        if (f.nombre.isBlank()) return avisar("Escribe el nombre del producto.")

        val precioVenta = if (f.precioVenta.isBlank()) 0.0 else Dinero.parsear(f.precioVenta)
            ?: return avisar("El precio de venta no es un número válido.")
        if (precioVenta < 0) return avisar("El precio de venta no puede ser negativo.")
        if (f.vendible && precioVenta == 0.0) return avisar("Pon el precio de venta, o desmarca \"Se vende\".")

        val datos = DatosProducto(
            nombre = f.nombre,
            categoriaID = f.categoriaID,
            vendible = f.vendible,
            precioVentaUnitario = precioVenta,
            comprable = f.comprable,
            stockeable = f.stockeable,
            // La foto nueva NO va aquí: se sube después y el Worker pone la fotoUrl.
            fotoUrl = if (esNuevo) "" else f.fotoUrl,
        )

        if (esNuevo) {
            val stock = if (f.stockInicial.isBlank()) 0 else f.stockInicial.trim().toIntOrNull()
                ?: return avisar("El stock inicial tiene que ser un número entero.")
            if (stock < 0) return avisar("El stock no puede ser negativo.")
            val precios = preciosNuevos.value.map {
                DatosPrecio(it.tiendaID, it.presentacion, it.cantidadEnPack, it.valorCompra)
            }
            var nuevoId = ""
            escribir { productoRepository.crearConPrecios(datos, stock, precios).also { nuevoId = it.first }.second }
            subirFotoDespues(nuevoId, f)
        } else {
            val anterior = uiState.value.producto?.fotoUrl.orEmpty()
            escribir { productoRepository.actualizar(productoId, datos, fotoAnterior = anterior) }
            if (f.fotoQuitada && f.fotoLocal.isBlank()) fotosPendientes.cancelar(TipoItemFoto.PRODUCTO, productoId)
            subirFotoDespues(productoId, f)
        }
        extra.value = extra.value.copy(listo = true)
    }

    /** Primero se guardó el documento; ahora se encola la subida de la foto elegida (si hay). */
    private fun subirFotoDespues(id: String, f: FormProducto) {
        if (id.isBlank() || f.fotoLocal.isBlank()) return
        fotosPendientes.encolar(TipoItemFoto.PRODUCTO, id, uid, f.fotoLocal)
    }

    /** @return true si se guardó (para cerrar el diálogo). */
    fun ajustarStock(texto: String): Boolean {
        val nuevo = texto.trim().toIntOrNull()
        if (nuevo == null || nuevo < 0) {
            avisar("Escribe una cantidad entera de 0 o más.")
            return false
        }
        escribir { productoRepository.ajustarStock(productoId, nuevo) }
        return true
    }

    /** @return true si se guardó (para cerrar el diálogo). */
    fun guardarPrecio(
        precioId: String,
        tiendaID: String,
        presentacion: Presentacion,
        cantidadEnPack: String,
        valorCompra: String,
    ): Boolean {
        if (tiendaID.isEmpty()) {
            avisar("Elige la tienda.")
            return false
        }
        val cantidad = if (presentacion == Presentacion.UNIDAD) 1 else cantidadEnPack.trim().toIntOrNull()
        if (cantidad == null || cantidad < 1) {
            avisar("La cantidad por pack tiene que ser un número entero mayor que 0.")
            return false
        }
        val valor = Dinero.parsear(valorCompra)
        if (valor == null || valor <= 0) {
            avisar("Escribe cuánto pagas, mayor que 0.")
            return false
        }
        if (esNuevo) {
            // Producto nuevo: el precio queda en la lista hasta tocar Guardar. Uno por tienda.
            val lista = preciosNuevos.value
            val reemplaza = lista.any { it.tiendaID == tiendaID && it.id != precioId }
            val nuevo = Precio(
                id = precioId.ifEmpty { "nuevo-" + System.nanoTime() },
                tiendaID = tiendaID,
                presentacion = presentacion,
                cantidadEnPack = cantidad,
                valorCompra = valor,
            )
            preciosNuevos.value = lista.filter { it.id != precioId && it.tiendaID != tiendaID } + nuevo
            if (reemplaza) {
                val tienda = uiState.value.tiendas.firstOrNull { it.id == tiendaID }?.nombre ?: "esa tienda"
                avisar("Ya tenías un precio en $tienda: lo reemplacé.")
            }
            return true
        }
        escribir {
            productoRepository.guardarPrecio(
                productoId, precioId, DatosPrecio(tiendaID, presentacion, cantidad, valor),
                preciosActuales = uiState.value.precios,
            )
        }
        return true
    }

    fun eliminarPrecio(precioId: String) {
        if (esNuevo) {
            preciosNuevos.value = preciosNuevos.value.filter { it.id != precioId }
            return
        }
        escribir { productoRepository.eliminarPrecio(productoId, precioId, uiState.value.precios) }
    }

    fun cambiarActivo(activo: Boolean) = escribir { productoRepository.cambiarActivo(productoId, activo) }

    /**
     * Foto elegida (galería o cámara): se comprime y queda como borrador local, solo para la vista
     * previa. NO se sube nada hasta que se guarda el producto (ver [guardar]).
     */
    fun elegirFoto(uri: Uri) {
        if (extra.value.subiendoFoto) return
        extra.value = extra.value.copy(subiendoFoto = true)
        viewModelScope.launch {
            try {
                val borrador = fotosPendientes.crearBorrador(uri)
                form.value.fotoLocal.takeIf { it.isNotBlank() }?.let(fotosPendientes::descartar)
                form.value = form.value.copy(fotoLocal = borrador.absolutePath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error preparando la foto", e)
                avisar("No se pudo usar esa foto. Prueba con otra.")
            } finally {
                extra.value = extra.value.copy(subiendoFoto = false)
            }
        }
    }

    /** Quita la foto: descarta la elegida y, al guardar, deja el producto sin foto. */
    fun quitarFoto() {
        form.value.fotoLocal.takeIf { it.isNotBlank() }?.let(fotosPendientes::descartar)
        form.value = form.value.copy(fotoUrl = "", fotoLocal = "", fotoQuitada = true)
    }

    /** Si se sale sin guardar, el borrador se borra (no queda nada en Cloudinary). */
    override fun onCleared() {
        if (!extra.value.listo) form.value.fotoLocal.takeIf { it.isNotBlank() }?.let(fotosPendientes::descartar)
        super.onCleared()
    }

    /**
     * Borra el producto y sus precios, y cierra la pantalla.
     * La foto queda en Cloudinary (decisión del dueño: se borra a mano en Media Library).
     */
    fun eliminar() {
        if (esNuevo) return
        val precios = uiState.value.precios
        extra.value = extra.value.copy(listo = true)
        // Si la foto aún no subió, ya no se sube (no queda huérfana en Cloudinary).
        fotosPendientes.cancelar(TipoItemFoto.PRODUCTO, productoId)
        try {
            val p = uiState.value.producto
            productoRepository.eliminar(productoId, precios, p?.fotoUrl ?: form.value.fotoUrl, p?.nombre ?: form.value.nombre).addOnFailureListener { e ->
                Log.e(TAG, "Error al eliminar", e)
                avisar("No se pudo eliminar el producto.")
            }
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Sin sesión", e)
            avisar("Tu sesión se cerró. Vuelve a entrar.")
        }
    }

    fun mensajeMostrado() {
        extra.value = extra.value.copy(mensaje = null)
    }

    private fun avisar(texto: String) {
        extra.value = extra.value.copy(mensaje = texto)
    }

    /** La escritura se aplica al instante en el teléfono; aquí solo se escucha si falla. */
    private fun escribir(accion: () -> Task<Void>) {
        try {
            accion().addOnFailureListener { e ->
                Log.e(TAG, "Error al guardar", e)
                avisar("No se pudo guardar. Inténtalo otra vez.")
            }
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Sin sesión", e)
            avisar("Tu sesión se cerró. Vuelve a entrar.")
        }
    }

    companion object {
        private const val TAG = "ProductoViewModel"
        const val ARG_PRODUCTO_ID = "productoId"
        const val NUEVO = "nuevo"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val c = appContainer()
                ProductoViewModel(
                    createSavedStateHandle(),
                    c.productoRepository,
                    c.categoriaRepository,
                    c.tiendaRepository,
                    c.fotosPendientes,
                    uid = c.auth.currentUser?.uid.orEmpty(),
                )
            }
        }
    }
}
