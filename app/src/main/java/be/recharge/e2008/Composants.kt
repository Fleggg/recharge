package be.recharge.e2008

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
