@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.producto

import com.josliblue.puestito.ui.common.MarcaSubiendo
import com.josliblue.puestito.ui.common.fotoPendiente
import com.josliblue.puestito.data.fotos.TipoItemFoto
import com.josliblue.puestito.ui.common.BarraSecundaria
import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.material3.ButtonDefaults
import com.josliblue.puestito.ui.common.rememberHapticos
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.josliblue.puestito.data.fotos.FotoProcesador
import java.io.File
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.josliblue.puestito.data.model.Precio
import com.josliblue.puestito.data.model.Presentacion
import com.josliblue.puestito.ui.common.Opcion
import com.josliblue.puestito.ui.common.Selector
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductoScreen(
    contentPadding: PaddingValues,
    onVolver: () -> Unit,
    viewModel: ProductoViewModel = viewModel(factory = ProductoViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialogoStock by remember { mutableStateOf(false) }
    var confirmarEliminar by remember { mutableStateOf(false) }
    // null = cerrado; Precio con id "" = nuevo.
    var precioEditando by remember { mutableStateOf<Precio?>(null) }
    val hapticos = rememberHapticos()

    LaunchedEffect(uiState.mensaje) {
        uiState.mensaje?.let {
            hapticos.segunMensaje(it)
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }
    LaunchedEffect(uiState.listo) {
        // Guardado (o eliminado): vibración de "listo" y se vuelve atrás.
        if (uiState.listo) { hapticos.confirmar(); onVolver() }
    }

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            BarraSecundaria(titulo = if (uiState.esNuevo) "Nuevo producto" else "Editar producto", onVolver = onVolver)
        }
    ) { padding ->
        if (uiState.cargando) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }

        val f = uiState.form
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Vista previa: la foto elegida (local), la que espera subir, o la de Cloudinary.
            val pendiente = fotoPendiente(TipoItemFoto.PRODUCTO, uiState.producto?.id)
            val porSubir = f.fotoLocal.isBlank() && !f.fotoQuitada && pendiente != null
            SeccionFoto(
                foto = when {
                    f.fotoLocal.isNotBlank() -> File(f.fotoLocal)
                    porSubir -> pendiente
                    f.fotoUrl.isNotBlank() -> f.fotoUrl
                    else -> null
                },
                porSubir = porSubir || f.fotoLocal.isNotBlank(),
                subiendo = uiState.subiendoFoto,
                onFotoElegida = viewModel::elegirFoto,
                onQuitar = viewModel::quitarFoto,
            )

            OutlinedTextField(
                value = f.nombre,
                onValueChange = { v -> viewModel.editar { it.copy(nombre = v) } },
                label = { Text("Nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Selector(
                etiqueta = "Categoría",
                opciones = listOf(Opcion("", "Sin categoría")) +
                    uiState.categorias
                        .filter { it.activo || it.id == f.categoriaID }
                        .map { Opcion(it.id, it.nombre) },
                seleccionado = f.categoriaID,
                onSeleccionar = { v -> viewModel.editar { it.copy(categoriaID = v) } },
            )

            FilaSwitch("Se vende", f.vendible) { v -> viewModel.editar { it.copy(vendible = v) } }
            if (f.vendible) {
                CampoNumero(
                    valor = f.precioVenta,
                    etiqueta = "Precio de venta por unidad",
                    decimal = true,
                    onCambio = { v -> viewModel.editar { it.copy(precioVenta = v) } }
                )
            }
            FilaSwitch("Se compra", f.comprable) { v -> viewModel.editar { it.copy(comprable = v) } }
            FilaSwitch("Lleva stock", f.stockeable) { v -> viewModel.editar { it.copy(stockeable = v) } }
            if (uiState.esNuevo && f.stockeable) {
                CampoNumero(
                    valor = f.stockInicial,
                    etiqueta = "Stock inicial (unidades)",
                    decimal = false,
                    onCambio = { v -> viewModel.editar { it.copy(stockInicial = v) } }
                )
            }

            // Precios de compra por tienda. Al crear van antes de Guardar (se guardan junto con el producto).
            val seccionPrecios: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Precios de compra", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { precioEditando = Precio() }, modifier = Modifier.expresivo()) { Text("Agregar") }
                }
                if (uiState.precios.isEmpty()) {
                    Text(
                        "Agrega lo que pagas por este producto en cada tienda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val nombresTienda = uiState.tiendas.associate { it.id to it.nombre }
                uiState.precios.forEach { precio ->
                    ListItem(
                        headlineContent = { Text(nombresTienda[precio.tiendaID] ?: "Tienda borrada") },
                        supportingContent = { Text(textoPrecio(precio)) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { precioEditando = precio }, modifier = Modifier.expresivo()) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Editar precio")
                                }
                                IconButton(onClick = { viewModel.eliminarPrecio(precio.id) }, modifier = Modifier.expresivo()) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Quitar precio")
                                }
                            }
                        }
                    )
                    HorizontalDivider()
                }
            }
            if (uiState.esNuevo) seccionPrecios()

            Button(
                onClick = viewModel::guardar,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())
            ) {
                Text("Guardar")
            }

            val producto = uiState.producto
            if (!uiState.esNuevo && producto != null) {
                if (producto.stockeable) {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Stock", style = MaterialTheme.typography.titleMedium)
                            Text("${producto.stock} unidades", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Costo por unidad: ${producto.costoUnitario.comoMoneda()} · " +
                                    "Valor: ${Dinero.multiplicar(producto.costoUnitario, producto.stock).comoMoneda()}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(onClick = { dialogoStock = true }, modifier = Modifier.expresivo()) { Text("Ajustar stock") }
                        }
                    }
                }

                seccionPrecios()

                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.cambiarActivo(!producto.activo) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())
                ) {
                    Text(if (producto.activo) "Desactivar producto" else "Reactivar producto")
                }
                TextButton(
                    onClick = { confirmarEliminar = true },
                    modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Eliminar producto", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (confirmarEliminar) {
        AlertDialog(
            onDismissRequest = { confirmarEliminar = false },
            title = { Text("¿Eliminar \"${uiState.producto?.nombre.orEmpty()}\"?") },
            text = {
                Text(
                    "Se borrarán el producto y sus precios de compra. Esto no se puede deshacer. " +
                        "Las ventas pasadas conservan el nombre del producto. " +
                        "Si solo quieres ocultarlo, usa Desactivar."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmarEliminar = false
                    viewModel.eliminar()
                }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmarEliminar = false }, modifier = Modifier.expresivo()) { Text("Cancelar") }
            },
        )
    }

    if (dialogoStock) {
        DialogoStock(
            stockActual = uiState.producto?.stock ?: 0,
            onCerrar = { dialogoStock = false },
            onGuardar = { if (viewModel.ajustarStock(it)) dialogoStock = false }
        )
    }

    precioEditando?.let { precio ->
        DialogoPrecio(
            precio = precio,
            tiendas = uiState.tiendas
                .filter { it.activo || it.id == precio.tiendaID }
                .map { Opcion(it.id, it.nombre) },
            onCerrar = { precioEditando = null },
            onGuardar = { tiendaId, presentacion, cantidad, valor ->
                if (viewModel.guardarPrecio(precio.id, tiendaId, presentacion, cantidad, valor)) {
                    precioEditando = null
                }
            }
        )
    }
}

