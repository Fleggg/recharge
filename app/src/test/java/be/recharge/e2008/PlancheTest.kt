package be.recharge.e2008

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Dessine la planche du design system avec les vrais composants : elle ne peut pas mentir. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-rBE-w900dp-h900dp-xhdpi")
class PlancheTest {
    @get:Rule val regle = createComposeRule()

    @Test fun planche() {
        regle.setContent { RechargeTheme { Planche() } }
        regle.onRoot().captureRoboImage("build/captures/design-system.png")
    }

    @Composable private fun Planche() {
        Column(Modifier.fillMaxSize().background(Couleurs.nuit).padding(40.dp), Arrangement.spacedBy(40.dp)) {
            Row(Modifier.fillMaxSize().weight(0.17f), Arrangement.spacedBy(16.dp)) {
                Couleur("nuit", "Fond", Couleurs.nuit); Couleur("nuit1", "Posé dessus", Couleurs.nuit1)
                Couleur("nuit2", "À toucher", Couleurs.nuit2); Couleur("bleu", "Déjà chargé", Couleurs.bleu)
                Couleur("brume", "Secondaire", Couleurs.brume); Couleur("lune", "Principal", Couleurs.lune)
                Couleur("rose", "Énergie", Couleurs.rose)
            }
            Row(Modifier.fillMaxSize().weight(0.83f), Arrangement.spacedBy(56.dp)) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(24.dp)) {
                    Column {
                        Affiche("3\u00A0h\u00A010", "Fin à", "19:52")
                        Text("affiche, 104, puis titre, 40", style = Textes.note, color = Couleurs.brume)
                    }
                    Style("repere, 20", "80 %", Textes.repere); Style("corps, 18", "J'ai lancé la recharge !", Textes.corps)
                    Style("note, 15", "35 kWh, environ 21 €", Textes.note)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                        TypeRecharge.entries.forEach { Icon(painterResource(it.icone), null, Modifier.size(36.dp), tint = Couleurs.lune) }
                        Icon(painterResource(R.drawable.ic_reglages), null, Modifier.size(28.dp), tint = Couleurs.brume)
                        Icon(painterResource(R.drawable.ic_app), null, Modifier.background(Couleurs.nuit1, Formes.surface).size(56.dp), tint = Color.Unspecified)
                    }
                    Column(Modifier.width(364.dp)) {
                        LigneCrans("Avance, prise et rue", 10, 5..30, 5, ::formaterDuree) {}
                        LigneInterrupteur("Sonner aussi à la fin", true) {}
                        LigneInterrupteur("Sonner sur prise renforcée", false) {}
                    }
                }
                Column(Modifier.width(364.dp), Arrangement.spacedBy(20.dp)) {
                    Jauge(20, 80, TypeRecharge.RAPIDE_100, null, 80.dp, {}, {})
                    Jauge(20, 80, TypeRecharge.RUE_11, 43, 80.dp, {}, {}, onLacher = {})
                    Column {
                        LigneBorne(TypeRecharge.RUE_11, "3 h 10", true, 52.dp) {}
                        LigneBorne(TypeRecharge.RAPIDE_50, "43 min", false, 52.dp) {}
                    }
                    Message("Les notifications sont désactivées.", R.drawable.ic_cloche_barree) {}
                    Bouton("J'ai lancé la recharge !", principal = true) {}
                    Bouton("Partager l'heure de fin", principal = false, icone = R.drawable.ic_partage) {}
                }
            }
        }
    }

    @Composable private fun androidx.compose.foundation.layout.RowScope.Couleur(nom: String, role: String, couleur: Color) {
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Box(Modifier.fillMaxSize().weight(1f).background(couleur, Formes.surface).border(1.dp, Couleurs.nuit2, Formes.surface))
            Text(nom, style = Textes.corps, color = Couleurs.lune, modifier = Modifier.padding(top = 8.dp))
            Text(role, style = Textes.note.copy(fontSize = 13.sp), color = Couleurs.brume, maxLines = 1)
        }
    }

    @Composable private fun Style(nom: String, exemple: String, style: TextStyle) {
        Column {
            Text(exemple, style = style, color = Couleurs.lune, maxLines = 1)
            Text(nom, style = Textes.note, color = Couleurs.brume)
        }
    }
}
