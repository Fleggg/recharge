package be.recharge.e2008

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

private val POIGNEE = 5.dp
private val DEPASSEMENT = 10.dp
private val INTERVALLE = 5.dp

private const val AUCUNE = 0
private const val GAUCHE = 1
private const val DROITE = 2

/** La place des pourcentages suit la taille de texte choisie dans le téléphone. */
@Composable
private fun placeChiffres(): Dp = with(LocalDensity.current) { Textes.repere.lineHeight.toDp() } + 4.dp

/**
 * La batterie de la voiture, et l'élément central de l'application. Son contour suit la puissance que
 * la voiture accepte : plat sur une borne lente, en pente douce sur une borne rapide.
 *
 * Sans [niveau], c'est un curseur à deux poignées. Avec un [niveau], c'est l'avancement de la recharge.
 */
@Composable
fun Jauge(
    depart: Int,
    cible: Int,
    type: TypeRecharge,
    niveau: Int?,
    batterie: Dp,
    onDepart: (Int) -> Unit,
    onCible: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mesure = rememberTextMeasurer()
    val contour = contourAnime(type)
    val retour = LocalHapticFeedback.current

    val departActuel by rememberUpdatedState(depart)
    val cibleActuelle by rememberUpdatedState(cible)
    val changerDepart by rememberUpdatedState(onDepart)
    val changerCible by rememberUpdatedState(onCible)
    var tenue by remember { mutableIntStateOf(AUCUNE) }

    // Au lancement, le rose se vide jusqu'au niveau réel, puis se remplit pendant la charge.
    val rempli by animateFloatAsState((niveau ?: cible).toFloat(), tween(if (niveau == null) 0 else Mouvements.MOYEN), label = "niveau")

    val gestes = if (niveau != null) Modifier else Modifier
        .systemGestureExclusion()
        .pointerInput(Unit) {
            fun abscisse(pourcent: Int) = size.width * pourcent / 100f
            awaitEachGesture {
                val appui = awaitFirstDown()
                val x0 = appui.position.x
                val versDepart = abs(x0 - abscisse(departActuel))
                val versCible = abs(x0 - abscisse(cibleActuelle))
                val prendDepart = if (versDepart == versCible) x0 < abscisse(departActuel) else versDepart < versCible
                tenue = if (prendDepart) GAUCHE else DROITE
                val deplacer: (Float) -> Unit = { x ->
                    val p = (x / size.width * 100).roundToInt().coerceIn(if (prendDepart) 0..99 else 1..100)
                    if (p != if (prendDepart) departActuel else cibleActuelle) {
                        // Un cran léger à chaque pourcent, plus net tous les 10 : on règle sans fixer le chiffre.
                        retour.performHapticFeedback(
                            if (p % 10 == 0) HapticFeedbackType.SegmentTick else HapticFeedbackType.SegmentFrequentTick,
                        )
                        if (prendDepart) changerDepart(p) else changerCible(p)
                    }
                }
                // Doigt posé près de la poignée : elle garde son écart au doigt, donc elle ne saute pas.
                val poignee = abscisse(if (prendDepart) departActuel else cibleActuelle)
                val ecart = if (abs(x0 - poignee) <= 28.dp.toPx()) poignee - x0 else 0f
                if (ecart == 0f) deplacer(x0)
                appui.consume()
                horizontalDrag(appui.id) {
                    deplacer(it.position.x + ecart)
                    it.consume()
                }
                tenue = AUCUNE
            }
        }

    val chiffres = placeChiffres()
    BoxWithConstraints(modifier.fillMaxWidth().height(chiffres + DEPASSEMENT * 2 + batterie)) {
        Canvas(Modifier.fillMaxSize().then(gestes)) {
            val haut = (chiffres + DEPASSEMENT).toPx()
            val bas = size.height - DEPASSEMENT.toPx()
            fun x(pourcent: Float) = size.width * pourcent / 100f

            val silhouette = Path().apply {
                moveTo(0f, bas)
                for (i in 0..100) lineTo(x(i.toFloat()), bas - (bas - haut) * contour(i))
                lineTo(size.width, bas)
                close()
            }

            // Les morceaux de batterie, séparés par un intervalle où se logent les poignées.
            val limites = if (niveau == null) listOf(depart.toFloat(), cible.toFloat())
            else listOf(depart.toFloat(), rempli.coerceIn(depart.toFloat(), cible.toFloat()), cible.toFloat())
            val couleurs = if (niveau == null) listOf(Couleurs.bleu, Couleurs.rose, Couleurs.nuit1)
            else listOf(Couleurs.bleu, Couleurs.rose, Couleurs.nuit2, Couleurs.nuit1)
            val demi = if (niveau == null) INTERVALLE.toPx() + POIGNEE.toPx() / 2 else 1.5.dp.toPx()
            for (i in couleurs.indices) {
                // Sans poignée, un morceau qui touche 0 ou 100 % va jusqu'au bord, avec ses coins ronds.
                val auBord = { limite: Float, bord: Float -> niveau != null && limite == bord }
                val gauche = if (i == 0 || auBord(limites[i - 1], 0f)) 0f else x(limites[i - 1]) + demi
                val droite = if (i == couleurs.lastIndex || auBord(limites[i], 100f)) size.width else x(limites[i]) - demi
                morceau(silhouette, gauche, droite, haut, bas, couleurs[i])
            }

            if (niveau == null) {
                barre(x(depart.toFloat()), haut, bas, tenue == GAUCHE)
                barre(x(cible.toFloat()), haut, bas, tenue == DROITE)
            }

            val premier = niveau ?: depart
            val a = mesure.measure("$premier\u00A0%", Textes.repere)
            val b = mesure.measure("$cible\u00A0%", Textes.repere)
            val (xa, xb) = ecarter(a, x(premier.toFloat()), b, x(cible.toFloat()), 12.dp.toPx())
            drawText(a, Couleurs.lune, Offset(xa, 0f))
            if (niveau != cible) drawText(b, if (niveau == null) Couleurs.lune else Couleurs.brume, Offset(xb, 0f))
        }

        if (niveau == null) {
            // Les poignées dessinées n'existent pas pour TalkBack : on les décrit ici.
            val pas = (maxWidth - Espaces.toucher) / 100
            Poignee("Batterie actuelle", depart, 0f..99f, Modifier.offset(x = pas * depart), onDepart)
            Poignee("Charger jusqu'à", cible, 1f..100f, Modifier.offset(x = pas * cible), onCible)
        } else {
            Box(Modifier.fillMaxSize().semantics { contentDescription = "Batterie à $niveau % environ, sur $cible %" })
        }
    }
}

