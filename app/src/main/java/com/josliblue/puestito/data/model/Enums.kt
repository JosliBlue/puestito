package com.josliblue.puestito.data.model

// Firestore guarda los enum como texto con su nombre ("PACK", "VENTA", ...).

enum class Presentacion { PACK, UNIDAD }

enum class Estado { ABIERTA, CERRADA }

/** ABONO = pago de un fiado; entra como efectivo. */
enum class TipoTransaccion { VENTA, COMPRA, GASTO, ABONO }

enum class FormaPago { EFECTIVO, FIADO }

enum class EstadoFiado { PENDIENTE, PAGADO }
