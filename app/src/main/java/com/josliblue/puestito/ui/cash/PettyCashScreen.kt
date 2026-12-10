@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.cash

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.Timestamp
import com.josliblue.puestito.data.calcularResumen
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun PettyCashScreen(
    contentPadding: PaddingValues,
    viewModel: PettyCashViewModel = viewModel(factory = PettyCashViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialogoCerrar by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(mensaje) {
        mensaje?.let {
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }

    Box(Modifier.fillMaxSize().padding(contentPadding)) {
        if (uiState.cargando) {
            LoadingIndicator(Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                val temporada = uiState.temporada
                val semana = uiState.semanaAbierta
                when {
                    temporada == null -> item {
                        TarjetaAbrir(
                            clave = "temporada",
                            titulo = "Abrir temporada",
                            explicacion = "Una temporada agrupa tus semanas de trabajo. Al abrirla se abre también la semana 1.",
                            fondoSugerido = null,
                            inventarioSugerido = uiState.inicio.inventarioInicial,
                            notaInventario = "Calculado con tu stock × costo por unidad. Puedes cambiarlo.",
                            boton = "Abrir temporada",
                            onAbrir = viewModel::abrirTemporada,
                        )
                    }
                    semana != null -> {
                        item { TarjetaTemporada(temporada) }
                        item { TarjetaSemanaAbierta(semana, uiState, onCerrar = { dialogoCerrar = true }) }
                    }
                    else -> {
                        item { TarjetaTemporada(temporada) }
                        item {
                            TarjetaAbrir(
                                clave = "semana${uiState.inicio.numero}",
                                titulo = "Abrir semana ${uiState.inicio.numero}",
                                explicacion = "El fondo es lo que quedó en caja la semana anterior (contado − ahorros).",
                                fondoSugerido = uiState.inicio.fondoInicial,
                                inventarioSugerido = uiState.inicio.inventarioInicial,
                                notaInventario = "Es el inventario final de la semana anterior. Puedes cambiarlo.",
                                boton = "Abrir semana",
                                onAbrir = viewModel::abrirSemana,
                            )
                        }
                    }
                }

                val cerradas = uiState.semanas.filter { it.resumen != null }
                if (cerradas.isNotEmpty()) {
                    item {
                        Text(
                            "Semanas cerradas",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    items(cerradas, key = { it.id }) { FilaSemanaCerrada(it) }
                }

                item {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (uiState.correo.isNotEmpty()) {
                            Text(
                                "Sesión: ${uiState.correo}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = viewModel::cerrarSesion) { Text("Cerrar sesión") }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }

    val semana = uiState.semanaAbierta
    if (dialogoCerrar && semana != null) {
        DialogoCerrarSemana(
            semana = semana,
            uiState = uiState,
            onCerrar = { dialogoCerrar = false },
            onConfirmar = { contado, ahorros, inventario ->
                viewModel.cerrarSemana(contado, ahorros, inventario)
                dialogoCerrar = false
            }
        )
    }
}

@Composable
private fun TarjetaTemporada(temporada: Temporada) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Temporada abierta", style = MaterialTheme.typography.labelLarge)
            Text("Desde el ${temporada.fechaInicio.corta()}", style = MaterialTheme.typography.titleMedium)
            Fila("Fondo inicial", temporada.fondoInicial)
            Fila("Inventario inicial", temporada.inventarioInicial)
        }
    }
}

@Composable
private fun TarjetaSemanaAbierta(semana: Seccion, uiState: PettyCashUiState, onCerrar: () -> Unit) {
    val mov = uiState.movimientos
    val sobrante = Dinero.restar(semana.fondoInicial, mov.compras)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Semana ${semana.numero}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Abierta desde el ${semana.fechaInicio.corta()}", style = MaterialTheme.typography.bodyMedium)
            Fila("Fondo inicial", semana.fondoInicial)
            Fila("Inventario inicial", semana.inventarioInicial)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Fila("Compras y gastos", mov.compras)
            Fila("Efectivo sobrante", sobrante, if (sobrante < 0) MaterialTheme.colorScheme.error else Color.Unspecified)
            Fila("Ventas en efectivo", mov.ventas)
            Fila("Efectivo esperado", uiState.efectivoEsperado, negrita = true)
            if (sobrante < 0) {
                Text(
                    "Las compras superaron el fondo de la semana.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Button(onClick = onCerrar, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text("Cerrar semana")
            }
        }
    }
}

@Composable
private fun TarjetaAbrir(
    clave: String,
    titulo: String,
    explicacion: String,
    fondoSugerido: Double?,
    inventarioSugerido: Double,
    notaInventario: String,
    boton: String,
    onAbrir: (String, String) -> Unit,
) {
    var fondo by rememberSaveable(clave) { mutableStateOf(fondoSugerido?.aTexto().orEmpty()) }
    var inventario by rememberSaveable(clave) { mutableStateOf(inventarioSugerido.aTexto()) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleLarge)
            Text(explicacion, style = MaterialTheme.typography.bodyMedium)
            CampoMonto("Fondo inicial (efectivo en caja)", fondo) { fondo = it }
            CampoMonto("Inventario inicial", inventario, nota = notaInventario) { inventario = it }
            Button(onClick = { onAbrir(fondo, inventario) }, modifier = Modifier.fillMaxWidth()) { Text(boton) }
        }
    }
}

@Composable
private fun FilaSemanaCerrada(semana: Seccion) {
    val r = semana.resumen ?: return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                "Semana ${semana.numero} · ${semana.fechaInicio.corta()} – ${semana.fechaFin.corta()}",
                style = MaterialTheme.typography.titleSmall
            )
            Fila("Ganancia", r.ganancia, if (r.ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified)
            Fila("Ahorros", r.ahorros)
        }
    }
}

@Composable
private fun DialogoCerrarSemana(
    semana: Seccion,
    uiState: PettyCashUiState,
    onCerrar: () -> Unit,
    onConfirmar: (String, String, String) -> Unit,
) {
    var contado by rememberSaveable { mutableStateOf(uiState.efectivoEsperado.aTexto()) }
    var ahorros by rememberSaveable { mutableStateOf("0") }
    var inventario by rememberSaveable { mutableStateOf(uiState.valorInventarioActual.aTexto()) }

    val c = Dinero.parsear(contado)
    val a = Dinero.parsear(ahorros)
    val i = Dinero.parsear(inventario)
    val vistaPrevia = if (c != null && a != null && i != null) {
        calcularResumen(semana, uiState.movimientos, c, a, i, uiState.flujoAnterior)
    } else null

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Cerrar semana ${semana.numero}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Fila("Efectivo esperado", uiState.efectivoEsperado)
                CampoMonto("Efectivo contado", contado) { contado = it }
                CampoMonto("Ahorros (lo que retiras)", ahorros) { ahorros = it }
                CampoMonto("Inventario final", inventario, nota = "Calculado con tu stock × costo por unidad.") { inventario = it }
                if (vistaPrevia != null) {
                    val diferencia = Dinero.restar(vistaPrevia.efectivoContado, vistaPrevia.efectivoFinal)
                    HorizontalDivider()
                    Fila(
                        when {
                            diferencia > 0 -> "Sobra"
                            diferencia < 0 -> "Falta"
                            else -> "La caja cuadra"
                        },
                        kotlin.math.abs(diferencia),
                        if (diferencia < 0) MaterialTheme.colorScheme.error else Color.Unspecified
                    )
                    Fila("Ganancia de la semana", vistaPrevia.ganancia, negrita = true)
                    Fila("Fondo de la próxima semana", Dinero.restar(vistaPrevia.efectivoContado, vistaPrevia.ahorros))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(contado, ahorros, inventario) }) { Text("Cerrar semana") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
    )
}

@Composable
private fun CampoMonto(etiqueta: String, valor: String, nota: String? = null, onCambio: (String) -> Unit) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        isError = valor.isNotBlank() && Dinero.parsear(valor) == null,
        supportingText = nota?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Fila(texto: String, valor: Double, color: Color = Color.Unspecified, negrita: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(texto, style = MaterialTheme.typography.bodyMedium)
        Text(
            valor.comoMoneda(),
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            fontWeight = if (negrita) FontWeight.Bold else null
        )
    }
}

/** Monto como texto editable: "12.50". */
private fun Double.aTexto(): String = String.format(Locale.US, "%.2f", this)

/** "9 dic". Mientras el servidor no pone la fecha (sin internet), muestra "hoy". */
internal fun Timestamp?.corta(): String =
    this?.toDate()?.let { SimpleDateFormat("d MMM", Locale.forLanguageTag("es")).format(it) } ?: "hoy"
