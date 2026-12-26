package be.recharge.e2008

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** La réponse : un grand nombre dont les unités s'effacent, puis l'heure de fin. */
@Composable
fun Affiche(valeur: String, avantHeure: String, heure: String, taille: TextUnit = Textes.affiche.fontSize) {
    Column {
        Text(
            unitesDiscretes(valeur, taille),
            style = Textes.affiche.copy(fontSize = taille, lineHeight = taille),
            color = Couleurs.lune,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Couleurs.brume)) { append("$avantHeure ") }
                append(heure)
            },
            style = Textes.titre,
            color = Couleurs.lune,
        )
    }
}

/** « 3 h 10 » : les chiffres se lisent de loin, « h », « min » et « % » restent en retrait. */
private fun unitesDiscretes(texte: String, taille: TextUnit): AnnotatedString = buildAnnotatedString {
    val unite = SpanStyle(fontSize = taille * 0.46f, color = Couleurs.brume, letterSpacing = 0.sp)
    Regex("\\d+|\\D+").findAll(texte).forEach {
        if (it.value[0].isDigit()) append(it.value) else withStyle(unite) { append(it.value) }
    }
}

/** Une borne de la liste. */
@Composable
fun LigneBorne(type: TypeRecharge, duree: String, choisie: Boolean, hauteur: Dp, onClick: () -> Unit) {
    val fond by animateColorAsState(if (choisie) Couleurs.nuit1 else Couleurs.nuit, tween(Mouvements.COURT), label = "fond")
    val discret by animateColorAsState(if (choisie) Couleurs.lune else Couleurs.brume, tween(Mouvements.COURT), label = "texte")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Formes.surface)
            .background(fond)
            .selectable(choisie, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = hauteur)
            .padding(horizontal = Espaces.moyen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(type.icone), null, Modifier.size(32.dp), tint = discret)
        Spacer(Modifier.width(Espaces.moyen))
        Text(type.nom, style = Textes.corps, color = discret, modifier = Modifier.weight(1f))
        Text(duree, style = Textes.repere, color = discret)
    }
}

/**
 * Le bouton du bas de l'écran. [principal] : l'action attendue, en clair sur la nuit.
 * Sinon : une action utile mais facultative.
 */
@Composable
fun Bouton(texte: String, principal: Boolean, icone: Int? = null, onClick: () -> Unit) {
    val encre = if (principal) Couleurs.nuit else Couleurs.lune
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Formes.bouton)
            .background(if (principal) Couleurs.lune else Couleurs.nuit2)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = Espaces.grand, vertical = Espaces.petit),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) {
            Icon(painterResource(icone), null, Modifier.size(22.dp), tint = encre)
            Spacer(Modifier.width(12.dp))
        }
        Text(texte, style = Textes.corps, color = encre)
    }
}

/** Une action en retrait, dans un coin. Le [point] signale du nouveau. */
@Composable
fun Lien(texte: String, onClick: () -> Unit, point: Boolean = false) {
    Row(
        Modifier
            .clip(Formes.surface)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = Espaces.toucher)
            .padding(horizontal = Espaces.moyen),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (point) {
            Box(Modifier.size(Espaces.petit).clip(CircleShape).background(Couleurs.lune))
            Spacer(Modifier.width(Espaces.petit))
        }
        Text(texte, style = if (point) Textes.note else Textes.corps, color = Couleurs.brume)
    }
}

/** Une information qui mène à un réglage : l'icône dit quoi, le chevron dit qu'on peut toucher. */
@Composable
fun Message(texte: String, icone: Int, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(Formes.surface)
            .background(Couleurs.nuit1)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = Espaces.toucher)
            .padding(horizontal = Espaces.moyen, vertical = Espaces.petit),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icone), null, Modifier.size(24.dp), tint = Couleurs.brume)
        Text(texte, style = Textes.note, color = Couleurs.lune, modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Couleurs.brume)
    }
}

/** Une icône à toucher, sans texte : [nom] est lu par TalkBack. */
@Composable
fun BoutonIcone(icone: Int, nom: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(Espaces.toucher).clip(CircleShape).clickable(role = Role.Button, onClickLabel = nom, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icone), nom, Modifier.size(24.dp), tint = Couleurs.brume) }
}

/** Une ligne de réglage : ce qu'on règle à gauche, sa valeur ou sa commande à droite. */
@Composable
fun LigneReglage(texte: String, modifier: Modifier = Modifier, icone: Int? = null, discret: Boolean = false, droite: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icone != null) {
            Icon(painterResource(icone), null, Modifier.size(28.dp), tint = Couleurs.brume)
            Spacer(Modifier.width(12.dp))
        }
        Text(
            texte,
            style = Textes.corps,
            color = if (discret) Couleurs.brume else Couleurs.lune,
            modifier = Modifier.weight(1f).padding(end = Espaces.moyen, top = Espaces.petit, bottom = Espaces.petit),
        )
        droite()
    }
}

