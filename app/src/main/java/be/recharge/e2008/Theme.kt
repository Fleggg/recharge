package be.recharge.e2008

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Une seule palette, de jour comme de nuit : bleu nuit, et le rose pour ce qui se charge ou s'active. */
object Couleurs {
    val nuit = Color(0xFF0C1A36)
    val nuitClaire = Color(0xFF182A50)
    val batterie = Color(0xFF52699E)
    val brume = Color(0xFF9BADD3)
    val lune = Color(0xFFF1F4FB)
    val rose = Color(0xFFF27C8F)
}

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
)

private val BarlowEtroit = FontFamily(
    Font(R.font.barlow_semi_condensed_medium, FontWeight.Medium),
    Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold),
)

/** Chiffres de largeur fixe : ils ne sautillent pas pendant qu'on déplace un curseur. */
private const val CHIFFRES_FIXES = "tnum"

object Textes {
    val duree = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.SemiBold, fontSize = 92.sp, lineHeight = 92.sp, letterSpacing = (-2).sp, fontFeatureSettings = CHIFFRES_FIXES)
    val fin = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.Medium, fontSize = 40.sp, lineHeight = 46.sp, fontFeatureSettings = CHIFFRES_FIXES)
    val poignee = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 26.sp, fontFeatureSettings = CHIFFRES_FIXES)
    val bouton = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 25.sp)
    val ligne = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp)
    val chiffreLigne = TextStyle(fontFamily = BarlowEtroit, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp, fontFeatureSettings = CHIFFRES_FIXES)
    val detail = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp)
}

@Composable
fun RechargeTheme(contenu: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Couleurs.rose,
            onPrimary = Couleurs.nuit,
            background = Couleurs.nuit,
            onBackground = Couleurs.lune,
            surface = Couleurs.nuit,
            onSurface = Couleurs.lune,
        ),
        content = contenu,
    )
}
