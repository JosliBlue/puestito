package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.util.Dinero

/**
 * Reportes de Caja chica y cierre de temporada. Funciones puras, probadas con JUnit.
 */

/** Una semana en los gráficos: lo que entró, lo que salió y el flujo acumulado. */
data class PuntoSemana(
    val numero: Int,
    val ventas: Double,
    val compras: Double,
    /** flujoCajaNeto acumulado hasta esta semana. */
    val flujo: Double,
    val enCurso: Boolean,
) {
    val neto: Double get() = Dinero.restar(ventas, compras)
}

/**
 * Las semanas de la temporada en orden, para los gráficos.
 * Las cerradas usan su resumen; la abierta, los movimientos en vivo.
 */
fun puntosSemanas(semanas: List<Seccion>, abierta: Seccion?, movAbierta: MovimientosSemana): List<PuntoSemana> {
    val cerradas = semanas.filter { it.resumen != null && it.id != abierta?.id }.sortedBy { it.numero }
    val puntos = cerradas.map {
        val r = it.resumen!!
        PuntoSemana(it.numero, r.ventas, r.compras, r.flujoCajaNeto, enCurso = false)
    }
    if (abierta == null) return puntos
    val flujoPrevio = puntos.lastOrNull()?.flujo ?: 0.0
    return puntos + PuntoSemana(
        numero = abierta.numero,
        ventas = movAbierta.ventas,
        compras = movAbierta.compras,
        flujo = Dinero.restar(Dinero.sumar(flujoPrevio, movAbierta.ventas), movAbierta.compras),
        enCurso = true,
    )
}

/** Cambio porcentual de [anterior] a [actual]; null si no se puede calcular (anterior 0 o sin datos). */
fun variacionPorcentual(anterior: Double?, actual: Double): Double? {
    if (anterior == null || anterior == 0.0) return null
    return (actual - anterior) / kotlin.math.abs(anterior) * 100
}

/** Lo que se guarda al terminar la temporada. */
data class CierreTemporada(
    /** Efectivo que queda en caja: contado − ahorros de la última semana. */
    val fondoFinal: Double,
    /** Suma de lo que retiraste como ahorro en todas las semanas. */
    val ahorros: Double,
    /** Inventario final de la última semana. */
    val inventarioFinal: Double,
    /** Suma de las ganancias de las semanas. */
    val ganancia: Double,
) {
    /**
     * Comprobación: fondo final + ahorros + inventario final − (fondo inicial + inventario inicial).
     * Si la caja cuadró todas las semanas, es igual a la ganancia.
     */
    fun crecimiento(temporada: Temporada): Double =
        Dinero.restar(
            Dinero.sumar(fondoFinal, ahorros, inventarioFinal),
            Dinero.sumar(temporada.fondoInicial, temporada.inventarioInicial),
        )
}

/** Calcula el cierre con las semanas cerradas. Null si no hay ninguna cerrada. */
fun cierreTemporada(semanas: List<Seccion>): CierreTemporada? {
    val cerradas = semanas.filter { it.resumen != null }.sortedBy { it.numero }
    val ultima = cerradas.lastOrNull()?.resumen ?: return null
    return CierreTemporada(
        fondoFinal = Dinero.restar(ultima.efectivoContado, ultima.ahorros),
        ahorros = Dinero.sumar(cerradas.map { it.resumen!!.ahorros }),
        inventarioFinal = ultima.inventarioFinal,
        ganancia = Dinero.sumar(cerradas.map { it.resumen!!.ganancia }),
    )
}

/** Ventas de un producto en un periodo. */
data class VentaProducto(
    val productoId: String,
    val nombre: String,
    val unidades: Int,
    val ingresos: Double,
    /** unidades × costo por unidad actual (aproximado: la venta no guarda el costo). */
    val costo: Double,
) {
    val margen: Double get() = Dinero.restar(ingresos, costo)
    /** Margen sobre ingresos, en %. Null si no hubo ingresos. */
    val margenPorcentaje: Double? get() = if (ingresos > 0) margen / ingresos * 100 else null
}

/**
 * Suma por producto las VENTA no anuladas, de la que más unidades vendió a la que menos.
 * @param costos costo por unidad actual de cada producto (0 si no se conoce).
 */
fun ventasPorProducto(transacciones: List<Transaccion>, costos: Map<String, Double>): List<VentaProducto> =
    transacciones
        .filter { it.tipo == TipoTransaccion.VENTA && !it.anulada }
        .flatMap { it.items }
        .groupBy { it.productoID }
        .map { (id, items) ->
            val unidades = items.sumOf { it.unidades }
            VentaProducto(
                productoId = id,
                nombre = items.last().nombre,
                unidades = unidades,
                ingresos = Dinero.sumar(items.map { it.subtotal }),
                costo = Dinero.multiplicar(costos[id] ?: 0.0, unidades),
            )
        }
        .sortedWith(compareByDescending<VentaProducto> { it.unidades }.thenByDescending { it.ingresos })

/** Gastos y deudas (fiado) de una semana, para el gráfico de barras de Caja chica. */
data class GastosDeudasSemana(
    val numero: Int,
    /** Compras y gastos de la semana (los mismos del resumen; la abierta, en vivo). */
    val gastos: Double,
    /** Total vendido al fiado en la semana (ventas FIADO no anuladas). No cambia con los abonos. */
    val deudas: Double,
)

/**
 * Una entrada por semana del periodo, en orden.
 * @param puntos las semanas con sus compras (de [puntosSemanas]).
 * @param semanas las secciones del periodo, para saber el número de cada seccionID.
 * @param transacciones las transacciones del periodo.
 */
fun gastosYDeudasPorSemana(
    puntos: List<PuntoSemana>,
    semanas: List<Seccion>,
    transacciones: List<Transaccion>,
): List<GastosDeudasSemana> {
    val numeroDe = semanas.associate { it.id to it.numero }
    val fiadoPorNumero = transacciones
        .filter { !it.anulada && it.tipo == TipoTransaccion.VENTA && it.formaPago == FormaPago.FIADO }
        .groupBy { numeroDe[it.seccionID] }
        .mapValues { (_, l) -> Dinero.sumar(l.map { it.valor }) }
    return puntos.sortedBy { it.numero }.map { p ->
        GastosDeudasSemana(p.numero, p.compras, fiadoPorNumero[p.numero] ?: 0.0)
    }
}
