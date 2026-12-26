package be.recharge.e2008

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MiseAJourTest {
    private val contexte: Context = RuntimeEnvironment.getApplication()
    private val t0 = 1_798_300_000_000
    private var lectures = 0

    /** Ce que l'écran reçoit, dans l'ordre. « rien » : aucune nouveauté à montrer. */
    private fun verifier(maintenant: Long, reponse: String?, installee: Int = 7): List<String> {
        val recus = LinkedBlockingQueue<String>()
        MiseAJour.verifier(contexte, maintenant, installee, { lectures++; reponse }) { recus += it?.nom ?: "rien" }
        val liste = mutableListOf(recus.poll(1, TimeUnit.SECONDS)!!)
        recus.poll(300, TimeUnit.MILLISECONDS)?.let { liste += it }
        return liste
    }

    @Test fun `signale une version plus recente et la retient`() {
        assertEquals(listOf("rien", "3.3"), verifier(t0, "8 3.3"))
        // Moins d'une heure après : même réponse, sans connexion
        assertEquals(listOf("3.3"), verifier(t0 + 59 * MINUTE, "9 3.4"))
        assertEquals(1, lectures)
        assertEquals(listOf("3.3", "3.4"), verifier(t0 + 60 * MINUTE, "9 3.4"))
        // Après l'installation, plus rien à signaler
        assertEquals(listOf("rien"), verifier(t0 + 61 * MINUTE, "9 3.4", installee = 9))
    }

    @Test fun `se tait quand la version est a jour`() {
        assertEquals(listOf("rien", "rien"), verifier(t0, "7 3.2"))
    }

    @Test fun `sans reseau, reessaie a l'ouverture suivante`() {
        assertEquals(listOf("rien"), verifier(t0, null))
        assertEquals(listOf("rien", "3.3"), verifier(t0 + MINUTE, "8 3.3"))
    }

    @Test fun `une horloge reculee ne bloque pas la verification`() {
        verifier(t0, "7 3.2")
        assertEquals(listOf("rien", "3.3"), verifier(t0 - 24 * 60 * MINUTE, "8 3.3"))
    }

    @Test fun `refuse tout contenu inattendu`() {
        for (texte in listOf(null, "", "<html>", "8", "8 ", "8 3", "huit 3.3", "8 3.3 x", "8 ../../autre/3.3", "8 3.3\n9 3.4", "9999999999 3.3")) {
            assertNull("$texte", MiseAJour.lire(texte))
        }
        assertEquals(Version(8, "3.3"), MiseAJour.lire("8 3.3\n"))
        assertEquals("https://raw.githubusercontent.com/Fleggg/recharge/main/apk/Recharge-e2008-3.3.apk", Version(8, "3.3").adresse)
    }

    /** Oublier ce fichier en publiant rendrait la nouvelle version invisible. */
    @Test fun `le fichier publie correspond a la version compilee`() {
        val fichier = File("../apk/derniere-version.txt")
        assertTrue(fichier.exists())
        assertEquals(Version(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME), MiseAJour.lire(fichier.readText()))
    }
}
