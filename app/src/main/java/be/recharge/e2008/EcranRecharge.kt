package be.recharge.e2008

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/** Ce que l'application retient d'une fois à l'autre. */
data class Reglages(val cible: Int = 80, val type: TypeRecharge = TypeRecharge.RUE_11)

/** Ce qui change selon la taille de l'écran. */
private class Gabarit(val duree: Int, val ligne: Dp, val espace: Dp)

/**
 * L'unique écran. Sans [recharge], on règle et on lance. Avec une [recharge], on suit le chrono.
 */
@Composable
fun EcranRecharge(
    reglages: Reglages,
    recharge: Recharge?,
    alerteAutorisee: Boolean,
    onRetenir: (Reglages) -> Unit,
    onLancer: (Recharge) -> Unit,
    onArreter: () -> Unit,
    onPartager: (Recharge) -> Unit,
    onAutoriserAlerte: () -> Unit,
    departInitial: Int = 20,
    horloge: () -> Long = System::currentTimeMillis,
) {
    var depart by rememberSaveable { mutableIntStateOf(minOf(departInitial, reglages.cible - 1)) }
    var cible by rememberSaveable { mutableIntStateOf(reglages.cible) }
    var type by rememberSaveable { mutableStateOf(reglages.type) }

    var maintenant by remember { mutableStateOf(horloge()) }
    val heure by rememberUpdatedState(horloge)
    val cycleDeVie = LocalLifecycleOwner.current
    LaunchedEffect(cycleDeVie, recharge) {
        cycleDeVie.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                maintenant = heure()
                delay(2_000)
            }
        }
    }
    LaunchedEffect(cible, type) {
        delay(400)
        onRetenir(Reglages(cible, type))
    }

    // Tout est calculé ici, ensemble : les blocs de l'écran peuvent se redessiner séparément.
    val vue = if (recharge != null) vueEnCours(recharge, maintenant) else vueReglage(depart, cible, type, maintenant)

    val resultat: @Composable (Gabarit) -> Unit = { gabarit ->
        Column {
            // Vide pendant le réglage, mais la ligne garde sa hauteur : rien ne bouge au lancement.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(vue.titre, style = Textes.ligne, color = Couleurs.brume, modifier = Modifier.weight(1f))
                if (recharge != null && maintenant < recharge.fin) Lien("Arrêter", Couleurs.brume, onArreter)
            }
            Text(
                vue.duree,
                style = Textes.duree.copy(fontSize = gabarit.duree.sp, lineHeight = gabarit.duree.sp),
                color = Couleurs.lune,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.semantics { heading() },
            )
            Text(vue.fin, style = Textes.fin, color = Couleurs.lune)
        }
    }
    val batterie: @Composable () -> Unit = {
        Column {
            Batterie(
                depart = vue.depart,
                cible = vue.cible,
                type = vue.type,
                niveau = vue.niveau,
                onDepart = {
                    depart = it.coerceIn(0, 99)
                    if (cible <= depart) cible = depart + 1
                },
                onCible = {
                    cible = it.coerceIn(1, 100)
                    if (depart >= cible) depart = cible - 1
                },
            )
            Text(
                vue.energie,
                style = Textes.detail,
                color = Couleurs.brume,
                modifier = Modifier.padding(start = RAYON_POIGNEE, top = 8.dp),
            )
        }
    }
    val choix: @Composable (Gabarit) -> Unit = { gabarit ->
        if (recharge == null) {
            Column(Modifier.selectableGroup()) {
                TypeRecharge.entries.forEach {
                    Borne(it, estimer(depart, cible, it).minutes, it == type, gabarit.ligne) { type = it }
                }
            }
        } else {
            // Même hauteur que la liste : rien ne bouge quand le chrono démarre.
            Box(Modifier.heightIn(min = gabarit.ligne * TypeRecharge.entries.size).padding(top = 8.dp)) {
                Suivi(recharge, maintenant, alerteAutorisee, onAutoriserAlerte)
            }
        }
    }
    val action: @Composable () -> Unit = {
        when {
            recharge == null -> Bouton("J'ai lancé la recharge !", Couleurs.rose, Couleurs.nuit) {
                onLancer(Recharge.lancer(depart, cible, type, heure()))
            }
            maintenant >= recharge.fin -> Bouton("Nouvelle recharge", Couleurs.rose, Couleurs.nuit, onArreter)
            // Même place et même forme que le bouton de lancement : un double appui n'arrête rien.
            else -> Bouton("Partager l'heure de fin", Couleurs.rose, Couleurs.nuit) { onPartager(recharge) }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Couleurs.nuit).safeDrawingPadding()) {
        if (maxWidth >= 640.dp) {
            val gabarit = Gabarit(duree = 76, ligne = 48.dp, espace = 14.dp)
            Row(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 14.dp), Arrangement.spacedBy(40.dp)) {
                Defilant(Modifier.weight(1f).fillMaxHeight()) {
                    Box(Modifier.padding(start = RAYON_POIGNEE)) { resultat(gabarit) }
                    batterie()
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Defilant(Modifier.weight(1f)) { choix(gabarit) }
                    action()
                }
            }
        } else {
            val gabarit = when {
                maxHeight < 660.dp -> Gabarit(duree = 68, ligne = 46.dp, espace = 10.dp)
                maxHeight < 760.dp -> Gabarit(duree = 80, ligne = 50.dp, espace = 14.dp)
                else -> Gabarit(duree = 92, ligne = 56.dp, espace = 18.dp)
            }
            val cote = Modifier.padding(horizontal = RAYON_POIGNEE)
            Column(Modifier.fillMaxSize().padding(horizontal = 24.dp - RAYON_POIGNEE)) {
                Defilant(Modifier.weight(1f)) {
                    Box(cote.padding(top = gabarit.espace)) { resultat(gabarit) }
                    Box(Modifier.padding(vertical = gabarit.espace)) { batterie() }
                    Box(cote.padding(bottom = gabarit.espace)) { choix(gabarit) }
                }
                Box(cote.padding(bottom = 16.dp)) { action() }
            }
        }
    }
}

