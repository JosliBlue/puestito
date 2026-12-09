package com.josliblue.puestito.ui.inventory

import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.paraBuscar

/** Valor especial del filtro de categoría para mostrar todas. */
const val TODAS_LAS_CATEGORIAS = ""

/**
 * Filtra los productos por texto (sin importar tildes ni mayúsculas) y por categoría.
 * Los inactivos solo salen si [mostrarInactivos] es true.
 */
fun filtrarProductos(
    productos: List<Producto>,
    busqueda: String,
    categoriaId: String,
    mostrarInactivos: Boolean,
): List<Producto> {
    val texto = busqueda.paraBuscar()
    return productos.filter { p ->
        (mostrarInactivos || p.activo) &&
            (categoriaId == TODAS_LAS_CATEGORIAS || p.categoriaID == categoriaId) &&
            (texto.isEmpty() || p.nombre.paraBuscar().contains(texto))
    }
}

/**
 * Valor de la mercadería: suma de stock × costo unitario de los productos
 * activos que llevan stock. Es lo que la Fase 2 usará como inventario inicial.
 */
fun valorInventario(productos: List<Producto>): Double =
    Dinero.sumar(
        productos
            .filter { it.activo && it.stockeable }
            .map { Dinero.multiplicar(it.costoUnitario, it.stock) }
    )
