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

    /** [avance] minutes avant la fin, ou à la fin si la recharge est plus courte que ça. */
    fun alerte(avance: Int = AVANCE_ALERTE_MINUTES): Long = if (fin - debut > avance * MINUTE) fin - avance * MINUTE else fin

    /** Une recharge finie depuis plus longtemps n'intéresse plus personne. */
    val oubli: Long = fin + OUBLI_HEURES * 60 * MINUTE

    fun minutesRestantes(maintenant: Long): Int = ceil((fin - maintenant) / MINUTE.toDouble()).toInt().coerceAtLeast(0)

    /** Niveau estimé de la batterie, en suivant la courbe de la voiture. */
    fun niveau(maintenant: Long): Int {
        if (maintenant >= fin) return cible
        val cumul = minutesCumulees(depart, cible, type)
        // La minute que peut ajouter [viser] retarde la fin, elle ne ralentit pas la charge.
        val duree = minOf(fin - debut, estimer(depart, cible, type).minutes * MINUTE)
        val avancement = ((maintenant - debut).toDouble() / duree).coerceIn(0.0, 1.0)
        return (depart + cumul.indexOfLast { it <= avancement * cumul.last() }).coerceAtMost(cible - 1)
    }

    /**
     * La même recharge avec une autre cible, comme si elle avait été choisie au départ. L'arrondi des durées
     * ne doit pas la déclarer finie : il reste toujours au moins une minute.
     */
    fun viser(cible: Int, maintenant: Long): Recharge {
        val ecoulees = ceil((maintenant - debut) / MINUTE.toDouble()).toInt()
        return copy(cible = cible, fin = debut + maxOf(estimer(depart, cible, type).minutes, ecoulees + 1) * MINUTE)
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
 * pendant toute la charge, l'alerte un peu avant la fin, puis « Charge finie ». Android s'en charge
 * même si l'application est fermée. Le moment et le bruit dépendent des [Preferences].
 */
object Alerte {
    const val CANAL = "alerte"
    private const val CANAL_SUIVI = "recharge-en-cours"
    private const val NOTIFICATION = 1
    private const val NOTIFICATION_TEST = 2

    /** Un seul réveil à la fois : l'alerte, puis la fin une fois qu'on a [averti]. */
    fun programmer(contexte: Context, recharge: Recharge, averti: Boolean = false) {
        val alarmes = contexte.getSystemService(AlarmManager::class.java)
        val instant = if (averti) recharge.fin else Preferences.lire(contexte).alerte(recharge)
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
        preparer(contexte)

        val finie = maintenant >= recharge.fin
        val heure = formaterHeure(recharge.fin)
        // Court : Android coupe un texte plus long sur l'écran verrouillé.
        val consigne = if (recharge.type == TypeRecharge.PRISE_14A) "" else ". Libérez la borne."
        val texte = when {
            finie -> "${recharge.cible}\u00A0% à $heure$consigne"
            maintenant >= Preferences.lire(contexte).alerte(recharge) -> "Bientôt ${recharge.cible}\u00A0%$consigne"
            else -> "Charge jusqu'à ${recharge.cible}\u00A0%"
        }
        val notification = notification(contexte, if (sonner && autorisee(contexte)) CANAL else CANAL_SUIVI)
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

    /** Met à jour la notification sans bruit. Si elle a été effacée à la main, rien ne revient. */
    fun actualiser(contexte: Context, recharge: Recharge, maintenant: Long) {
        val affichees = contexte.getSystemService(NotificationManager::class.java).activeNotifications
        if (affichees.any { it.id == NOTIFICATION }) afficher(contexte, recharge, maintenant)
    }

    /** Pour entendre et sentir l'alerte sans attendre une recharge. */
    @SuppressLint("MissingPermission") // vérifié par autorisee()
    fun tester(contexte: Context) {
        if (!autorisee(contexte)) return
        preparer(contexte)
        NotificationManagerCompat.from(contexte).notify(
            NOTIFICATION_TEST,
            notification(contexte, CANAL)
                .setContentTitle("Test de l'alerte")
                .setContentText("Elle arrivera comme ceci.")
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setAutoCancel(true)
                .setTimeoutAfter(MINUTE)
                .build(),
        )
    }

    /**
     * Crée les deux catégories que montre Android. Il fige le son et la vibration à la création, pour laisser
     * la main à l'utilisateur : les changer ici demande un nouvel identifiant. « fin-de-recharge » ne vibrait
     * pas, « alerte » l'a remplacée en 3.8.
     */
    fun preparer(contexte: Context) {
        val gestionnaire = NotificationManagerCompat.from(contexte)
        gestionnaire.deleteNotificationChannel("fin-de-recharge")
        gestionnaire.createNotificationChannel(
            NotificationChannel(CANAL, "Alerte", NotificationManager.IMPORTANCE_HIGH).apply { enableVibration(true) },
        )
        gestionnaire.createNotificationChannel(
            // Importance normale mais sans son : une notification « silencieuse » est souvent masquée
            // sur l'écran verrouillé.
            NotificationChannel(CANAL_SUIVI, "Recharge en cours", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            },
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

/** Reçoit l'alarme deux fois : un peu avant la fin, puis à la fin. */
class AlerteReceiver : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intent: Intent) {
        val memoire = Memoire(contexte)
        val recharge = memoire.recharge ?: return
        val maintenant = System.currentTimeMillis()
        val premiere = !memoire.averti
        if (!premiere && maintenant < recharge.fin) return
        memoire.averti = true
        val preferences = Preferences.lire(contexte)
        if (preferences.sonne(recharge.type) && (premiere || preferences.sonnerFin)) {
            Alerte.afficher(contexte, recharge, maintenant, sonner = true)
        } else {
            Alerte.actualiser(contexte, recharge, maintenant)
        }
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
