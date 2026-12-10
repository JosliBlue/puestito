package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.Cliente
import com.josliblue.puestito.data.observarLista
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Clientes. Por ahora solo lo necesario para vender (la pantalla de clientes llega en la Fase 5). */
class ClienteRepository(private val rutas: () -> FirestorePaths) {

    /** Clientes activos ordenados por nombre. Se filtra y ordena aquí para no necesitar índices. */
    fun observarActivos(): Flow<List<Cliente>> =
        observarLista(Cliente::class.java) { rutas().clientes() }
            .map { lista -> lista.filter { it.activo }.sortedBy { it.nombreCompleto().lowercase() } }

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
}
