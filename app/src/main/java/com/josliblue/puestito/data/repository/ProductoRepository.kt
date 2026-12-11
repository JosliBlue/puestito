package com.josliblue.puestito.data.repository

import com.josliblue.puestito.data.Colecciones
import com.josliblue.puestito.util.carpetaDePublicId
import com.josliblue.puestito.util.publicIdCloudinary
import com.google.firebase.firestore.WriteBatch
import com.josliblue.puestito.data.costosDeProducto
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.costoPorUnidad
import com.josliblue.puestito.data.mejorPrecio
import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.observarDocumento
import com.josliblue.puestito.data.observarLista
import com.josliblue.puestito.util.Dinero
import kotlinx.coroutines.flow.Flow

/** Datos que se pueden editar en el formulario de producto. */
data class DatosProducto(
    val nombre: String,
    val categoriaID: String,
    val vendible: Boolean,
    val precioVentaUnitario: Double,
    val comprable: Boolean,
    val stockeable: Boolean,
    val fotoUrl: String = "",
)

/** Datos de un precio de compra en una tienda. */
data class DatosPrecio(
    val tiendaID: String,
    val presentacion: Presentacion,
    val cantidadEnPack: Int,
    val valorCompra: Double,
)

/**
 * Productos, sus precios de compra por tienda y el stock.
 * Igual que en los otros repositorios, las escrituras devuelven el Task sin esperar al servidor.
 */
