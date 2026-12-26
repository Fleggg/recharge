package be.recharge.e2008

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

private val HAUTEUR = 144.dp
private val HAUT_POUR_CHIFFRES = 36.dp

/** Les poignées débordent d'autant de chaque côté : la batterie, elle, s'aligne sur les textes. */
val RAYON_POIGNEE = 15.dp

/**
 * La batterie de la voiture. Sa silhouette est la puissance acceptée à chaque pourcentage : un bloc
 * plein sur une borne lente, la courbe réelle qui s'effondre après 80 % sur une borne rapide.
 *
 * Sans [niveau], c'est un curseur à deux poignées. Avec un [niveau], c'est l'avancement de la recharge.
 */
@Composable
fun Batterie(
    depart: Int,
    cible: Int,
    type: TypeRecharge,
    niveau: Int?,
    onDepart: (Int) -> Unit,
    onCible: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mesure = rememberTextMeasurer()
    val profil = profilAnime(type)

    val departActuel by rememberUpdatedState(depart)
    val cibleActuelle by rememberUpdatedState(cible)
    val changerDepart by rememberUpdatedState(onDepart)
    val changerCible by rememberUpdatedState(onCible)

    val gestes = if (niveau != null) Modifier else Modifier
        .systemGestureExclusion()
        .pointerInput(Unit) {
            val marge = RAYON_POIGNEE.toPx()
            val parPourcent = (size.width - 2 * marge) / 100
            fun abscisse(pourcent: Int) = marge + pourcent * parPourcent
            awaitEachGesture {
                val appui = awaitFirstDown()
                val x0 = appui.position.x
                val versDepart = abs(x0 - abscisse(departActuel))
                val versCible = abs(x0 - abscisse(cibleActuelle))
                val prendDepart = if (versDepart == versCible) x0 < abscisse(departActuel) else versDepart < versCible
                val deplacer: (Float) -> Unit = { x ->
                    val p = ((x - marge) / parPourcent).roundToInt().coerceIn(0, 100)
                    if (prendDepart) changerDepart(p) else changerCible(p)
                }
                // Doigt posé sur la poignée : elle garde son écart au doigt, donc elle ne saute pas.
                val poignee = abscisse(if (prendDepart) departActuel else cibleActuelle)
                val ecart = if (abs(x0 - poignee) <= 28.dp.toPx()) poignee - x0 else 0f
                if (ecart == 0f) deplacer(x0)
                appui.consume()
                horizontalDrag(appui.id) {
                    deplacer(it.position.x + ecart)
                    it.consume()
                }
            }
        }

    BoxWithConstraints(modifier.fillMaxWidth().height(HAUTEUR)) {
        Canvas(Modifier.fillMaxSize().then(gestes)) {
            val marge = RAYON_POIGNEE.toPx()
            val largeur = size.width - 2 * marge
            val haut = HAUT_POUR_CHIFFRES.toPx()
            val bas = size.height - marge
            fun x(pourcent: Int) = marge + largeur * pourcent / 100f

            val silhouette = Path().apply {
                moveTo(x(0), bas)
                for (i in 0..100) lineTo(x(i), bas - (bas - haut) * profil(i))
                lineTo(x(100), bas)
                close()
            }
            val boitier = Path().apply {
                addRoundRect(RoundRect(Rect(x(0), haut, x(100), bas), CornerRadius(12.dp.toPx())))
            }
            val charge = niveau ?: cible
            clipPath(boitier) {
                clipRect(left = x(0), right = x(depart)) { drawPath(silhouette, Couleurs.batterie) }
                clipRect(left = x(depart), right = x(charge)) { drawPath(silhouette, Couleurs.rose) }
                clipRect(left = x(charge), right = x(cible)) {
                    drawPath(silhouette, Couleurs.nuitClaire)
                    drawPath(silhouette, Couleurs.rose, alpha = 0.35f)
                }
                clipRect(left = x(cible), right = x(100)) { drawPath(silhouette, Couleurs.nuitClaire) }
            }

            if (niveau == null) {
                poignee(x(depart), haut, bas, marge)
                poignee(x(cible), haut, bas, marge)
            } else {
                drawLine(Couleurs.lune, Offset(x(niveau), haut - 4.dp.toPx()), Offset(x(niveau), bas), 2.5.dp.toPx())
            }

            val gauche = mesure.measure("${niveau ?: depart}\u00A0%", Textes.poignee)
            val droite = mesure.measure("$cible\u00A0%", Textes.poignee)
            val (xGauche, xDroite) = ecarter(gauche, x(niveau ?: depart), droite, x(cible), 10.dp.toPx())
            drawText(gauche, Couleurs.lune, Offset(xGauche, 0f))
            if (niveau != cible) drawText(droite, Couleurs.rose, Offset(xDroite, 0f))
        }

        if (niveau == null) {
            // Les poignées dessinées n'existent pas pour TalkBack : on les décrit ici.
            val pas = (maxWidth - RAYON_POIGNEE * 2) / 100
            Poignee("Batterie actuelle", depart, 0f..99f, Modifier.offset(x = pas * depart).width(RAYON_POIGNEE * 2), onDepart)
            Poignee("Charger jusqu'à", cible, 1f..100f, Modifier.offset(x = pas * cible).width(RAYON_POIGNEE * 2), onCible)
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
        modifier.fillMaxHeight().semantics {
            contentDescription = nom
            stateDescription = "$valeur %"
            progressBarRangeInfo = ProgressBarRangeInfo(valeur.toFloat(), plage, 0)
            setProgress { onChanger(it.roundToInt()); true }
        },
    )
}

private fun DrawScope.poignee(x: Float, haut: Float, bas: Float, rayon: Float) {
    drawLine(Couleurs.lune, Offset(x, haut - 4.dp.toPx()), Offset(x, bas), 2.5.dp.toPx())
    drawCircle(Couleurs.lune, rayon, Offset(x, bas))
    for (sens in listOf(-1f, 1f)) {
        val pointe = Offset(x + sens * 8.5.dp.toPx(), bas)
        val recul = -sens * 4.dp.toPx()
        val demi = 4.dp.toPx()
        drawLine(Couleurs.nuit, pointe, pointe + Offset(recul, -demi), 2.dp.toPx(), StrokeCap.Round)
        drawLine(Couleurs.nuit, pointe, pointe + Offset(recul, demi), 2.dp.toPx(), StrokeCap.Round)
    }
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

/** Passe en douceur d'une silhouette à l'autre quand on change de borne. */
@Composable
private fun profilAnime(type: TypeRecharge): (Int) -> Float {
    val vise = remember(type) {
        val max = (0..100).maxOf { type.puissanceA(it) }
        FloatArray(101) { (type.puissanceA(it) / max).toFloat() }
    }
    var avant by remember { mutableStateOf(vise) }
    var apres by remember { mutableStateOf(vise) }
    val avancee = remember { Animatable(1f) }
    LaunchedEffect(vise) {
        if (apres !== vise) {
            avant = FloatArray(101) { avant[it] + (apres[it] - avant[it]) * avancee.value }
            apres = vise
            avancee.snapTo(0f)
            avancee.animateTo(1f, tween(320))
        }
    }
    return { i -> avant[i] + (apres[i] - avant[i]) * avancee.value }
}
