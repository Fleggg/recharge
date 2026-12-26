package be.recharge.e2008

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlin.math.ceil

const val MINUTE = 60_000L
const val AVANCE_ALERTE_MINUTES = 10

/** Une recharge en cours. Les instants sont en millisecondes Unix. */
data class Recharge(val depart: Int, val cible: Int, val type: TypeRecharge, val debut: Long, val fin: Long) {

    /** 10 minutes avant la fin, ou à la fin si la recharge est plus courte que ça. */
    val alerte: Long = if (fin - debut > AVANCE_ALERTE_MINUTES * MINUTE) fin - AVANCE_ALERTE_MINUTES * MINUTE else fin

    fun minutesRestantes(maintenant: Long): Int = ceil((fin - maintenant) / MINUTE.toDouble()).toInt().coerceAtLeast(0)

    /** Niveau estimé de la batterie, en suivant la courbe de la voiture. */
    fun niveau(maintenant: Long): Int {
        if (maintenant >= fin) return cible
        val cumul = minutesCumulees(depart, cible, type)
        val avancement = ((maintenant - debut).toDouble() / (fin - debut)).coerceIn(0.0, 1.0)
        return depart + cumul.indexOfLast { it <= avancement * cumul.last() }
    }

    companion object {
        fun lancer(depart: Int, cible: Int, type: TypeRecharge, maintenant: Long) =
            Recharge(depart, cible, type, maintenant, maintenant + estimer(depart, cible, type).minutes * MINUTE)
    }
}

/** Garde la recharge en cours : elle survit à la fermeture de l'application et au redémarrage du téléphone. */
class Memoire(contexte: Context) {
    private val prefs: SharedPreferences = contexte.getSharedPreferences("recharge", Context.MODE_PRIVATE)

    var recharge: Recharge?
        get() {
            val fin = prefs.getLong("fin", 0)
            if (fin == 0L) return null
            return Recharge(
                prefs.getInt("depart", 0), prefs.getInt("cible", 100),
                TypeRecharge.depuisNom(prefs.getString("type", null)), prefs.getLong("debut", 0), fin,
            )
        }
        set(valeur) = prefs.edit(commit = true) {
            clear()
            if (valeur != null) {
                putInt("depart", valeur.depart)
                putInt("cible", valeur.cible)
                putString("type", valeur.type.name)
                putLong("debut", valeur.debut)
                putLong("fin", valeur.fin)
            }
        }

    /** Évite d'avertir deux fois, par exemple après un redémarrage. */
    var averti: Boolean
        get() = prefs.getBoolean("averti", false)
        set(valeur) = prefs.edit(commit = true) { putBoolean("averti", valeur) }
}

/**
 * Ce que le téléphone affiche hors de l'application : le temps restant pendant toute la charge,
 * puis l'alerte 10 minutes avant la fin. Android s'en charge même si l'application est fermée.
 */
object Alerte {
    private const val CANAL = "fin-de-recharge"
    private const val CANAL_SUIVI = "recharge-en-cours"
    private const val NOTIFICATION = 1
    private const val NOTIFICATION_SUIVI = 2

    fun programmer(contexte: Context, recharge: Recharge) {
        val alarmes = contexte.getSystemService(AlarmManager::class.java)
        val exacte = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmes.canScheduleExactAlarms()
        if (exacte) {
            alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, recharge.alerte, intention(contexte))
        } else {
            alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, recharge.alerte, intention(contexte))
        }
    }

    fun annuler(contexte: Context) {
        contexte.getSystemService(AlarmManager::class.java).cancel(intention(contexte))
        NotificationManagerCompat.from(contexte).run {
            cancel(NOTIFICATION)
            cancel(NOTIFICATION_SUIVI)
        }
    }

    fun autorisee(contexte: Context): Boolean {
        val gestionnaire = NotificationManagerCompat.from(contexte)
        return gestionnaire.areNotificationsEnabled() &&
            gestionnaire.getNotificationChannel(CANAL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /**
     * Temps restant sur l'écran verrouillé, sans son. Le compte à rebours est tenu par Android :
     * l'application ne tourne pas et la notification disparaît d'elle-même à la fin.
     */
    @SuppressLint("MissingPermission") // vérifié par areNotificationsEnabled()
    fun afficherSuivi(contexte: Context, recharge: Recharge, maintenant: Long) {
        val gestionnaire = NotificationManagerCompat.from(contexte)
        if (maintenant >= recharge.fin || !gestionnaire.areNotificationsEnabled()) return
        gestionnaire.createNotificationChannel(
            // Importance normale mais sans son : une notification « silencieuse » est souvent masquée
            // sur l'écran verrouillé.
            NotificationChannel(CANAL_SUIVI, "Recharge en cours", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
        )
        gestionnaire.notify(
            NOTIFICATION_SUIVI,
            notification(contexte, CANAL_SUIVI)
                .setContentTitle("Fin ${avantHeure(maintenant, recharge.fin)} ${formaterHeure(recharge.fin)}")
                .setContentText("Charge jusqu'à ${recharge.cible}\u00A0%")
                .setWhen(recharge.fin)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setTimeoutAfter(recharge.fin - maintenant)
                .setCategory(NotificationCompat.CATEGORY_PROGRESS)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setRequestPromotedOngoing(true) // Android 16 : aussi dans la barre d'état
                .build(),
        )
    }

    @SuppressLint("MissingPermission") // vérifié par autorisee()
    fun avertir(contexte: Context, recharge: Recharge, maintenant: Long) {
        if (!autorisee(contexte)) return
        val gestionnaire = NotificationManagerCompat.from(contexte)
        gestionnaire.createNotificationChannel(
            NotificationChannel(CANAL, "Fin de recharge", NotificationManager.IMPORTANCE_HIGH),
        )
        val reste = recharge.minutesRestantes(maintenant)
        val titre = when (reste) {
            0 -> "La recharge est terminée"
            1 -> "Recharge terminée dans 1 minute"
            else -> "Recharge terminée dans $reste minutes"
        }
        gestionnaire.notify(
            NOTIFICATION,
            notification(contexte, CANAL)
                .setContentTitle(titre)
                .setContentText("${recharge.cible}\u00A0% à ${formaterHeure(recharge.fin)}. Pensez à libérer la borne.")
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build(),
        )
    }

    /** Base commune : visible en entier sur l'écran verrouillé, et ouvre l'application. */
    private fun notification(contexte: Context, canal: String) = NotificationCompat.Builder(contexte, canal)
        .setSmallIcon(R.drawable.ic_type2_tri)
        .setColor(contexte.getColor(R.color.rose))
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setContentIntent(
            PendingIntent.getActivity(
                contexte, 0, Intent(contexte, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            ),
        )

    private fun intention(contexte: Context): PendingIntent = PendingIntent.getBroadcast(
        contexte, 0, Intent(contexte, AlerteReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Reçoit l'alarme, 10 minutes avant la fin. */
class AlerteReceiver : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intent: Intent) {
        val memoire = Memoire(contexte)
        val recharge = memoire.recharge ?: return
        if (memoire.averti) return
        memoire.averti = true
        Alerte.avertir(contexte, recharge, System.currentTimeMillis())
    }
}

/** Android oublie alarmes et notifications quand le téléphone redémarre ou que l'application est mise à jour. */
class RedemarrageReceiver : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val memoire = Memoire(contexte)
        val recharge = memoire.recharge ?: return
        if (!memoire.averti) Alerte.programmer(contexte, recharge)
        Alerte.afficherSuivi(contexte, recharge, System.currentTimeMillis())
    }
}

fun notificationsADemander(contexte: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(contexte, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
