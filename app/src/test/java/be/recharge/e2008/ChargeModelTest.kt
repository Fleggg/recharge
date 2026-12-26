package be.recharge.e2008

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChargeModelTest {
    private fun verifie(attendu: Double, obtenu: Double, tolerance: Double) = assertEquals(attendu, obtenu, tolerance)

    @Test fun `retrouve les temps officiels Peugeot de 20 a 80 pourcent`() {
        verifie(670.0, dureeExacteMinutes(20, 80, TypeRecharge.PRISE_14A), 3.0)   // 11 h 10
        verifie(280.0, dureeExacteMinutes(20, 80, TypeRecharge.RUE_7), 2.0)       // 4 h 40
        verifie(190.0, dureeExacteMinutes(20, 80, TypeRecharge.RUE_11), 2.0)      // 3 h 10
        verifie(27.0, dureeExacteMinutes(20, 80, TypeRecharge.RAPIDE_100), 0.3)   // 27 min
    }

    @Test fun `borne 50 kW entre les deux mesures publiees de 10 a 80 pourcent`() {
        val t = dureeExacteMinutes(10, 80, TypeRecharge.RAPIDE_50)
        assertTrue("$t", t in 47.0..56.0)
    }

    @Test fun `la liste va de la plus lente a la plus rapide`() {
        assertEquals(
            listOf("Prise renforcée", "7,4 kW", "11 ou 22 kW", "50 kW", "100 kW ou plus"),
            TypeRecharge.entries.map { it.nom },
        )
        for (a in 0..99) for (b in a + 1..100) {
            val durees = TypeRecharge.entries.map { dureeExacteMinutes(a, b, it) }
            assertEquals(durees.sortedDescending(), durees)
        }
    }

    @Test fun `le temps est additif`() {
        for (type in TypeRecharge.entries) for (a in 0..98) {
            val m = (a + 100) / 2
            verifie(dureeExacteMinutes(a, 100, type), dureeExacteMinutes(a, m, type) + dureeExacteMinutes(m, 100, type), 1e-6)
        }
    }

    @Test fun `energie et cout de 20 a 80 pourcent dans la rue`() {
        val e = estimer(20, 80, TypeRecharge.RUE_11)
        verifie(33.26, e.kwhBorne, 0.01)
        verifie(20.62, e.cout, 0.01)
    }

    @Test fun `formats`() {
        assertEquals("45\u00A0min", formaterDuree(45))
        assertEquals("3\u00A0h", formaterDuree(180))
        assertEquals("18\u00A0h\u00A005", formaterDuree(18 * 60 + 5))
        assertEquals(60, arrondirDuree(59.7))
        assertEquals("0,50\u00A0€", formaterCout(0.2))
        assertEquals("21\u00A0€", formaterCout(20.62))
        assertEquals("0,6\u00A0kWh", formaterKwh(0.554))
        assertEquals("10\u00A0kWh", formaterKwh(9.98))
    }

    @Test fun `types enregistres par les anciennes versions`() {
        assertEquals(TypeRecharge.RAPIDE_100, TypeRecharge.depuisNom("RAPIDE_150"))
        assertEquals(TypeRecharge.PRISE_14A, TypeRecharge.depuisNom("PRISE_8A"))
        assertEquals(TypeRecharge.RAPIDE_50, TypeRecharge.depuisNom("RAPIDE_50"))
        assertEquals(TypeRecharge.RUE_11, TypeRecharge.depuisNom(null))
    }
}
