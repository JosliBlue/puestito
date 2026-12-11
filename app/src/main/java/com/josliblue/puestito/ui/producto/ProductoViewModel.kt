package com.josliblue.puestito.ui.producto

import com.josliblue.puestito.data.repository.MotivoFoto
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
import com.josliblue.puestito.data.fotos.CloudinaryConfig
import com.josliblue.puestito.data.fotos.CloudinaryUploader
import com.josliblue.puestito.data.fotos.FotoProcesador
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
import com.josliblue.puestito.util.CarpetaFoto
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
    /** URL de la foto en Cloudinary ("" = sin foto). */
    val fotoUrl: String = "",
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
    /** true mientras la foto se comprime y se sube. */
    val subiendoFoto: Boolean = false,
)

private data class Extra(val mensaje: String? = null, val listo: Boolean = false, val subiendoFoto: Boolean = false)

class ProductoViewModel(
    savedStateHandle: SavedStateHandle,
    private val productoRepository: ProductoRepository,
    categoriaRepository: CategoriaRepository,
    tiendaRepository: TiendaRepository,
    private val fotoProcesador: FotoProcesador,
    private val cloudinary: CloudinaryUploader,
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
            fotoUrl = f.fotoUrl,
        )

        if (esNuevo) {
            val stock = if (f.stockInicial.isBlank()) 0 else f.stockInicial.trim().toIntOrNull()
                ?: return avisar("El stock inicial tiene que ser un número entero.")
            if (stock < 0) return avisar("El stock no puede ser negativo.")
            val precios = preciosNuevos.value.map {
                DatosPrecio(it.tiendaID, it.presentacion, it.cantidadEnPack, it.valorCompra)
            }
            escribir { productoRepository.crearConPrecios(datos, stock, precios, fotosDescartadas.toList()).second }
        } else {
            escribir { productoRepository.actualizar(productoId, datos) }
        }
        extra.value = extra.value.copy(listo = true)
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
     * Comprime la foto (de la galería o de la cámara), la sube a Cloudinary y pone la URL en el formulario.
     * Si el producto ya existe, guarda la foto de una vez, sin esperar al botón Guardar.
     */
    /** Producto nuevo: fotos subidas y luego cambiadas o quitadas antes de guardar (para historialFotos). */
    private val fotosDescartadas = mutableListOf<Pair<String, MotivoFoto>>()

    /** La foto que tiene ahora el producto (la guardada, o la del formulario si aún no se guarda). */
    private fun fotoActual(): String = uiState.value.producto?.fotoUrl ?: form.value.fotoUrl

    private fun nombreActual(): String = uiState.value.producto?.nombre ?: form.value.nombre

    fun subirFoto(uri: Uri) {
        if (extra.value.subiendoFoto) return
        if (!CloudinaryConfig.configurado) {
            avisar("Falta configurar Cloudinary (CloudinaryConfig.kt).")
            return
        }
        extra.value = extra.value.copy(subiendoFoto = true)
        viewModelScope.launch {
            try {
                val archivo = fotoProcesador.prepararParaSubir(uri)
                val url = cloudinary.subir(archivo, uid, CarpetaFoto.PRODUCTOS)
                val anterior = fotoActual()
                form.value = form.value.copy(fotoUrl = url)
                if (!esNuevo) escribir { productoRepository.actualizarFoto(productoId, url, anterior, nombreActual()) }
                else if (anterior.isNotBlank()) fotosDescartadas += anterior to MotivoFoto.REEMPLAZADA
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error subiendo la foto", e)
                avisar("No se pudo subir la foto. Revisa tu internet e inténtalo otra vez.")
            } finally {
                extra.value = extra.value.copy(subiendoFoto = false)
            }
        }
    }

    /** Quita la foto del producto. La imagen queda en Cloudinary (borrarla necesita el API Secret). */
    fun quitarFoto() {
        val anterior = fotoActual()
        form.value = form.value.copy(fotoUrl = "")
        if (!esNuevo) escribir { productoRepository.actualizarFoto(productoId, "", anterior, nombreActual()) }
        else if (anterior.isNotBlank()) fotosDescartadas += anterior to MotivoFoto.ELIMINADA
    }

    /**
     * Borra el producto y sus precios, y cierra la pantalla.
     * La foto queda en Cloudinary (decisión del dueño: se borra a mano en Media Library).
     */
    fun eliminar() {
        if (esNuevo) return
        val precios = uiState.value.precios
        extra.value = extra.value.copy(listo = true)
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
                    c.fotoProcesador,
                    c.cloudinaryUploader,
                    uid = c.auth.currentUser?.uid.orEmpty(),
                )
            }
        }
    }
}
