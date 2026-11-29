package com.lunikapp.manette_batterie

import android.app.*
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast

class ManetteService : Service() {
    companion object {
        @Volatile var actif = false
        const val CANAL = "suivi"
        const val CANAL_VEILLE = "veille"
        const val CANAL_ALERTE = "alerte"
        const val ID = 1
        const val ID_ALERTE = 2
    }

    private val h = Handler(Looper.getMainLooper())
    private lateinit var nm: NotificationManager
    private lateinit var im: InputManager
    private var envoye1 = false
    private var envoye2 = false
    private var delai = 5000L
    private var dernier: String? = null // manette suivie au dernier passage

    private val boucle = object : Runnable {
        override fun run() {
            maj()
            h.postDelayed(this, delai)
        }
    }

    // Connexion / déconnexion : mise à jour immédiate, puis un 2e passage
    // (le niveau de batterie arrive parfois un instant après la connexion)
    private val ecouteur = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = reveiller()
        override fun onInputDeviceRemoved(id: Int) = reveiller()
        override fun onInputDeviceChanged(id: Int) {}
    }

    private fun reveiller() {
        h.removeCallbacks(boucle)
        h.post(boucle)
        h.postDelayed({ maj() }, 1500)
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Historique.init(applicationContext)
        nm = getSystemService(NotificationManager::class.java)
        im = getSystemService(InputManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CANAL, "Suivi manette", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(
            NotificationChannel(CANAL_VEILLE, "Veille (manette non connectée)",
                NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(
            NotificationChannel(CANAL_ALERTE, "Alerte batterie faible",
                NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 150, 300)
            })
    }

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        actif = true
        startForeground(ID, construire(null, null))
        im.unregisterInputDeviceListener(ecouteur)
        im.registerInputDeviceListener(ecouteur, h)
        h.removeCallbacks(boucle)
        h.post(boucle)
        return START_STICKY
    }

    override fun onDestroy() {
        actif = false
        h.removeCallbacks(boucle)
        im.unregisterInputDeviceListener(ecouteur)
        nm.cancel(ID_ALERTE)
        Lumiere.fermer()
        WidgetManette.rafraichir(this, null, null)
        super.onDestroy()
    }

    private fun maj() {
        val e = Manettes.lire(this).firstOrNull()
        if (e != null) Historique.ajouter(e.desc, e.niveau, e.enCharge || e.pleine)
        val reste = if (e != null) Historique.resteMinutes() else null
        delai = if (e == null) 10000L else 5000L
        nm.notify(ID, construire(e, reste))
        WidgetManette.rafraichir(this, e, reste)
        Lumiere.appliquer(this)
        if (e?.desc != dernier) {
            dernier = e?.desc
            if (e != null) annoncer(e)
        }
        if (e != null) alertes(e) else nm.cancel(ID_ALERTE)
    }

    private fun annoncer(e: Manettes.Etat) {
        val txt = if (e.niveau >= 0) "Manette connectée : ${e.nom} (${e.niveau} %)"
        else "Manette connectée : ${e.nom}"
        Toast.makeText(this, txt, Toast.LENGTH_LONG).show()
    }

    private fun construire(e: Manettes.Etat?, reste: Int?): Notification {
        val pi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val niveau = e?.niveau ?: -1
        val charge = e != null && (e.enCharge || e.pleine)
        val titre = when {
            e == null -> "Surveillance de la manette"
            niveau < 0 -> "${e.nom} : niveau indisponible"
            e.pleine -> "${e.nom} : batterie pleine"
            e.enCharge && reste != null -> "$niveau % · pleine dans ≈ ${Historique.formater(reste)}"
            e.enCharge -> "${e.nom} : $niveau % · en charge"
            reste != null -> "$niveau % · ≈ ${Historique.formater(reste)} restantes"
            else -> "${e.nom} : $niveau %"
        }
        val texte = when {
            e == null -> "En attente de la manette"
            e.pleine -> "Charge terminée"
            e.enCharge -> "${e.nom} · en charge"
            else -> "${e.nom} · sur batterie"
        }
        return Notification.Builder(this, if (e == null) CANAL_VEILLE else CANAL)
            .setSmallIcon(IconeBatterie.creer(niveau, charge))
            .setContentTitle(titre)
            .setContentText(texte)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
    }

    private fun alertes(e: Manettes.Etat) {
        if (e.niveau < 0) return
        val s1 = Reglages.seuil1(this)
        val s2 = Reglages.seuil2(this)
        if (e.enCharge || e.pleine || e.niveau > s1 + 5) {
            envoye1 = false
            envoye2 = false
            nm.cancel(ID_ALERTE)
            return
        }
        if (e.niveau <= s2 && !envoye2) {
            envoye2 = true
            envoye1 = true
            alerter(e, "Batterie critique")
        } else if (e.niveau <= s1 && !envoye1) {
            envoye1 = true
            alerter(e, "Batterie faible")
        }
    }

    private fun alerter(e: Manettes.Etat, titre: String) {
        val n = Notification.Builder(this, CANAL_ALERTE)
            .setSmallIcon(IconeBatterie.creer(e.niveau))
            .setContentTitle("$titre : ${e.niveau} %")
            .setContentText("Pense à recharger ${e.nom}")
            .setAutoCancel(true)
            .build()
        nm.notify(ID_ALERTE, n)
    }
}
