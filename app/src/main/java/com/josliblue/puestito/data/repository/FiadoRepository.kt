package com.josliblue.puestito.data.repository

import com.josliblue.puestito.data.observarListaConOrigen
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

    /** Como [observarPendientes], diciendo si la lista ya vino del servidor (ver [observarListaConOrigen]). */
    fun observarPendientesConOrigen(): Flow<Pair<List<Fiado>, Boolean>> =
        observarListaConOrigen(Fiado::class.java) {
            rutas().fiados().whereEqualTo("estado", EstadoFiado.PENDIENTE.name)
        }

    /** Como [observarDeCliente], diciendo si la lista ya vino del servidor. */
    fun observarDeClienteConOrigen(clienteId: String): Flow<Pair<List<Fiado>, Boolean>> =
        observarListaConOrigen(Fiado::class.java) { rutas().fiados().whereEqualTo("clienteID", clienteId) }

    /** Un id nuevo para la transacción ABONO (se pide al abrir el diálogo; ver [registrarAbono]). */
    fun nuevoIdAbono(): String = rutas().transacciones().document().id

    /**
     * Pone el saldoFiado del cliente en el valor exacto (la deuda calculada desde sus fiados).
     * Es update (no set): si el cliente no existe, no crea un documento a medias.
     */
    fun corregirSaldoCliente(clienteId: String, valor: Double): Task<Void> =
        rutas().clientes().document(clienteId).update("saldoFiado", Dinero.redondear(valor))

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
     * - un abono en cada fiado (con la sección en que entró la plata);
     * - el saldo de cada fiado BAJA con increment (así dos teléfonos no se pisan) y se marca
     *   PAGADO si, según lo que se conoce, llega a 0;
     * - baja el saldoFiado del cliente;
     * - una transacción ABONO en la sección, así Caja chica la cuenta como ingreso en efectivo.
     * @param idAbono id de la transacción (de [nuevoIdAbono]). Los abonos de cada fiado usan el
     * mismo id: si el mismo pago se mandara dos veces, se sobrescriben en vez de duplicarse.
     */
    fun registrarAbono(
        idAbono: String,
        seccion: Seccion,
        cliente: Cliente,
        reparto: List<Pair<Fiado, Double>>,
    ): Task<Void> {
        require(reparto.isNotEmpty()) { "No hay nada que abonar" }
        val r = rutas()
        val total = Dinero.sumar(reparto.map { it.second })
        val transaccionRef = r.transacciones().document(idAbono)
        val batch = firestore.batch()

        batch.set(
            transaccionRef,
            Transaccion(
                temporadaID = seccion.temporadaID,
                seccionID = seccion.id,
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
                r.abonos(fiado.id).document(idAbono),
                Abono(valor = valor, seccionID = seccion.id, transaccionID = transaccionRef.id)
            )
            val cambios = mutableMapOf<String, Any>("saldo" to FieldValue.increment(-valor))
            if (despuesDeAbonar(fiado, valor).second == EstadoFiado.PAGADO) cambios["estado"] = EstadoFiado.PAGADO.name
            batch.update(r.fiados().document(fiado.id), cambios)
        }
        batch.update(r.clientes().document(cliente.id), "saldoFiado", FieldValue.increment(-total))
        return batch.commit()
    }
}
