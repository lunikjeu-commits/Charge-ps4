package com.lunikapp.manette_batterie

import android.annotation.TargetApi
import android.content.Context
import android.graphics.Color
import android.hardware.lights.Light
import android.hardware.lights.LightState
import android.hardware.lights.LightsManager
import android.hardware.lights.LightsRequest
import android.os.Build
import android.view.InputDevice

@TargetApi(31)
object Lumiere {
    private val COULEURS = intArrayOf(0x0000FF, 0xFF0000, 0x00FF00, 0xFFFFFF, 0x8000FF)
    private val sessions = mutableMapOf<Int, LightsManager.LightsSession>()
    private var signature = ""

    fun supporte(d: InputDevice): Boolean = try {
        Build.VERSION.SDK_INT >= 31 && d.lightsManager.lights.isNotEmpty()
    } catch (_: Throwable) {
        false
    }

    // Couleur finale = couleur choisie x luminosité (0 % = éteinte)
    private fun couleur(c: Context): Int {
        val base = COULEURS[Reglages.ledCouleur(c).coerceIn(0, COULEURS.size - 1)]
        val k = Reglages.ledPct(c).coerceIn(0, 100) / 100f
        return Color.rgb(
            (((base shr 16) and 0xFF) * k).toInt(),
            (((base shr 8) and 0xFF) * k).toInt(),
            ((base and 0xFF) * k).toInt()
        )
    }

    private fun estRgb(l: Light): Boolean = try {
        l.javaClass.getMethod("hasRgbControl").invoke(l) as Boolean
    } catch (_: Throwable) {
        true
    }

    @Synchronized
    fun fermer() {
        sessions.values.forEach { try { it.close() } catch (_: Throwable) {} }
        sessions.clear()
        signature = ""
    }

    @Synchronized
    fun appliquer(c: Context, force: Boolean = false) {
        if (Build.VERSION.SDK_INT < 31) return
        val ids = Manettes.ids()
        val sig = "${Reglages.ledPerso(c)}|${Reglages.ledPct(c)}|${Reglages.ledCouleur(c)}|$ids"
        if (!force && sig == signature) return
        fermer()
        signature = sig
        if (!Reglages.ledPerso(c)) return
        val rgb = couleur(c)
        for (id in ids) {
            try {
                val lm = InputDevice.getDevice(id)?.lightsManager ?: continue
                val light = lm.lights.firstOrNull { estRgb(it) } ?: continue
                val s = lm.openSession()
                s.requestLights(
                    LightsRequest.Builder()
                        .addLight(light, LightState.Builder().setColor(rgb).build())
                        .build()
                )
                sessions[id] = s
            } catch (_: Throwable) {
            }
        }
    }
}
