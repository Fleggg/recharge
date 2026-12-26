package be.recharge.e2008

import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** L'application entière, d'un écran à l'autre. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rBE-w412dp-h892dp-xhdpi")
class NavigationTest {
    // Pas de createAndroidComposeRule : il se bloque dès que l'activité reçoit un autre lien.
    @get:Rule val regle = createEmptyComposeRule()
    private val controle by lazy { Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_MAIN)).setup() }
    private val ecran get() = controle.get()

    @Before fun ouvrir() { controle }

    private fun regler(nom: String, valeur: Float) =
        regle.onNodeWithContentDescription(nom).performSemanticsAction(SemanticsActions.SetProgress) { it(valeur) }

    @Test fun `un tour dans les preferences ne perd rien de ce qui etait regle`() {
        regler("Batterie actuelle", 37f)
        regle.onNodeWithContentDescription("Préférences").performClick()
        regler("11 ou 22 kW", 40f)
        regler("Avance, prise et rue", 20f)
        regle.runOnUiThread { ecran.onBackPressedDispatcher.onBackPressed() }
        regle.onNodeWithText("25\u00A0kWh, environ 10\u00A0€").assertIsDisplayed() // de 37 à 80 %, à 0,40 €
        assertEquals(false, ecran.isFinishing)
        assertEquals(Preferences(avance = 20).avecPrix(TypeRecharge.RUE_11, 40), Preferences.lire(ecran))
    }

    @Test fun `un lien recu passe devant les preferences`() {
        regle.onNodeWithContentDescription("Préférences").performClick()
        regle.onNodeWithText("Préférences").assertIsDisplayed()
        val lien = LienPartage.ecrire(Recharge.lancer(20, 80, TypeRecharge.RUE_11, System.currentTimeMillis()))
        regle.runOnUiThread { controle.newIntent(Intent(Intent.ACTION_VIEW, Uri.parse(lien))) }
        regle.onNodeWithText("Partager l'heure de fin").assertIsDisplayed()
    }

    @Test fun `les lignes qui menent aux reglages d'Android`() {
        regle.onNodeWithContentDescription("Préférences").performClick()
        fun toucher(ligne: String): Intent {
            regle.onNodeWithText(ligne).performScrollTo().performClick()
            regle.waitForIdle()
            return shadowOf(ecran).nextStartedActivity
        }
        toucher("Son et vibration").run {
            assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, action)
            assertEquals("alerte", getStringExtra(Settings.EXTRA_CHANNEL_ID))
        }
        assertEquals("package:be.recharge.e2008", toucher("Restrictions de batterie").dataString)
        assertEquals("https://github.com/Fleggg/recharge#origine-des-donn%C3%A9es", toucher("Origine des chiffres").dataString)
        shadowOf(ecran.getSystemService(PowerManager::class.java)).setIgnoringBatteryOptimizations(ecran.packageName, true)
        regle.runOnUiThread { controle.pause().resume() }
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, toucher("Restrictions de batterie").action)
    }
}