class ProductoRepository(
    private val db: FirebaseFirestore,
    private val rutas: () -> FirestorePaths,
) {

    fun observarTodos(): Flow<List<Producto>> =
        observarLista(Producto::class.java) { rutas().productos().orderBy("nombre", Query.Direction.ASCENDING) }

    fun observar(id: String): Flow<Producto?> =
        observarDocumento(Producto::class.java) { rutas().productos().document(id) }

    fun observarPrecios(productoId: String): Flow<List<Precio>> =
        observarLista(Precio::class.java) { rutas().precios(productoId) }

    /**
     * Crea un producto nuevo con su stock inicial (en unidades).
     * @return el id del producto nuevo y el Task de la escritura.
     */
    fun crear(datos: DatosProducto, stockInicial: Int): Pair<String, Task<Void>> =
        crearConPrecios(datos, stockInicial, emptyList())

    /**
     * Crea un producto nuevo y, en la MISMA escritura (WriteBatch), sus precios de compra por tienda.
     * Funciona sin internet: queda en cola y se sube sola. Los costos del producto se calculan
     * con [costosDeProducto] (costoUnitario = el último precio, mejor costo = el más barato).
     * @return el id del producto nuevo y el Task de la escritura.
     */
    fun crearConPrecios(
        datos: DatosProducto,
        stockInicial: Int,
        precios: List<DatosPrecio>,
        /** Fotos que se subieron y luego se cambiaron o quitaron antes de guardar (url → motivo). */
        fotosDescartadas: List<Pair<String, MotivoFoto>> = emptyList(),
    ): Pair<String, Task<Void>> {
        val ref = rutas().productos().document()
        val batch = db.batch()
        fotosDescartadas.forEach { (url, motivo) -> registrarFoto(batch, ref.id, url, motivo, datos.nombre) }
        val nuevos = precios.map { p ->
            val precioRef = rutas().precios(ref.id).document()
            val precio = p.aPrecio(precioRef.id)
            batch.set(precioRef, precio.aMapa())
            precio
        }
        val costos = costosDeProducto(nuevos)
        batch.set(
            ref,
            datos.aMapa() + mapOf(
                "stock" to if (datos.stockeable) stockInicial.coerceAtLeast(0) else 0,
                "costoUnitario" to costos.costoUnitario,
                "mejorCostoUnitario" to costos.mejorCostoUnitario,
                "mejorCostoTiendaID" to costos.mejorCostoTiendaID,
                "activo" to true,
            )
        )
        return ref.id to batch.commit()
    }

    /** Actualiza solo los campos del formulario. No toca stock ni costoUnitario. */
    fun actualizar(id: String, datos: DatosProducto): Task<Void> =
        rutas().productos().document(id).update(datos.aMapa())

    fun cambiarActivo(id: String, activo: Boolean): Task<Void> =
        rutas().productos().document(id).update("activo", activo)

    /**
     * Borra el producto y todos sus precios de compra, en una sola escritura.
     * Las ventas y compras pasadas no se rompen: cada item guarda su propio nombre y precio.
     * La foto queda en Cloudinary: se anota en historialFotos (PRODUCTO_ELIMINADO) para borrarla a mano.
     * historialFotos NO se borra: Firestore no borra las subcolecciones al borrar el documento.
     *
     * @param precios los precios que tiene el producto, para borrarlos sin volver a leer Firestore.
     */
    fun eliminar(id: String, precios: List<Precio>, fotoUrl: String = "", nombre: String = ""): Task<Void> {
        val batch = db.batch()
        registrarFoto(batch, id, fotoUrl, MotivoFoto.PRODUCTO_ELIMINADO, nombre)
        precios.forEach { batch.delete(rutas().precios(id).document(it.id)) }
        batch.delete(rutas().productos().document(id))
        return batch.commit()
    }

    /**
     * Cambia solo la foto ("" = quitarla). Si había otra foto, la anota en historialFotos
     * (REEMPLAZADA o ELIMINADA) en la misma escritura.
     */
    fun actualizarFoto(id: String, fotoUrl: String, anterior: String = "", nombre: String = ""): Task<Void> {
        val batch = db.batch()
        batch.update(rutas().productos().document(id), "fotoUrl", fotoUrl)
        if (anterior != fotoUrl) {
            registrarFoto(batch, id, anterior, if (fotoUrl.isBlank()) MotivoFoto.ELIMINADA else MotivoFoto.REEMPLAZADA, nombre)
        }
        return batch.commit()
    }

    /** Anota una foto que dejó de usarse (si no está vacía). Ver [Colecciones.HISTORIAL_FOTOS]. */
    private fun registrarFoto(batch: WriteBatch, productoId: String, url: String, motivo: MotivoFoto, nombre: String) {
        if (url.isBlank()) return
        val publicId = publicIdCloudinary(url).orEmpty()
        batch.set(
            rutas().historialFotos(productoId).document(),
            mapOf(
                "url" to url,
                "publicId" to publicId,
                "carpeta" to carpetaDePublicId(publicId),
                "motivo" to motivo.name,
                "fecha" to FieldValue.serverTimestamp(),
                "nombreItem" to nombre,
            )
        )
    }

    /**
     * Ajuste manual de stock (por ejemplo, el conteo inicial).
     * Pone el valor exacto que contaste, en unidades.
     */
    fun ajustarStock(id: String, nuevoStock: Int): Task<Void> =
        rutas().productos().document(id).update("stock", nuevoStock.coerceAtLeast(0))

    /**
     * Crea o actualiza un precio de compra. En la misma escritura actualiza en el producto:
     * - costoUnitario: este valorCompra ÷ cantidadEnPack (el último que registraste).
     * - mejorCostoUnitario y mejorCostoTiendaID: el más barato por unidad entre todos sus precios.
     *
     * @param preciosActuales los precios que el producto ya tiene (incluido el que se edita),
     * para calcular el mejor costo sin volver a leer Firestore.
     */
    fun guardarPrecio(
        productoId: String,
        precioId: String,
        datos: DatosPrecio,
        preciosActuales: List<Precio>,
    ): Task<Void> {
        val precioRef = if (precioId.isEmpty()) {
            rutas().precios(productoId).document()
        } else {
            rutas().precios(productoId).document(precioId)
        }
        val nuevo = datos.aPrecio(precioRef.id)
        val todos = preciosActuales.filter { it.id != precioRef.id } + nuevo

        return db.batch()
            .set(precioRef, nuevo.aMapa())
            .update(
                rutas().productos().document(productoId),
                mapOf("costoUnitario" to costoPorUnidad(nuevo)) + camposMejorCosto(todos)
            )
            .commit()
    }

    /**
     * Quita un precio de compra y recalcula el mejor costo con los que quedan.
     * Es solo configuración: las compras ya registradas guardan su propio precio.
     */
    fun eliminarPrecio(productoId: String, precioId: String, preciosActuales: List<Precio>): Task<Void> =
        db.batch()
            .delete(rutas().precios(productoId).document(precioId))
            .update(
                rutas().productos().document(productoId),
                camposMejorCosto(preciosActuales.filter { it.id != precioId })
            )
            .commit()

    private fun camposMejorCosto(precios: List<Precio>): Map<String, Any> {
        val mejor = mejorPrecio(precios)
        return mapOf(
            "mejorCostoUnitario" to (mejor?.let { costoPorUnidad(it) } ?: 0.0),
            "mejorCostoTiendaID" to (mejor?.tiendaID ?: ""),
        )
    }

    /** Normaliza los datos del formulario: UNIDAD = 1 por pack, valor redondeado a centavos. */
    private fun DatosPrecio.aPrecio(id: String) = Precio(
        id = id,
        tiendaID = tiendaID,
        presentacion = presentacion,
        cantidadEnPack = if (presentacion == Presentacion.UNIDAD) 1 else cantidadEnPack.coerceAtLeast(1),
        valorCompra = Dinero.redondear(valorCompra),
    )

    /** Forma del documento de un precio de compra (la misma al crear y al editar). */
    private fun Precio.aMapa(): Map<String, Any> = mapOf(
        "tiendaID" to tiendaID,
        "presentacion" to presentacion.name,
        "cantidadEnPack" to cantidadEnPack,
        "valorCompra" to valorCompra,
        "fechaActualizacion" to FieldValue.serverTimestamp(),
    )

    private fun DatosProducto.aMapa(): Map<String, Any> = mapOf(
        "nombre" to nombre.trim(),
        "categoriaID" to categoriaID,
        "vendible" to vendible,
        "precioVentaUnitario" to Dinero.redondear(precioVentaUnitario),
        "comprable" to comprable,
        "stockeable" to stockeable,
        "fotoUrl" to fotoUrl,
    )
}

/** Por qué una foto dejó de usarse (campo motivo de historialFotos). */
enum class MotivoFoto { REEMPLAZADA, ELIMINADA, PRODUCTO_ELIMINADO }
