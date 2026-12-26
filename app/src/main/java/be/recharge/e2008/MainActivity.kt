package be.recharge.e2008

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri

class MainActivity : ComponentActivity() {
    private lateinit var memoire: Memoire
    private var recharge by mutableStateOf<Recharge?>(null)
    private var alerteAutorisee by mutableStateOf(true)
    private var nouveaute by mutableStateOf<Version?>(null)

    /** Pour que « Reprendre » ne fasse pas sonner une deuxième fois. */
    private var avertiAvantArret = false

    private val demandeNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { verifierAutorisation() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barres = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(barres, barres)
        memoire = Memoire(this)

        // On retient la cible et la borne d'une fois à l'autre, pas le niveau de batterie.
        val prefs = getSharedPreferences("reglages", Context.MODE_PRIVATE)
        val reglages = Reglages(
            cible = prefs.getInt("cible", 80).coerceIn(1, 100),
            type = TypeRecharge.depuisNom(prefs.getString("type", null)),
        )

        setContent {
            RechargeTheme {
                EcranRecharge(
                    reglages = reglages,
                    recharge = recharge,
                    alerteAutorisee = alerteAutorisee,
                    nouveaute = nouveaute,
                    onRetenir = {
                        prefs.edit {
                            putInt("cible", it.cible)
                            putString("type", it.type.name)
                        }
                    },
                    onLancer = { lancer(it) },
                    onArreter = ::arreter,
                    onReprendre = { lancer(it, averti = avertiAvantArret) },
                    onPartager = ::partager,
                    onAutoriserAlerte = ::ouvrirReglagesNotifications,
                    onTelecharger = { ouvrir(Intent(Intent.ACTION_VIEW, it.adresse.toUri())) },
                )
            }
        }
        // Un lien ne compte qu'à sa première ouverture, pas quand l'écran tourne ou revient de l'historique.
        val dejaVu = savedInstanceState != null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (!dejaVu) ouvrirLien(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ouvrirLien(intent)
    }

    override fun onResume() {
        super.onResume()
        recharge = memoire.recharge
        if (recharge?.let { System.currentTimeMillis() > it.oubli } == true) arreter()
        verifierAutorisation()
        MiseAJour.verifier(this) { runOnUiThread { nouveaute = it } }
    }

    /** Si les notifications viennent d'être autorisées, le temps restant doit apparaître tout de suite. */
    private fun verifierAutorisation() {
        val avant = alerteAutorisee
        alerteAutorisee = Alerte.autorisee(this)
        if (alerteAutorisee && !avant) recharge?.let { afficher(it) }
    }

    private fun afficher(enCours: Recharge) {
        val maintenant = System.currentTimeMillis()
        if (maintenant < enCours.fin) Alerte.afficher(this, enCours, maintenant)
    }

    private fun ouvrirLien(intent: Intent) {
        if (intent.action != Intent.ACTION_VIEW) return
        val recue = LienPartage.lire(intent.dataString, System.currentTimeMillis()) ?: return
        if (LienPartage.remplace(recue, memoire.recharge)) lancer(recue)
    }

    private fun lancer(nouvelle: Recharge, averti: Boolean = false) {
        Alerte.annuler(this)
        memoire.recharge = nouvelle
        memoire.averti = averti
        recharge = nouvelle
        if (System.currentTimeMillis() >= nouvelle.fin) return // lien ouvert trop tard : on montre que c'est fini, sans alerte
        Alerte.programmer(this, nouvelle, averti)
        afficher(nouvelle)
        if (notificationsADemander(this)) demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun arreter() {
        avertiAvantArret = memoire.averti
        Alerte.annuler(this)
        memoire.recharge = null
        recharge = null
    }

    private fun partager(enCours: Recharge) {
        val envoi = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, messagePartage(System.currentTimeMillis(), enCours))
        startActivity(Intent.createChooser(envoi, null))
    }

    private fun ouvrirReglagesNotifications() {
        ouvrir(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    /** Un téléphone peut n'avoir aucune application pour répondre : mieux vaut ne rien faire que planter. */
    private fun ouvrir(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }
}
