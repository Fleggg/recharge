package be.recharge.e2008

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Le design system de l'application. Un écran n'utilise que ce qui est défini ici et dans
 * Composants.kt : aucune couleur, taille de texte ou marge écrite ailleurs.
 */

/**
 * Une seule teinte, le bleu nuit, en paliers. Une seule couleur vive, le rose, réservée à l'énergie :
 * celle qu'on va ajouter pendant le réglage, celle de la batterie pendant la recharge. Il ne sert ni
 * aux boutons, ni aux liens, ni à décorer.
 */
object Couleurs {
    /** Fond de tout l'écran, de jour comme de nuit. */
    val nuit = Color(0xFF0B1733)
    /** Ce qui se pose sur le fond : ligne choisie, partie de la batterie hors de la recharge. */
    val nuit1 = Color(0xFF152550)
    /** Ce qui se pose au-dessus, ou qu'on peut toucher : bouton discret, batterie qui se remplit. */
    val nuit2 = Color(0xFF263B70)
    /** Pendant le réglage, l'énergie déjà dans la batterie. */
    val bleu = Color(0xFF5A74B2)
    /** Texte secondaire et icônes au repos. */
    val brume = Color(0xFFA6B5D8)
    /** Texte principal et action principale. */
    val lune = Color(0xFFF2F5FC)
    /** L'énergie, et rien d'autre. */
    val rose = Color(0xFFF27C8F)
}

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
)

private val BarlowEtroit = FontFamily(
    Font(R.font.barlow_semi_condensed_medium, FontWeight.Medium),
)

/** Chiffres de largeur fixe : ils ne sautillent pas pendant qu'on déplace un curseur. */
private const val CHIFFRES_FIXES = "tnum"

/** Cinq rôles, du plus lisible de loin au plus discret. Les chiffres sont en Barlow étroit, les mots en Barlow. */
object Textes {
    /** La réponse, une seule par écran. */
    val affiche = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.Medium, fontSize = 104.sp, lineHeight = 104.sp, letterSpacing = (-2).sp, fontFeatureSettings = CHIFFRES_FIXES)
    /** L'heure de fin. */
    val titre = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.Medium, fontSize = 40.sp, lineHeight = 48.sp, fontFeatureSettings = CHIFFRES_FIXES)
    /** Pourcentages et durées de la liste. */
    val repere = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 24.sp, fontFeatureSettings = CHIFFRES_FIXES)
    /** Lignes, boutons, liens. */
    val corps = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)
    /** Ce qui peut ne pas être lu. */
    val note = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 20.sp)
}

/** Tout est multiple de 8. */
object Espaces {
    /** À l'intérieur d'un élément. */
    val petit = 8.dp
    /** Entre deux éléments liés. */
    val moyen = 16.dp
    /** Marges de l'écran. */
    val grand = 24.dp
    /** Entre deux groupes. */
    val ecart = 40.dp
    /** Taille minimale de ce qu'on touche. */
    val toucher = 48.dp
}

object Formes {
    val surface = RoundedCornerShape(16.dp)
    val bouton = RoundedCornerShape(28.dp)
}

/** Une animation montre ce qui vient de changer, elle ne décore pas. */
object Mouvements {
    const val COURT = 200
    const val MOYEN = 400
    /** Un bouton maintenu se met à défiler après ce délai, puis avance à ce rythme. */
    const val MAINTIEN = 400L
    const val DEFILEMENT = 70L
}

@Composable
fun RechargeTheme(contenu: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Couleurs.lune,
            onPrimary = Couleurs.nuit,
            background = Couleurs.nuit,
            onBackground = Couleurs.lune,
            surface = Couleurs.nuit,
            onSurface = Couleurs.lune,
        ),
        content = contenu,
    )
}
