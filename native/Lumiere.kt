package com.lunikapp.manette_batterie

import android.annotation.TargetApi
import android.content.Context
import android.graphics.Color
import android.hardware.lights.Light
import android.hardware.lights.LightState
import android.hardware.lights.LightsManager
import android.hardware.lights.LightsRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.InputDevice

@TargetApi(31)
object Lumiere {
    private class Prise(val session: LightsManager.LightsSession, val light: Light)

    private val COULEURS = intArrayOf(0x0000FF, 0xFF0000, 0x00FF00, 0xFFFFFF, 0x8000FF)
    private val prises = mutableMapOf<Int, Prise>()
    private val h = Handler(Looper.getMainLooper())
    private var signature = ""
    private var clignote = false
    private var allume = true

    // Rouge clignotant : on alterne rouge / éteint toutes les 600 ms
    private val clignoter = object : Runnable {
        override fun run() {
            if (!clignote) return
            allume = !allume
            envoyer(if (allume) Color.rgb(255, 0, 0) else Color.BLACK)
            h.postDelayed(this, 600)
        }
    }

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

    private fun requete(light: Light, rgb: Int) = LightsRequest.Builder()
        .addLight(light, LightState.Builder().setColor(rgb).build())
        .build()

    private fun envoyer(rgb: Int) {
        for (p in prises.values) {
            try {
                p.session.requestLights(requete(p.light, rgb))
            } catch (_: Throwable) {
            }
        }
    }

    // Alerte si la manette suivie est sous le seuil critique (et pas en charge)
    private fun alerteRouge(c: Context): Boolean {
        if (!Reglages.ledAlerte(c)) return false
        val e = Manettes.lire(c).firstOrNull() ?: return false
        return e.niveau in 0..Reglages.seuil2(c) && !e.enCharge && !e.pleine
    }

    @Synchronized
    fun fermer() {
        clignote = false
        h.removeCallbacks(clignoter)
        prises.values.forEach { try { it.session.close() } catch (_: Throwable) {} }
        prises.clear()
        signature = ""
    }

    @Synchronized
    fun appliquer(c: Context, force: Boolean = false) {
        if (Build.VERSION.SDK_INT < 31) return
        val ids = Manettes.ids()
        val rouge = alerteRouge(c)
        val perso = Reglages.ledPerso(c)
        val clig = Reglages.ledClignote(c)
        val sig = "$perso|$rouge|$clig|${Reglages.ledPct(c)}|${Reglages.ledCouleur(c)}|$ids"
        if (!force && sig == signature) return
        fermer()
        signature = sig
        if (!perso && !rouge) return
        val rgb = if (rouge) Color.rgb(255, 0, 0) else couleur(c)
        for (id in ids) {
            try {
                val lm = InputDevice.getDevice(id)?.lightsManager ?: continue
                val light = lm.lights.firstOrNull { estRgb(it) } ?: continue
                val s = lm.openSession()
                s.requestLights(requete(light, rgb))
                prises[id] = Prise(s, light)
            } catch (_: Throwable) {
            }
        }
        if (rouge && clig && prises.isNotEmpty()) {
            clignote = true
            allume = true
            h.postDelayed(clignoter, 600)
        }
    }
}
