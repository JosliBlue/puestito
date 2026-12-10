package com.josliblue.puestito.ui.cash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.josliblue.puestito.data.PuntoSemana
import com.josliblue.puestito.util.comoMoneda

/** Colores de los gráficos: ventas y compras/gastos. Los textos usan los colores de texto del tema. */
@Composable
private fun colorVentas() = MaterialTheme.colorScheme.primary

@Composable
private fun colorCompras() = MaterialTheme.colorScheme.tertiary

@Composable
private fun Leyenda(color: Color, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).background(color, CircleShape))
        Spacer(Modifier.width(4.dp))
        Text(texto, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * "Ventas vs. compras y gastos" por semana: dos barras horizontales por semana,
 * con el mismo máximo para todas (así se comparan entre semanas) y el neto a la derecha.
 */
@Composable
fun BarrasSemanas(puntos: List<PuntoSemana>, modifier: Modifier = Modifier) {
    val maximo = puntos.maxOfOrNull { maxOf(it.ventas, it.compras) }?.takeIf { it > 0 } ?: 1.0
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Leyenda(colorVentas(), "Ventas")
            Leyenda(colorCompras(), "Compras y gastos")
        }
        if (puntos.isEmpty()) {
            Text("Todavía no hay semanas.", style = MaterialTheme.typography.bodyMedium)
        }
        puntos.forEach { p ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Semana ${p.numero}", style = MaterialTheme.typography.titleSmall)
                    if (p.enCurso) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                            Text("EN CURSO", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        (if (p.neto >= 0) "+" else "") + p.neto.comoMoneda() + " neto",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (p.neto < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
                Barra(p.ventas, maximo, colorVentas())
                Barra(p.compras, maximo, colorCompras())
            }
        }
    }
}

@Composable
private fun Barra(valor: Double, maximo: Double, color: Color) {
    val fraccion = (valor / maximo).toFloat().coerceIn(0f, 1f)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(12.dp)) {
            if (fraccion > 0f) {
                Box(
                    Modifier.fillMaxWidth(fraccion).height(12.dp)
                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                        .background(color)
                )
            }
        }
        Text(
            valor.comoMoneda(),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.width(92.dp)
        )
    }
}

/**
 * Línea del flujo de caja neto acumulado, una marca por semana.
 * El último punto (la semana actual) se resalta; las etiquetas van abajo.
 */
@Composable
fun GraficoFlujo(puntos: List<PuntoSemana>, modifier: Modifier = Modifier) {
    val linea = MaterialTheme.colorScheme.primary
    val base = MaterialTheme.colorScheme.outlineVariant
    val superficie = MaterialTheme.colorScheme.surface
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(140.dp).padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (puntos.isEmpty()) return@Canvas
            val valores = puntos.map { it.flujo.toFloat() }
            val min = minOf(valores.min(), 0f)
            val max = maxOf(valores.max(), 0f).let { if (it == min) min + 1f else it }
            fun x(i: Int) = if (puntos.size == 1) size.width / 2 else size.width * i / (puntos.size - 1)
            fun y(v: Float) = size.height - (v - min) / (max - min) * size.height

            // Línea del cero, discreta.
            drawLine(base, Offset(0f, y(0f)), Offset(size.width, y(0f)), strokeWidth = 1.dp.toPx())

            val camino = Path()
            valores.forEachIndexed { i, v -> if (i == 0) camino.moveTo(x(i), y(v)) else camino.lineTo(x(i), y(v)) }
            if (puntos.size > 1) {
                val area = Path().apply {
                    addPath(camino)
                    lineTo(x(valores.lastIndex), size.height)
                    lineTo(x(0), size.height)
                    close()
                }
                drawPath(area, Brush.verticalGradient(listOf(linea.copy(alpha = 0.18f), Color.Transparent)))
                drawPath(camino, linea, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
            valores.forEachIndexed { i, v ->
                val radio = if (i == valores.lastIndex) 5.dp.toPx() else 4.dp.toPx()
                drawCircle(superficie, radio + 2.dp.toPx(), Offset(x(i), y(v)))
                drawCircle(linea, radio, Offset(x(i), y(v)))
            }
        }
        // Etiquetas: como mucho 4 (primera, última y algunas al medio) para que no se encimen.
        val indices = if (puntos.size <= 4) puntos.indices.toList()
        else listOf(0, puntos.size / 3, 2 * puntos.size / 3, puntos.lastIndex).distinct()
        Row(Modifier.fillMaxWidth()) {
            indices.forEach { i ->
                val p = puntos[i]
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = when (i) {
                        0 -> Alignment.Start
                        puntos.lastIndex -> Alignment.End
                        else -> Alignment.CenterHorizontally
                    }
                ) {
                    Text(
                        p.flujo.comoMoneda(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (i == puntos.lastIndex) FontWeight.Bold else null
                    )
                    Text("Semana ${p.numero}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
