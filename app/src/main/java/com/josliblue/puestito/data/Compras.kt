package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.ItemTransaccion
import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.util.Dinero

/**
 * Cálculos de una compra. Funciones puras, probadas con JUnit.
 */

/** Un producto comprado: cuántos packs (o unidades) y a cuánto cada uno. */
data class LineaCompra(
    val producto: Producto,
    val presentacion: Presentacion,
    /** Unidades por pack; 1 si es UNIDAD. */
    val cantidadEnPack: Int,
    /** Packs (o unidades) comprados. */
    val cantidad: Int,
    /** Precio de un pack (o de una unidad). */
    val valorCompra: Double,
) {
    val packReal: Int get() = if (presentacion == Presentacion.UNIDAD) 1 else cantidadEnPack.coerceAtLeast(1)

    /** Lo que sube el stock: cantidad × cantidadEnPack. */
    val unidades: Int get() = cantidad * packReal

    val subtotal: Double get() = Dinero.multiplicar(valorCompra, cantidad)
}

fun itemsDeCompra(lineas: List<LineaCompra>): List<ItemTransaccion> =
    lineas.filter { it.cantidad > 0 }.map {
        ItemTransaccion(
            productoID = it.producto.id,
            nombre = it.producto.nombre,
            presentacion = it.presentacion,
            cantidad = it.cantidad,
            unidades = it.unidades,
            precioUnitario = Dinero.redondear(it.valorCompra),
            subtotal = it.subtotal,
        )
    }

fun totalCompra(lineas: List<LineaCompra>): Double =
    Dinero.sumar(lineas.filter { it.cantidad > 0 }.map { it.subtotal })

/** "2 pack ×12 Gaseosa, 5 Galleta", cortado a 120 caracteres. */
fun descripcionCompra(lineas: List<LineaCompra>): String =
    lineas.filter { it.cantidad > 0 }
        .joinToString(", ") {
            if (it.presentacion == Presentacion.PACK) "${it.cantidad} pack ×${it.packReal} ${it.producto.nombre}"
            else "${it.cantidad} ${it.producto.nombre}"
        }
        .let { if (it.length > 120) it.take(119) + "…" else it }

/** El precio guardado para esa tienda y presentación (mismo tamaño de pack), si existe. */
fun buscarPrecio(precios: List<Precio>, tiendaId: String, presentacion: Presentacion, cantidadEnPack: Int): Precio? {
    val pack = if (presentacion == Presentacion.UNIDAD) 1 else cantidadEnPack
    return precios.firstOrNull { it.tiendaID == tiendaId && it.presentacion == presentacion && it.cantidadEnPack == pack }
}

/**
 * Los precios del producto después de la compra: actualiza el de esa tienda y presentación
 * con el nuevo valor, o agrega uno nuevo si no existía.
 * @param idNuevo id para el precio nuevo (si hace falta crearlo).
 * @return la lista nueva y el precio que quedó (el editado o el nuevo).
 */
fun preciosDespuesDeComprar(
    precios: List<Precio>,
    tiendaId: String,
    linea: LineaCompra,
    idNuevo: String,
): Pair<List<Precio>, Precio> {
    val existente = buscarPrecio(precios, tiendaId, linea.presentacion, linea.packReal)
    val actualizado = Precio(
        id = existente?.id ?: idNuevo,
        tiendaID = tiendaId,
        presentacion = linea.presentacion,
        cantidadEnPack = linea.packReal,
        valorCompra = Dinero.redondear(linea.valorCompra),
    )
    return (precios.filter { it.id != actualizado.id } + actualizado) to actualizado
}
