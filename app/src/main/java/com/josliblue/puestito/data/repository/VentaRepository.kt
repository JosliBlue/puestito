package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.LineaVenta
import com.josliblue.puestito.data.descripcionVenta
import com.josliblue.puestito.data.itemsDeVenta
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Producto
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.totalVenta

/**
 * Registra y anula ventas.
 * Todo va en un solo WriteBatch con FieldValue.increment: se guarda completo o no se guarda nada,
 * y funciona sin internet (queda en cola y se sube solo al volver la conexión).
 */
class VentaRepository(
    private val firestore: FirebaseFirestore,
    private val rutas: () -> FirestorePaths,
) {

    /**
     * Guarda la venta, descuenta el stock y, si es FIADO, crea el fiado y sube el saldo del cliente.
     * El fiado usa el mismo id que la transacción, así es fácil encontrarlo al anular.
     */
    fun registrar(
        temporadaId: String,
        seccionId: String,
        lineas: List<LineaVenta>,
        formaPago: FormaPago,
        cliente: Cliente?,
    ): Task<Void> {
        require(formaPago == FormaPago.EFECTIVO || cliente != null) { "Una venta fiada necesita cliente" }
        val r = rutas()
        val ventaRef = r.transacciones().document()
        val total = totalVenta(lineas)
        val descripcion = descripcionVenta(lineas)
        val batch = firestore.batch()

        batch.set(
            ventaRef,
            Transaccion(
                temporadaID = temporadaId,
                seccionID = seccionId,
                tipo = TipoTransaccion.VENTA,
                descripcion = descripcion,
                valor = total,
                formaPago = formaPago,
                clienteID = cliente?.id,
                clienteNombre = cliente?.nombreCompleto(),
                items = itemsDeVenta(lineas),
            )
        )

        lineas.filter { it.cantidad > 0 && it.producto.stockeable }.forEach {
            batch.update(r.productos().document(it.producto.id), "stock", FieldValue.increment(-it.cantidad.toLong()))
        }

        if (formaPago == FormaPago.FIADO && cliente != null) {
            batch.set(
                r.fiados().document(ventaRef.id),
                Fiado(
                    clienteID = cliente.id,
                    clienteNombre = cliente.nombreCompleto(),
                    descripcion = descripcion,
                    transaccionID = ventaRef.id,
                    valor = total,
                    saldo = total,
                )
            )
            batch.update(r.clientes().document(cliente.id), "saldoFiado", FieldValue.increment(total))
        }
        return batch.commit()
    }

    /**
     * Anula una venta: la marca como anulada y devuelve el stock.
     * Si era FIADO, anula el fiado y baja su saldo y el del cliente en lo que quedaba pendiente
     * (con increment, así no pisa lo que haga otro teléfono).
     * @param productos los productos actuales; los que ya no existen o no llevan stock se saltan.
     * @param saldoFiado saldo conocido del fiado (hoy solo se anula sin abonos, así que = valor).
     */
    fun anular(venta: Transaccion, productos: Map<String, Producto>, saldoFiado: Double = venta.valor): Task<Void> {
        val r = rutas()
        val batch = firestore.batch()
        batch.update(r.transacciones().document(venta.id), "anulada", true)

        venta.items.forEach { item ->
            val producto = productos[item.productoID]
            if (producto != null && producto.stockeable) {
                batch.update(r.productos().document(producto.id), "stock", FieldValue.increment(item.unidades.toLong()))
            }
        }

        val clienteId = venta.clienteID
        if (venta.formaPago == FormaPago.FIADO && clienteId != null) {
            batch.update(r.fiados().document(venta.id), mapOf("anulado" to true, "saldo" to FieldValue.increment(-saldoFiado)))
            batch.update(r.clientes().document(clienteId), "saldoFiado", FieldValue.increment(-saldoFiado))
        }
        return batch.commit()
    }
}

/** "Nombres Apellidos" sin espacios de más. */
fun Cliente.nombreCompleto(): String = "$nombres $apellidos".trim()
