package com.lunikapp.manette_batterie

import android.content.Context

object Registre {
    private fun sp(c: Context) =
        c.applicationContext.getSharedPreferences("lc_registre", Context.MODE_PRIVATE)

    fun principale(c: Context): String? = sp(c).getString("principale", null)

    fun nom(c: Context, desc: String): String? =
        sp(c).getString("nom_$desc", null)?.takeIf { it.isNotBlank() }

    fun enregistrer(c: Context, desc: String, nom: String, principale: Boolean) {
        val e = sp(c).edit()
        if (nom.isBlank()) e.remove("nom_$desc") else e.putString("nom_$desc", nom.trim())
        if (principale) e.putString("principale", desc)
        else if (principale(c) == desc) e.remove("principale")
        e.apply()
    }
}
