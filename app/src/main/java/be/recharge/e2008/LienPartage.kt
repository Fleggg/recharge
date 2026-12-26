package be.recharge.e2008

/**
 * Le lien ajouté au message partagé. L'ouvrir lance le même chrono, et donc la même alerte, sur
 * l'autre téléphone.
 *
 * Exemple : https://fleggg.github.io/recharge/#20-80-RUE_11-1798301403-190
 * soit départ, cible, borne, début en secondes Unix, durée en minutes.
 *
 * Tout est après le # : un navigateur n'envoie jamais cette partie au serveur.
 */
object LienPartage {
    private const val ADRESSE = "https://fleggg.github.io/recharge/#"
    private const val DUREE_MAX_MINUTES = 24 * 60
    private const val HEURE = 60 * MINUTE

    fun ecrire(r: Recharge): String =
        ADRESSE + listOf(r.depart, r.cible, r.type.name, r.debut / 1000, (r.fin - r.debut) / MINUTE).joinToString("-")

    /**
     * La recharge décrite par [adresse], ou nul si ce n'est pas un lien valable. Un lien peut venir de
     * n'importe où, donc rien n'est supposé : une valeur impossible et le lien entier est ignoré.
     */
    fun lire(adresse: String?, maintenant: Long): Recharge? {
        val morceaux = adresse?.substringAfter('#', "")?.split('-') ?: return null
        if (morceaux.size != 5) return null
        val depart = morceaux[0].toIntOrNull() ?: return null
        val cible = morceaux[1].toIntOrNull() ?: return null
        val type = TypeRecharge.entries.firstOrNull { it.name == morceaux[2] } ?: return null
        val debut = (morceaux[3].toLongOrNull() ?: return null).takeIf { it in 0..Long.MAX_VALUE / 1000 } ?: return null
        val minutes = morceaux[4].toIntOrNull() ?: return null
        if (depart !in 0..99 || cible !in depart + 1..100 || minutes !in 1..DUREE_MAX_MINUTES) return null

        val recharge = Recharge(depart, cible, type, debut * 1000, debut * 1000 + minutes * MINUTE)
        val pasEncoreLancee = recharge.debut > maintenant + HEURE // au-delà d'un écart d'horloge
        val oubliee = maintenant > recharge.oubli
        return recharge.takeUnless { pasEncoreLancee || oubliee }
    }

    /**
     * Il n'y a qu'une voiture : la recharge lancée en dernier l'emporte. Toucher deux fois le même lien,
     * ou son propre lien, ne change donc rien. Le même départ avec une autre cible veut dire qu'elle a été
     * changée en cours de charge : le lien qu'on vient de toucher l'emporte.
     */
    fun remplace(recue: Recharge, enCours: Recharge?): Boolean {
        if (enCours == null) return true
        val memeDepart = recue.debut / 1000 == enCours.debut / 1000 // le lien arrondit à la seconde
        return if (memeDepart) recue.cible != enCours.cible else recue.debut > enCours.debut
    }
}
