package com.josliblue.puestito.data

import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.ResumenSeccion
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.util.Dinero

/**
 * Fórmulas de caja del plan (puestito-plan.md, "Fórmulas de caja").
 * Son funciones puras: no tocan Firestore, así se pueden probar con JUnit.
 */

/** Lo que entró y salió en la semana. */
data class MovimientosSemana(
    /** COMPRA + GASTO */
    val compras: Double = 0.0,
    /** VENTA en efectivo + ABONO (pagos de fiados cobrados en la semana). */
    val ventas: Double = 0.0,
)

/**
 * Suma las transacciones de una semana. Las anuladas y las ventas FIADO no cuentan como efectivo;
 * los ABONO (pagos de fiados) sí entran como ingreso en efectivo de la semana en que se cobran.
 */
fun movimientosDe(transacciones: List<Transaccion>, abonosCobrados: Double = 0.0): MovimientosSemana {
    val validas = transacciones.filter { !it.anulada }
    val compras = validas.filter { it.tipo == TipoTransaccion.COMPRA || it.tipo == TipoTransaccion.GASTO }
        .map { it.valor }
    val ventas = validas.filter { (it.tipo == TipoTransaccion.VENTA && it.formaPago != FormaPago.FIADO) || it.tipo == TipoTransaccion.ABONO }
        .map { it.valor }
    return MovimientosSemana(
        compras = Dinero.sumar(compras),
        ventas = Dinero.sumar(ventas + abonosCobrados),
    )
}

/** fondoInicial − compras. Si sale negativo, las compras superaron el fondo. */
fun efectivoSobrante(fondoInicial: Double, mov: MovimientosSemana): Double =
    Dinero.restar(fondoInicial, mov.compras)

/** efectivoSobrante + ventas: lo que debería haber en caja. */
fun efectivoEsperado(fondoInicial: Double, mov: MovimientosSemana): Double =
    Dinero.sumar(efectivoSobrante(fondoInicial, mov), mov.ventas)

/**
 * Arma el resumen que se guarda al cerrar la semana.
 * @param flujoAnterior flujoCajaNeto de la semana anterior (0 en la primera).
 */
fun calcularResumen(
    seccion: Seccion,
    mov: MovimientosSemana,
    efectivoContado: Double,
    ahorros: Double,
    inventarioFinal: Double,
    flujoAnterior: Double,
): ResumenSeccion = ResumenSeccion(
    compras = mov.compras,
    efectivoSobrante = efectivoSobrante(seccion.fondoInicial, mov),
    ventas = mov.ventas,
    efectivoFinal = efectivoEsperado(seccion.fondoInicial, mov),
    efectivoContado = Dinero.redondear(efectivoContado),
    ahorros = Dinero.redondear(ahorros),
    inventarioFinal = Dinero.redondear(inventarioFinal),
    // ventas − compras + inventarioFinal − inventarioInicial
    ganancia = Dinero.restar(
        Dinero.sumar(mov.ventas, inventarioFinal),
        Dinero.sumar(mov.compras, seccion.inventarioInicial),
    ),
    // flujoCajaNeto anterior + ventas − compras
    flujoCajaNeto = Dinero.restar(Dinero.sumar(flujoAnterior, mov.ventas), mov.compras),
)

/** Lo que se sugiere al abrir la semana siguiente (el usuario lo puede cambiar). */
data class InicioSemana(val numero: Int, val fondoInicial: Double, val inventarioInicial: Double)

/**
 * Sugerencia para la siguiente semana de la temporada, a partir de la última semana cerrada.
 * El fondo es lo que de verdad quedó en caja: efectivo contado − ahorros.
 * Si no hay semanas cerradas, usa el fondo y el inventario de la temporada.
 */
fun inicioSiguienteSemana(
    semanas: List<Seccion>,
    fondoTemporada: Double,
    inventarioTemporada: Double,
): InicioSemana {
    val numero = (semanas.maxOfOrNull { it.numero } ?: 0) + 1
    val ultima = semanas.filter { it.resumen != null }.maxByOrNull { it.numero }
    val resumen = ultima?.resumen ?: return InicioSemana(numero, fondoTemporada, inventarioTemporada)
    return InicioSemana(
        numero = numero,
        fondoInicial = Dinero.restar(resumen.efectivoContado, resumen.ahorros),
        inventarioInicial = resumen.inventarioFinal,
    )
}

