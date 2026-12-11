@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.josliblue.puestito.ui.cash

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import com.josliblue.puestito.data.flujoAlCambiar
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.josliblue.puestito.data.sobranteAlCambiarCompras
import com.josliblue.puestito.data.fondoSiguienteSeccion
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
 * Caja chica (Fase 6): gráficos de la temporada, la sección abierta
 * y los botones para cerrar la sección o terminar la temporada.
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
    // Vibración de "listo" cuando de verdad se abre o cierra una sección o temporada
    // (si faltaba un dato, el aviso del snackbar vibra como error).
    val claveCaja = "${uiState.temporada?.id}|${uiState.seccionAbierta?.id}"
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
                    val seccion = uiState.seccionAbierta
                    if (temporada == null) {
                        item { SinTemporada(onIniciar = { dialogoAbrir = true }) }
                        return@LazyColumn
                    }

                    item { TarjetaTemporada(temporada, uiState) }

                    if (uiState.puntos.isNotEmpty()) {
                        item { CarruselGraficos(uiState) }
                    }

                    if (seccion != null) {
                        item { TarjetaSeccionAbierta(seccion, uiState) }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (seccion != null) {
                                Button(onClick = { dialogoCerrar = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                                    Text("Cerrar sección ${seccion.numero}")
                                }
                            } else {
                                Button(onClick = { dialogoAbrir = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                                    Text("Abrir sección ${uiState.inicio.numero}")
                                }
                            }
                            OutlinedButton(onClick = { dialogoTerminar = true }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo().then(Modifier.fillMaxWidth())) {
                                Text("Cerrar temporada")
                            }
                        }
                    }

                    val cerradas = uiState.secciones.filter { it.resumen != null }
                    if (cerradas.isNotEmpty()) {
                        item {
                            Text(
                                "Secciones cerradas",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(cerradas, key = { it.id }) { FilaSeccionCerrada(it) }
                    }
                }
            }
        }
    }

    val seccion = uiState.seccionAbierta
    val temporada = uiState.temporada
    if (dialogoAbrir) {
        if (temporada == null) {
            DialogoAbrir(
                clave = "temporada",
                titulo = "Iniciar temporada",
                explicacion = "Al iniciar la temporada se abre también la sección 1.",
                fondoSugerido = null,
                inventarioSugerido = uiState.inicio.inventarioInicial,
                notaInventario = "Calculado con tu stock × costo por unidad. Puedes cambiarlo.",
                boton = "Iniciar",
                onCerrar = { dialogoAbrir = false },
                onConfirmar = { f, i -> if (viewModel.abrirTemporada(f, i)) dialogoAbrir = false },
            )
        } else if (seccion == null) {
            DialogoAbrir(
                clave = "seccion${uiState.inicio.numero}",
                titulo = "Abrir sección ${uiState.inicio.numero}",
                explicacion = "Sugerido con el cierre de la sección anterior. Puedes cambiarlo.",
                fondoSugerido = uiState.inicio.fondoInicial,
                inventarioSugerido = uiState.inicio.inventarioInicial,
                notaInventario = "Es el inventario final de la sección anterior.",
                boton = "Abrir sección",
                onCerrar = { dialogoAbrir = false },
                onConfirmar = { f, i -> if (viewModel.abrirSeccion(f, i)) dialogoAbrir = false },
            )
        } else {
            dialogoAbrir = false
        }
    }
    if (dialogoCerrar && seccion != null) {
        DialogoCerrarSeccion(
            seccion = seccion,
            uiState = uiState,
            onCerrar = { dialogoCerrar = false },
            onConfirmar = { compras, sobrante, ventas, flujo, ahorros, inventario ->
                if (viewModel.cerrarSeccion(compras, sobrante, ventas, flujo, ahorros, inventario)) dialogoCerrar = false
            }
        )
    }
    if (dialogoTerminar && temporada != null) {
        DialogoCerrarTemporada(
            seccionAbierta = seccion,
            cierre = uiState.cierre,
            onCerrar = { dialogoTerminar = false },
            onConfirmar = { fondo, inventario ->
                if (viewModel.cerrarTemporada(fondo, inventario)) dialogoTerminar = false
            }
        )
    }
}

/** Sin temporada abierto: solo el botón "Iniciar temporada". */
@Composable
private fun SinTemporada(onIniciar: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("No hay ninguna temporada abierta", style = MaterialTheme.typography.titleLarge)
        Text(
            "Una temporada agrupa tus secciones de trabajo. Al iniciarla se abre también la sección 1.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = onIniciar,
            shapes = ButtonDefaults.shapes(),
            contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            modifier = Modifier.expresivo().then(Modifier.fillMaxWidth().heightIn(min = ButtonDefaults.MediumContainerHeight))
        ) { Text("Iniciar temporada", style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)) }
    }
}

