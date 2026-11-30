package com.lunikapp.manette_batterie

import android.content.Context

object Reglages {
    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences("lc_reglages", Context.MODE_PRIVATE)

    fun seuil1(c: Context) = sp(c).getInt("seuil1", 20)
    fun seuil2(c: Context) = sp(c).getInt("seuil2", 10)
    fun auto(c: Context) = sp(c).getBoolean("auto", true)
    fun ledPerso(c: Context) = sp(c).getBoolean("led_perso", false)
    fun ledPct(c: Context) = sp(c).getInt("led_pct", 30)
    fun ledCouleur(c: Context) = sp(c).getInt("led_couleur", 0)
    fun ledAlerte(c: Context) = sp(c).getBoolean("led_alerte", true)
    fun ledClignote(c: Context) = sp(c).getBoolean("led_clignote", true)

    fun lire(c: Context): Map<String, Any> = mapOf(
        "seuil1" to seuil1(c), "seuil2" to seuil2(c), "auto" to auto(c),
        "ledPerso" to ledPerso(c), "ledPct" to ledPct(c), "ledCouleur" to ledCouleur(c),
        "ledAlerte" to ledAlerte(c), "ledClignote" to ledClignote(c)
    )

    // Les valeurs sont bornées : une sauvegarde abîmée ne peut pas casser les curseurs
    fun ecrire(c: Context, m: Map<*, *>) {
        val e = sp(c).edit()
        (m["seuil1"] as? Number)?.let { e.putInt("seuil1", it.toInt().coerceIn(15, 50)) }
        (m["seuil2"] as? Number)?.let { e.putInt("seuil2", it.toInt().coerceIn(5, 14)) }
        (m["auto"] as? Boolean)?.let { e.putBoolean("auto", it) }
        (m["ledPerso"] as? Boolean)?.let { e.putBoolean("led_perso", it) }
        (m["ledPct"] as? Number)?.let { e.putInt("led_pct", it.toInt().coerceIn(0, 100)) }
        (m["ledCouleur"] as? Number)?.let { e.putInt("led_couleur", it.toInt().coerceIn(0, 4)) }
        (m["ledAlerte"] as? Boolean)?.let { e.putBoolean("led_alerte", it) }
        (m["ledClignote"] as? Boolean)?.let { e.putBoolean("led_clignote", it) }
        e.apply()
    }
}
