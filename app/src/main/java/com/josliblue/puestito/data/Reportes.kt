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

/** Una sección en los gráficos: lo que entró, lo que salió y el flujo acumulado. */
data class PuntoSeccion(
    val numero: Int,
    val ventas: Double,
    val compras: Double,
    /** flujoCajaNeto acumulado hasta esta sección. */
    val flujo: Double,
    val enCurso: Boolean,
) {
    val neto: Double get() = Dinero.restar(ventas, compras)
}

/**
 * Las secciones de la temporada en orden, para los gráficos.
 * Las cerradas usan su resumen; la abierta, los movimientos en vivo.
 */
fun puntosSecciones(secciones: List<Seccion>, abierta: Seccion?, movAbierta: MovimientosSeccion): List<PuntoSeccion> {
    val cerradas = secciones.filter { it.resumen != null && it.id != abierta?.id }.sortedBy { it.numero }
    val puntos = cerradas.map {
        val r = it.resumen!!
        PuntoSeccion(it.numero, r.ventas, r.compras, r.flujoCajaNeto, enCurso = false)
    }
    if (abierta == null) return puntos
    val flujoPrevio = puntos.lastOrNull()?.flujo ?: 0.0
    return puntos + PuntoSeccion(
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
    /** Efectivo que queda en caja: contado − ahorros de la última sección. */
    val fondoFinal: Double,
    /** Suma de lo que retiraste como ahorro en todas las secciones. */
    val ahorros: Double,
    /** Inventario final de la última sección. */
    val inventarioFinal: Double,
    /** Suma de las ganancias de las secciones. */
    val ganancia: Double,
) {
    /**
     * Comprobación: fondo final + ahorros + inventario final − (fondo inicial + inventario inicial).
     * Si la caja cuadró todas las secciones, es igual a la ganancia.
     */
    fun crecimiento(temporada: Temporada): Double =
        Dinero.restar(
            Dinero.sumar(fondoFinal, ahorros, inventarioFinal),
            Dinero.sumar(temporada.fondoInicial, temporada.inventarioInicial),
        )
}

/** Calcula el cierre con las secciones cerradas. Null si no hay ninguna cerrada. */
fun cierreTemporada(secciones: List<Seccion>): CierreTemporada? {
    val cerradas = secciones.filter { it.resumen != null }.sortedBy { it.numero }
    val ultima = cerradas.lastOrNull()?.resumen ?: return null
    return CierreTemporada(
        fondoFinal = Dinero.restar(ultima.efectivoContado, ultima.ahorros),
        ahorros = Dinero.sumar(cerradas.map { it.resumen!!.ahorros }),
        inventarioFinal = ultima.inventarioFinal,
        ganancia = Dinero.sumar(cerradas.map { it.resumen!!.ganancia }),
    )
}

/** Ventas de un producto en una temporada. */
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

/** Gastos y deudas (fiado) de una sección, para el gráfico de barras de Caja chica. */
data class GastosDeudasSeccion(
    val numero: Int,
    /** Compras y gastos de la sección (los mismos del resumen; la abierta, en vivo). */
    val gastos: Double,
    /** Total vendido al fiado en la sección (ventas FIADO no anuladas). No cambia con los abonos. */
    val deudas: Double,
)

/**
 * Una entrada por sección de la temporada, en orden.
 * @param puntos las secciones con sus compras (de [puntosSecciones]).
 * @param secciones las secciones de la temporada, para saber el número de cada seccionID.
 * @param transacciones las transacciones de la temporada.
 */
fun gastosYDeudasPorSeccion(
    puntos: List<PuntoSeccion>,
    secciones: List<Seccion>,
    transacciones: List<Transaccion>,
): List<GastosDeudasSeccion> {
    val numeroDe = secciones.associate { it.id to it.numero }
    val fiadoPorNumero = transacciones
        .filter { !it.anulada && it.tipo == TipoTransaccion.VENTA && it.formaPago == FormaPago.FIADO }
        .groupBy { numeroDe[it.seccionID] }
        .mapValues { (_, l) -> Dinero.sumar(l.map { it.valor }) }
    return puntos.sortedBy { it.numero }.map { p ->
        GastosDeudasSeccion(p.numero, p.compras, fiadoPorNumero[p.numero] ?: 0.0)
    }
}
