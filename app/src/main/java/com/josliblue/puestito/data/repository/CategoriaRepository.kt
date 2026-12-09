package com.josliblue.puestito.data.repository

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.Query
import com.josliblue.puestito.data.FirestorePaths
import com.josliblue.puestito.data.model.Categoria
import com.josliblue.puestito.data.observarLista
import kotlinx.coroutines.flow.Flow

/**
 * Categorías para agrupar los productos.
 *
 * Las escrituras no esperan al servidor: Firestore las aplica al instante en el
 * teléfono (y las sube cuando hay internet). Por eso devuelven el Task, para que
 * quien llama solo escuche si falla.
 */
class CategoriaRepository(private val rutas: () -> FirestorePaths) {

    /** Todas las categorías (activas e inactivas), ordenadas por nombre. */
    fun observarTodas(): Flow<List<Categoria>> =
        observarLista(Categoria::class.java) { rutas().categorias().orderBy("nombre", Query.Direction.ASCENDING) }

    /** Crea la categoría si [id] está vacío; si no, actualiza nombre y descripción. */
    fun guardar(id: String, nombre: String, descripcion: String): Task<Void> {
        val datos = mapOf("nombre" to nombre.trim(), "descripcion" to descripcion.trim())
        return if (id.isEmpty()) {
            rutas().categorias().document().set(datos + ("activo" to true))
        } else {
            rutas().categorias().document(id).update(datos)
        }
    }

    /** Borrado lógico: no se borra nada, se marca activo = false. */
    fun cambiarActivo(id: String, activo: Boolean): Task<Void> =
        rutas().categorias().document(id).update("activo", activo)
}
