package be.recharge.e2008

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDateTime
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-rBE-w412dp-h892dp-xhdpi")
class EcranTest {
    @get:Rule val regle = createComposeRule()
    private val depart0 = LocalDateTime.of(2026, 12, 26, 16, 42).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private var maintenant = depart0
    private var recharge by mutableStateOf<Recharge?>(null)
    private var retenus: Reglages? = null
    private val partages = mutableListOf<Recharge>()
    private var telechargee: Version? = null
    private var preferences = Preferences()
    private var visees = 0
    private var engrenage = 0

    private fun ouvrir(depart: Int = 20, reglages: Reglages = Reglages(), alerteAutorisee: Boolean = true, nouveaute: Version? = null) = regle.setContent {
        RechargeTheme {
            EcranRecharge(
                reglages, recharge, preferences, alerteAutorisee, { retenus = it }, { recharge = it }, { recharge = null }, { recharge = it },
                { recharge = it; visees++ }, { partages += it }, {}, { engrenage++ }, nouveaute, { telechargee = it }, depart, { maintenant },
            )
        }
    }

    private fun photo(nom: String) = regle.onRoot().captureRoboImage("build/captures/$nom.png")
    private fun attendre(ms: Long = 3000) { regle.mainClock.advanceTimeBy(ms); regle.waitForIdle() }

    @Test fun parcoursComplet() {
        ouvrir()
        attendre()
        regle.onNodeWithText("Fin à 19:52").assertIsDisplayed()
        regle.onNodeWithText("35\u00A0kWh, environ 21\u00A0€").assertIsDisplayed()
        photo("1-reglage-rue")

        regle.onNodeWithText("J'ai lancé la recharge !").performClick()
        maintenant = depart0 + 74 * MINUTE
        attendre()
        assertEquals(depart0 + 190 * MINUTE, recharge!!.fin)
        regle.onNodeWithText("1\u00A0h\u00A056").assertIsDisplayed()
        photo("3-chrono")

        maintenant = recharge!!.fin + 3 * MINUTE
        attendre()
        regle.onNodeWithText("Recharge terminée").assertIsDisplayed()
        photo("4-terminee")
        regle.onNodeWithText("Nouvelle recharge").performClick()
        attendre()
        assertNull(recharge)
        regle.onNodeWithText("J'ai lancé la recharge !").assertIsDisplayed()
    }

    @Test fun borneRapideEtPoignees() {
        ouvrir()
        regle.onNodeWithText("100 kW ou plus").performClick()
        attendre()
        regle.onNodeWithText("Fin à 17:08").assertIsDisplayed()
        // Glisser la poignée de droite : posée au centre de la poignée, elle suit le doigt sans sauter
        val droite = regle.onNodeWithContentDescription("Charger jusqu'à")
        regle.onRoot().performTouchInput {
            val y = droite.fetchSemanticsNode().boundsInRoot.center.y
            val x = droite.fetchSemanticsNode().boundsInRoot.center.x
            down(androidx.compose.ui.geometry.Offset(x + 12f, y)); moveBy(androidx.compose.ui.geometry.Offset(30f, 0f))
            moveTo(androidx.compose.ui.geometry.Offset(width.toFloat(), y)); up()
        }
        attendre()
        assertEquals(Reglages(100, TypeRecharge.RAPIDE_100), retenus)
        photo("2-reglage-rapide")
    }

    @Test fun cranA80() {
        ouvrir(reglages = Reglages(60))
        val y = regle.onNodeWithContentDescription("Charger jusqu'à").fetchSemanticsNode().boundsInRoot.center.y
        var cible = 60
        fun glisserVers(pourcent: Float) {
            regle.onRoot().performTouchInput {
                val marge = Espaces.grand.toPx()
                fun x(p: Float) = marge + (width - 2 * marge) * p / 100
                // Saisie exactement sur la poignée, puis un premier mouvement qui dépasse le seuil de glissement
                down(androidx.compose.ui.geometry.Offset(x(cible.toFloat()), y))
                moveBy(androidx.compose.ui.geometry.Offset(-60f, 0f))
                moveTo(androidx.compose.ui.geometry.Offset(x(pourcent), y)); up()
            }
            attendre()
            cible = retenus!!.cible
        }
        // Le doigt s'arrête un peu à côté : c'est 80 quand même
        glisserVers(78.6f); assertEquals(80, cible)
        glisserVers(81.4f); assertEquals(80, cible)
        // Un peu plus loin, les voisins restent accessibles
        glisserVers(77.8f); assertEquals(79, cible)
        glisserVers(82.2f); assertEquals(81, cible)
        glisserVers(90f); assertEquals(90, cible)
    }

