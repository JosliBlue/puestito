package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.util.Dinero

/** Lo que cuesta una unidad con este precio: valorCompra ÷ cantidadEnPack, con 4 decimales. */
fun costoPorUnidad(precio: Precio): Double =
    Dinero.dividirCosto(precio.valorCompra, precio.cantidadEnPack.coerceAtLeast(1))

/** El precio con el menor costo por unidad, o null si no hay precios. */
fun mejorPrecio(precios: List<Precio>): Precio? =
    precios.minByOrNull { costoPorUnidad(it) }
