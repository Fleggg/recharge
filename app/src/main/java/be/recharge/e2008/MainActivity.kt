package be.recharge.e2008

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.net.toUri

private const val ORIGINE = "https://github.com/Fleggg/recharge#origine-des-donn%C3%A9es"

class MainActivity : ComponentActivity() {
    private lateinit var memoire: Memoire
    private var recharge by mutableStateOf<Recharge?>(null)
    private var alerteAutorisee by mutableStateOf(true)
    private var nouveaute by mutableStateOf<Version?>(null)
    private var recherche by mutableStateOf(Recherche.JAMAIS)
    private var preferences by mutableStateOf(Preferences())
    private var batterieLibre by mutableStateOf(false)

    /** Pour que « Reprendre » ne fasse pas sonner une deuxième fois. */
    private var avertiAvantArret = false

    private val demandeNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { verifierAutorisation() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barres = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(barres, barres)
        memoire = Memoire(this)
        preferences = Preferences.lire(this)
        Alerte.preparer(this)

        // On retient la cible et la borne d'une fois à l'autre, pas le niveau de batterie.
        val prefs = getSharedPreferences("reglages", Context.MODE_PRIVATE)
        val reglages = Reglages(
            cible = prefs.getInt("cible", 80).coerceIn(1, 100),
            type = TypeRecharge.depuisNom(prefs.getString("type", null)),
        )

        setContent {
            RechargeTheme {
                // Un lien reçu pendant qu'on règle les préférences passe devant.
                var ouvertes by rememberSaveable { mutableStateOf(false) }
                val enPreferences = ouvertes && recharge == null
                BackHandler(enPreferences) { ouvertes = false }
                // Garde ce qui était réglé sur l'écran principal pendant qu'on est ailleurs.
                val ecrans = rememberSaveableStateHolder()
                Crossfade(enPreferences, animationSpec = tween(Mouvements.COURT), label = "ecran") { dansPreferences ->
                    ecrans.SaveableStateProvider(dansPreferences) {
                        if (dansPreferences) {
                            EcranPreferences(
                                preferences = preferences,
                                batterieLibre = batterieLibre,
                                nouveaute = nouveaute,
                                recherche = recherche,
                                onChanger = {
                                    preferences = it
                                    it.enregistrer(this)
                                },
                                onSonEtVibration = ::ouvrirReglagesAlerte,
                                onTester = ::tester,
                                onBatterie = ::ouvrirReglagesBatterie,
                                onOrigine = { ouvrir(Intent(Intent.ACTION_VIEW, ORIGINE.toUri())) },
                                onVersion = { nouveaute?.let(::telecharger) ?: chercherVersion() },
                                onFermer = { ouvertes = false },
                            )
                        } else {
                            EcranRecharge(
                                reglages = reglages,
                                recharge = recharge,
                                preferences = preferences,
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
                                onViser = ::viser,
                                onPartager = ::partager,
                                onAutoriserAlerte = ::ouvrirReglagesNotifications,
                                onPreferences = { ouvertes = true },
                                onTelecharger = ::telecharger,
                            )
                        }
                    }
                }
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
        batterieLibre = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        chercherVersion()
    }

    private fun chercherVersion() {
        if (recherche == Recherche.EN_COURS) return
        recherche = Recherche.EN_COURS
        MiseAJour.verifier(
            this,
            onFin = { repondu -> runOnUiThread { recherche = if (repondu) Recherche.A_JOUR else Recherche.HORS_LIGNE } },
        ) { runOnUiThread { nouveaute = it } }
    }

    private fun telecharger(version: Version) = ouvrir(Intent(Intent.ACTION_VIEW, version.adresse.toUri()))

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

    /** Nouvelle cible, nouvelle fin. L'alerte sonnera de nouveau, sauf si son heure est déjà passée. */
    private fun viser(nouvelle: Recharge) =
        lancer(nouvelle, averti = System.currentTimeMillis() >= preferences.alerte(nouvelle))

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

    /** Android ne laisse pas une application changer le son ou la vibration d'une catégorie existante. */
    private fun ouvrirReglagesAlerte() {
        ouvrir(
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, Alerte.CANAL),
        )
    }

    private fun tester() = when {
        notificationsADemander(this) -> demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        Alerte.autorisee(this) -> Alerte.tester(this)
        else -> ouvrirReglagesNotifications()
    }

    /** Android propose de lever la restriction. Une fois levée, on ne la remet que dans ses réglages. */
    @SuppressLint("BatteryLife") // interdit sur le Play Store, où cette application n'est pas publiée
    private fun ouvrirReglagesBatterie() = ouvrir(
        if (batterieLibre) Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        else Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName".toUri()),
    )

    /** Un téléphone peut n'avoir aucune application pour répondre : mieux vaut ne rien faire que planter. */
    private fun ouvrir(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }
}