@Composable
private fun Poignee(
    nom: String,
    valeur: Int,
    plage: ClosedFloatingPointRange<Float>,
    modifier: Modifier,
    onChanger: (Int) -> Unit,
) {
    Box(
        modifier.width(Espaces.toucher).fillMaxHeight().semantics {
            contentDescription = nom
            stateDescription = "$valeur %"
            progressBarRangeInfo = ProgressBarRangeInfo(valeur.toFloat(), plage, 0)
            setProgress { onChanger(it.roundToInt()); true }
        },
    )
}

/** Un morceau de batterie : coins ronds vers l'extérieur, presque droits vers l'intérieur. */
private fun DrawScope.morceau(silhouette: Path, gauche: Float, droite: Float, haut: Float, bas: Float, couleur: Color) {
    if (droite - gauche < 1f) return
    val dehors = 16.dp.toPx().coerceAtMost((droite - gauche) / 2)
    val dedans = 4.dp.toPx().coerceAtMost((droite - gauche) / 2)
    val g = CornerRadius(if (gauche == 0f) dehors else dedans)
    val d = CornerRadius(if (droite == size.width) dehors else dedans)
    val forme = Path().apply { addRoundRect(RoundRect(Rect(gauche, haut, droite, bas), g, d, d, g)) }
    clipPath(forme) { drawPath(silhouette, couleur) }
}

/** Une poignée. Elle s'épaissit quand on la tient. */
private fun DrawScope.barre(x: Float, haut: Float, bas: Float, tenue: Boolean) {
    val largeur = POIGNEE.toPx() + if (tenue) 3.dp.toPx() else 0f
    val gauche = (x - largeur / 2).coerceIn(0f, size.width - largeur)
    val depassement = DEPASSEMENT.toPx()
    drawRoundRect(
        Couleurs.lune,
        Offset(gauche, haut - depassement),
        Size(largeur, bas - haut + depassement * 2),
        CornerRadius(largeur / 2),
    )
}

/** Centre deux textes sur leurs repères, en les écartant s'ils se touchent. */
private fun DrawScope.ecarter(a: TextLayoutResult, xa: Float, b: TextLayoutResult, xb: Float, ecart: Float): Pair<Float, Float> {
    var ga = (xa - a.size.width / 2f).coerceIn(0f, size.width - a.size.width)
    var gb = (xb - b.size.width / 2f).coerceIn(0f, size.width - b.size.width)
    val manque = ga + a.size.width + ecart - gb
    if (manque > 0) {
        ga -= manque / 2
        gb += manque / 2
        if (ga < 0) { gb -= ga; ga = 0f }
        val depasse = gb + b.size.width - size.width
        if (depasse > 0) { gb -= depasse; ga -= depasse }
    }
    return ga to gb
}

private const val SOCLE = 0.2

/**
 * Le contour pour ce type de borne, de 0 à 1. La courbe réelle est en escalier : on l'adoucit pour l'œil.
 * Un socle garde à la batterie sa forme de batterie, même quand la puissance devient très faible.
 * Sur une borne lente, seuls les 3 derniers pourcents ralentissent : trop étroit pour être dessiné.
 */
internal fun contour(type: TypeRecharge): FloatArray {
    if (!type.continu) return FloatArray(101) { 1f }
    val max = (0..100).maxOf { type.puissanceA(it) }
    var profil = DoubleArray(101) { type.puissanceA(it) / max }
    repeat(3) {
        val avant = profil
        profil = DoubleArray(101) { i ->
            val voisins = (i - 5).coerceAtLeast(0)..(i + 5).coerceAtMost(100)
            voisins.sumOf { avant[it] } / voisins.count()
        }
    }
    val sommet = profil.max()
    return FloatArray(101) { (SOCLE + (1 - SOCLE) * profil[it] / sommet).toFloat() }
}

/** Passe en douceur d'un contour à l'autre quand on change de borne. */
@Composable
private fun contourAnime(type: TypeRecharge): (Int) -> Float {
    val vise = remember(type) { contour(type) }
    var avant by remember { mutableStateOf(vise) }
    var apres by remember { mutableStateOf(vise) }
    val avancee = remember { Animatable(1f) }
    LaunchedEffect(vise) {
        if (apres !== vise) {
            avant = FloatArray(101) { avant[it] + (apres[it] - avant[it]) * avancee.value }
            apres = vise
            avancee.snapTo(0f)
            avancee.animateTo(1f, tween(Mouvements.MOYEN))
        }
    }
    return { i -> avant[i] + (apres[i] - avant[i]) * avancee.value }
}