/** Los dos valores de la temporada: fondo inicial y flujo de caja neto (acumulado, con la sección en curso). */
@Composable
private fun TarjetaTemporada(temporada: Temporada, uiState: PettyCashUiState) {
    val flujo = uiState.puntos.lastOrNull()?.flujo ?: 0.0
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Temporada desde el ${temporada.fechaInicio.corta()}", style = MaterialTheme.typography.labelLarge)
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
internal fun TarjetaGrafico(titulo: String, subtitulo: String? = null, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) {
    Card(modifier.fillMaxWidth()) {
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
private fun TarjetaFlujo(uiState: PettyCashUiState, modifier: Modifier = Modifier) {
    val puntos = uiState.puntos
    val actual = puntos.last()
    val variacion = variacionPorcentual(puntos.getOrNull(puntos.size - 2)?.flujo, actual.flujo)
    TarjetaGrafico("Flujo de caja neto acumulado", modifier = modifier) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(actual.flujo.comoMoneda(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            if (variacion != null) {
                Text(
                    "${if (variacion >= 0) "▲" else "▼"} ${String.format(Locale.US, "%.1f", kotlin.math.abs(variacion))}% vs. sección ${puntos[puntos.size - 2].numero}",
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
private fun TarjetaSeccionAbierta(seccion: Seccion, uiState: PettyCashUiState) {
    val mov = uiState.movimientos
    val sobrante = Dinero.restar(seccion.fondoInicial, mov.compras)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Sección ${seccion.numero}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Abierta desde el ${seccion.fechaInicio.corta()}", style = MaterialTheme.typography.bodyMedium)
            Fila("Fondo inicial", seccion.fondoInicial)
            Fila("Inventario inicial", seccion.inventarioInicial)
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            Fila("Compras y gastos", mov.compras)
            Fila("Efectivo sobrante", sobrante, if (sobrante < 0) MaterialTheme.colorScheme.error else Color.Unspecified)
            Fila("Ventas en efectivo y abonos", mov.ventas)
            Fila("Efectivo esperado", uiState.efectivoEsperado, negrita = true)
            if (sobrante < 0) {
                Text(
                    "Las compras superaron el fondo de la sección.",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

/** Cerrar la temporada: fondo final e inventario final (sugeridos y editables). */
@Composable
private fun DialogoCerrarTemporada(
    seccionAbierta: Seccion?,
    cierre: CierreTemporada?,
    onCerrar: () -> Unit,
    onConfirmar: (String, String) -> Unit,
) {
    if (seccionAbierta != null || cierre == null) {
        // No se puede cerrar todavía: vibración de "rechazo".
        val hapticos = rememberHapticos()
        LaunchedEffect(Unit) { hapticos.rechazar() }
        AlertDialog(
            onDismissRequest = onCerrar,
            title = { Text("Cerrar temporada") },
            text = {
                Text(
                    if (seccionAbierta != null) "Primero cierra la sección ${seccionAbierta.numero}."
                    else "Cierra al menos una sección antes de cerrar la temporada."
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
        title = { Text("Cerrar temporada") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Se guardará el cierre y la temporada quedará en tu historial.", style = MaterialTheme.typography.bodyMedium)
                CampoMonto("Fondo final", fondo, nota = "Sugerido: con lo que empezaría la próxima sección.") { fondo = it }
                CampoMonto("Inventario final", inventario, nota = "Sugerido: el inventario final de la última sección.") { inventario = it }
                HorizontalDivider()
                Fila("Ahorros de la temporada", cierre.ahorros)
                Fila("Ganancia total", cierre.ganancia, if (cierre.ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified, negrita = true)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(fondo, inventario) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Cerrar temporada") } },
        dismissButton = { TextButton(onClick = onCerrar, modifier = Modifier.expresivo()) { Text("Cancelar") } },
    )
}

/** Iniciar temporada o abrir sección: fondo inicial e inventario inicial. */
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
private fun FilaSeccionCerrada(seccion: Seccion) {
    val r = seccion.resumen ?: return
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                "Sección ${seccion.numero} · ${seccion.fechaInicio.corta()} – ${seccion.fechaFin.corta()}",
                style = MaterialTheme.typography.titleSmall
            )
            Fila("Ganancia", r.ganancia, if (r.ganancia < 0) MaterialTheme.colorScheme.error else Color.Unspecified)
            Fila("Ahorros", r.ahorros)
        }
    }
}

/**
 * Cerrar sección: compras, sobrante, ventas e inventario final vienen sugeridos y se pueden editar;
 * el flujo de caja neto se calcula (no editable); ahorros vacío.
 */
@Composable
private fun DialogoCerrarSeccion(
    seccion: Seccion,
    uiState: PettyCashUiState,
    onCerrar: () -> Unit,
    onConfirmar: (String, String, String, String, String, String) -> Unit,
) {
    val mov = uiState.movimientos
    var compras by rememberSaveable { mutableStateOf(mov.compras.aTexto()) }
    var sobrante by rememberSaveable { mutableStateOf(Dinero.restar(seccion.fondoInicial, mov.compras).aTexto()) }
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
        title = { Text("Cerrar sección ${seccion.numero}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CampoMonto("Compras", compras) {
                    compras = it
                    sobrante = sobranteAlCambiarCompras(seccion.fondoInicial, it, sobrante, sobranteEditado)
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
                        "La próxima sección empezarías con ${fondoSiguienteSeccion(s, v, a).comoMoneda()} de fondo inicial y ${i.comoMoneda()} de inventario inicial.",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(compras, sobrante, ventas, flujo, ahorros, inventario) }, shapes = ButtonDefaults.shapes(), modifier = Modifier.expresivo()) { Text("Cerrar sección") } },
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

/**
 * Las tarjetas de la temporada que se deslizan de lado (HorizontalPager nativo), con puntitos debajo:
 * ventas vs. compras, gastos y deudas, flujo de caja neto, y ganancia y productos. Mismo alto.
 */
@Composable
private fun CarruselGraficos(uiState: PettyCashUiState) {
    val paginas = 4
    val estado = rememberPagerState { paginas }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HorizontalPager(
            state = estado,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth().height(340.dp)
        ) { pagina ->
            when (pagina) {
                0 -> TarjetaGrafico(
                    "Ventas vs. compras y gastos",
                    "Por sección; el neto es ventas − compras y gastos.",
                    Modifier.fillMaxSize()
                ) {
                    BarrasSecciones(uiState.puntos, Modifier.verticalScroll(rememberScrollState()))
                }
                2 -> TarjetaFlujo(uiState, Modifier.fillMaxSize())
                3 -> TarjetaGrafico("Ganancia y productos", modifier = Modifier.fillMaxSize()) {
                    ResumenGanancia(uiState, Modifier.fillMaxSize())
                }
                else -> TarjetaGrafico(
                    "Gastos y deudas",
                    "Por sección: compras y gastos, y lo vendido al fiado. Toca una sección para ver los montos.",
                    Modifier.fillMaxSize()
                ) {
                    BarrasGastosDeudas(uiState.gastosDeudas, Modifier.fillMaxSize())
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(paginas) { i ->
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(8.dp)
                        .background(
                            if (estado.currentPage == i) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                            CircleShape
                        )
                )
            }
        }
    }
}

/**
 * Ganancia hasta la última sección cerrada ([cierreTemporada]) y los 5 productos más vendidos
 * de la temporada. Lo que antes estaba en "Reporte de la temporada" de Perfil.
 */
@Composable
private fun ResumenGanancia(uiState: PettyCashUiState, modifier: Modifier = Modifier) {
    val cierre = uiState.cierre
    val ultimaCerrada = uiState.secciones.filter { it.resumen != null }.maxOfOrNull { it.numero }
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (cierre == null || ultimaCerrada == null) {
            Text(
                "La ganancia aparece al cerrar la primera sección.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Text("Ganancia", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                cierre.ganancia.comoMoneda(),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (cierre.ganancia < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            Text(
                "Hasta la sección $ultimaCerrada cerrada",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Fila("Fondo final", cierre.fondoFinal)
            Fila("Ahorros acumulados", cierre.ahorros)
            Fila("Inventario final", cierre.inventarioFinal)
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text("Productos más vendidos", style = MaterialTheme.typography.titleSmall)
        val top = uiState.productosVendidos.take(5)
        if (top.isEmpty()) {
            Text(
                "Todavía no hay ventas en esta temporada.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        top.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.nombre, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${p.unidades} u. · margen " + (p.margenPorcentaje?.let { String.format(Locale.US, "%.0f%%", it) } ?: "—"),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(p.ingresos.comoMoneda(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}
