package com.josliblue.puestito.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

/** usuarios/{uid}/temporadas/{temporadaID} */
data class Temporada(
    @DocumentId val id: String = "",
    @ServerTimestamp val fechaInicio: Timestamp? = null,
    val fechaFin: Timestamp? = null,
    val estado: Estado = Estado.ABIERTA,
    val fondoInicial: Double = 0.0,
    val inventarioInicial: Double = 0.0,
    val fondoFinal: Double? = null,
    val inventarioFinal: Double? = null,
    val ahorros: Double? = null,
    val ganancia: Double? = null,
)

/** usuarios/{uid}/secciones/{seccionID}. Una sección dura normalmente una semana de trabajo. */
data class Seccion(
    @DocumentId val id: String = "",
    val temporadaID: String = "",
    /** 1, 2, 3… dentro de la temporada. */
    val numero: Int = 0,
    @ServerTimestamp val fechaInicio: Timestamp? = null,
    val fechaFin: Timestamp? = null,
    val estado: Estado = Estado.ABIERTA,
    val fondoInicial: Double = 0.0,
    val inventarioInicial: Double = 0.0,
    /** Se guarda solo al cerrar. Mientras está abierta se calcula en vivo. */
    val resumen: ResumenSeccion? = null,
)

data class ResumenSeccion(
    val compras: Double = 0.0,
    val efectivoSobrante: Double = 0.0,
    val ventas: Double = 0.0,
    val efectivoFinal: Double = 0.0,
    val efectivoContado: Double = 0.0,
    val ahorros: Double = 0.0,
    val inventarioFinal: Double = 0.0,
    val ganancia: Double = 0.0,
    val flujoCajaNeto: Double = 0.0,
)

/** usuarios/{uid}/transacciones/{transaccionID} */
data class Transaccion(
    @DocumentId val id: String = "",
    val temporadaID: String = "",
    val seccionID: String = "",
    @ServerTimestamp val fecha: Timestamp? = null,
    val tipo: TipoTransaccion = TipoTransaccion.VENTA,
    val descripcion: String = "",
    /** Suma de subtotales, o monto libre en GASTO. */
    val valor: Double = 0.0,
    /** Solo VENTA. */
    val formaPago: FormaPago? = null,
    val clienteID: String? = null,
    val clienteNombre: String? = null,
    /** COMPRA y GASTO. */
    val tiendaID: String? = null,
    val tiendaNombre: String? = null,
    val anulada: Boolean = false,
    /** Vacío en GASTO. */
    val items: List<ItemTransaccion> = emptyList(),
)

data class ItemTransaccion(
    val productoID: String = "",
    val nombre: String = "",
    val presentacion: Presentacion = Presentacion.UNIDAD,
    val cantidad: Int = 0,
    /** cantidad × cantidadEnPack */
    val unidades: Int = 0,
    val precioUnitario: Double = 0.0,
    val subtotal: Double = 0.0,
)

/** usuarios/{uid}/fiados/{fiadoID} */
data class Fiado(
    @DocumentId val id: String = "",
    @ServerTimestamp val fecha: Timestamp? = null,
    val clienteID: String = "",
    val clienteNombre: String = "",
    val descripcion: String = "",
    /** Venta que lo originó. */
    val transaccionID: String? = null,
    val valor: Double = 0.0,
    /** valor − suma de abonos */
    val saldo: Double = 0.0,
    val estado: EstadoFiado = EstadoFiado.PENDIENTE,
    /** true si se anuló la venta que lo originó. */
    val anulado: Boolean = false,
)

/** usuarios/{uid}/fiados/{fiadoID}/abonos/{abonoID} */
data class Abono(
    @DocumentId val id: String = "",
    @ServerTimestamp val fecha: Timestamp? = null,
    val valor: Double = 0.0,
    /** Sección en que entró a caja. */
    val seccionID: String = "",
    /** Transacción ABONO de la que salió este abono. */
    val transaccionID: String = "",
)
