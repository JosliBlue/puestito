package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.observarDocumento
import com.josliblue.puestito.data.observarLista
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Clientes. No se borran: se desactivan (activo = false). */
class ClienteRepository(private val rutas: () -> FirestorePaths) {

    /** Todos los clientes (activos e inactivos) ordenados por nombre. */
    fun observarTodos(): Flow<List<Cliente>> =
        observarLista(Cliente::class.java) { rutas().clientes() }
            .map { lista -> lista.sortedBy { it.nombreCompleto().lowercase() } }

    /** Clientes activos ordenados por nombre. */
    fun observarActivos(): Flow<List<Cliente>> = observarTodos().map { lista -> lista.filter { it.activo } }

    fun observar(id: String): Flow<Cliente?> = observarDocumento(Cliente::class.java) { rutas().clientes().document(id) }

    /** Crea un cliente y devuelve su id de una vez (funciona sin internet). */
    fun crear(nombres: String, apellidos: String, telefono: String?): Pair<String, Task<Void>> {
        val ref = rutas().clientes().document()
        return ref.id to ref.set(
            Cliente(
                nombres = nombres.trim(),
                apellidos = apellidos.trim(),
                telefono = telefono?.trim()?.ifEmpty { null },
            )
        )
    }

    /** Cambia los datos del cliente. El saldo no se toca aquí: solo lo cambian ventas y abonos. */
    fun actualizar(id: String, nombres: String, apellidos: String, telefono: String?): Task<Void> =
        rutas().clientes().document(id).update(
            mapOf(
                "nombres" to nombres.trim(),
                "apellidos" to apellidos.trim(),
                "telefono" to telefono?.trim()?.ifEmpty { null },
            )
        )

    fun cambiarActivo(id: String, activo: Boolean): Task<Void> =
        rutas().clientes().document(id).update("activo", activo)
}
