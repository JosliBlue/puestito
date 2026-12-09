package com.josliblue.puestito.data.model

// Firestore guarda los enum como texto con su nombre ("PACK", "VENTA", ...).

enum class Presentacion { PACK, UNIDAD }

enum class Estado { ABIERTA, CERRADA }

enum class TipoTransaccion { VENTA, COMPRA, GASTO }

enum class FormaPago { EFECTIVO, FIADO }

enum class EstadoFiado { PENDIENTE, PAGADO }
