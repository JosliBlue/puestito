package com.josliblue.puestito.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.ServerTimestamp

// Todas las clases tienen valores por defecto: Firestore necesita un
// constructor sin argumentos para convertir documentos con toObject().
// El dinero es Double redondeado a 2 decimales (ver util/Dinero.kt).

/** usuarios/{uid}/tiendas/{tiendaID} */
data class Tienda(
    @DocumentId val id: String = "",
    val nombre: String = "",
    val descripcion: String = "",
    val activo: Boolean = true,
)

/** usuarios/{uid}/categorias/{categoriaID} */
data class Categoria(
    @DocumentId val id: String = "",
    val nombre: String = "",
    val descripcion: String = "",
    val activo: Boolean = true,
)

/** usuarios/{uid}/productos/{productoID} */
data class Producto(
    @DocumentId val id: String = "",
    val nombre: String = "",
    val categoriaID: String = "",
    val vendible: Boolean = true,
    val precioVentaUnitario: Double = 0.0,
    val comprable: Boolean = true,
    val stockeable: Boolean = true,
    /** Siempre en unidades. */
    val stock: Int = 0,
    /** Último valorCompra / cantidadEnPack. */
    val costoUnitario: Double = 0.0,
    /** El menor costo por unidad entre sus precios de compra (0 si no tiene precios). */
    val mejorCostoUnitario: Double = 0.0,
    /** Tienda donde está ese mejor costo ("" si no tiene precios). */
    val mejorCostoTiendaID: String = "",
    /** URL https de la foto en Cloudinary ("" = sin foto). */
    val fotoUrl: String = "",
    val activo: Boolean = true,
)

/** usuarios/{uid}/productos/{productoID}/precios/{precioID} */
data class Precio(
    @DocumentId val id: String = "",
    val tiendaID: String = "",
    val presentacion: Presentacion = Presentacion.UNIDAD,
    /** 1 si es UNIDAD. */
    val cantidadEnPack: Int = 1,
    val valorCompra: Double = 0.0,
    @ServerTimestamp val fechaActualizacion: Timestamp? = null,
)

/** usuarios/{uid}/clientes/{clienteID} */
data class Cliente(
    @DocumentId val id: String = "",
    val nombres: String = "",
    val apellidos: String = "",
    val telefono: String? = null,
    /** Suma de saldos pendientes de sus fiados. */
    val saldoFiado: Double = 0.0,
    val activo: Boolean = true,
)
