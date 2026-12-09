package com.josliblue.puestito.ui.catalogo

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.android.gms.tasks.Task
import com.josliblue.puestito.di.appContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Tiendas y categorías tienen la misma forma: nombre, descripción y activo. */
data class ItemSimple(
    val id: String,
    val nombre: String,
    val descripcion: String,
    val activo: Boolean,
)

/** Lo que cambia entre tiendas y categorías: de dónde se leen y dónde se guardan. */
interface FuenteListaSimple {
    fun observar(): Flow<List<ItemSimple>>
    fun guardar(id: String, nombre: String, descripcion: String): Task<Void>
    fun cambiarActivo(id: String, activo: Boolean): Task<Void>
}

data class ListaSimpleUiState(
    val cargando: Boolean = true,
    val items: List<ItemSimple> = emptyList(),
    val mensaje: String? = null,
)

/** Un solo ViewModel para las pantallas de Tiendas y de Categorías. */
class ListaSimpleViewModel(private val fuente: FuenteListaSimple) : ViewModel() {

    private val mensaje = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ListaSimpleUiState> =
        combine(fuente.observar(), mensaje) { items, msg ->
            // Activas primero, luego inactivas; cada grupo por nombre (ya viene ordenado).
            ListaSimpleUiState(
                cargando = false,
                items = items.sortedBy { !it.activo },
                mensaje = msg,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ListaSimpleUiState())

    /** @return false si el nombre está vacío (el diálogo se queda abierto). */
    fun guardar(id: String, nombre: String, descripcion: String): Boolean {
        if (nombre.isBlank()) {
            mensaje.value = "Escribe un nombre."
            return false
        }
        escribir { fuente.guardar(id, nombre, descripcion) }
        return true
    }

    fun cambiarActivo(id: String, activo: Boolean) = escribir { fuente.cambiarActivo(id, activo) }

    fun mensajeMostrado() {
        mensaje.value = null
    }

    private fun escribir(accion: () -> Task<Void>) {
        try {
            accion().addOnFailureListener { e ->
                Log.e(TAG, "Error al guardar", e)
                mensaje.value = "No se pudo guardar. Inténtalo otra vez."
            }
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Sin sesión", e)
            mensaje.value = "Tu sesión se cerró. Vuelve a entrar."
        }
    }

    companion object {
        private const val TAG = "ListaSimpleViewModel"

        val TiendasFactory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repo = appContainer().tiendaRepository
                ListaSimpleViewModel(object : FuenteListaSimple {
                    override fun observar() = repo.observarTodas().map { lista ->
                        lista.map { ItemSimple(it.id, it.nombre, it.descripcion, it.activo) }
                    }
                    override fun guardar(id: String, nombre: String, descripcion: String) =
                        repo.guardar(id, nombre, descripcion)
                    override fun cambiarActivo(id: String, activo: Boolean) = repo.cambiarActivo(id, activo)
                })
            }
        }

        val CategoriasFactory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val repo = appContainer().categoriaRepository
                ListaSimpleViewModel(object : FuenteListaSimple {
                    override fun observar() = repo.observarTodas().map { lista ->
                        lista.map { ItemSimple(it.id, it.nombre, it.descripcion, it.activo) }
                    }
                    override fun guardar(id: String, nombre: String, descripcion: String) =
                        repo.guardar(id, nombre, descripcion)
                    override fun cambiarActivo(id: String, activo: Boolean) = repo.cambiarActivo(id, activo)
                })
            }
        }
    }
}
