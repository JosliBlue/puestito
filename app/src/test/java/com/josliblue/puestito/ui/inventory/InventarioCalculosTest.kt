package com.josliblue.puestito.ui.inventory

import com.josliblue.puestito.data.model.Producto
import org.junit.Assert.assertEquals
import org.junit.Test

class InventarioCalculosTest {

    private val productos = listOf(
        Producto(id = "1", nombre = "Azúcar", categoriaID = "abarrotes", stock = 10, costoUnitario = 1.25),
        Producto(id = "2", nombre = "Coca Cola 500ml", categoriaID = "bebidas", stock = 24, costoUnitario = 0.42),
        Producto(id = "3", nombre = "Agua", categoriaID = "bebidas", stock = 5, costoUnitario = 0.30, activo = false),
        Producto(id = "4", nombre = "Hielo", categoriaID = "bebidas", stockeable = false, stock = 99, costoUnitario = 1.0),
    )

    private fun ids(lista: List<Producto>) = lista.map { it.id }

    @Test
    fun busca_sin_importar_tildes_ni_mayusculas() {
        assertEquals(listOf("1"), ids(filtrarProductos(productos, "AZUCAR", TODAS_LAS_CATEGORIAS, false)))
        assertEquals(listOf("2"), ids(filtrarProductos(productos, "  coca ", TODAS_LAS_CATEGORIAS, false)))
    }

    @Test
    fun filtra_por_categoria_y_oculta_inactivos() {
        assertEquals(listOf("2", "4"), ids(filtrarProductos(productos, "", "bebidas", false)))
        assertEquals(listOf("2", "3", "4"), ids(filtrarProductos(productos, "", "bebidas", true)))
    }

    @Test
    fun sin_filtros_muestra_todos_los_activos() {
        assertEquals(listOf("1", "2", "4"), ids(filtrarProductos(productos, "", TODAS_LAS_CATEGORIAS, false)))
    }

    @Test
    fun valor_del_inventario_solo_cuenta_activos_con_stock() {
        // 10 × 1.25 + 24 × 0.42 = 12.50 + 10.08 = 22.58 (Agua inactiva y Hielo sin stock no cuentan)
        assertEquals(22.58, valorInventario(productos), 0.0)
        assertEquals(0.0, valorInventario(emptyList()), 0.0)
    }
}
