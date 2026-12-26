package be.recharge.e2008

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-rBE-w412dp-h892dp-xhdpi")
class PreferencesTest {
    @get:Rule val regle = createComposeRule()
    private val contexte = ApplicationProvider.getApplicationContext<Application>()
    private var preferences by mutableStateOf(Preferences())
    private var nouveaute by mutableStateOf<Version?>(null)
    private val appels = mutableListOf<String>()

    private fun ouvrir() = regle.setContent {
        RechargeTheme {
            EcranPreferences(
                preferences, false, nouveaute, Recherche.A_JOUR, { preferences = it }, { appels += "son" }, { appels += "test" },
                { appels += "batterie" }, { appels += "origine" }, { appels += "version" }, { appels += "fermer" },
            )
        }
    }

    private fun photo(nom: String) = regle.onRoot().captureRoboImage("build/captures/$nom.png")
    private fun attendre(ms: Long = 1000) { regle.waitForIdle(); regle.mainClock.advanceTimeBy(ms); regle.waitForIdle() }
    private fun cran(ligne: String, plus: Boolean, duree: Long = 50) {
        regle.onNodeWithContentDescription(ligne).performScrollTo().performTouchInput {
            val p = androidx.compose.ui.geometry.Offset(if (plus) width - 48f else width - 48f * 2 - 64f * 2 - 48f, centerY)
            down(p); advanceEventTime(duree); up()
        }
        attendre()
    }

    @Test fun `relues a l'identique, valeurs aberrantes ramenees dans les bornes`() {
        assertEquals(Preferences(), Preferences.lire(contexte))
        val p = Preferences(15, 5, sonnerFin = true, sonnerSurPrise = true).avecPrix(TypeRecharge.RUE_7, 45).avecPrix(TypeRecharge.PRISE_14A, 0)
        p.enregistrer(contexte)
        assertEquals(p, Preferences.lire(contexte))
        Preferences().enregistrer(contexte)
        assertEquals(Preferences(), Preferences.lire(contexte))
        contexte.getSharedPreferences("preferences", Context.MODE_PRIVATE).edit().putInt("avance", 900).putInt("prix_RUE_7", -5).commit()
        assertEquals(30, Preferences.lire(contexte).avance)
        assertEquals(0, Preferences.lire(contexte).centimes(TypeRecharge.RUE_7))
    }

    @Test fun `un prix ramene a l'origine suivra les prochaines versions`() {
        val p = Preferences().avecPrix(TypeRecharge.RUE_11, 45)
        assertEquals(0.45, p.prixKwh(TypeRecharge.RUE_11), 0.0)
        assertEquals(0.62, p.prixKwh(TypeRecharge.RUE_7), 0.0)
        assertEquals(Preferences(), p.avecPrix(TypeRecharge.RUE_11, 62))
        assertEquals("0\u00A0€", formaterCout(estimer(20, 80, TypeRecharge.RUE_11, 0.0).cout))
        assertEquals("0,05\u00A0€", formaterPrix(5))
    }

    @Test fun regler() {
        ouvrir()
        attendre()
        photo("20-preferences")
        cran("Avance, prise et rue", plus = true)
        assertEquals(15, preferences.avance)
        cran("Avance, prise et rue", plus = false)
        cran("Avance, prise et rue", plus = false)
        cran("Avance, prise et rue", plus = false) // déjà au minimum
        assertEquals(5, preferences.avance)
        cran("Avance, borne rapide", plus = true)
        assertEquals(15, preferences.avanceRapide)
        regle.onNodeWithText("Sonner aussi à la fin").assertIsOff().performClick().assertIsOn()
        regle.onNodeWithText("Sonner sur prise renforcée").performClick()
        assertTrue(preferences.sonnerFin && preferences.sonnerSurPrise)
        for (l in listOf("Son et vibration", "Tester l'alerte", "Restrictions de batterie", "Origine des chiffres")) {
            regle.onNodeWithText(l).performScrollTo().performClick()
        }
        regle.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").performScrollTo().performClick()
        assertEquals(listOf("son", "test", "batterie", "origine", "version"), appels)
        attendre()
        photo("21-preferences-bas")
    }

    /** Un appui long défile, puis le doigt qui se lève n'ajoute pas un cran de plus. */
    @Test fun prixMaintenu() {
        ouvrir()
        cran("7,4 kW", plus = false)
        assertEquals(61, preferences.centimes(TypeRecharge.RUE_7))
        cran("7,4 kW", plus = false, duree = 1100) // 400 ms, puis un cran toutes les 70 ms
        val apres = preferences.centimes(TypeRecharge.RUE_7)
        assertTrue("$apres", apres in 47..53)
        attendre(2000)
        assertEquals(apres, preferences.centimes(TypeRecharge.RUE_7))
        regle.onNodeWithContentDescription("50 kW").performSemanticsAction(SemanticsActions.SetProgress) { it(500f) }
        assertEquals(200, preferences.centimes(TypeRecharge.RAPIDE_50))
        regle.onNode(hasContentDescription("50 kW") and hasStateDescription("2,00\u00A0€")).assertExists()
    }

    @Test fun remettreParDefautPuisAnnuler() {
        val reglees = Preferences(avance = 20).avecPrix(TypeRecharge.RAPIDE_100, 59)
        ouvrir()
        regle.onNodeWithText("Tout est par défaut").performScrollTo().assertIsDisplayed()
        preferences = reglees
        regle.onNodeWithText("Tout remettre par défaut").performClick()
        assertEquals(Preferences(), preferences)
        regle.onNodeWithText("Annuler la remise par défaut").performClick()
        assertEquals(reglees, preferences)
        regle.onNodeWithText("Tout remettre par défaut").performClick()
        attendre(11_000)
        regle.onNodeWithText("Tout est par défaut").assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-rBE-w360dp-h640dp-xhdpi", fontScale = 1.3f)
    fun petitEcranGrandsCaracteres() {
        nouveaute = Version(99, "3.9")
        preferences = Preferences().avecPrix(TypeRecharge.PRISE_14A, 30)
        ouvrir()
        attendre()
        photo("22-preferences-petit")
        regle.onNodeWithText("Prise renforcée", useUnmergedTree = true).performScrollTo()
        regle.onNodeWithText("Tout remettre par défaut").performScrollTo()
        attendre()
        photo("23-preferences-petit-bas")
        regle.onNodeWithText("Installer la 3.9", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test @Config(qualifiers = "fr-rBE-w892dp-h412dp-land-xhdpi")
    fun paysage() { ouvrir(); attendre(); photo("24-preferences-paysage") }
}
