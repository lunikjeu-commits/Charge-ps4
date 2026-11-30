package com.lunikapp.manette_batterie

import android.content.Context
import org.json.JSONObject

object Sauvegarde {
    fun exporter(c: Context): String {
        val manettes = JSONObject()
            .put("principale", Registre.principale(c) ?: "")
            .put("noms", JSONObject(Registre.noms(c)))
        return JSONObject()
            .put("version", 1)
            .put("reglages", JSONObject(Reglages.lire(c)))
            .put("manettes", manettes)
            .toString(2)
    }

    fun importer(c: Context, texte: String) {
        val o = JSONObject(texte)
        require(o.getInt("version") == 1)
        val r = o.getJSONObject("reglages")
        val reglages = mutableMapOf<String, Any?>()
        r.keys().forEach { reglages[it] = r.get(it) }
        val m = o.getJSONObject("manettes")
        val noms = m.getJSONObject("noms")
        val n = mutableMapOf<String, String>()
        noms.keys().forEach { n[it] = noms.getString(it) }
        Reglages.ecrire(c, reglages)
        Registre.restaurer(c, m.optString("principale", "").ifEmpty { null }, n)
    }
}
