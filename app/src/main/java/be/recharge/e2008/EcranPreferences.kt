package be.recharge.e2008

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Où en est la recherche d'une version plus récente. */
enum class Recherche(val texte: String) {
    JAMAIS("Vérifier"), EN_COURS("Vérification"), A_JOUR("À jour"), HORS_LIGNE("Pas de réseau")
}

/** Le temps d'annuler une remise par défaut. */
private const val ANNULER_MS = 10_000L

/** Ce qui se règle une fois pour toutes. Tout prend effet aussitôt : il n'y a rien à valider. */
@Composable
fun EcranPreferences(
    preferences: Preferences,
    batterieLibre: Boolean,
    nouveaute: Version?,
    recherche: Recherche,
    onChanger: (Preferences) -> Unit,
    onSonEtVibration: () -> Unit,
    onTester: () -> Unit,
    onBatterie: () -> Unit,
    onOrigine: () -> Unit,
    onVersion: () -> Unit,
    onFermer: () -> Unit,
) {
    var avantRemise by remember { mutableStateOf<Preferences?>(null) }
    LaunchedEffect(avantRemise) {
        delay(ANNULER_MS)
        avantRemise = null
    }
    val changer: (Preferences) -> Unit = {
        avantRemise = null
        onChanger(it)
    }

    Box(Modifier.fillMaxSize().background(Couleurs.nuit).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Espaces.grand),
        ) {
            BoutonIcone(R.drawable.ic_retour, "Retour", Modifier.offset(x = -(Espaces.toucher - 24.dp) / 2), onFermer)
            Text("Préférences", style = Textes.titre, color = Couleurs.lune, modifier = Modifier.semantics { heading() })

            Titre("Alerte")
            LigneCrans("Avance, prise et rue", preferences.avance, Preferences.AVANCES, Preferences.PAS_AVANCE, ::formaterDuree) {
                changer(preferences.copy(avance = it))
            }
            LigneCrans("Avance, borne rapide", preferences.avanceRapide, Preferences.AVANCES_RAPIDES, Preferences.PAS_AVANCE, ::formaterDuree) {
                changer(preferences.copy(avanceRapide = it))
            }
            LigneInterrupteur("Sonner aussi à la fin", preferences.sonnerFin) { changer(preferences.copy(sonnerFin = it)) }
            LigneInterrupteur("Sonner sur prise renforcée", preferences.sonnerSurPrise) { changer(preferences.copy(sonnerSurPrise = it)) }
            LigneAction("Son et vibration", ailleurs = true, onClick = onSonEtVibration)
            LigneAction("Tester l'alerte", onClick = onTester)

            Titre("Prix du kWh")
            TypeRecharge.entries.forEach { type ->
                LigneCrans(type.nom, preferences.centimes(type), Preferences.CENTIMES, 1, ::formaterPrix, type.icone) {
                    changer(preferences.avecPrix(type, it))
                }
            }

            Titre("Système")
            LigneAction("Restrictions de batterie", if (batterieLibre) "Levées" else "Actives", ailleurs = true, onClick = onBatterie)
            LigneAction("Origine des chiffres", ailleurs = true, onClick = onOrigine)
            LigneAction(
                "Version ${BuildConfig.VERSION_NAME}",
                if (nouveaute != null) "Installer la ${nouveaute.nom}" else recherche.texte,
                ailleurs = nouveaute != null,
                onClick = onVersion,
            )
            val avant = avantRemise
            when {
                avant != null -> LigneAction("Annuler la remise par défaut") { changer(avant) }
                preferences == Preferences() -> LigneAction("Tout est par défaut", onClick = null)
                else -> LigneAction("Tout remettre par défaut") {
                    onChanger(Preferences())
                    avantRemise = preferences
                }
            }
            Spacer(Modifier.height(Espaces.grand))
        }
    }
}

@Composable
private fun Titre(texte: String) {
    Text(
        texte,
        style = Textes.note,
        color = Couleurs.brume,
        modifier = Modifier.fillMaxWidth().padding(top = Espaces.grand, bottom = Espaces.petit).semantics { heading() },
    )
}
