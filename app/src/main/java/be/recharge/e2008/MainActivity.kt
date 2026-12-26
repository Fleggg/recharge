package be.recharge.e2008

import android.Manifest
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

class MainActivity : ComponentActivity() {
    private lateinit var memoire: Memoire
    private var recharge by mutableStateOf<Recharge?>(null)
    private var alerteAutorisee by mutableStateOf(true)

    private val demandeNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { alerteAutorisee = Alerte.autorisee(this) }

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
                    onRetenir = {
                        prefs.edit {
                            putInt("cible", it.cible)
                            putString("type", it.type.name)
                        }
                    },
                    onLancer = ::lancer,
                    onArreter = ::arreter,
                    onAutoriserAlerte = ::ouvrirReglagesNotifications,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        recharge = memoire.recharge
        alerteAutorisee = Alerte.autorisee(this)
    }

    private fun lancer(nouvelle: Recharge) {
        memoire.recharge = nouvelle
        recharge = nouvelle
        Alerte.programmer(this, nouvelle)
        if (notificationsADemander(this)) demandeNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun arreter() {
        Alerte.annuler(this)
        memoire.recharge = null
        recharge = null
    }

    private fun ouvrirReglagesNotifications() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
        )
    }
}
