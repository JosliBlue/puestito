package com.josliblue.puestito.ui.common

import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

/** Igual que el TAP_TIMEOUT de Android: si el dedo se mueve antes, es un scroll y no un toque. */
private const val ESPERA_TOQUE_MS = 100L

/**
 * Base común: vibra (Vibracion.toque) al presionar. Sin animaciones propias: lo visual
 * (ripple y cambio de forma de los botones) lo hace Material 3 Expressive de serie.
 */
private abstract class PresionNodeBase :
    DelegatingNode(), CompositionLocalConsumerModifierNode {

    fun presionar() {
        if (!isAttached) return
        Vibracion.de(currentValueOf(LocalContext)).toque()
    }
}

/**
 * Indicación global (LocalIndication) para Modifier.clickable / combinedClickable:
 * el ripple nativo de Material 3 + vibración al presionar.
 */
object IndicacionExpressive : IndicationNodeFactory {
    private val rippleM3 = ripple()

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        IndicacionNode(interactionSource, rippleM3.create(interactionSource))

    override fun hashCode(): Int = -1
    override fun equals(other: Any?): Boolean = other === this
}

private class IndicacionNode(
    private val fuente: InteractionSource,
    ripple: DelegatableNode,
) : PresionNodeBase() {
    init { delegate(ripple) }

    override fun onAttach() {
        coroutineScope.launch {
            fuente.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press -> presionar()
                }
            }
        }
    }
}

/**
 * Para los componentes de Material 3 (Button, IconButton, Card con onClick, FilterChip, SegmentedButton,
 * NavigationBarItem, DropdownMenuItem…), que dibujan su propio ripple y no usan LocalIndication:
 * vibra al tocarlos (lo visual es el de serie del componente). No consume el toque, así que funciona igual.
 * Como un clickable, espera un instante: si el dedo se mueve (scroll), no vibra.
 *
 * @param enabled pásale el mismo `enabled` del componente para que no vibre deshabilitado.
 */
fun Modifier.expresivo(enabled: Boolean = true): Modifier =
    this then PresionElement(enabled)

private data class PresionElement(val enabled: Boolean) : ModifierNodeElement<PresionNode>() {
    override fun create() = PresionNode(enabled)
    override fun update(node: PresionNode) {
        node.enabled = enabled
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "expresivo"
        properties["enabled"] = enabled
    }
}

/**
 * El último toque que ya "reclamó" un elemento. En el pase Main los hijos reciben el toque antes que
 * los padres, así que si hay un botón dentro de una tarjeta, solo vibra el botón (el más profundo).
 */
private var ultimoToqueReclamado: PointerId? = null

private class PresionNode(var enabled: Boolean) : PresionNodeBase() {
    init {
        delegate(SuspendingPointerInputModifierNode {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                if (ultimoToqueReclamado == down.id) return@awaitEachGesture
                ultimoToqueReclamado = down.id
                if (!enabled) return@awaitEachGesture
                val slop = viewConfiguration.touchSlop

                // 0 = siguió presionado (toque largo o lento), 1 = soltó rápido, 2 = se movió (scroll).
                val inicio = withTimeoutOrNull(ESPERA_TOQUE_MS) {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Main)
                        val c = ev.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull 2
                        if (!c.pressed) return@withTimeoutOrNull 1
                        if ((c.position - down.position).getDistance() > slop) return@withTimeoutOrNull 2
                    }
                    @Suppress("UNREACHABLE_CODE") 0
                } ?: 0
                when (inicio) {
                    2 -> return@awaitEachGesture
                    1 -> { presionar(); return@awaitEachGesture }
                }
                presionar()
            }
        })
    }
}
