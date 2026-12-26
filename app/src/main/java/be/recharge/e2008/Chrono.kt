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
private const val OUBLI_HEURES = 12

/** Une recharge en cours. Les instants sont en millisecondes Unix. */
data class Recharge(val depart: Int, val cible: Int, val type: TypeRecharge, val debut: Long, val fin: Long) {

    /** 10 minutes avant la fin, ou à la fin si la recharge est plus courte que ça. */
    val alerte: Long = if (fin - debut > AVANCE_ALERTE_MINUTES * MINUTE) fin - AVANCE_ALERTE_MINUTES * MINUTE else fin

    /** Une recharge finie depuis plus longtemps n'intéresse plus personne. */
    val oubli: Long = fin + OUBLI_HEURES * 60 * MINUTE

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
 * Ce que le téléphone affiche hors de l'application, dans une seule notification : le temps restant
 * pendant toute la charge, l'alerte 10 minutes avant la fin, puis « Charge finie ». Android s'en charge
 * même si l'application est fermée.
 */
object Alerte {
    private const val CANAL = "fin-de-recharge"
    private const val CANAL_SUIVI = "recharge-en-cours"
    private const val NOTIFICATION = 1

    /** Un seul réveil à la fois : l'alerte, puis la fin une fois qu'on a [averti]. */
    fun programmer(contexte: Context, recharge: Recharge, averti: Boolean = false) {
        val alarmes = contexte.getSystemService(AlarmManager::class.java)
        val instant = if (averti) recharge.fin else recharge.alerte
        val exacte = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmes.canScheduleExactAlarms()
        if (exacte) {
            alarmes.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instant, intention(contexte))
        } else {
            alarmes.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instant, intention(contexte))
        }
    }

    fun annuler(contexte: Context) {
        contexte.getSystemService(AlarmManager::class.java).cancel(intention(contexte))
        NotificationManagerCompat.from(contexte).cancel(NOTIFICATION)
    }

    fun autorisee(contexte: Context): Boolean {
        val gestionnaire = NotificationManagerCompat.from(contexte)
        return gestionnaire.areNotificationsEnabled() &&
            gestionnaire.getNotificationChannel(CANAL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    /**
     * Affiche la notification, ou remplace celle qui y est déjà. Elle ne fait du bruit que pour [sonner].
     *
     * Le compte à rebours est tenu par Android et l'application ne tourne pas : le reste du texte doit
     * donc rester vrai jusqu'au changement suivant, sans durée ni « demain ».
     */
    @SuppressLint("MissingPermission") // vérifié par areNotificationsEnabled()
    fun afficher(contexte: Context, recharge: Recharge, maintenant: Long, sonner: Boolean = false) {
        val gestionnaire = NotificationManagerCompat.from(contexte)
        if (!gestionnaire.areNotificationsEnabled()) return
        val canal = if (sonner && autorisee(contexte)) canalAlerte() else canalSuivi()
        gestionnaire.createNotificationChannel(canal)

        val finie = maintenant >= recharge.fin
        val heure = formaterHeure(recharge.fin)
        // Court : Android coupe un texte plus long sur l'écran verrouillé.
        val consigne = if (recharge.type == TypeRecharge.PRISE_14A) "" else ". Libérez la borne."
        val texte = when {
            finie -> "${recharge.cible}\u00A0% à $heure$consigne"
            maintenant >= recharge.alerte -> "Bientôt ${recharge.cible}\u00A0%$consigne"
            else -> "Charge jusqu'à ${recharge.cible}\u00A0%"
        }
        val notification = NotificationCompat.Builder(contexte, canal.id)
            .setSmallIcon(R.drawable.ic_type2_tri)
            .setColor(contexte.getColor(R.color.rose))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // en entier sur l'écran verrouillé
            .setContentIntent(
                PendingIntent.getActivity(
                    contexte, 0, Intent(contexte, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                ),
            )
            .setContentTitle(if (finie) "Charge finie" else "Fin à $heure")
            .setContentText(texte)
            .setCategory(if (sonner || finie) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_PROGRESS)
            .setOnlyAlertOnce(!sonner)
        if (finie) {
            // Une durée est obligatoire : sans elle, Android 13 et avant gardent celle du compte à rebours.
            notification.setAutoCancel(true).setTimeoutAfter((recharge.oubli - maintenant).coerceAtLeast(MINUTE))
        } else {
            notification
                .setWhen(recharge.fin)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                // Secours si le réveil de la fin tarde. La minute en plus évite d'effacer « Charge finie ».
                .setTimeoutAfter(recharge.fin + MINUTE - maintenant)
                .setOngoing(true)
                .setRequestPromotedOngoing(true) // Android 16 : aussi dans la barre d'état
        }
        gestionnaire.notify(NOTIFICATION, notification.build())
    }

    /** Le compte à rebours devient « Charge finie », sans bruit. S'il a été effacé à la main, rien ne revient. */
    fun terminer(contexte: Context, recharge: Recharge, maintenant: Long) {
        val affichees = contexte.getSystemService(NotificationManager::class.java).activeNotifications
        if (affichees.any { it.id == NOTIFICATION }) afficher(contexte, recharge, maintenant)
    }

    private fun canalAlerte() = NotificationChannel(CANAL, "Fin de recharge", NotificationManager.IMPORTANCE_HIGH)

    /** Importance normale mais sans son : une notification « silencieuse » est souvent masquée sur l'écran verrouillé. */
    private fun canalSuivi() =
        NotificationChannel(CANAL_SUIVI, "Recharge en cours", NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

    private fun intention(contexte: Context): PendingIntent = PendingIntent.getBroadcast(
        contexte, 0, Intent(contexte, AlerteReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Reçoit l'alarme deux fois : 10 minutes avant la fin, puis à la fin. */
class AlerteReceiver : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intent: Intent) {
        val memoire = Memoire(contexte)
        val recharge = memoire.recharge ?: return
        val maintenant = System.currentTimeMillis()
        if (memoire.averti) {
            if (maintenant >= recharge.fin) Alerte.terminer(contexte, recharge, maintenant)
            return
        }
        memoire.averti = true
        Alerte.afficher(contexte, recharge, maintenant, sonner = true)
        if (maintenant < recharge.fin) Alerte.programmer(contexte, recharge, averti = true)
    }
}

/** Android oublie alarmes et notifications quand le téléphone redémarre ou que l'application est mise à jour. */
class RedemarrageReceiver : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val memoire = Memoire(contexte)
        val recharge = memoire.recharge ?: return
        val maintenant = System.currentTimeMillis()
        if (maintenant >= recharge.oubli) return
        val enCharge = maintenant < recharge.fin
        if (enCharge) Alerte.afficher(contexte, recharge, maintenant)
        if (enCharge || !memoire.averti) Alerte.programmer(contexte, recharge, memoire.averti)
    }
}

fun notificationsADemander(contexte: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(contexte, Manifest.permission.POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED
