package com.lunikapp.manette_batterie

import android.content.Context

object Registre {
    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences("lc_registre", Context.MODE_PRIVATE)

    fun principale(c: Context): String? = sp(c).getString("principale", null)

    fun nom(c: Context, desc: String): String? =
        sp(c).getString("nom_$desc", null)?.takeIf { it.isNotBlank() }

    fun noms(c: Context): Map<String, String> =
        sp(c).all.filterKeys { it.startsWith("nom_") }
            .mapKeys { it.key.removePrefix("nom_") }
            .mapValues { it.value.toString() }

    fun enregistrer(c: Context, desc: String, nom: String, principale: Boolean) {
        val e = sp(c).edit()
        if (nom.isBlank()) e.remove("nom_$desc") else e.putString("nom_$desc", nom.trim())
        if (principale) e.putString("principale", desc)
        else if (principale(c) == desc) e.remove("principale")
        e.apply()
    }

    // Remplace tout le registre (restauration d'une sauvegarde)
    fun restaurer(c: Context, principale: String?, noms: Map<String, String>) {
        val e = sp(c).edit().clear()
        noms.forEach { (d, n) -> if (n.isNotBlank()) e.putString("nom_$d", n.trim()) }
        if (!principale.isNullOrEmpty()) e.putString("principale", principale)
        e.apply()
    }
}
