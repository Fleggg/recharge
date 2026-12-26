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
        verifie(27.0, dureeExacteMinutes(20, 80, TypeRecharge.RAPIDE_100), 1.5)   // 27 min
    }

    /** ADAC, Peugeot e-2008 156 GT. */
    @Test fun `retrouve la recharge rapide mesuree par l'ADAC sur cette voiture`() {
        verifie(10.0, dureeExacteMinutes(10, 39, TypeRecharge.RAPIDE_100), 1.0)
        verifie(20.0, dureeExacteMinutes(10, 64, TypeRecharge.RAPIDE_100), 1.0)
        verifie(29.0, dureeExacteMinutes(10, 80, TypeRecharge.RAPIDE_100), 1.0)
    }

    /** Bevolt : 80 à 100 % en 43 min (e-308) et 46 min (e-208), 10 à 100 % en 71 et 75 min. */
    @Test fun `fin de charge rapide entre les deux essais mesures`() {
        assertTrue(dureeExacteMinutes(80, 100, TypeRecharge.RAPIDE_100) in 43.0..46.0)
        assertTrue(dureeExacteMinutes(10, 100, TypeRecharge.RAPIDE_100) in 71.0..75.0)
    }

    /** ADAC : 57,6 kWh à la prise pour une charge complète. */
    @Test fun `energie facturee pour une charge complete dans la rue`() {
        verifie(57.6, estimer(0, 100, TypeRecharge.RUE_11).kwhBorne, 0.2)
    }

    /** Jeep Avenger, même batterie : la puissance chute vers 95 %, puis environ 40 min. */
    @Test fun `les derniers pourcents sont lents dans la rue`() {
        assertTrue(dureeExacteMinutes(95, 100, TypeRecharge.RUE_11) in 35.0..45.0)
        // Et seulement eux
        verifie(0.51 * 96 / 9.66 * 60, dureeExacteMinutes(0, 96, TypeRecharge.RUE_11), 0.1)
    }

    @Test fun `borne 50 kW au milieu des durees publiees de 10 a 80 pourcent`() {
        val t = dureeExacteMinutes(10, 80, TypeRecharge.RAPIDE_50)
        assertTrue("$t", t in 46.0..56.0)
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
        verifie(34.58, e.kwhBorne, 0.01)
        verifie(21.44, e.cout, 0.01)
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