/** Ej.: "PACK de 24 · $10,00 · $0,42 c/u" */
private fun textoPrecio(precio: Precio): String {
    val unidad = Dinero.dividir(precio.valorCompra, precio.cantidadEnPack.coerceAtLeast(1))
    return if (precio.presentacion == Presentacion.PACK) {
        "PACK de ${precio.cantidadEnPack} · ${precio.valorCompra.comoMoneda()} · ${unidad.comoMoneda()} c/u"
    } else {
        "UNIDAD · ${precio.valorCompra.comoMoneda()}"
    }
}

/** Foto del producto: vista previa y botones para elegir de la galería o tomarla con la cámara. */
@Composable
private fun SeccionFoto(
    /** Lo que se muestra: archivo local (File) o URL de Cloudinary; null = sin foto. */
    foto: Any?,
    /** true si la foto todavía no está en Cloudinary (se sube al guardar). */
    porSubir: Boolean,
    subiendo: Boolean,
    onFotoElegida: (Uri) -> Unit,
    onQuitar: () -> Unit,
) {
    val context = LocalContext.current
    // rememberSaveable: la app de cámara puede hacer que Android recree esta pantalla.
    var uriCamara by rememberSaveable { mutableStateOf<Uri?>(null) }

    // Selector de fotos de Android: no pide permisos.
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onFotoElegida)
    }
    // La cámara guarda la foto en un archivo de la caché que le pasamos con FileProvider.
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = uriCamara
        if (ok && uri != null) onFotoElegida(uri)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (foto != null) {
                AsyncImage(
                    model = foto,
                    contentDescription = "Foto del producto",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    Icons.Filled.PhotoCamera,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp)
                )
            }
            if (porSubir && !subiendo) MarcaSubiendo(Modifier.align(Alignment.BottomEnd).padding(8.dp))
            if (subiendo) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) { ContainedLoadingIndicator() }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                enabled = !subiendo,
                onClick = {
                    galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, modifier = Modifier.expresivo(enabled = !subiendo)
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Galería")
            }
            OutlinedButton(
                enabled = !subiendo,
                onClick = {
                    val archivo = File(FotoProcesador.carpetaTemporal(context), "camara_${System.currentTimeMillis()}.jpg")
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fotos", archivo)
                    uriCamara = uri
                    camara.launch(uri)
                }, modifier = Modifier.expresivo(enabled = !subiendo)
            ) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Cámara")
            }
        }
        if (foto != null && !subiendo) {
            TextButton(onClick = onQuitar, modifier = Modifier.expresivo()) { Text("Quitar foto") }
        }
    }
}

