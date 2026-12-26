package be.recharge.e2008

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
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

    private fun titre() = notifications.allNotifications.single().extras.getString(Notification.EXTRA_TITLE)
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

    @Test fun `la notification annonce le temps restant reel`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        Alerte.avertir(contexte, r, r.alerte)
        assertEquals("Recharge terminée dans 10 minutes", titre())
        assertEquals("80\u00A0% à 19:52. Pensez à libérer la borne.", notifications.allNotifications.single().extras.getString(Notification.EXTRA_TEXT))
        Alerte.avertir(contexte, r, r.fin - 4 * MINUTE)
        assertEquals("Recharge terminée dans 4 minutes", titre())
        Alerte.avertir(contexte, r, r.fin + MINUTE)
        assertEquals("La recharge est terminée", titre())
    }

    @Test fun `une seule notification par recharge, aucune une fois arretee`() {
        memoire.recharge = Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis())
        recevoirAlarme()
        assertEquals(1, notifications.size())
        contexte.getSystemService(NotificationManager::class.java).cancelAll()
        recevoirAlarme()
        assertEquals(0, notifications.size())
        memoire.recharge = null
        recevoirAlarme()
        assertEquals(0, notifications.size())
    }

    @Test fun `sans autorisation, pas de notification ni de plantage`() {
        shadowOf(contexte).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        notifications.setNotificationsEnabled(false)
        Alerte.avertir(contexte, Recharge.lancer(20, 80, TypeRecharge.RUE_11, 0), 0)
        assertEquals(0, notifications.size())
    }

    @Test fun `temps restant pendant toute la charge`() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, instant(16, 42))
        Alerte.afficherSuivi(contexte, r, r.debut)
        val n = notifications.allNotifications.single()
        assertEquals("Fin à 19:52", titre())
        assertEquals("Charge jusqu'à 80\u00A0%", n.extras.getString(Notification.EXTRA_TEXT))
        assertEquals(r.fin, n.`when`)
        assertTrue(n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertTrue(n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN))
        assertEquals(190 * MINUTE, n.timeoutAfter) // disparaît d'elle-même à la fin
        assertEquals(Notification.VISIBILITY_PUBLIC, n.visibility)
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        val canal = contexte.getSystemService(NotificationManager::class.java).getNotificationChannel(n.channelId)
        assertNull(canal.sound)

        // L'alerte s'ajoute, puis tout disparaît quand on arrête
        Alerte.avertir(contexte, r, r.alerte)
        assertEquals(2, notifications.size())
        Alerte.annuler(contexte)
        assertEquals(0, notifications.size())

        Alerte.afficherSuivi(contexte, r, r.fin)
        assertEquals(0, notifications.size())
    }

    @Test fun `le temps restant revient apres un redemarrage, meme si l'alerte est passee`() {
        memoire.recharge = Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis())
        memoire.averti = true
        RedemarrageReceiver().onReceive(contexte, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(1, notifications.size())
        assertTrue(alarmes.scheduledAlarms.isEmpty())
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
        memoire.averti = true
        RedemarrageReceiver().onReceive(contexte, Intent(Intent.ACTION_BOOT_COMPLETED))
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
