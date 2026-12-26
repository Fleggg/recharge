package be.recharge.e2008

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ChronoTest {
    private val contexte = ApplicationProvider.getApplicationContext<Application>()
    private val memoire = Memoire(contexte)
    private val alarmes = shadowOf(contexte.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(contexte.getSystemService(NotificationManager::class.java))

    private fun instant(h: Int, m: Int) =
        LocalDateTime.of(2026, 12, 26, h, m).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun affichee() = notifications.allNotifications.single()
    private fun titre() = affichee().extras.getString(Notification.EXTRA_TITLE)
    private fun texte() = affichee().extras.getString(Notification.EXTRA_TEXT)
    private fun canal() = contexte.getSystemService(NotificationManager::class.java).getNotificationChannel(affichee().channelId)
    private fun ouvrir() = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup()
    private fun recevoirAlarme() = AlerteReceiver().onReceive(contexte, Intent())

    @Before fun preparer() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(contexte).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test fun `alerte dix minutes avant la fin`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        assertEquals(instant(19, 52), r.fin)
        assertEquals(instant(19, 42), r.alerte)
        Alerte.programmer(contexte, r)
        val alarme = alarmes.scheduledAlarms.single()
        assertEquals(r.alerte, alarme.triggerAtMs)
        assertEquals(AlarmManager.RTC_WAKEUP, alarme.type)
        assertTrue(alarme.isAllowWhileIdle)
    }

    @Test fun `recharge trop courte, alerte a la fin`() {
        val r = Recharge.lancer(50, 60, TypeRecharge.RAPIDE_100, instant(12, 0))
        assertTrue(r.fin - r.debut <= 10 * MINUTE)
        assertEquals(r.fin, r.alerte)
    }

    @Test fun `une seule notification, du lancement a la fin`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        Alerte.afficher(contexte, r, r.debut)
        assertEquals("Fin à 19:52" to "Charge jusqu'à 80\u00A0%", titre() to texte())
        assertNull(canal().sound)

        // L'alerte prend sa place, sonne et garde le compte à rebours
        Alerte.afficher(contexte, r, r.alerte, sonner = true)
        assertEquals("Fin à 19:52" to "Bientôt 80\u00A0%. Libérez la borne.", titre() to texte())
        assertEquals(NotificationManager.IMPORTANCE_HIGH, canal().importance)
        assertEquals(0, affichee().flags and Notification.FLAG_ONLY_ALERT_ONCE)
        assertTrue(affichee().extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(r.fin, affichee().`when`)

        // La fin aussi, sans bruit, et on peut l'effacer
        Alerte.terminer(contexte, r, r.fin)
        assertEquals("Charge finie" to "80\u00A0% à 19:52. Libérez la borne.", titre() to texte())
        assertNull(canal().sound)
        assertFalse(affichee().extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(0, affichee().flags and Notification.FLAG_ONGOING_EVENT)
        assertEquals(12 * 60 * MINUTE, affichee().timeoutAfter)
    }

    @Test fun `alerte effacee a la main, la fin ne revient pas`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        Alerte.afficher(contexte, r, r.alerte, sonner = true)
        contexte.getSystemService(NotificationManager::class.java).cancelAll()
        Alerte.terminer(contexte, r, r.fin)
        assertEquals(0, notifications.size())
    }

    @Test fun `sur une prise, pas de borne a liberer`() {
        val r = Recharge.lancer(60, 80, TypeRecharge.PRISE_14A, instant(16, 0))
        Alerte.afficher(contexte, r, r.alerte, sonner = true)
        assertEquals("Bientôt 80\u00A0%", texte())
        Alerte.terminer(contexte, r, r.fin)
        assertEquals("80\u00A0% à ${formaterHeure(r.fin)}", texte())
    }

    @Test fun `le titre reste vrai apres minuit`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(22, 0))
        Alerte.afficher(contexte, r, r.debut)
        assertEquals("Fin à 01:10", titre())
    }

    @Test fun `l'alarme sonne une fois, puis attend la fin`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis() - 185 * MINUTE)
        memoire.recharge = r
        recevoirAlarme()
        assertEquals("fin-de-recharge", affichee().channelId)
        assertEquals(r.fin, alarmes.scheduledAlarms.single().triggerAtMs)
        // Un réveil en double ne change rien
        val avant = affichee()
        recevoirAlarme()
        assertSame(avant, affichee())
        // La fin arrive
        memoire.recharge = r.copy(debut = r.debut - 10 * MINUTE, fin = r.fin - 10 * MINUTE)
        memoire.averti = true
        recevoirAlarme()
        assertEquals("Charge finie", titre())
        assertEquals("recharge-en-cours", affichee().channelId)
        // Une recharge arrêtée ne dit plus rien
        Alerte.annuler(contexte)
        memoire.recharge = null
        recevoirAlarme()
        assertEquals(0, notifications.size())
    }

    @Test fun `recharge courte, la fin sonne`() {
        memoire.recharge = Recharge.lancer(50, 60, TypeRecharge.RAPIDE_100, System.currentTimeMillis() - 10 * MINUTE)
        recevoirAlarme()
        assertEquals("Charge finie", titre())
        assertEquals("fin-de-recharge", affichee().channelId)
        assertTrue(alarmes.scheduledAlarms.isEmpty())
    }

    @Test fun `sans autorisation, pas de notification ni de plantage`() {
        shadowOf(contexte).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifications.setNotificationsEnabled(false)
        Alerte.afficher(contexte, Recharge.lancer(20, 80, TypeRecharge.RUE_11, 0), 0, sonner = true)
        assertEquals(0, notifications.size())
    }

    @Test fun `temps restant pendant toute la charge`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        Alerte.afficher(contexte, r, r.debut)
        val n = affichee()
        assertEquals("Fin à 19:52", titre())
        assertEquals("Charge jusqu'à 80\u00A0%", texte())
        assertEquals(r.fin, n.`when`)
        assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(191 * MINUTE, n.timeoutAfter) // disparaît d'elle-même si le réveil de la fin tarde
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        Alerte.annuler(contexte)
        assertEquals(0, notifications.size())
    }

    @Test fun `le temps restant revient apres un redemarrage, meme si l'alerte est passee`() {
        memoire.recharge = Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis())
        memoire.averti = true
        RedemarrageReceiver().onReceive(contexte, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, notifications.size())
        assertEquals(memoire.recharge!!.fin, alarmes.scheduledAlarms.single().triggerAtMs) // il ne reste que la fin
    }

    @Test fun `apres un redemarrage, une recharge finie ne revient pas`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis() - 4 * 60 * MINUTE)
        val redemarrer = { RedemarrageReceiver().onReceive(contexte, Intent(Intent.ACTION_BOOT_COMPLETED)) }
        memoire.recharge = r
        memoire.averti = true
        redemarrer()
        assertTrue(alarmes.scheduledAlarms.isEmpty())
        // Téléphone éteint pendant l'alerte : elle est due, sauf si c'est trop vieux
        memoire.averti = false
        redemarrer()
        assertEquals(1, alarmes.scheduledAlarms.size)
        Alerte.annuler(contexte)
        memoire.recharge = r.copy(debut = r.debut - 12 * 60 * MINUTE, fin = r.fin - 12 * 60 * MINUTE)
        redemarrer()
        assertTrue(alarmes.scheduledAlarms.isEmpty())
        assertEquals(0, notifications.size())
    }

    @Test fun `retour au reglage douze heures apres la fin`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis())
        fun finieDepuis(heures: Int) = r.copy(debut = r.debut - r.fin + r.debut - heures * 60 * MINUTE, fin = r.debut - heures * 60 * MINUTE)
        memoire.recharge = finieDepuis(11)
        ouvrir()
        assertEquals(finieDepuis(11), memoire.recharge)
        memoire.recharge = finieDepuis(13)
        ouvrir()
        assertNull(memoire.recharge)
    }

    @Test fun `message a partager`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        assertEquals(
            "e-2008 prête à 19:52, chargée à 80\u00A0%.\nPour recevoir l'alerte aussi : ${LienPartage.ecrire(r)}",
            messagePartage(instant(17, 0), r),
        )
        val nuit = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(22, 0)) // un samedi
        assertTrue(messagePartage(instant(22, 5), nuit).startsWith("e-2008 prête dimanche à 01:10, chargée à 80\u00A0%."))
    }

    @Test fun `l'alarme est reposee apres un redemarrage`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_7, System.currentTimeMillis())
        memoire.recharge = r
        RedemarrageReceiver().onReceive(contexte, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(r.alerte, alarmes.scheduledAlarms.single().triggerAtMs)
        Alerte.annuler(contexte)
        assertTrue(alarmes.scheduledAlarms.isEmpty())
    }

    @Test fun `la recharge est relue a l'identique`() {
        assertNull(memoire.recharge)
        val r = Recharge.lancer(12, 95, TypeRecharge.RAPIDE_50, instant(9, 7))
        memoire.averti = true
        memoire.recharge = r
        assertEquals(r, Memoire(contexte).recharge)
        assertTrue(!memoire.averti)
    }

    @Test fun `niveau estime pendant la recharge`() {
        val lente = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(10, 0))
        assertEquals(20, lente.niveau(lente.debut))
        assertEquals(50, lente.niveau((lente.debut + lente.fin) / 2))
        assertEquals(80, lente.niveau(lente.fin + MINUTE))
        // En rapide, la moitié du temps donne nettement plus que la moitié de la charge
        val rapide = Recharge.lancer(10, 100, TypeRecharge.RAPIDE_100, instant(10, 0))
        assertTrue(rapide.niveau((rapide.debut + rapide.fin) / 2) > 70)
    }

    @Test fun `textes du chrono`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(22, 0))
        val v = vueEnCours(r, instant(22, 29))
        assertEquals("2\u00A0h\u00A041", v.valeur)
        assertEquals("Fin demain à 01:10", v.avantHeure + " " + v.heure)
        assertEquals("Fin à", vueEnCours(r, instant(22, 0) + 150 * MINUTE).avantHeure)
        val finie = vueEnCours(r, r.fin)
        assertEquals("Recharge terminée", finie.etat)
        assertEquals("80\u00A0%", finie.valeur)
        assertEquals("Depuis 01:10", finie.avantHeure + " " + finie.heure)
    }
}
