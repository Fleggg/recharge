package be.recharge.e2008

import kotlin.math.min
import kotlin.math.roundToInt

/** Capacité utile de la batterie « 54 kWh » du e-2008 156 ch (fiche Peugeot Belgique 2026). */
const val CAPACITE_UTILE_KWH = 51.0

/**
 * Les bornes proposées, de la plus lente à la plus rapide.
 *
 * @property puissanceBatterieKw puissance qui arrive réellement dans la batterie.
 *   En courant alternatif, elle est déduite des temps 20 à 80 % publiés par Peugeot.
 *   En courant continu, c'est un plafond : la courbe de la voiture fait le reste.
 * @property pertes part de l'énergie facturée qui n'arrive pas dans la batterie.
 * @property prixKwh prix moyen en euros par kWh, voir README pour les sources.
 */
enum class TypeRecharge(
    val nom: String,
    val icone: Int,
    val puissanceBatterieKw: Double,
    val pertes: Double,
    val prixKwh: Double,
    val continu: Boolean = false,
) {
    PRISE_14A("Prise renforcée", R.drawable.ic_prise, 2.74, 0.13, 0.40),
    RUE_7("7,4 kW", R.drawable.ic_type2_mono, 6.56, 0.10, 0.62),
    RUE_11("11 ou 22 kW", R.drawable.ic_type2_tri, 9.66, 0.08, 0.62),
    RAPIDE_50("50 kW", R.drawable.ic_ccs, 43.0, 0.04, 0.71, continu = true),
    RAPIDE_100("100 kW ou plus", R.drawable.ic_ccs_plein, 100.0, 0.04, 0.78, continu = true),
    ;

    /** Puissance (kW) entrant dans la batterie quand elle est à [soc] %. */
    fun puissanceA(soc: Int): Double =
        if (continu) min(COURBE_CCS[soc] * CALAGE_CCS, puissanceBatterieKw) else puissanceBatterieKw

    companion object {
        /** Retrouve un type enregistré, y compris ceux que les versions 1.x proposaient en plus. */
        fun depuisNom(nom: String?): TypeRecharge = when (nom) {
            "RAPIDE_150" -> RAPIDE_100
            "PRISE_8A" -> PRISE_14A
            else -> entries.firstOrNull { it.name == nom } ?: RUE_11
        }
    }
}

data class Estimation(
    /** Durée arrondie : à 5 minutes près au-delà d'une heure, à la minute en dessous. */
    val minutes: Int,
    val kwhBorne: Double,
    val cout: Double,
)

/** Minutes écoulées à chaque pourcent, de [depart] à [cible] inclus. */
fun minutesCumulees(depart: Int, cible: Int, type: TypeRecharge): DoubleArray {
    require(depart in 0..100 && cible in 0..100 && depart <= cible)
    val kwhParPourcent = CAPACITE_UTILE_KWH / 100
    val cumul = DoubleArray(cible - depart + 1)
    for (i in 1..cumul.lastIndex) {
        val soc = depart + i - 1
        val puissance = (type.puissanceA(soc) + type.puissanceA(soc + 1)) / 2
        cumul[i] = cumul[i - 1] + kwhParPourcent / puissance * 60
    }
    return cumul
}

fun dureeExacteMinutes(depart: Int, cible: Int, type: TypeRecharge): Double = minutesCumulees(depart, cible, type).last()

fun estimer(depart: Int, cible: Int, type: TypeRecharge): Estimation {
    val kwhBorne = (cible - depart) * CAPACITE_UTILE_KWH / 100 / (1 - type.pertes)
    return Estimation(
        minutes = arrondirDuree(dureeExacteMinutes(depart, cible, type)),
        kwhBorne = kwhBorne,
        cout = kwhBorne * type.prixKwh,
    )
}

fun arrondirDuree(minutes: Double): Int =
    if (minutes < 60) minutes.roundToInt().coerceAtLeast(1) else (minutes / 5).roundToInt() * 5

/**
 * Courbe de recharge rapide du e-2008 54 kWh : puissance en kW pour chaque pourcent de batterie,
 * de 0 à 100 (relevé EVKX), batterie à bonne température.
 */
private val COURBE_CCS = intArrayOf(
    50, 55, 60, 65, 70, 75, 80, 85, 90, 95,
    100, 100, 100, 100, 100, 100, 100, 100, 100, 98,
    97, 97, 97, 97, 97, 98, 98, 98, 98, 98,
    98, 89, 80, 80, 80, 80, 81, 81, 81, 81,
    81, 81, 81, 81, 82, 82, 82, 82, 82, 82,
    82, 82, 83, 83, 83, 83, 77, 71, 65, 65,
    65, 65, 65, 65, 65, 65, 65, 65, 65, 65,
    65, 65, 65, 65, 65, 65, 65, 65, 65, 48,
    30, 30, 30, 30, 30, 30, 30, 30, 30, 30,
    30, 29, 28, 27, 26, 25, 24, 23, 22, 21,
    20,
)

/** Ramène la courbe au temps officiel Peugeot : 27 minutes de 20 à 80 % sur une borne de 100 kW. */
private const val CALAGE_CCS = 0.907
