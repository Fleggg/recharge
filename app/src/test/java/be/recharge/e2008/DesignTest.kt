package be.recharge.e2008

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignTest {
    private fun contraste(a: Color, b: Color): Float {
        val (clair, sombre) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (clair + 0.05f) / (sombre + 0.05f)
    }

    private fun verifie(minimum: Float, devant: Color, derriere: Color, quoi: String) {
        val c = contraste(devant, derriere)
        println("%-32s %.1f".format(quoi, c))
        assertTrue("$quoi : $c", c >= minimum)
    }

    @Test fun `tous les textes sont lisibles, y compris dehors`() {
        verifie(7f, Couleurs.lune, Couleurs.nuit, "lune sur nuit")
        verifie(7f, Couleurs.lune, Couleurs.nuit1, "lune sur nuit1")
        verifie(7f, Couleurs.lune, Couleurs.nuit2, "lune sur nuit2")
        verifie(7f, Couleurs.nuit, Couleurs.lune, "nuit sur lune")
        verifie(7f, Couleurs.brume, Couleurs.nuit, "brume sur nuit")
        verifie(4.5f, Couleurs.brume, Couleurs.nuit1, "brume sur nuit1")
    }

    @Test fun `les parties de la batterie se distinguent`() {
        verifie(3f, Couleurs.rose, Couleurs.nuit1, "rose sur nuit1")
        verifie(3f, Couleurs.bleu, Couleurs.nuit1, "bleu sur nuit1")
        verifie(3f, Couleurs.rose, Couleurs.nuit2, "rose sur nuit2")
    }

    @Test fun `cran a 80 pourcent, sans rendre les autres inaccessibles`() {
        val positions = (0..10_000).map { it / 100f }
        val lus = positions.map { accrocher(it) }
        assertEquals((0..100).toList(), lus.distinct()) // tous accessibles, dans l'ordre, sans saut
        val place = positions.zip(lus).groupBy({ it.second }, { it.first }).mapValues { it.value.size / 100f }
        assertEquals(3.7f, place.getValue(80), 0.05f)
        for (p in listOf(76, 77, 78, 79, 81, 82, 83, 84)) assertTrue("$p : ${place[p]}", place.getValue(p) > 0.65f)
        // Ailleurs, la poignée suit le doigt comme avant
        for (x in listOf(3.4f, 20f, 50.6f, 74.9f, 85.2f, 99.6f)) assertEquals(Math.round(x), accrocher(x))
    }

    @Test fun `contour plat sur une borne lente, en pente sur une borne rapide`() {
        assertTrue(contour(TypeRecharge.RUE_11).all { it > 0.999f })
        val rapide = contour(TypeRecharge.RAPIDE_100)
        assertEquals(1f, rapide.max(), 0f)
        assertTrue(rapide[90] < 0.5f && rapide[100] < rapide[90] && rapide[100] > 0.2f)
        // Adouci : jamais de marche visible d'un pourcent à l'autre
        for (i in 1..100) assertTrue(kotlin.math.abs(rapide[i] - rapide[i - 1]) < 0.05f)
    }
}
