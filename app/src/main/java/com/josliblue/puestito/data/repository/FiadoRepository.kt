package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.despuesDeAbonar
import com.josliblue.puestito.data.model.Abono
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.model.EstadoFiado
import com.josliblue.puestito.data.model.Fiado
import com.josliblue.puestito.data.model.FormaPago
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.TipoTransaccion
import com.josliblue.puestito.data.model.Transaccion
import com.josliblue.puestito.data.observarLista
import com.josliblue.puestito.util.Dinero
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Fiados y abonos. */
class FiadoRepository(
    private val firestore: FirebaseFirestore,
    private val rutas: () -> FirestorePaths,
) {

    /** Fiados con estado PENDIENTE (incluye anulados; se filtran en [com.josliblue.puestito.data.deudores]). */
    fun observarPendientes(): Flow<List<Fiado>> =
        observarLista(Fiado::class.java) {
            rutas().fiados().whereEqualTo("estado", EstadoFiado.PENDIENTE.name)
        }

    /** Todos los fiados de un cliente, del más nuevo al más viejo (sin índice compuesto). */
    fun observarDeCliente(clienteId: String): Flow<List<Fiado>> =
        observarLista(Fiado::class.java) {
            rutas().fiados().whereEqualTo("clienteID", clienteId)
        }.map { lista -> lista.sortedByDescending { it.fecha?.seconds ?: Long.MAX_VALUE } }

    /** Abonos de un fiado, del más viejo al más nuevo. */
    fun observarAbonos(fiadoId: String): Flow<List<Abono>> =
        observarLista(Abono::class.java) { rutas().abonos(fiadoId) }
            .map { lista -> lista.sortedBy { it.fecha?.seconds ?: Long.MAX_VALUE } }

    /**
     * Registra un pago del cliente, ya repartido entre sus fiados. En una sola escritura:
     * - un abono en cada fiado (con la semana en que entró la plata);
     * - el nuevo saldo de cada fiado, y PAGADO si llegó a 0;
     * - baja el saldoFiado del cliente;
     * - una transacción ABONO en la semana, así Caja chica la cuenta como ingreso en efectivo.
     */
    fun registrarAbono(
        semana: Seccion,
        cliente: Cliente,
        reparto: List<Pair<Fiado, Double>>,
    ): Task<Void> {
        require(reparto.isNotEmpty()) { "No hay nada que abonar" }
        val r = rutas()
        val total = Dinero.sumar(reparto.map { it.second })
        val transaccionRef = r.transacciones().document()
        val batch = firestore.batch()

        batch.set(
            transaccionRef,
            Transaccion(
                temporadaID = semana.temporadaID,
                seccionID = semana.id,
                tipo = TipoTransaccion.ABONO,
                descripcion = "Abono de ${cliente.nombreCompleto()}",
                valor = total,
                formaPago = FormaPago.EFECTIVO,
                clienteID = cliente.id,
                clienteNombre = cliente.nombreCompleto(),
            )
        )
        reparto.forEach { (fiado, valor) ->
            batch.set(
                r.abonos(fiado.id).document(),
                Abono(valor = valor, seccionID = semana.id, transaccionID = transaccionRef.id)
            )
            val (saldo, estado) = despuesDeAbonar(fiado, valor)
            batch.update(r.fiados().document(fiado.id), mapOf("saldo" to saldo, "estado" to estado.name))
        }
        batch.update(r.clientes().document(cliente.id), "saldoFiado", FieldValue.increment(-total))
        return batch.commit()
    }
}
