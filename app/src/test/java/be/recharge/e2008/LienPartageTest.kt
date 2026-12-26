package be.recharge.e2008

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LienPartageTest {
    private val contexte = ApplicationProvider.getApplicationContext<Application>()
    private val memoire = Memoire(contexte)
    private val alarmes = shadowOf(contexte.getSystemService(AlarmManager::class.java))
    private val maintenant = System.currentTimeMillis() / 1000 * 1000
    private val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, maintenant)

    private fun lien(depart: Any = 20, cible: Any = 80, type: String = "RUE_11", debut: Any = maintenant / 1000, minutes: Any = 190) =
        "https://fleggg.github.io/recharge/#$depart-$cible-$type-$debut-$minutes"

    private fun vue(adresse: String) =
        Intent(Intent.ACTION_VIEW, Uri.parse(adresse)).setClass(contexte, MainActivity::class.java)

    @Before fun preparer() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        shadowOf(contexte).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test fun `aller-retour pour toutes les bornes`() {
        for (type in TypeRecharge.entries) {
            val depart = Recharge.lancer(12, 95, type, maintenant)
            assertEquals(depart, LienPartage.lire(LienPartage.ecrire(depart), maintenant))
        }
        assertEquals(lien(), LienPartage.ecrire(r))
    }

    @Test fun `le bouton de la page web donne la meme recharge`() {
        assertEquals(r, LienPartage.lire(lien().replace("https://fleggg.github.io/recharge/", "recharge://chrono"), maintenant))
    }

    @Test fun `tout lien douteux est ignore`() {
        val douteux = listOf(
            null, "", "https://fleggg.github.io/recharge/", "https://fleggg.github.io/recharge/#", lien() + "-1",
            lien(depart = -5), lien(depart = 100, cible = 100), lien(depart = 80, cible = 80), lien(cible = 101), lien(depart = "vingt"),
            lien(type = "RUE_99"), lien(debut = "abc"), lien(debut = Long.MAX_VALUE), lien(minutes = 0), lien(minutes = 1441),
            lien(debut = maintenant / 1000 + 2 * 3600), lien(debut = maintenant / 1000 - 24 * 3600),
        )
        for (l in douteux) assertNull("$l", LienPartage.lire(l, maintenant))
    }

    @Test fun `la recharge lancee en dernier l'emporte`() {
        assertTrue(LienPartage.remplace(r, null))
        assertFalse(LienPartage.remplace(r, r))
        assertFalse(LienPartage.remplace(r, r.copy(debut = r.debut + 640))) // son propre lien, arrondi à la seconde
        assertFalse(LienPartage.remplace(r.copy(debut = r.debut - 60_000), r))
        assertTrue(LienPartage.remplace(r.copy(debut = r.debut + 60_000), r))
        // Même départ, autre cible : elle a été changée en cours de charge, le lien touché l'emporte
        assertTrue(LienPartage.remplace(r.viser(100, maintenant), r))
        assertTrue(LienPartage.remplace(r, r.copy(debut = r.debut + 640).viser(100, maintenant)))
    }

    @Test fun `ouvrir le lien lance le chrono et programme l'alerte`() {
        val ecran = Robolectric.buildActivity(MainActivity::class.java, vue(LienPartage.ecrire(r))).setup()
        assertEquals(r, memoire.recharge)
        assertEquals(r.alerte(), alarmes.scheduledAlarms.single().triggerAtMs)

        // Un lien plus ancien arrive pendant la charge : ignoré
        ecran.newIntent(vue(lien(depart = 5, debut = maintenant / 1000 - 600)))
        assertEquals(r, memoire.recharge)
        // Un plus récent : il remplace, avec une seule alarme
        val suivante = Recharge.lancer(30, 90, TypeRecharge.RAPIDE_50, maintenant + 5000)
        ecran.newIntent(vue(LienPartage.ecrire(suivante)))
        assertEquals(suivante, memoire.recharge)
        assertEquals(suivante.alerte(), alarmes.scheduledAlarms.single().triggerAtMs)
    }

    @Test fun `lien ouvert apres la fin, pas d'alerte`() {
        Robolectric.buildActivity(MainActivity::class.java, vue(lien(debut = maintenant / 1000 - 200 * 60))).setup()
        assertEquals(80, memoire.recharge!!.cible)
        assertTrue(alarmes.scheduledAlarms.isEmpty())
    }

    @Test fun `revenir par l'historique ne relance pas une recharge arretee`() {
        Robolectric.buildActivity(
            MainActivity::class.java, vue(LienPartage.ecrire(r)).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY),
        ).setup()
        assertNull(memoire.recharge)
    }

    @Test fun `ouvrir l'application normalement ne lance rien`() {
        Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup()
        assertNull(memoire.recharge)
    }
}
