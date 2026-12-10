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
