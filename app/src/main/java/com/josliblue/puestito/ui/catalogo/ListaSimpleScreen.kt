@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.catalogo

import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun TiendasScreen(contentPadding: PaddingValues, onVolver: () -> Unit) {
    ListaSimpleScreen(
        titulo = "Tiendas",
        nombreSingular = "tienda",
        textoVacio = "Agrega las tiendas o proveedores donde compras tu mercadería.",
        contentPadding = contentPadding,
        onVolver = onVolver,
        viewModel = viewModel(key = "tiendas", factory = ListaSimpleViewModel.TiendasFactory),
    )
}

@Composable
fun CategoriasScreen(contentPadding: PaddingValues, onVolver: () -> Unit) {
    ListaSimpleScreen(
        titulo = "Categorías",
        nombreSingular = "categoría",
        textoVacio = "Agrega categorías para agrupar tus productos, por ejemplo Bebidas o Snacks.",
        contentPadding = contentPadding,
        onVolver = onVolver,
        viewModel = viewModel(key = "categorias", factory = ListaSimpleViewModel.CategoriasFactory),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListaSimpleScreen(
    titulo: String,
    nombreSingular: String,
    textoVacio: String,
    contentPadding: PaddingValues,
    onVolver: () -> Unit,
    viewModel: ListaSimpleViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    // null = diálogo cerrado; ItemSimple con id "" = nuevo.
    var editando by remember { mutableStateOf<ItemSimple?>(null) }

    LaunchedEffect(uiState.mensaje) {
        uiState.mensaje?.let {
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(titulo) },
                navigationIcon = {
                    IconButton(onClick = onVolver, modifier = Modifier.expresivo()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                windowInsets = WindowInsets(0),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editando = ItemSimple("", "", "", true) }, modifier = Modifier.expresivo()) {
                Icon(Icons.Filled.Add, contentDescription = "Agregar $nombreSingular")
            }
        }
    ) { padding ->
        when {
            uiState.cargando -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                LoadingIndicator()
            }
            uiState.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
                Text(textoVacio, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(bottom = 88.dp),
            ) {
                items(uiState.items, key = { it.id }) { item ->
                    ListItem(
                        modifier = Modifier.clickable { editando = item },
                        headlineContent = {
                            Text(
                                item.nombre,
                                color = if (item.activo) MaterialTheme.colorScheme.onSurface
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingContent = if (item.descripcion.isNotBlank()) {
                            { Text(item.descripcion) }
                        } else null,
                        trailingContent = if (!item.activo) {
                            {
                                TextButton(onClick = { viewModel.cambiarActivo(item.id, true) }, modifier = Modifier.expresivo()) {
                                    Text("Reactivar")
                                }
                            }
                        } else null,
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    editando?.let { item ->
        DialogoItemSimple(
            item = item,
            nombreSingular = nombreSingular,
            onCerrar = { editando = null },
            onGuardar = { nombre, descripcion ->
                if (viewModel.guardar(item.id, nombre, descripcion)) editando = null
            },
            onDesactivar = {
                viewModel.cambiarActivo(item.id, false)
                editando = null
            },
        )
    }
}

@Composable
private fun DialogoItemSimple(
    item: ItemSimple,
    nombreSingular: String,
    onCerrar: () -> Unit,
    onGuardar: (nombre: String, descripcion: String) -> Unit,
    onDesactivar: () -> Unit,
) {
    var nombre by remember { mutableStateOf(item.nombre) }
    var descripcion by remember { mutableStateOf(item.descripcion) }
    val esNuevo = item.id.isEmpty()

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (esNuevo) "Nueva $nombreSingular" else "Editar $nombreSingular") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = descripcion,
                    onValueChange = { descripcion = it },
                    label = { Text("Descripción (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (!esNuevo && item.activo) {
                    TextButton(onClick = onDesactivar, modifier = Modifier.expresivo()) {
                        Text("Desactivar", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(nombre, descripcion) }, modifier = Modifier.expresivo()) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") }
        },
    )
}
