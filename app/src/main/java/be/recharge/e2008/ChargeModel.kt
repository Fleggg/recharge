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
 * @property prixKwh prix moyen en euros par kWh, modifiable dans les Préférences.
 *
 * L'origine de chaque valeur, et ce qu'elle vaut, est dans le README.
 */
enum class TypeRecharge(
    val nom: String,
    val icone: Int,
    val puissanceBatterieKw: Double,
    val pertes: Double,
    val prixKwh: Double,
    val continu: Boolean = false,
) {
    PRISE_14A("Prise renforcée", R.drawable.ic_prise, 2.74, 0.14, 0.41),
    RUE_7("7,4 kW", R.drawable.ic_type2_mono, 6.56, 0.115, 0.62),
    RUE_11("11 ou 22 kW", R.drawable.ic_type2_tri, 9.66, 0.115, 0.62),
    RAPIDE_50("50 kW", R.drawable.ic_ccs, 43.0, 0.09, 0.71, continu = true),
    RAPIDE_100("100 kW ou plus", R.drawable.ic_ccs_plein, 100.0, 0.09, 0.78, continu = true),
    ;

    /** Puissance (kW) entrant dans la batterie quand elle est à [soc] %. */
    fun puissanceA(soc: Int): Double = when {
        continu -> min(COURBE_CCS[soc] * CALAGE_CCS, puissanceBatterieKw)
        soc >= DEBUT_EQUILIBRAGE -> min(PUISSANCE_EQUILIBRAGE_KW, puissanceBatterieKw)
        else -> puissanceBatterieKw
    }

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

fun estimer(depart: Int, cible: Int, type: TypeRecharge, prixKwh: Double = type.prixKwh): Estimation {
    val kwhBorne = (cible - depart) * CAPACITE_UTILE_KWH / 100 / (1 - type.pertes)
    return Estimation(
        minutes = arrondirDuree(dureeExacteMinutes(depart, cible, type)),
        kwhBorne = kwhBorne,
        cout = kwhBorne * prixKwh,
    )
}

fun arrondirDuree(minutes: Double): Int =
    if (minutes < 60) minutes.roundToInt().coerceAtLeast(1) else (minutes / 5).roundToInt() * 5

/**
 * Sur une borne de rue, la voiture charge à pleine puissance presque jusqu'au bout, puis la réduit
 * fortement pour équilibrer les cellules : les derniers pourcents prennent une bonne demi-heure.
 */
private const val DEBUT_EQUILIBRAGE = 97
private const val PUISSANCE_EQUILIBRAGE_KW = 2.7

/**
 * Courbe de recharge rapide du e-2008 54 kWh : puissance en kW à la borne pour chaque pourcent de
 * batterie, de 0 à 100, batterie à bonne température. Jusqu'à 78 %, relevé EVKX. Au-delà, courbe
 * reconstruite sur les essais Bevolt de la e-308 (même capacité) et de la e-208 (51 kWh) : EVKX donne
 * 24 minutes de 80 à 100 %, les essais en ont mesuré 43 et 46.
 */
private val COURBE_CCS = doubleArrayOf(
    50.0, 55.0, 60.0, 65.0, 70.0, 75.0, 80.0, 85.0, 90.0, 95.0,
    100.0, 100.0, 100.0, 100.0, 100.0, 100.0, 100.0, 100.0, 100.0, 98.0,
    97.0, 97.0, 97.0, 97.0, 97.0, 98.0, 98.0, 98.0, 98.0, 98.0,
    98.0, 89.0, 80.0, 80.0, 80.0, 80.0, 81.0, 81.0, 81.0, 81.0,
    81.0, 81.0, 81.0, 81.0, 82.0, 82.0, 82.0, 82.0, 82.0, 82.0,
    82.0, 82.0, 83.0, 83.0, 83.0, 83.0, 77.0, 71.0, 65.0, 65.0,
    65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0,
    65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 65.0, 62.0,
    55.0, 50.0, 45.0, 40.0, 35.0, 31.0, 28.0, 26.0, 24.0, 22.0,
    20.0, 17.0, 14.5, 13.0, 12.0, 11.5, 11.0, 10.5, 7.0, 5.0,
    4.0,
)

/**
 * Part de cette puissance qui entre dans la batterie. Calée sur la mesure de l'ADAC pour cette voiture :
 * de 10 %, elle atteint 39 % en 10 minutes, 64 % en 20 minutes et 80 % en 29 minutes.
 */
private const val CALAGE_CCS = 0.94
