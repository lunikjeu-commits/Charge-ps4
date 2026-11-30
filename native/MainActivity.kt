package com.lunikapp.manette_batterie

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    companion object {
        const val REQ_EXPORT = 4101
        const val REQ_IMPORT = 4102
    }

    private var attente: MethodChannel.Result? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        Historique.init(applicationContext)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "lc/manette")
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "getControllers" -> result.success(Manettes.lire(this).map { Manettes.enMap(it) })
                    "startService" -> {
                        demanderNotifications()
                        startForegroundService(Intent(this, ManetteService::class.java))
                        result.success(true)
                    }
                    "stopService" -> {
                        stopService(Intent(this, ManetteService::class.java))
                        result.success(true)
                    }
                    "serviceActif" -> result.success(ManetteService.actif)
                    "getReglages" -> result.success(Reglages.lire(this))
                    "setReglages" -> {
                        Reglages.ecrire(this, call.arguments as Map<*, *>)
                        Lumiere.appliquer(this, true)
                        result.success(true)
                    }
                    "setManette" -> {
                        val m = call.arguments as Map<*, *>
                        Registre.enregistrer(
                            this, m["desc"] as String, (m["nom"] as? String) ?: "",
                            m["principale"] as? Boolean ?: false)
                        result.success(true)
                    }
                    "resetApprentissage" -> {
                        Historique.reinitialiser()
                        result.success(true)
                    }
                    "getHistorique" -> result.success(mapOf(
                        "points" to Historique.points().map { listOf(it.t, it.n) },
                        "reste" to Historique.resteMinutes()
                    ))
                    "exporter" -> choisirFichier(result, REQ_EXPORT, Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "application/json"
                        putExtra(Intent.EXTRA_TITLE, "batterie-manette-sauvegarde.json")
                    })
                    "importer" -> choisirFichier(result, REQ_IMPORT, Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    })
                    else -> result.notImplemented()
                }
            }
    }

    private fun choisirFichier(result: MethodChannel.Result, code: Int, intent: Intent) {
        if (attente != null) {
            result.success("erreur")
            return
        }
        attente = result
        startActivityForResult(intent, code)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_EXPORT && requestCode != REQ_IMPORT) return
        val r = attente ?: return
        attente = null
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) {
            r.success("annule")
            return
        }
        try {
            if (requestCode == REQ_EXPORT) {
                contentResolver.openOutputStream(uri)?.use {
                    it.write(Sauvegarde.exporter(this).toByteArray())
                }
            } else {
                val texte = contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: ""
                Sauvegarde.importer(this, texte)
                Lumiere.appliquer(this, true)
            }
            r.success("ok")
        } catch (_: Throwable) {
            r.success("erreur")
        }
    }

    private fun demanderNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}
