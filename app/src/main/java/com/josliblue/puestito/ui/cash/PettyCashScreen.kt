@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.cash

import com.josliblue.puestito.ui.common.expresivo
import androidx.compose.material3.ButtonDefaults
import com.josliblue.puestito.ui.common.rememberHapticos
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.josliblue.puestito.data.CierreTemporada
import com.josliblue.puestito.data.calcularResumen
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.variacionPorcentual
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Caja chica (Fase 6): gráficos de la temporada, la semana abierta, las fórmulas
 * y los botones para cerrar la semana o terminar la temporada.
 */
@Composable
fun PettyCashScreen(
    contentPadding: PaddingValues,
    onReportes: () -> Unit,
    onTemporadas: () -> Unit,
    viewModel: PettyCashViewModel = viewModel(factory = PettyCashViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialogoCerrar by rememberSaveable { mutableStateOf(false) }
    var dialogoTerminar by rememberSaveable { mutableStateOf(false) }
    val hapticos = rememberHapticos()

    LaunchedEffect(mensaje) {
        mensaje?.let {
            hapticos.segunMensaje(it)
            snackbar.showSnackbar(it)
            viewModel.mensajeMostrado()
        }
    }
    // Vibración de "listo" cuando de verdad se abre o cierra una semana o temporada
    // (si faltaba un dato, el aviso del snackbar vibra como error).
    val claveCaja = "${uiState.temporada?.id}|${uiState.semanaAbierta?.id}"
    var claveAnterior by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(claveCaja, uiState.cargando) {
        if (uiState.cargando) return@LaunchedEffect
        if (claveAnterior != null && claveAnterior != claveCaja) hapticos.confirmar()
        claveAnterior = claveCaja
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
                item {
                    Encabezado(
                        correo = uiState.correo,
                        onReportes = onReportes,
                        onTemporadas = onTemporadas,
                        onCerrarSesion = viewModel::cerrarSesion,
                    )
                }

                val temporada = uiState.temporada
                val semana = uiState.semanaAbierta
                if (temporada == null) {
                    item {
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
                    item { TarjetaFormulas() }
                    return@LazyColumn
                }

                item { TarjetaTemporada(temporada) }

                if (uiState.puntos.isNotEmpty()) {
                    item {
                        TarjetaGrafico("Ventas vs. compras y gastos", "Por semana; el neto es ventas − compras y gastos.") {
                            BarrasSemanas(uiState.puntos)
                        }
                    }
                    item { TarjetaFlujo(uiState) }
                }

                if (semana != null) {
                    item { TarjetaSemanaAbierta(semana, uiState) }
                } else {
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

                item { TarjetaFormulas() }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (semana != null) {
                            Button(onClick = { dialogoCerrar = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(escalar = false).then(Modifier.fillMaxWidth())) {
                                Text("Cerrar semana ${semana.numero}")
                            }
                        }
                        OutlinedButton(onClick = { dialogoTerminar = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(escalar = false).then(Modifier.fillMaxWidth())) {
                            Text("Terminar temporada")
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
    val temporada = uiState.temporada
    if (dialogoTerminar && temporada != null) {
        DialogoTerminarTemporada(
            temporada = temporada,
            semanaAbierta = semana,
            cierre = uiState.cierre,
            onCerrar = { dialogoTerminar = false },
            onConfirmar = {
                viewModel.terminarTemporada()
                dialogoTerminar = false
            }
        )
    }
}

@Composable
private fun Encabezado(
    correo: String,
    onReportes: () -> Unit,
    onTemporadas: () -> Unit,
    onCerrarSesion: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Caja chica", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (correo.isNotEmpty()) {
                Text(correo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.expresivo()) { Icon(Icons.Filled.MoreVert, contentDescription = "Más opciones") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Reporte de la temporada") }, onClick = { menu = false; onReportes() }, modifier = Modifier.expresivo())
                DropdownMenuItem(text = { Text("Temporadas anteriores") }, onClick = { menu = false; onTemporadas() }, modifier = Modifier.expresivo())
                DropdownMenuItem(text = { Text("Cerrar sesión") }, onClick = { menu = false; onCerrarSesion() }, modifier = Modifier.expresivo())
            }
        }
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
internal fun TarjetaGrafico(titulo: String, subtitulo: String? = null, contenido: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column {
                Text(titulo, style = MaterialTheme.typography.titleMedium)
                subtitulo?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            contenido()
        }
    }
}

@Composable
private fun TarjetaFlujo(uiState: PettyCashUiState) {
    val puntos = uiState.puntos
    val actual = puntos.last()
    val variacion = variacionPorcentual(puntos.getOrNull(puntos.size - 2)?.flujo, actual.flujo)
    TarjetaGrafico("Flujo de caja neto acumulado") {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(actual.flujo.comoMoneda(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (variacion != null) {
                Text(
                    "${if (variacion >= 0) "▲" else "▼"} ${String.format(Locale.US, "%.1f", kotlin.math.abs(variacion))}% vs. semana ${puntos[puntos.size - 2].numero}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (variacion >= 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }
        GraficoFlujo(puntos)
    }
}

@Composable
private fun TarjetaSemanaAbierta(semana: Seccion, uiState: PettyCashUiState) {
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
            Fila("Ventas en efectivo y abonos", mov.ventas)
            Fila("Efectivo esperado", uiState.efectivoEsperado, negrita = true)
            if (sobrante < 0) {
                Text(
                    "Las compras superaron el fondo de la semana.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun TarjetaFormulas() {
    val formulas = listOf(
        "Efectivo sobrante" to "Fondo inicial − compras y gastos",
        "Efectivo esperado" to "Efectivo sobrante + ventas en efectivo y abonos",
        "Ganancia" to "Ventas − compras + inventario final − inventario inicial",
        "Flujo de caja neto" to "Flujo de la semana anterior + ventas − compras",
        "Fondo de la semana siguiente" to "Efectivo contado − ahorros",
        "Inventario" to "Σ stock × costo por unidad",
    )
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Fórmulas", style = MaterialTheme.typography.titleMedium)
            formulas.forEach { (nombre, formula) ->
                Column {
                    Text(nombre, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(formula, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun DialogoTerminarTemporada(
    temporada: Temporada,
    semanaAbierta: Seccion?,
    cierre: CierreTemporada?,
    onCerrar: () -> Unit,
    onConfirmar: () -> Unit,
) {
    if (semanaAbierta != null || cierre == null) {
        // No se puede terminar todavía: vibración de "rechazo".
        val hapticos = rememberHapticos()
        LaunchedEffect(Unit) { hapticos.rechazar() }
        AlertDialog(
            onDismissRequest = onCerrar,
            title = { Text("Terminar temporada") },
            text = {
                Text(
                    if (semanaAbierta != null) "Primero cierra la semana ${semanaAbierta.numero}: el cierre de la temporada usa lo contado en la última semana."
                    else "Cierra al menos una semana antes de terminar la temporada."
                )
            },
            confirmButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Entendido") } },
        )
        return
    }
    val crecimiento = cierre.crecimiento(temporada)
    val diferencia = Dinero.restar(crecimiento, cierre.ganancia)
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Terminar temporada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Se guardará este cierre y la temporada quedará en tu historial.", style = MaterialTheme.typography.bodyMedium)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Fila("Fondo final (contado − ahorros)", cierre.fondoFinal)
                Fila("Ahorros de la temporada", cierre.ahorros)
                Fila("Inventario final", cierre.inventarioFinal)
                Fila("Ganancia total", cierre.ganancia, if (cierre.ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified, negrita = true)
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Fila("Crecimiento real", crecimiento)
                Text(
                    if (diferencia == 0.0) "Cuadra con la ganancia: fondo + ahorros + inventario final − (fondo + inventario inicial)."
                    else "Difiere de la ganancia en ${kotlin.math.abs(diferencia).comoMoneda()}: es lo que sobró o faltó al contar la caja en las semanas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirmar, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(escalar = false)) { Text("Terminar temporada") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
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
            Button(
                onClick = { onAbrir(fondo, inventario) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.expresivo(escalar = false).then(Modifier.fillMaxWidth())
            ) { Text(boton) }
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
        confirmButton = { TextButton(onClick = { onConfirmar(contado, ahorros, inventario) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo(escalar = false)) { Text("Cerrar semana") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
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
internal fun Fila(texto: String, valor: Double, color: Color = Color.Unspecified, negrita: Boolean = false) {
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
internal fun Double.aTexto(): String = String.format(Locale.US, "%.2f", this)

/** "9 dic". Mientras el servidor no pone la fecha (sin internet), muestra "hoy". */
internal fun Timestamp?.corta(): String =
    this?.toDate()?.let { SimpleDateFormat("d MMM", Locale.forLanguageTag("es")).format(it) } ?: "hoy"
