package com.josliblue.puestito.ui.common

import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ripple
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch

/** Escala al presionar (0.96) y resorte de vuelta, parecido al "fast spatial" de Material 3 Expressive. */
private const val ESCALA_PRESIONADO = 0.96f
private val Resorte = spring<Float>(dampingRatio = 0.6f, stiffness = 800f)

/** Igual que el TAP_TIMEOUT de Android: si el dedo se mueve antes, es un scroll y no un toque. */
private const val ESPERA_TOQUE_MS = 100L

/**
 * Base común: vibra (ContextClick) al presionar y dibuja el contenido escalado mientras está presionado.
 */
private abstract class PresionNodeBase(var escalar: Boolean) :
    DelegatingNode(), DrawModifierNode, CompositionLocalConsumerModifierNode {

    private val escala = Animatable(1f)

    fun presionar() {
        if (!isAttached) return
        currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.ContextClick)
        if (escalar) coroutineScope.launch { escala.animateTo(ESCALA_PRESIONADO, Resorte) }
    }

    fun soltar() {
        if (!isAttached) return
        coroutineScope.launch { escala.animateTo(1f, Resorte) }
    }

    override fun ContentDrawScope.draw() {
        val s = escala.value
        if (s == 1f) drawContent() else scale(s) { this@draw.drawContent() }
    }
}

/**
 * Indicación global (LocalIndication) para Modifier.clickable / combinedClickable:
 * el ripple de Material 3 + vibración + "apretón" al presionar.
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
) : PresionNodeBase(escalar = true) {
    init { delegate(ripple) }

    override fun onAttach() {
        coroutineScope.launch {
            fuente.interactions.collect { i ->
                when (i) {
                    is PressInteraction.Press -> presionar()
                    is PressInteraction.Release, is PressInteraction.Cancel -> soltar()
                }
            }
        }
    }
}

/**
 * Para los componentes de Material 3 (Button, IconButton, Card con onClick, FilterChip, SegmentedButton,
 * NavigationBarItem, DropdownMenuItem…), que dibujan su propio ripple y no usan LocalIndication:
 * vibra y se "aprieta" al tocarlos. No consume el toque, así que el componente funciona igual.
 * Como un clickable, espera un instante: si el dedo se mueve (scroll), no vibra.
 *
 * @param enabled pásale el mismo `enabled` del componente para que no vibre deshabilitado.
 * @param escalar false en los botones que ya cambian de forma (shapes), para no exagerar el efecto.
 */
fun Modifier.expresivo(enabled: Boolean = true, escalar: Boolean = true): Modifier =
    this then PresionElement(enabled, escalar)

private data class PresionElement(val enabled: Boolean, val escalar: Boolean) : ModifierNodeElement<PresionNode>() {
    override fun create() = PresionNode(enabled, escalar)
    override fun update(node: PresionNode) {
        node.enabled = enabled
        node.escalar = escalar
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "expresivo"
        properties["enabled"] = enabled
        properties["escalar"] = escalar
    }
}

/**
 * El último toque que ya "reclamó" un elemento. En el pase Main los hijos reciben el toque antes que
 * los padres, así que si hay un botón dentro de una tarjeta, solo vibra el botón (el más profundo).
 */
private var ultimoToqueReclamado: PointerId? = null

private class PresionNode(var enabled: Boolean, escalar: Boolean) : PresionNodeBase(escalar) {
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
                    1 -> { presionar(); soltar(); return@awaitEachGesture }
                }
                presionar()
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Main)
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed || (c.position - down.position).getDistance() > slop) break
                }
                soltar()
            }
        })
    }
}
