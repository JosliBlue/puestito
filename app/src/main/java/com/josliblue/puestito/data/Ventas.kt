package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.ItemTransaccion
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.util.Dinero

/**
 * Cálculos de una venta. Funciones puras, probadas con JUnit.
 * Por ahora se vende siempre por unidad (el producto solo tiene precioVentaUnitario).
 */

/** Un producto del carrito con su cantidad (en unidades). */
data class LineaVenta(val producto: Producto, val cantidad: Int) {
    val subtotal: Double get() = Dinero.multiplicar(producto.precioVentaUnitario, cantidad)
}

/** Las líneas del carrito como ítems de la transacción. Ignora cantidades de 0 o menos. */
fun itemsDeVenta(lineas: List<LineaVenta>): List<ItemTransaccion> =
    lineas.filter { it.cantidad > 0 }.map {
        ItemTransaccion(
            productoID = it.producto.id,
            nombre = it.producto.nombre,
            presentacion = Presentacion.UNIDAD,
            cantidad = it.cantidad,
            unidades = it.cantidad,
            precioUnitario = it.producto.precioVentaUnitario,
            subtotal = it.subtotal,
        )
    }

fun totalVenta(lineas: List<LineaVenta>): Double =
    Dinero.sumar(lineas.filter { it.cantidad > 0 }.map { it.subtotal })

/** Líneas que piden más de lo que hay en stock (solo productos que llevan stock). */
fun sinStockSuficiente(lineas: List<LineaVenta>): List<LineaVenta> =
    lineas.filter { it.producto.stockeable && it.cantidad > it.producto.stock }

/** "2 × Gaseosa, 1 × Galleta", cortado a 120 caracteres. */
fun descripcionVenta(lineas: List<LineaVenta>): String =
    lineas.filter { it.cantidad > 0 }
        .joinToString(", ") { "${it.cantidad} × ${it.producto.nombre}" }
        .let { if (it.length > 120) it.take(119) + "…" else it }

/** Totales de las ventas de una sección. Las anuladas no cuentan. */
data class TotalesVentas(
    val efectivo: Double = 0.0,
    val fiado: Double = 0.0,
    val cantidad: Int = 0,
) {
    val total: Double get() = Dinero.sumar(efectivo, fiado)
}

fun totalesVentas(transacciones: List<Transaccion>): TotalesVentas {
    val ventas = transacciones.filter { it.tipo == TipoTransaccion.VENTA && !it.anulada }
    val (fiadas, efectivo) = ventas.partition { it.formaPago == FormaPago.FIADO }
    return TotalesVentas(
        efectivo = Dinero.sumar(efectivo.map { it.valor }),
        fiado = Dinero.sumar(fiadas.map { it.valor }),
        cantidad = ventas.size,
    )
}
