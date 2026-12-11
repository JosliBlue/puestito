package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.util.Dinero

/** Lo que cuesta una unidad con este precio: valorCompra ÷ cantidadEnPack, con 4 decimales. */
fun costoPorUnidad(precio: Precio): Double =
    Dinero.dividirCosto(precio.valorCompra, precio.cantidadEnPack.coerceAtLeast(1))

/** El precio con el menor costo por unidad, o null si no hay precios. */
fun mejorPrecio(precios: List<Precio>): Precio? =
    precios.minByOrNull { costoPorUnidad(it) }

/** Costos que se guardan en el producto según sus precios de compra. */
data class CostosProducto(
    /** Costo por unidad del último precio registrado (regla de "Guardar precio"). */
    val costoUnitario: Double,
    /** El menor costo por unidad entre todos los precios (0 si no hay). */
    val mejorCostoUnitario: Double,
    /** Tienda de ese mejor costo ("" si no hay). */
    val mejorCostoTiendaID: String,
)

/**
 * Costos de un producto con estos [precios], en el orden en que se registraron:
 * costoUnitario es el del último (igual que al guardar un precio de un producto existente),
 * y el mejor costo es el más barato por unidad. Costos con 4 decimales.
 */
fun costosDeProducto(precios: List<Precio>): CostosProducto {
    val mejor = mejorPrecio(precios)
    return CostosProducto(
        costoUnitario = precios.lastOrNull()?.let { costoPorUnidad(it) } ?: 0.0,
        mejorCostoUnitario = mejor?.let { costoPorUnidad(it) } ?: 0.0,
        mejorCostoTiendaID = mejor?.tiendaID ?: "",
    )
}
