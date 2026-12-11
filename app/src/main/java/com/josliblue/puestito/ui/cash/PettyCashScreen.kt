@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.cash

import com.josliblue.puestito.data.flujoAlCambiar
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.josliblue.puestito.data.sobranteAlCambiarCompras
import com.josliblue.puestito.data.fondoSiguienteSemana
import com.josliblue.puestito.data.flujoCajaNeto
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.Scaffold
import com.josliblue.puestito.ui.common.BarraPrincipal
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.josliblue.puestito.data.model.Seccion
import com.josliblue.puestito.data.model.Temporada
import com.josliblue.puestito.data.variacionPorcentual
import com.josliblue.puestito.util.Dinero
import com.josliblue.puestito.util.comoMoneda
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Caja chica (Fase 6): gráficos de la temporada, la semana abierta
 * y los botones para cerrar la semana o terminar la temporada.
 * Las fórmulas, los reportes y cerrar sesión están en Perfil (la foto de arriba).
 */
@Composable
fun PettyCashScreen(
    contentPadding: PaddingValues,
    onPerfil: () -> Unit,
    viewModel: PettyCashViewModel = viewModel(factory = PettyCashViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val mensaje by viewModel.mensaje.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var dialogoCerrar by rememberSaveable { mutableStateOf(false) }
    var dialogoTerminar by rememberSaveable { mutableStateOf(false) }
    var dialogoAbrir by rememberSaveable { mutableStateOf(false) }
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

    Scaffold(
        modifier = Modifier.padding(contentPadding),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = { BarraPrincipal(titulo = "Caja chica", onPerfil = onPerfil) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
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
                    if (temporada == null) {
                        item { SinPeriodo(onIniciar = { dialogoAbrir = true }) }
                        return@LazyColumn
                    }

                    item { TarjetaPeriodo(temporada, uiState) }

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
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (semana != null) {
                                Button(onClick = { dialogoCerrar = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                                    Text("Cerrar semana ${semana.numero}")
                                }
                            } else {
                                Button(onClick = { dialogoAbrir = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                                    Text("Abrir semana ${uiState.inicio.numero}")
                                }
                            }
                            OutlinedButton(onClick = { dialogoTerminar = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                                Text("Cerrar periodo")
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
        }
    }

    val semana = uiState.semanaAbierta
    val temporada = uiState.temporada
    if (dialogoAbrir) {
        if (temporada == null) {
            DialogoAbrir(
                clave = "periodo",
                titulo = "Iniciar periodo",
                explicacion = "Al iniciar el periodo se abre también la semana 1.",
                fondoSugerido = null,
                inventarioSugerido = uiState.inicio.inventarioInicial,
                notaInventario = "Calculado con tu stock × costo por unidad. Puedes cambiarlo.",
                boton = "Iniciar",
                onCerrar = { dialogoAbrir = false },
                onConfirmar = { f, i -> if (viewModel.abrirTemporada(f, i)) dialogoAbrir = false },
            )
        } else if (semana == null) {
            DialogoAbrir(
                clave = "semana${uiState.inicio.numero}",
                titulo = "Abrir semana ${uiState.inicio.numero}",
                explicacion = "Sugerido con el cierre de la semana anterior. Puedes cambiarlo.",
                fondoSugerido = uiState.inicio.fondoInicial,
                inventarioSugerido = uiState.inicio.inventarioInicial,
                notaInventario = "Es el inventario final de la semana anterior.",
                boton = "Abrir semana",
                onCerrar = { dialogoAbrir = false },
                onConfirmar = { f, i -> if (viewModel.abrirSemana(f, i)) dialogoAbrir = false },
            )
        } else {
            dialogoAbrir = false
        }
    }
    if (dialogoCerrar && semana != null) {
        DialogoCerrarSemana(
            semana = semana,
            uiState = uiState,
            onCerrar = { dialogoCerrar = false },
            onConfirmar = { compras, sobrante, ventas, flujo, ahorros, inventario ->
                if (viewModel.cerrarSemana(compras, sobrante, ventas, flujo, ahorros, inventario)) dialogoCerrar = false
            }
        )
    }
    if (dialogoTerminar && temporada != null) {
        DialogoCerrarPeriodo(
            semanaAbierta = semana,
            cierre = uiState.cierre,
            onCerrar = { dialogoTerminar = false },
            onConfirmar = { fondo, inventario ->
                if (viewModel.cerrarPeriodo(fondo, inventario)) dialogoTerminar = false
            }
        )
    }
}

/** Sin periodo abierto: solo el botón "Iniciar periodo". */
@Composable
private fun SinPeriodo(onIniciar: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("No hay ningún periodo abierto", style = MaterialTheme.typography.titleLarge)
        Text(
            "Un periodo agrupa tus semanas de trabajo. Al iniciarlo se abre también la semana 1.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = onIniciar,
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            modifier = Modifier.expresivo().then(Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight))
        ) { Text("Iniciar periodo", style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)) }
    }
}

/** Los dos valores del periodo: fondo inicial y flujo de caja neto (acumulado, con la semana en curso). */
@Composable
private fun TarjetaPeriodo(temporada: Temporada, uiState: PettyCashUiState) {
    val flujo = uiState.puntos.lastOrNull()?.flujo ?: 0.0
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Periodo desde el ${temporada.fechaInicio.corta()}", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Fondo inicial", style = MaterialTheme.typography.bodyMedium)
                    Text(temporada.fondoInicial.comoMoneda(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text("Flujo de caja neto", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        flujo.comoMoneda(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (flujo < 0) MaterialTheme.colorScheme.error else Color.Unspecified
                    )
                }
            }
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

/** Cerrar el periodo: fondo final e inventario final (sugeridos y editables). */
@Composable
private fun DialogoCerrarPeriodo(
    semanaAbierta: Seccion?,
    cierre: CierreTemporada?,
    onCerrar: () -> Unit,
    onConfirmar: (String, String) -> Unit,
) {
    if (semanaAbierta != null || cierre == null) {
        // No se puede cerrar todavía: vibración de "rechazo".
        val hapticos = rememberHapticos()
        LaunchedEffect(Unit) { hapticos.rechazar() }
        AlertDialog(
            onDismissRequest = onCerrar,
            title = { Text("Cerrar periodo") },
            text = {
                Text(
                    if (semanaAbierta != null) "Primero cierra la semana ${semanaAbierta.numero}."
                    else "Cierra al menos una semana antes de cerrar el periodo."
                )
            },
            confirmButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Entendido") } },
        )
        return
    }
    var fondo by rememberSaveable { mutableStateOf(cierre.fondoFinal.aTexto()) }
    var inventario by rememberSaveable { mutableStateOf(cierre.inventarioFinal.aTexto()) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Cerrar periodo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Se guardará el cierre y el periodo quedará en tu historial.", style = MaterialTheme.typography.bodyMedium)
                CampoMonto("Fondo final", fondo, nota = "Sugerido: con lo que empezaría la próxima semana.") { fondo = it }
                CampoMonto("Inventario final", inventario, nota = "Sugerido: el inventario final de la última semana.") { inventario = it }
                HorizontalDivider()
                Fila("Ahorros del periodo", cierre.ahorros)
                Fila("Ganancia total", cierre.ganancia, if (cierre.ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified, negrita = true)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(fondo, inventario) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Cerrar periodo") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
}

/** Iniciar periodo o abrir semana: fondo inicial e inventario inicial. */
@Composable
private fun DialogoAbrir(
    clave: String,
    titulo: String,
    explicacion: String,
    fondoSugerido: Double?,
    inventarioSugerido: Double,
    notaInventario: String,
    boton: String,
    onCerrar: () -> Unit,
    onConfirmar: (String, String) -> Unit,
) {
    var fondo by rememberSaveable(clave) { mutableStateOf(fondoSugerido?.aTexto().orEmpty()) }
    var inventario by rememberSaveable(clave) { mutableStateOf(inventarioSugerido.aTexto()) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(explicacion, style = MaterialTheme.typography.bodyMedium)
                CampoMonto("Fondo inicial (efectivo en caja)", fondo) { fondo = it }
                CampoMonto("Inventario inicial", inventario, nota = notaInventario) { inventario = it }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(fondo, inventario) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text(boton) } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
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

/**
 * Cerrar semana: compras, sobrante, ventas e inventario final vienen sugeridos y se pueden editar;
 * el flujo de caja neto se calcula (no editable); ahorros vacío.
 */
@Composable
private fun DialogoCerrarSemana(
    semana: Seccion,
    uiState: PettyCashUiState,
    onCerrar: () -> Unit,
    onConfirmar: (String, String, String, String, String, String) -> Unit,
) {
    val mov = uiState.movimientos
    var compras by rememberSaveable { mutableStateOf(mov.compras.aTexto()) }
    var sobrante by rememberSaveable { mutableStateOf(Dinero.restar(semana.fondoInicial, mov.compras).aTexto()) }
    var sobranteEditado by rememberSaveable { mutableStateOf(false) }
    var ventas by rememberSaveable { mutableStateOf(mov.ventas.aTexto()) }
    var flujo by rememberSaveable { mutableStateOf(flujoCajaNeto(uiState.flujoAnterior, mov.ventas, mov.compras).aTexto()) }
    var flujoEditado by rememberSaveable { mutableStateOf(false) }
    var ahorros by rememberSaveable { mutableStateOf("") }
    var inventario by rememberSaveable { mutableStateOf(uiState.valorInventarioActual.aTexto()) }

    val s = Dinero.parsear(sobrante)
    val v = Dinero.parsear(ventas)
    val a = if (ahorros.isBlank()) 0.0 else Dinero.parsear(ahorros)
    val i = Dinero.parsear(inventario)

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Cerrar semana ${semana.numero}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoMonto("Compras", compras) {
                    compras = it
                    sobrante = sobranteAlCambiarCompras(semana.fondoInicial, it, sobrante, sobranteEditado)
                    flujo = flujoAlCambiar(uiState.flujoAnterior, it, ventas, flujo, flujoEditado)
                }
                CampoMonto("Efectivo sobrante", sobrante, nota = "Fondo inicial − compras.") { sobrante = it; sobranteEditado = true }
                CampoMonto("Ventas", ventas, nota = "En efectivo, más los abonos cobrados.") {
                    ventas = it
                    flujo = flujoAlCambiar(uiState.flujoAnterior, compras, it, flujo, flujoEditado)
                }
                CampoMonto("Flujo de caja neto", flujo, nota = "Flujo anterior + ventas − compras.") { flujo = it; flujoEditado = true }
                CampoMonto("Ahorros", ahorros) { ahorros = it }
                CampoMonto("Valor de inventario final", inventario, nota = "Calculado con tu stock × costo por unidad.") { inventario = it }
                if (s != null && v != null && a != null && i != null) {
                    Text(
                        "La próxima semana empezarías con ${fondoSiguienteSemana(s, v, a).comoMoneda()} de fondo inicial y ${i.comoMoneda()} de inventario inicial.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(compras, sobrante, ventas, flujo, ahorros, inventario) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Cerrar semana") } },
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
