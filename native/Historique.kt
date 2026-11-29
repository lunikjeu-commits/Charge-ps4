package com.lunikapp.manette_batterie

import android.content.Context
import android.content.SharedPreferences

object Historique {
    data class Point(val t: Long, val n: Int)

    // Décharge : DualShock 4 V2 (1000 mAh), 4 à 8 h ; sans vibreur, départ à 8 h
    private const val DECH_DEFAUT = 100.0 / 8.0
    private const val DECH_MIN = 8.0
    private const val DECH_MAX = 40.0

    // Charge : ~2 h depuis 0 % selon Sony, plus lent en jouant -> départ à 2 h 30
    private const val CHG_DEFAUT = 100.0 / 2.5
    private const val CHG_MIN = 100.0 / 6.0
    private const val CHG_MAX = 100.0 / 1.5

    private class Serie(val cle: String) {
        val pts = mutableListOf<Point>()
    }

    private var sp: SharedPreferences? = null
    private val dech = Serie("pts")
    private val chg = Serie("ptsc")
    private var proprio = ""
    private var modeCharge = false

    @Synchronized
    fun init(c: Context) {
        if (sp != null) return
        val p = c.applicationContext.getSharedPreferences("lc_histo", Context.MODE_PRIVATE)
        sp = p
        proprio = p.getString("proprio", "") ?: ""
        for (s in listOf(dech, chg)) {
            p.getString(s.cle, "")!!.split(";").forEach {
                val x = it.split(":")
                val t = x.getOrNull(0)?.toLongOrNull()
                val n = x.getOrNull(1)?.toIntOrNull()
                if (t != null && n != null) s.pts.add(Point(t, n))
            }
        }
    }

    @Synchronized
    fun ajouter(desc: String, niveau: Int, enCharge: Boolean) {
        if (niveau < 0) return
        if (desc != proprio) { // autre manette : on repart de zéro
            dech.pts.clear()
            chg.pts.clear()
            proprio = desc
            sp?.edit()?.putString("proprio", desc)?.apply()
            sauver(dech)
            sauver(chg)
        }
        modeCharge = enCharge
        val now = System.currentTimeMillis()
        if (enCharge) {
            if (dech.pts.isNotEmpty()) cloturer(dech, true)
            val d = chg.pts.lastOrNull()
            if (d != null && niveau < d.n) cloturer(chg, false)
            noter(chg, now, niveau)
        } else {
            if (chg.pts.isNotEmpty()) cloturer(chg, false)
            val d = dech.pts.lastOrNull()
            if (d != null && niveau != d.n &&
                (niveau > d.n || now - d.t > 3 * 3_600_000L)) cloturer(dech, true)
            noter(dech, now, niveau)
        }
    }

    // Efface la session en cours et toutes les vitesses apprises
    @Synchronized
    fun reinitialiser() {
        dech.pts.clear()
        chg.pts.clear()
        val p = sp ?: return
        val e = p.edit()
        p.all.keys.filter { it.startsWith("dech_") || it.startsWith("chg_") }
            .forEach { e.remove(it) }
        e.putString(dech.cle, "").putString(chg.cle, "").apply()
    }

    // Points de la session en cours (charge ou décharge)
    @Synchronized
    fun points(): List<Point> = (if (modeCharge) chg else dech).pts.toList()

    // En charge : minutes avant 100 %. Sur batterie : minutes de jeu restantes.
    @Synchronized
    fun resteMinutes(): Int? {
        if (modeCharge) {
            val d = chg.pts.lastOrNull() ?: return null
            if (d.n >= 100) return 0
            return Math.round((100 - d.n) / taux(chg, false) * 60).toInt().coerceAtLeast(1)
        }
        val d = dech.pts.lastOrNull() ?: return null
        val t = taux(dech, true)
        var niveau = d.n.toDouble()
        // Le niveau affiché est le milieu d'un palier de 10 % : on le fait
        // descendre en continu entre deux paliers (dès qu'un passage est connu)
        if (dech.pts.size >= 2 && d.n < 100) {
            val ecoule = (System.currentTimeMillis() - d.t) / 3_600_000.0
            niveau = (d.n + 5 - t * ecoule).coerceIn(d.n - 5.0, d.n + 5.0)
        }
        return Math.round(niveau / t * 60).toInt().coerceAtLeast(1)
    }

    fun formater(min: Int) =
        if (min >= 60) "${min / 60} h ${"%02d".format(min % 60)}" else "$min min"

    private fun noter(s: Serie, now: Long, n: Int) {
        if (s.pts.isEmpty() || s.pts.last().n != n) {
            s.pts.add(Point(now, n))
            if (s.pts.size > 300) s.pts.removeAt(0)
            sauver(s)
        }
    }

    private fun cloturer(s: Serie, decharge: Boolean) {
        apprendre(s, decharge)
        s.pts.clear()
        sauver(s)
    }

    private fun mini(decharge: Boolean) = if (decharge) DECH_MIN else CHG_MIN
    private fun maxi(decharge: Boolean) = if (decharge) DECH_MAX else CHG_MAX
    private fun cle(decharge: Boolean) =
        (if (decharge) "dech_" else "chg_") + Integer.toHexString(proprio.hashCode())

    // Vitesse mesurée (% par heure) et nombre de paliers de 10 % observés
    private fun mesure(s: Serie, decharge: Boolean): Pair<Double, Double>? {
        val p = s.pts
        if (p.size < 3) return null
        val ref = p[1]
        val fin = p.last()
        val delta = if (decharge) ref.n - fin.n else fin.n - ref.n
        val heures = (fin.t - ref.t) / 3_600_000.0
        if (delta <= 0 || heures <= 0) return null
        return Pair(delta / heures, delta / 10.0)
    }

    private fun appris(decharge: Boolean): Double {
        val t = sp?.getFloat(cle(decharge), 0f) ?: 0f
        val def = if (decharge) DECH_DEFAUT else CHG_DEFAUT
        return (if (t > 0f) t.toDouble() else def).coerceIn(mini(decharge), maxi(decharge))
    }

    // Mélange vitesse apprise et vitesse mesurée, selon la quantité observée
    private fun taux(s: Serie, decharge: Boolean): Double {
        val base = appris(decharge)
        val m = mesure(s, decharge) ?: return base
        val poids = m.second / (m.second + 2.0)
        return (poids * m.first + (1 - poids) * base).coerceIn(mini(decharge), maxi(decharge))
    }

    // Fin de session : on retient la vitesse si au moins 30 % ont été observés
    private fun apprendre(s: Serie, decharge: Boolean) {
        val m = mesure(s, decharge) ?: return
        if (m.second < 3.0) return
        val ancien = sp?.getFloat(cle(decharge), 0f) ?: 0f
        val nouveau = if (ancien > 0f) 0.6 * ancien + 0.4 * m.first else m.first
        sp?.edit()
            ?.putFloat(cle(decharge), nouveau.coerceIn(mini(decharge), maxi(decharge)).toFloat())
            ?.apply()
    }

    private fun sauver(s: Serie) {
        sp?.edit()?.putString(s.cle, s.pts.joinToString(";") { "${it.t}:${it.n}" })?.apply()
    }
}
