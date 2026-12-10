package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.LineaCompra
import com.josliblue.puestito.data.costoPorUnidad
import com.josliblue.puestito.data.descripcionCompra
import com.josliblue.puestito.data.itemsDeCompra
import com.josliblue.puestito.data.mejorPrecio
import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.Tienda
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.preciosDespuesDeComprar
import com.josliblue.puestito.data.totalCompra
import com.josliblue.puestito.util.Dinero

/**
 * Registra compras y gastos, y los anula.
 * Cada operación es un solo WriteBatch: se guarda todo o nada, y funciona sin internet.
 */
class CompraRepository(
    private val firestore: FirebaseFirestore,
    private val rutas: () -> FirestorePaths,
) {

    /**
     * Guarda la compra y, en la misma escritura, por cada producto:
     * - sube el stock (cantidad × cantidadEnPack), si el producto lleva stock;
     * - actualiza (o crea) su precio de compra en esa tienda con el valor pagado;
     * - actualiza costoUnitario (lo último que pagaste por unidad) y el mejor costo.
     *
     * @param preciosPorProducto los precios actuales de cada producto de la compra.
     */
    fun registrarCompra(
        temporadaId: String,
        seccionId: String,
        tienda: Tienda,
        lineas: List<LineaCompra>,
        preciosPorProducto: Map<String, List<Precio>>,
    ): Task<Void> {
        val r = rutas()
        val validas = lineas.filter { it.cantidad > 0 }
        require(validas.isNotEmpty()) { "La compra no tiene productos" }
        val batch = firestore.batch()

        batch.set(
            r.transacciones().document(),
            Transaccion(
                temporadaID = temporadaId,
                seccionID = seccionId,
                tipo = TipoTransaccion.COMPRA,
                descripcion = descripcionCompra(validas),
                valor = totalCompra(validas),
                tiendaID = tienda.id,
                tiendaNombre = tienda.nombre,
                items = itemsDeCompra(validas),
            )
        )

        validas.groupBy { it.producto.id }.forEach { (productoId, delProducto) ->
            var precios = preciosPorProducto[productoId].orEmpty()
            var ultimo: Precio? = null
            delProducto.forEach { linea ->
                val (nuevos, precio) = preciosDespuesDeComprar(
                    precios, tienda.id, linea, idNuevo = r.precios(productoId).document().id
                )
                precios = nuevos
                ultimo = precio
                batch.set(
                    r.precios(productoId).document(precio.id),
                    mapOf(
                        "tiendaID" to precio.tiendaID,
                        "presentacion" to precio.presentacion.name,
                        "cantidadEnPack" to precio.cantidadEnPack,
                        "valorCompra" to precio.valorCompra,
                        "fechaActualizacion" to FieldValue.serverTimestamp(),
                    )
                )
            }
            val mejor = mejorPrecio(precios)
            val campos = mutableMapOf<String, Any>(
                "costoUnitario" to costoPorUnidad(ultimo!!),
                "mejorCostoUnitario" to (mejor?.let { costoPorUnidad(it) } ?: 0.0),
                "mejorCostoTiendaID" to (mejor?.tiendaID ?: ""),
            )
            val producto = delProducto.first().producto
            if (producto.stockeable) {
                campos["stock"] = FieldValue.increment(delProducto.sumOf { it.unidades }.toLong())
            }
            batch.update(r.productos().document(productoId), campos)
        }
        return batch.commit()
    }

    /** Guarda un gasto suelto (sin productos), por ejemplo transporte o bolsas. */
    fun registrarGasto(
        temporadaId: String,
        seccionId: String,
        descripcion: String,
        valor: Double,
        tienda: Tienda?,
    ): Task<Void> =
        rutas().transacciones().document().set(
            Transaccion(
                temporadaID = temporadaId,
                seccionID = seccionId,
                tipo = TipoTransaccion.GASTO,
                descripcion = descripcion.trim(),
                valor = Dinero.redondear(valor),
                tiendaID = tienda?.id,
                tiendaNombre = tienda?.nombre,
            )
        )

    /**
     * Anula una compra o un gasto. En una compra, baja el stock que había subido.
     * Los precios de compra no se tocan (son solo una referencia).
     * @param productos los productos actuales; los que ya no existen o no llevan stock se saltan.
     */
    fun anular(transaccion: Transaccion, productos: Map<String, Producto>): Task<Void> {
        val r = rutas()
        val batch = firestore.batch()
        batch.update(r.transacciones().document(transaccion.id), "anulada", true)
        transaccion.items.forEach { item ->
            val producto = productos[item.productoID]
            if (producto != null && producto.stockeable) {
                batch.update(r.productos().document(producto.id), "stock", FieldValue.increment(-item.unidades.toLong()))
            }
        }
        return batch.commit()
    }
}