/** flujoCajaNeto de la última semana cerrada, o 0 si no hay. */
fun flujoAnterior(semanas: List<Seccion>): Double =
    semanas.filter { it.resumen != null }.maxByOrNull { it.numero }?.resumen?.flujoCajaNeto ?: 0.0

// ---------- Cierre de semana con los valores del modal (editables) ----------

/**
 * Fondo con el que empezaría la próxima semana: el efectivo real que queda en caja,
 * efectivo sobrante + ventas − ahorros (lo único que sale de caja y no vuelve son los ahorros).
 * ÚNICO lugar de esta fórmula: si se decide otra, se cambia solo aquí.
 */
fun fondoSiguienteSemana(efectivoSobrante: Double, ventas: Double, ahorros: Double): Double =
    Dinero.restar(Dinero.sumar(efectivoSobrante, ventas), ahorros)

/** flujoCajaNeto anterior + ventas − compras. */
fun flujoCajaNeto(flujoAnterior: Double, ventas: Double, compras: Double): Double =
    Dinero.restar(Dinero.sumar(flujoAnterior, ventas), compras)

/**
 * Efectivo sobrante del modal de cierre cuando cambia Compras: mientras el usuario no lo haya
 * editado a mano, se recalcula como fondo inicial − compras; si lo editó, se respeta.
 * @return el texto que debe quedar en el campo.
 */
fun sobranteAlCambiarCompras(fondoInicial: Double, comprasTexto: String, sobranteActual: String, editadoAMano: Boolean): String {
    if (editadoAMano) return sobranteActual
    val compras = Dinero.parsear(comprasTexto) ?: return sobranteActual
    return String.format(java.util.Locale.US, "%.2f", Dinero.restar(fondoInicial, compras))
}

/**
 * Flujo de caja neto del modal de cierre cuando cambian compras o ventas: mientras el usuario no
 * lo haya editado a mano, se recalcula como flujo anterior + ventas − compras; si lo editó, se respeta.
 * @return el texto que debe quedar en el campo.
 */
fun flujoAlCambiar(flujoAnterior: Double, comprasTexto: String, ventasTexto: String, flujoActual: String, editadoAMano: Boolean): String {
    if (editadoAMano) return flujoActual
    val compras = Dinero.parsear(comprasTexto) ?: return flujoActual
    val ventas = Dinero.parsear(ventasTexto) ?: return flujoActual
    return String.format(java.util.Locale.US, "%.2f", flujoCajaNeto(flujoAnterior, ventas, compras))
}

/** Lo que el usuario dejó en el modal de cerrar semana. */
data class ValoresCierreSemana(
    val compras: Double,
    val efectivoSobrante: Double,
    val ventas: Double,
    val ahorros: Double,
    val inventarioFinal: Double,
    /** Flujo de caja neto que quedó en el modal; null = calcularlo (flujo anterior + ventas − compras). */
    val flujoCajaNeto: Double? = null,
)

/**
 * Resumen de la semana con los valores DEL MODAL. Ya no se cuenta la caja:
 * efectivoContado = efectivoFinal = sobrante + ventas, así [inicioSiguienteSemana] (contado − ahorros)
 * y [com.josliblue.puestito.data.cierreTemporada] dan el mismo fondo que [fondoSiguienteSemana].
 */
fun resumenDesdeModal(seccion: Seccion, v: ValoresCierreSemana, flujoAnterior: Double): ResumenSeccion {
    val efectivoFinal = Dinero.sumar(v.efectivoSobrante, v.ventas)
    val flujo = v.flujoCajaNeto?.let { Dinero.redondear(it) } ?: flujoCajaNeto(flujoAnterior, v.ventas, v.compras)
    return ResumenSeccion(
        compras = Dinero.redondear(v.compras),
        efectivoSobrante = Dinero.redondear(v.efectivoSobrante),
        ventas = Dinero.redondear(v.ventas),
        efectivoFinal = efectivoFinal,
        efectivoContado = efectivoFinal,
        ahorros = Dinero.redondear(v.ahorros),
        inventarioFinal = Dinero.redondear(v.inventarioFinal),
        // ventas − compras + inventarioFinal − inventarioInicial
        ganancia = Dinero.restar(
            Dinero.sumar(v.ventas, v.inventarioFinal),
            Dinero.sumar(v.compras, seccion.inventarioInicial),
        ),
        flujoCajaNeto = flujo,
    )
}
