package be.recharge.e2008

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlin.math.roundToInt

/**
 * Ce qui se règle dans l'écran Préférences. Propre à chaque téléphone : le lien partagé n'en transporte rien.
 * Les valeurs d'ici sont celles d'une première installation.
 */
data class Preferences(
    /** Minutes entre l'alerte et la fin, sur une prise ou une borne de rue. */
    val avance: Int = AVANCE_ALERTE_MINUTES,
    val avanceRapide: Int = AVANCE_ALERTE_MINUTES,
    /** Une deuxième sonnerie, quand la charge est finie. */
    val sonnerFin: Boolean = false,
    /** Une charge sur prise finit souvent la nuit, et ne bloque aucune borne. */
    val sonnerSurPrise: Boolean = false,
    /** En centimes par kWh, seulement ceux qui ont été changés : les autres suivent [TypeRecharge.prixKwh]. */
    val prix: Map<TypeRecharge, Int> = emptyMap(),
) {
    fun alerte(recharge: Recharge): Long = recharge.alerte(if (recharge.type.continu) avanceRapide else avance)

    fun sonne(type: TypeRecharge): Boolean = type != TypeRecharge.PRISE_14A || sonnerSurPrise

    fun centimes(type: TypeRecharge): Int = prix[type] ?: type.centimes

    fun prixKwh(type: TypeRecharge): Double = centimes(type) / 100.0

    /** Un prix ramené à sa valeur d'origine n'est plus retenu : il suivra les prochaines versions. */
    fun avecPrix(type: TypeRecharge, centimes: Int): Preferences =
        copy(prix = if (centimes == type.centimes) prix - type else prix + (type to centimes))

    fun enregistrer(contexte: Context) = fichier(contexte).edit {
        clear()
        putInt("avance", avance)
        putInt("avanceRapide", avanceRapide)
        putBoolean("sonnerFin", sonnerFin)
        putBoolean("sonnerSurPrise", sonnerSurPrise)
        prix.forEach { (type, centimes) -> putInt(PRIX + type.name, centimes) }
    }

    companion object {
        const val PAS_AVANCE = 5
        val AVANCES = 5..30
        val AVANCES_RAPIDES = 5..20
        val CENTIMES = 0..200
        private const val PRIX = "prix_"

        private val TypeRecharge.centimes get() = (prixKwh * 100).roundToInt()

        private fun fichier(contexte: Context): SharedPreferences =
            contexte.getSharedPreferences("preferences", Context.MODE_PRIVATE)

        fun lire(contexte: Context): Preferences = fichier(contexte).run {
            Preferences(
                avance = getInt("avance", AVANCE_ALERTE_MINUTES).coerceIn(AVANCES),
                avanceRapide = getInt("avanceRapide", AVANCE_ALERTE_MINUTES).coerceIn(AVANCES_RAPIDES),
                sonnerFin = getBoolean("sonnerFin", false),
                sonnerSurPrise = getBoolean("sonnerSurPrise", false),
                prix = TypeRecharge.entries.filter { contains(PRIX + it.name) }
                    .associateWith { getInt(PRIX + it.name, 0).coerceIn(CENTIMES) },
            )
        }
    }
}