/** Une ligne qui agit ou mène ailleurs. Sans [onClick], elle informe seulement. */
@Composable
fun LigneAction(texte: String, valeur: String = "", ailleurs: Boolean = false, onClick: (() -> Unit)?) {
    val geste = if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick)
    LigneReglage(texte, geste, discret = onClick == null) {
        Text(valeur, style = Textes.note, color = Couleurs.brume)
        if (ailleurs) {
            Spacer(Modifier.width(Espaces.petit))
            Icon(painterResource(R.drawable.ic_chevron), null, Modifier.size(20.dp), tint = Couleurs.brume)
        }
    }
}

/** Oui ou non. Allumé : clair, comme une action principale. Le rose reste à l'énergie. */
@Composable
fun LigneInterrupteur(texte: String, allume: Boolean, onChanger: (Boolean) -> Unit) {
    val retour = LocalHapticFeedback.current
    val piste by animateColorAsState(if (allume) Couleurs.lune else Couleurs.nuit2, tween(Mouvements.COURT), label = "piste")
    val bouton by animateColorAsState(if (allume) Couleurs.nuit else Couleurs.brume, tween(Mouvements.COURT), label = "bouton")
    val place by animateDpAsState(if (allume) 24.dp else 4.dp, tween(Mouvements.COURT), label = "place")
    LigneReglage(
        texte,
        Modifier.toggleable(allume, role = Role.Switch) {
            retour.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
            onChanger(it)
        },
    ) {
        Box(Modifier.size(52.dp, 32.dp).clip(CircleShape).background(piste), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.offset(x = place).size(24.dp).clip(CircleShape).background(bouton))
        }
    }
}

/** Une valeur qu'on ajuste par crans. Un appui, un cran. Maintenu, elle défile. */
@Composable
fun LigneCrans(
    texte: String,
    valeur: Int,
    plage: IntRange,
    pas: Int,
    ecrire: (Int) -> String,
    icone: Int? = null,
    onChanger: (Int) -> Unit,
) {
    val retour = LocalHapticFeedback.current
    fun vers(p: Int) {
        retour.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onChanger(p.coerceIn(plage))
    }
    LigneReglage(
        texte,
        // TalkBack voit un seul curseur, plutôt que deux boutons sans valeur.
        Modifier.clearAndSetSemantics {
            contentDescription = texte
            stateDescription = ecrire(valeur)
            progressBarRangeInfo = ProgressBarRangeInfo(valeur.toFloat(), plage.first.toFloat()..plage.last.toFloat(), (plage.last - plage.first) / pas - 1)
            setProgress { vers((it / pas).roundToInt() * pas); true }
        },
        icone,
    ) {
        // Le rond s'aligne sur la marge, sa zone à toucher déborde.
        Row(Modifier.offset(x = Espaces.petit), verticalAlignment = Alignment.CenterVertically) {
            BoutonCran(R.drawable.ic_moins, valeur > plage.first) { vers(valeur - pas) }
            Text(
                ecrire(valeur),
                style = Textes.repere,
                color = Couleurs.lune,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.widthIn(min = 64.dp),
            )
            BoutonCran(R.drawable.ic_plus, valeur < plage.last) { vers(valeur + pas) }
        }
    }
}

@Composable
private fun BoutonCran(icone: Int, actif: Boolean, onCran: () -> Unit) {
    val cran by rememberUpdatedState(onCran)
    val encoreActif by rememberUpdatedState(actif)
    val source = remember { MutableInteractionSource() }
    val appuye by source.collectIsPressedAsState()
    var defile by remember { mutableStateOf(false) }
    LaunchedEffect(appuye) {
        if (!appuye) return@LaunchedEffect
        defile = false
        delay(Mouvements.MAINTIEN)
        defile = true // le doigt qui se lève ne doit pas ajouter un cran de plus
        while (encoreActif) {
            cran()
            delay(Mouvements.DEFILEMENT)
        }
    }
    Box(
        Modifier.size(Espaces.toucher).clip(CircleShape)
            .clickable(source, LocalIndication.current, role = Role.Button) { if (!defile && encoreActif) cran() },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(32.dp).clip(CircleShape).background(if (actif) Couleurs.nuit2 else Couleurs.nuit1), contentAlignment = Alignment.Center) {
            Icon(painterResource(icone), null, Modifier.size(18.dp), tint = if (actif) Couleurs.lune else Couleurs.bleu)
        }
    }
}