/** Les textes et les niveaux à afficher, sans rien de graphique. */
internal data class Vue(
    val titre: String,
    val duree: String,
    val fin: String,
    val energie: String,
    val depart: Int,
    val cible: Int,
    val type: TypeRecharge,
    val niveau: Int?,
)

private fun energie(depart: Int, cible: Int, type: TypeRecharge): String {
    val e = estimer(depart, cible, type)
    return "${formaterKwh(e.kwhBorne)}, environ ${formaterCout(e.cout)}"
}

internal fun vueReglage(depart: Int, cible: Int, type: TypeRecharge, maintenant: Long): Vue {
    val minutes = estimer(depart, cible, type).minutes
    return Vue(
        titre = "",
        duree = formaterDuree(minutes),
        fin = "Fin ${formaterMoment(maintenant, maintenant + minutes * MINUTE)}",
        energie = energie(depart, cible, type),
        depart = depart, cible = cible, type = type, niveau = null,
    )
}

internal fun vueEnCours(r: Recharge, maintenant: Long): Vue {
    val terminee = maintenant >= r.fin
    return Vue(
        titre = if (terminee) "Recharge terminée" else "Il reste",
        duree = if (terminee) "${r.cible}\u00A0%" else formaterDuree(r.minutesRestantes(maintenant)),
        fin = if (terminee) "Depuis ${formaterHeure(r.fin)}" else "Fin ${formaterMoment(maintenant, r.fin)}",
        energie = energie(r.depart, r.cible, r.type),
        depart = r.depart, cible = r.cible, type = r.type, niveau = r.niveau(maintenant),
    )
}

/** Contenu réparti sur toute la hauteur, qui défile seulement s'il ne tient pas. */
@Composable
private fun Defilant(modifier: Modifier, contenu: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val hauteur = maxHeight
        Column(
            Modifier.verticalScroll(rememberScrollState()).fillMaxWidth().heightIn(min = hauteur),
            verticalArrangement = Arrangement.SpaceBetween,
        ) { contenu() }
    }
}

@Composable
private fun Borne(type: TypeRecharge, minutes: Int, choisie: Boolean, hauteur: Dp, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (choisie) Couleurs.nuitClaire else Color.Transparent)
            .selectable(choisie, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = hauteur)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(type.icone),
            contentDescription = null,
            tint = if (choisie) Couleurs.rose else Couleurs.brume,
            modifier = Modifier.size(32.dp),
        )
        Spacer(Modifier.width(16.dp))
        Text(type.nom, style = Textes.ligne, color = Couleurs.lune, modifier = Modifier.weight(1f))
        Text(
            formaterDuree(minutes),
            style = Textes.chiffreLigne,
            color = if (choisie) Couleurs.lune else Couleurs.brume,
        )
    }
}

/** Sous le chrono : la borne utilisée, et un avertissement si l'alerte ne peut pas sonner. */
@Composable
private fun Suivi(recharge: Recharge, maintenant: Long, alerteAutorisee: Boolean, onAutoriser: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(recharge.type.icone), null, Modifier.size(32.dp), tint = Couleurs.rose)
            Spacer(Modifier.width(14.dp))
            Text(recharge.type.nom, style = Textes.ligne, color = Couleurs.lune)
        }
        if (!alerteAutorisee && maintenant < recharge.fin) {
            Text("Les notifications sont bloquées : pas d'alerte avant la fin.", style = Textes.detail, color = Couleurs.brume)
            Lien("Autoriser les notifications", Couleurs.rose, onAutoriser)
        }
    }
}

/** Une action discrète. Sans `clip`, Compose étend la zone à toucher à 48 dp autour du texte. */
@Composable
private fun Lien(texte: String, couleur: Color, onClick: () -> Unit) {
    Text(
        texte,
        style = Textes.ligne,
        color = couleur,
        modifier = Modifier.clickable(null, ripple(bounded = false), role = Role.Button, onClick = onClick),
    )
}

@Composable
private fun Bouton(texte: String, fond: Color, encre: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(fond)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texte, style = Textes.bouton, color = encre, textAlign = TextAlign.Center)
    }
}
