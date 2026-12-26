package be.recharge.e2008

import android.content.Context
import androidx.core.content.edit
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

private const val DOSSIER_APK = "https://raw.githubusercontent.com/Fleggg/recharge/main/apk"

/** Une version publiée. [code] augmente à chaque publication, [nom] est ce qu'on lit : « 3.2 ». */
data class Version(val code: Int, val nom: String) {
    val adresse get() = "$DOSSIER_APK/Recharge-e2008-$nom.apk"
}

/**
 * Sans Play Store, personne ne prévient d'une mise à jour. À l'ouverture, l'application lit donc le
 * numéro de la dernière version dans le dépôt GitHub. C'est sa seule connexion, et elle n'envoie rien.
 * Sans réseau, il ne se passe rien et elle réessaie à l'ouverture suivante.
 */
object MiseAJour {
    private val FORMAT = Regex("""(\d{1,6}) (\d{1,3}(?:\.\d{1,3}){1,2})""")

    /** Le fichier tient en une ligne, « 7 3.2 ». Tout autre contenu est ignoré. */
    fun lire(texte: String?): Version? =
        FORMAT.matchEntire(texte.orEmpty().trim())?.destructured?.let { (code, nom) -> Version(code.toInt(), nom) }

    /**
     * Donne tout de suite la nouveauté déjà connue, puis celle que GitHub annonce. [onFin] dit si GitHub a
     * répondu. Les deux arrivent hors du fil de l'écran.
     */
    fun verifier(
        contexte: Context,
        installee: Int = BuildConfig.VERSION_CODE,
        telecharger: () -> String? = ::telecharger,
        onFin: (Boolean) -> Unit = {},
        onNouveaute: (Version?) -> Unit,
    ) {
        val prefs = contexte.applicationContext.getSharedPreferences("version", Context.MODE_PRIVATE)
        fun signaler() = onNouveaute(lire(prefs.getString("derniere", null))?.takeIf { it.code > installee })
        signaler()
        thread(name = "version") {
            val derniere = telecharger()
            val lisible = lire(derniere) != null
            if (lisible) {
                prefs.edit(commit = true) { putString("derniere", derniere) }
                signaler()
            }
            onFin(lisible)
        }
    }

    private fun telecharger(): String? = try {
        val connexion = URL("$DOSSIER_APK/derniere-version.txt").openConnection() as HttpURLConnection
        connexion.connectTimeout = 5_000
        connexion.readTimeout = 5_000
        connexion.useCaches = false
        try {
            if (connexion.responseCode == 200) connexion.inputStream.bufferedReader().use { it.readLine() } else null
        } finally {
            connexion.disconnect()
        }
    } catch (_: Exception) {
        null // pas de réseau, GitHub indisponible : tant pis pour cette fois
    }
}