@Composable
private fun FilaSwitch(texto: String, valor: Boolean, onCambio: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(texto, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = valor, onCheckedChange = onCambio, modifier = Modifier.expresivo())
    }
}

@Composable
private fun CampoNumero(valor: String, etiqueta: String, decimal: Boolean, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DialogoStock(stockActual: Int, onCerrar: () -> Unit, onGuardar: (String) -> Unit) {
    var texto by remember { mutableStateOf(stockActual.toString()) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Ajustar stock") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Escribe cuántas unidades contaste. Reemplaza el stock actual ($stockActual).")
                CampoNumero(texto, "Unidades", decimal = false) { texto = it }
            }
        },
        confirmButton = { TextButton(onClick = { onGuardar(texto) }, modifier = Modifier.expresivo()) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
}

@Composable
private fun DialogoPrecio(
    precio: Precio,
    tiendas: List<Opcion>,
    onCerrar: () -> Unit,
    onGuardar: (tiendaId: String, presentacion: Presentacion, cantidad: String, valor: String) -> Unit,
) {
    val esNuevo = precio.id.isEmpty()
    var tiendaId by remember { mutableStateOf(precio.tiendaID) }
    var presentacion by remember { mutableStateOf(precio.presentacion) }
    var cantidad by remember { mutableStateOf(if (esNuevo) "" else precio.cantidadEnPack.toString()) }
    var valor by remember { mutableStateOf(if (esNuevo) "" else precio.valorCompra.toString()) }

    val cantidadNum = if (presentacion == Presentacion.UNIDAD) 1 else cantidad.trim().toIntOrNull()
    val valorNum = Dinero.parsear(valor)
    val costoUnidad = if (cantidadNum != null && cantidadNum > 0 && valorNum != null) {
        Dinero.dividir(valorNum, cantidadNum)
    } else null

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(if (esNuevo) "Nuevo precio de compra" else "Editar precio de compra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (tiendas.isEmpty()) {
                    Text(
                        "Primero agrega una tienda desde Inventario → Tiendas.",
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Selector(
                        etiqueta = "Tienda",
                        opciones = tiendas,
                        seleccionado = tiendaId,
                        onSeleccionar = { tiendaId = it },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Presentacion.entries.forEach { opcion ->
                        FilterChip(
                            selected = presentacion == opcion,
                            onClick = { presentacion = opcion },
                            label = { Text(opcion.name) }, modifier = Modifier.expresivo()
                        )
                    }
                }
                if (presentacion == Presentacion.PACK) {
                    CampoNumero(cantidad, "Unidades por pack", decimal = false) { cantidad = it }
                }
                CampoNumero(
                    valor,
                    if (presentacion == Presentacion.PACK) "Lo que pagas por el pack" else "Lo que pagas por unidad",
                    decimal = true
                ) { valor = it }
                costoUnidad?.let {
                    Text(
                        "Costo por unidad: ${it.comoMoneda()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onGuardar(tiendaId, presentacion, cantidad, valor) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
}
