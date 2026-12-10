package com.josliblue.puestito.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

/**
 * Utilidad de dinero. Regla del proyecto: el dinero se guarda como Double
 * redondeado a 2 decimales. Las cuentas se hacen con BigDecimal para evitar
 * errores como 0.1 + 0.2 = 0.30000000000000004.
 */
object Dinero {

    /** Redondea a 2 decimales (mitad hacia arriba: 2.345 -> 2.35). */
    fun redondear(valor: Double): Double = redondear(BigDecimal.valueOf(valor))

    fun sumar(vararg valores: Double): Double =
        redondear(valores.fold(BigDecimal.ZERO) { acc, v -> acc + BigDecimal.valueOf(v) })

    fun sumar(valores: Iterable<Double>): Double =
        redondear(valores.fold(BigDecimal.ZERO) { acc, v -> acc + BigDecimal.valueOf(v) })

    fun restar(a: Double, b: Double): Double =
        redondear(BigDecimal.valueOf(a) - BigDecimal.valueOf(b))

    /** precio × cantidad, por ejemplo el subtotal de un ítem. */
    fun multiplicar(precio: Double, cantidad: Int): Double =
        redondear(BigDecimal.valueOf(precio) * BigDecimal(cantidad))

    /** valor ÷ partes, por ejemplo costo unitario = valorCompra ÷ cantidadEnPack. */
    fun dividir(valor: Double, partes: Int): Double {
        require(partes > 0) { "partes debe ser mayor que 0" }
        return BigDecimal.valueOf(valor).divide(BigDecimal(partes), 2, RoundingMode.HALF_UP).toDouble()
    }

    /** valor ÷ partes con 4 decimales. Solo para costo por unidad; los totales se redondean a 2. */
    fun dividirCosto(valor: Double, partes: Int): Double {
        require(partes > 0) { "partes debe ser mayor que 0" }
        return BigDecimal.valueOf(valor).divide(BigDecimal(partes), 4, RoundingMode.HALF_UP).toDouble()
    }

    /** Formato de moneda según el idioma y país del teléfono (ej. "S/ 12.50" en es-PE). */
    fun formatear(valor: Double, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getCurrencyInstance(locale).format(redondear(valor))

    /**
     * Lee lo que el usuario escribe en un campo de monto. Acepta "12.5", "12,50" y espacios.
     * Devuelve null si no es un número válido.
     */
    fun parsear(texto: String): Double? {
        val limpio = texto.trim().replace(" ", "").replace(',', '.')
        if (limpio.isEmpty() || limpio.count { it == '.' } > 1) return null
        return limpio.toBigDecimalOrNull()?.let { redondear(it) }
    }

    private fun redondear(valor: BigDecimal): Double =
        valor.setScale(2, RoundingMode.HALF_UP).toDouble()
}

/** Atajo: `precio.redondeado()` */
fun Double.redondeado(): Double = Dinero.redondear(this)

/** Atajo: `total.comoMoneda()` */
fun Double.comoMoneda(locale: Locale = Locale.getDefault()): String = Dinero.formatear(this, locale)
