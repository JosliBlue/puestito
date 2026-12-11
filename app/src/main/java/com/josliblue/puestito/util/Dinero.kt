package com.josliblue.puestito.util

import kotlin.math.abs
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Utilidad de dinero. Regla del proyecto: el dinero se guarda como Double
 * redondeado a 2 decimales. Las cuentas se hacen con BigDecimal para evitar
 * errores como 0.1 + 0.2 = 0.30000000000000004.
 */
object Dinero {

    /**
     * Medio centavo: por debajo de esto un saldo cuenta como cero. Los incrementos de Firestore
     * con decimales pueden dejar residuos como 0.0000000001; con esto no se ven como deuda.
     */
    const val CENTAVO_MEDIO = 0.005

    /** true si [valor] es cero para fines de dinero (|valor| < medio centavo). */
    fun esCero(valor: Double): Boolean = abs(valor) < CENTAVO_MEDIO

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

    /** Formato de Ecuador: la moneda es el dólar, con coma decimal y punto de miles. */
    val LOCALE_EC: Locale = Locale.forLanguageTag("es-EC")

    /**
     * Monto en dólares (USD). Por defecto con formato de Ecuador, fijo, sin depender del
     * idioma del teléfono: 1234.5 -> "$1.234,50" y -3 -> "-$3,00".
     * Con otro [locale] usa el formato de ese país, pero siempre en dólares.
     */
    fun formatear(valor: Double, locale: Locale = LOCALE_EC): String {
        val monto = redondear(valor)
        if (locale != LOCALE_EC) {
            return NumberFormat.getCurrencyInstance(locale)
                .apply { currency = Currency.getInstance("USD") }
                .format(monto)
        }
        val simbolos = DecimalFormatSymbols(LOCALE_EC).apply {
            decimalSeparator = ','
            groupingSeparator = '.'
        }
        val numero = DecimalFormat("#,##0.00", simbolos).format(kotlin.math.abs(monto))
        return (if (monto < 0) "-$" else "$") + numero
    }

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
fun Double.comoMoneda(locale: Locale = Dinero.LOCALE_EC): String = Dinero.formatear(this, locale)
