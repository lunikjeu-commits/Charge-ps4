package com.lunikapp.manette_batterie

import android.content.Context
import android.os.Build
import android.view.InputDevice

object Manettes {
    data class Etat(
        val id: Int, val desc: String, val nom: String, val nomOrigine: String,
        val principale: Boolean, val niveau: Int, val statut: Int,
        val supporte: Boolean, val led: Boolean
    ) {
        val enCharge: Boolean get() = statut == 1
        val pleine: Boolean get() = statut == 4
    }

    private fun estManette(d: InputDevice?): Boolean {
        if (d == null || d.isVirtual) return false
        val s = d.sources
        return (s and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (s and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
    }

    fun ids(): List<Int> =
        InputDevice.getDeviceIds().filter { estManette(InputDevice.getDevice(it)) }

    // Liste triée : manette principale d'abord, puis celles qui donnent un niveau
    fun lire(c: Context): List<Etat> {
        val principale = Registre.principale(c)
        val liste = mutableListOf<Etat>()
        for (id in ids()) {
            val d = InputDevice.getDevice(id) ?: continue
            var niveau = -1
            var statut = 0
            var supporte = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val b = d.batteryState
                if (b.isPresent) {
                    supporte = true
                    val cap = b.capacity
                    if (!cap.isNaN()) niveau = Math.round(cap * 100)
                    statut = b.status
                }
            }
            val desc = d.descriptor
            liste.add(
                Etat(id, desc, Registre.nom(c, desc) ?: d.name, d.name,
                    desc == principale, niveau, statut, supporte, Lumiere.supporte(d))
            )
        }
        return liste.distinctBy { it.desc }.sortedWith(
            compareByDescending<Etat> { it.principale }
                .thenByDescending { it.supporte && it.niveau >= 0 }
        )
    }

    fun enMap(e: Etat): Map<String, Any?> = mapOf(
        "desc" to e.desc, "name" to e.nom, "origine" to e.nomOrigine,
        "principale" to e.principale, "level" to e.niveau, "status" to e.statut,
        "supported" to e.supporte, "led" to e.led
    )
}
