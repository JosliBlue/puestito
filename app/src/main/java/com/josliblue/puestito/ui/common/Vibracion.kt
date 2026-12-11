package com.josliblue.puestito.ui.common

import android.content.Context
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

// ===== Ajusta aquí la fuerza (0.0 = nada, 1.0 = lo máximo que da el motor del teléfono) =====
/** Al tocar cualquier botón, chip o tarjeta. */
const val FUERZA_TOQUE = 0.8f
/** Confirmar, error, mantener presionado. */
const val FUERZA_FUERTE = 1.0f
/** Pausa entre los dos golpes de "confirmar". */
const val PAUSA_CONFIRMAR_MS = 60

/**
 * Vibración con fuerza controlada (Vibrator + VibrationEffect), más fuerte que HapticFeedback.
 * Respeta "Vibración al tocar" del teléfono: si está apagada, no vibra.
 */
class Vibracion(context: Context) {
    private val app = context.applicationContext
    private val vibrator: Vibrator =
        app.getSystemService(VibratorManager::class.java).defaultVibrator
    private val atributos = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)

    private fun soporta(vararg primitivas: Int) = vibrator.areAllPrimitivesSupported(*primitivas)

    private fun activada(): Boolean =
        vibrator.hasVibrator() &&
            Settings.System.getInt(app.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0

    private fun vibrar(efecto: VibrationEffect) {
        if (activada()) vibrator.vibrate(efecto, atributos)
    }

    /** Un click firme. */
    fun toque() = vibrar(
        if (soporta(Composition.PRIMITIVE_CLICK))
            VibrationEffect.startComposition().addPrimitive(Composition.PRIMITIVE_CLICK, FUERZA_TOQUE).compose()
        else VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)
    )

    /** "Listo": dos clicks fuertes seguidos. */
    fun confirmar() = vibrar(
        if (soporta(Composition.PRIMITIVE_CLICK))
            VibrationEffect.startComposition()
                .addPrimitive(Composition.PRIMITIVE_CLICK, FUERZA_FUERTE)
                .addPrimitive(Composition.PRIMITIVE_CLICK, FUERZA_FUERTE, PAUSA_CONFIRMAR_MS)
                .compose()
        else VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
    )

    /** Error: un golpe grave ("thud"), distinto de confirmar. */
    fun rechazar() = vibrar(
        if (soporta(Composition.PRIMITIVE_THUD))
            VibrationEffect.startComposition().addPrimitive(Composition.PRIMITIVE_THUD, FUERZA_FUERTE).compose()
        else VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
    )

    /** Mantener presionado. */
    fun largo() = vibrar(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))

    /** El gesto de deslizar para recargar pasó el umbral. */
    fun umbral() = vibrar(
        if (soporta(Composition.PRIMITIVE_TICK))
            VibrationEffect.startComposition().addPrimitive(Composition.PRIMITIVE_TICK, FUERZA_FUERTE).compose()
        else VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
    )

    companion object {
        @Volatile private var instancia: Vibracion? = null

        /** Una sola instancia para toda la app. */
        fun de(context: Context): Vibracion =
            instancia ?: synchronized(this) { instancia ?: Vibracion(context).also { instancia = it } }
    }
}

@Composable
fun rememberVibracion(): Vibracion {
    val context = LocalContext.current
    return remember(context) { Vibracion.de(context) }
}
