package be.recharge.e2008

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

private const val INSECABLE = "\u00A0"
private val HEURE = DateTimeFormatter.ofPattern("HH:mm")
private val JOUR = DateTimeFormatter.ofPattern("EEEE", Locale.FRANCE)

/** 45 min, 3 h, 3 h 05 */
fun formaterDuree(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "$m${INSECABLE}min"
        m == 0 -> "$h${INSECABLE}h"
        else -> "$h${INSECABLE}h$INSECABLE${m.toString().padStart(2, '0')}"
    }
}

fun formaterKwh(kwh: Double): String =
    if (kwh < 9.95) String.format(Locale.FRANCE, "%.1f", kwh) + "${INSECABLE}kWh"
    else "${kwh.roundToInt()}${INSECABLE}kWh"

/** 0,62 €, le prix d'un kWh. */
fun formaterPrix(centimes: Int): String = String.format(Locale.FRANCE, "%.2f", centimes / 100.0) + "$INSECABLE€"

/** Coût volontairement arrondi : à l'euro au-delà de 10 €, à 50 centimes en dessous. */
fun formaterCout(euros: Double): String {
    if (euros < 0.005) return "0$INSECABLE€"
    if (euros >= 9.75) return "${euros.roundToInt()}$INSECABLE€"
    val demi = ((euros * 2).roundToInt() / 2.0).coerceAtLeast(0.5)
    val texte = if (demi % 1.0 == 0.0) demi.toInt().toString() else String.format(Locale.FRANCE, "%.2f", demi)
    return "$texte$INSECABLE€"
}

private fun Long.local(): ZonedDateTime = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())

fun formaterHeure(instant: Long): String = instant.local().format(HEURE)

/** Le message à envoyer. Il peut être lu plus tard, donc un autre jour est nommé : « dimanche à 01:10 ». */
fun messagePartage(maintenant: Long, recharge: Recharge): String {
    val fin = recharge.fin.local()
    val jour = if (fin.toLocalDate() == maintenant.local().toLocalDate()) "" else fin.format(JOUR) + " "
    return "e-2008 prête ${jour}à ${formaterHeure(recharge.fin)}, chargée à ${recharge.cible}$INSECABLE%.\n" +
        "Pour recevoir l'alerte aussi : ${LienPartage.ecrire(recharge)}"
}

/** « à » ou « demain à », selon le jour de [instant]. */
fun avantHeure(maintenant: Long, instant: Long): String {
    val jours = ChronoUnit.DAYS.between(maintenant.local().toLocalDate(), instant.local().toLocalDate())
    return if (jours == 1L) "demain à" else "à"
}