    @Test fun poigneesAccessibles() {
        ouvrir()
        regle.onNodeWithContentDescription("Batterie actuelle").performSemanticsAction(SemanticsActions.SetProgress) { it(37f) }
        regle.onNodeWithText("Fin à 18:57").assertIsDisplayed() // 43 % à 3,17 min
        // Un départ au-dessus de la cible la repousse
        regle.onNodeWithContentDescription("Batterie actuelle").performSemanticsAction(SemanticsActions.SetProgress) { it(85f) }
        attendre()
        assertEquals(86, retenus!!.cible)
        photo("5-poignees-proches")
    }

    @Test fun partagerPuisArreter() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        recharge = r
        ouvrir()
        regle.onNodeWithText("Partager l'heure de fin").performClick()
        assertEquals(listOf(r), partages)
        assertEquals(r, recharge)
        regle.onNodeWithText("Arrêter").assertHeightIsAtLeast(Espaces.toucher).assertWidthIsAtLeast(Espaces.toucher).performClick()
        assertNull(recharge)
        regle.onNodeWithText("J'ai lancé la recharge !").assertIsDisplayed()
    }

    @Test fun reprendre() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        recharge = r
        ouvrir(nouveaute = Version(8, "3.3"))
        regle.onNodeWithText("Arrêter").performClick()
        attendre(1000)
        photo("17-reprendre")
        regle.onNodeWithText("Version 3.3 disponible").assertDoesNotExist()
        regle.onNodeWithText("Reprendre").assertIsDisplayed().assertHeightIsAtLeast(Espaces.toucher).performClick()
        attendre(1000)
        assertEquals(r, recharge)
        // Sans réponse, il s'efface et laisse la place
        regle.onNodeWithText("Arrêter").performClick()
        regle.waitForIdle() // les 10 secondes partent une fois l'appui pris en compte
        attendre(9_000)
        regle.onNodeWithText("Reprendre").assertIsDisplayed()
        attendre(2_000)
        regle.onNodeWithText("Reprendre").assertDoesNotExist()
        regle.onNodeWithText("Version 3.3 disponible").assertIsDisplayed()
        assertNull(recharge)
    }

    /** « Reprendre » apparaît sous le doigt : un double appui sur « Arrêter » doit seulement arrêter. */
    @Test fun doubleAppuiSurArreter() {
        recharge = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        ouvrir()
        attendre(1000)
        regle.mainClock.autoAdvance = false // sinon les animations avancent l'horloge entre les deux appuis
        fun avancer(ms: Long) { regle.waitForIdle(); regle.mainClock.advanceTimeBy(ms); regle.waitForIdle() }
        regle.onNodeWithText("Arrêter").performClick()
        avancer(200)
        regle.onNodeWithText("Reprendre").performClick()
        avancer(200)
        assertNull(recharge)
        avancer(500)
        regle.onNodeWithText("Reprendre").performClick()
        avancer(200)
        assertEquals(80, recharge!!.cible)
    }

    @Test fun changerLaCiblePendantLaCharge() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        recharge = r
        maintenant = depart0 + 74 * MINUTE
        ouvrir()
        attendre()
        val y = regle.onNodeWithContentDescription("Charger jusqu'à").fetchSemanticsNode().boundsInRoot.center.y
        fun x(p: Float): Float { val l = regle.onRoot().fetchSemanticsNode().size.width; val m = 48f; return m + (l - 2 * m) * p / 100 }
        fun point(p: Float) = androidx.compose.ui.geometry.Offset(x(p), y)

        // Un appui, même sur la poignée, ou un glissement ailleurs : rien
        regle.onRoot().performTouchInput { down(point(81f)); up() }
        regle.onRoot().performTouchInput { down(point(30f)); moveTo(point(50f)); moveTo(point(70f)); up() }
        attendre()
        assertEquals(r, recharge)

        // Pendant le geste, l'heure suit déjà, mais rien n'est décidé
        regle.onRoot().performTouchInput { down(point(80f)); moveTo(point(84f)); moveTo(point(92f)); moveTo(point(104f)) }
        attendre()
        photo("19-cible-en-cours")
        regle.onNodeWithText("Fin à 21:22").assertIsDisplayed()
        assertEquals(r, recharge)
        regle.onRoot().performTouchInput { up() }
        attendre()
        assertEquals(Recharge.lancer(20, 100, TypeRecharge.RUE_11, depart0), recharge)
        assertEquals(1, visees)

        // Vers le bas, la poignée s'arrête juste au-dessus du niveau atteint
        regle.onRoot().performTouchInput { down(point(99f)); moveTo(point(90f)); moveTo(point(10f)); up() }
        attendre()
        assertEquals(44, recharge!!.cible)
        // Et TalkBack peut le faire aussi
        regle.onNodeWithContentDescription("Charger jusqu'à").performSemanticsAction(SemanticsActions.SetProgress) { it(80f) }
        attendre()
        assertEquals(r, recharge)
    }

    /** Sur une borne rapide, tirer la cible loin à gauche s'arrête au niveau atteint, qui ne bouge pas. */
    @Test fun ciblePousseeAuPlusBas() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RAPIDE_100, depart0)
        recharge = r
        maintenant = depart0 + 10 * MINUTE + 20_000
        val niveau = r.niveau(maintenant)
        ouvrir()
        val poignee = regle.onNodeWithContentDescription("Charger jusqu'à").fetchSemanticsNode().boundsInRoot.center
        regle.onRoot().performTouchInput { down(poignee) }
        repeat(40) {
            regle.onRoot().performTouchInput { moveTo(androidx.compose.ui.geometry.Offset(poignee.x - 15f * it, poignee.y)) }
            regle.waitForIdle()
            regle.onNodeWithContentDescription("Batterie à $niveau", substring = true).assertExists()
        }
        regle.onRoot().performTouchInput { up() }
        attendre()
        assertEquals(niveau + 1, recharge!!.cible)
        assertTrue(recharge!!.fin > maintenant)
    }

    @Test fun gesteInterrompu() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        recharge = r
        maintenant = depart0 + 74 * MINUTE
        ouvrir()
        val poignee = regle.onNodeWithContentDescription("Charger jusqu'à").fetchSemanticsNode().boundsInRoot.center
        regle.onRoot().performTouchInput { down(poignee); moveBy(androidx.compose.ui.geometry.Offset(40f, 0f)); moveBy(androidx.compose.ui.geometry.Offset(60f, 0f)); cancel() }
        attendre()
        assertEquals(r, recharge)
        assertEquals(0, visees)
        regle.onNodeWithText("Fin à 19:52").assertIsDisplayed()
    }

    @Test fun prixPersonnelEtEngrenage() {
        preferences = Preferences().avecPrix(TypeRecharge.RUE_11, 40)
        ouvrir()
        regle.onNodeWithText("35\u00A0kWh, environ 14\u00A0€").assertIsDisplayed()
        regle.onNodeWithContentDescription("Préférences").assertHeightIsAtLeast(Espaces.toucher).assertWidthIsAtLeast(Espaces.toucher).performClick()
        assertEquals(1, engrenage)
        regle.onNodeWithText("J'ai lancé la recharge !").performClick()
        attendre()
        regle.onNodeWithText("35\u00A0kWh, environ 14\u00A0€").assertIsDisplayed()
        regle.onNodeWithContentDescription("Préférences").assertDoesNotExist()
    }

    /** Une recharge finie se quitte exprès
 : rien à rattraper. */
    @Test fun rienAReprendreUneFoisFinie() {
        val r = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        recharge = r
        maintenant = r.fin + MINUTE
        ouvrir()
        attendre()
        regle.onNodeWithText("Nouvelle recharge").performClick()
        attendre(1000)
        regle.onNodeWithText("Reprendre").assertDoesNotExist()
    }

    @Test @Config(qualifiers = "fr-rBE-w360dp-h640dp-xhdpi")
    fun reprendrePetitEcran() {
        recharge = Recharge.lancer(0, 100, TypeRecharge.PRISE_14A, depart0)
        ouvrir(0, Reglages(100, TypeRecharge.PRISE_14A))
        regle.onNodeWithText("Arrêter").performClick()
        attendre(1000)
        photo("18-reprendre-petit")
    }

    /** Le suivi dans ses cas délicats : niveau collé au bord, niveau proche de la cible, cible à 100 %. */
    @Test fun suiviEtats() {
        for ((nom, cas) in listOf(
            "13-suivi-debut" to Triple(3, 80, 0.0), "14-suivi-fin" to Triple(20, 80, 0.95), "15-suivi-cent" to Triple(20, 100, 0.5),
        )) {
            val (d, c, avance) = cas
            val r = Recharge.lancer(d, c, TypeRecharge.RAPIDE_100, depart0)
            recharge = r
            maintenant = depart0 + ((r.fin - r.debut) * avance).toLong()
            if (nom.startsWith("13")) ouvrir()
            attendre()
            regle.onNodeWithContentDescription("Batterie à ${r.niveau(maintenant)} % environ, sur $c %").assertIsDisplayed()
            photo(nom)
        }
    }

    @Test fun notificationsBloquees() {
        recharge = Recharge.lancer(20, 80, TypeRecharge.RUE_11, depart0)
        ouvrir(alerteAutorisee = false)
        regle.onNodeWithText("Les notifications sont désactivées.").assertIsDisplayed()
        photo("6-bloquees")
    }

    @Test fun nouvelleVersion() {
        val version = Version(8, "3.3")
        ouvrir(nouveaute = version)
        attendre()
        photo("11-nouvelle-version")
        regle.onNodeWithText("Version 3.3 disponible").assertIsDisplayed().assertHeightIsAtLeast(Espaces.toucher).performClick()
        assertEquals(version, telechargee)
        // Pendant une charge, l'écran reste au chrono
        regle.onNodeWithText("J'ai lancé la recharge !").performClick()
        attendre()
        regle.onNodeWithText("Version 3.3 disponible").assertDoesNotExist()
        regle.onNodeWithText("Arrêter").assertIsDisplayed()
        // Une fois terminée, le signal revient
        maintenant = recharge!!.fin + MINUTE
        attendre()
        regle.onNodeWithText("Version 3.3 disponible").assertIsDisplayed()
        photo("16-nouvelle-version-terminee")
    }

    @Test @Config(qualifiers = "fr-rBE-w360dp-h640dp-xhdpi")
    fun nouvelleVersionPetitEcran() { ouvrir(0, Reglages(100, TypeRecharge.PRISE_14A), nouveaute = Version(8, "3.3")); photo("12-nouvelle-version-petit") }

    @Test @Config(qualifiers = "fr-rBE-w360dp-h740dp-xhdpi")
    fun ecranCourant() { ouvrir(35, Reglages(80, TypeRecharge.RAPIDE_50)); attendre(); photo("10-courant") }

    @Test @Config(qualifiers = "fr-rBE-w360dp-h640dp-xhdpi")
    fun petitEcran() { ouvrir(0, Reglages(100, TypeRecharge.PRISE_14A)); photo("7-petit") }

    @Test @Config(qualifiers = "fr-rBE-w360dp-h740dp-xhdpi", fontScale = 1.3f)
    fun grandsCaracteres() { ouvrir(); photo("8-grands-caracteres") }

    @Test @Config(qualifiers = "fr-rBE-w892dp-h412dp-land-xhdpi")
    fun paysage() { ouvrir(reglages = Reglages(80, TypeRecharge.RAPIDE_50)); photo("9-paysage") }
}
