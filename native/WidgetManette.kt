package com.lunikapp.manette_batterie

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class WidgetManette : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        appliquer(c, m, ids)
    }

    companion object {
        private fun sp(c: Context) =
            c.applicationContext.getSharedPreferences("lc_widget", Context.MODE_PRIVATE)

        fun rafraichir(c: Context, e: Manettes.Etat?, reste: Int?) {
            val s = sp(c)
            val nom = e?.nom ?: ""
            val niveau = e?.niveau ?: -1
            val statut = e?.statut ?: 0
            val r = reste ?: -1
            if (s.getBoolean("present", false) == (e != null) &&
                s.getInt("niveau", -2) == niveau && s.getInt("statut", -1) == statut &&
                s.getInt("reste", -2) == r && s.getString("nom", null) == nom) return
            s.edit().putBoolean("present", e != null).putString("nom", nom)
                .putInt("niveau", niveau).putInt("statut", statut).putInt("reste", r).apply()
            val m = AppWidgetManager.getInstance(c)
            val ids = m.getAppWidgetIds(ComponentName(c, WidgetManette::class.java))
            if (ids.isNotEmpty()) appliquer(c, m, ids)
        }

        private fun appliquer(c: Context, m: AppWidgetManager, ids: IntArray) {
            val s = sp(c)
            val present = s.getBoolean("present", false)
            val niveau = s.getInt("niveau", -1)
            val statut = s.getInt("statut", 0)
            val reste = s.getInt("reste", -1)
            val v = RemoteViews(c.packageName, R.layout.widget_manette)
            v.setImageViewBitmap(R.id.jauge, JaugeBitmap.creer(if (present) niveau else -1))
            v.setTextViewText(R.id.nom, if (present) s.getString("nom", "Manette") else "Manette")
            v.setTextViewText(R.id.reste, when {
                !present -> "Non connectée"
                statut == 1 && reste >= 0 -> "En charge · pleine dans ≈ ${Historique.formater(reste)}"
                statut == 1 -> "En charge"
                statut == 4 -> "Batterie pleine"
                reste >= 0 -> "≈ ${Historique.formater(reste)} restantes"
                else -> "Estimation en cours"
            })
            val pi = PendingIntent.getActivity(
                c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            v.setOnClickPendingIntent(R.id.racine, pi)
            m.updateAppWidget(ids, v)
        }
    }
}
