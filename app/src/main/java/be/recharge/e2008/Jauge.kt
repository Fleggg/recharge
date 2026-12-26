package be.recharge.e2008

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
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
import androidx.compose.ui.graphics.drawscope.clipRect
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt

private val POIGNEE = 5.dp
private val DEPASSEMENT = 10.dp
private val INTERVALLE = 5.dp
private val REPERE = 3.dp
/** On saisit une poignée jusqu'à cette distance. */
private val PRISE = 28.dp

private const val AUCUNE = 0
private const val GAUCHE = 1
private const val DROITE = 2

/** La place des pourcentages suit la taille de texte choisie dans le téléphone. */
@Composable
private fun placeChiffres(): Dp = with(LocalDensity.current) { Textes.repere.lineHeight.toDp() } + 4.dp

/**
 * La batterie de la voiture, et l'élément central de l'application.
 *
 * Sans [niveau], c'est un curseur à deux poignées. Son contour suit la puissance que la voiture accepte :
 * plat sur une borne lente, en pente douce sur une borne rapide.
 *
 * Avec un [niveau], c'est l'avancement de la recharge : une batterie qui se remplit, comme sur un
 * téléphone, et un repère à la cible. Le point de départ et la courbe n'y servent plus à rien. Avec
 * [onLacher], ce repère est une poignée : [onCible] suit le doigt, puis [onLacher] valide, ou annule si
 * Android a interrompu le geste.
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
    onLacher: ((valide: Boolean) -> Unit)? = null,
) {
    val mesure = rememberTextMeasurer()
    val suivi = niveau != null
    val contour = contourAnime(remember(type, suivi) { if (suivi) PLAT else contour(type) })
    val retour = LocalHapticFeedback.current

    val departActuel by rememberUpdatedState(depart)
    val cibleActuelle by rememberUpdatedState(cible)
    val changerDepart by rememberUpdatedState(onDepart)
    val changerCible by rememberUpdatedState(onCible)
    val niveauActuel by rememberUpdatedState(niveau)
    val lacher by rememberUpdatedState(onLacher)
    var tenue by remember { mutableIntStateOf(AUCUNE) }

    // Au lancement, le rose redescend de la cible au niveau réel, puis remonte pendant la charge.
    val rempli by animateFloatAsState((niveau ?: cible).toFloat(), tween(if (niveau == null) 0 else Mouvements.MOYEN), label = "niveau")

    // Un cran léger à chaque pourcent, plus net tous les 10 : on règle sans fixer le chiffre.
    fun vibrer(p: Int, versCible: Boolean) = retour.performHapticFeedback(
        when {
            versCible && p == CRAN -> HapticFeedbackType.LongPress
            p % 10 == 0 -> HapticFeedbackType.SegmentTick
            else -> HapticFeedbackType.SegmentFrequentTick
        },
    )

    val gestes = if (niveau != null && onLacher == null) Modifier else if (niveau != null) Modifier
        .systemGestureExclusion()
        .pointerInput(suivi) {
            // Pendant la recharge, un appui ne change rien : il faut saisir la poignée et la faire glisser.
            awaitEachGesture {
                val appui = awaitFirstDown()
                val poignee = size.width * cibleActuelle / 100f
                if (abs(appui.position.x - poignee) > PRISE.toPx()) return@awaitEachGesture
                val debut = awaitHorizontalTouchSlopOrCancellation(appui.id) { mouvement, _ -> mouvement.consume() }
                    ?: return@awaitEachGesture
                tenue = DROITE
                var dernier = cibleActuelle
                // Mesuré à l'appui, pas au début du glissement : sinon la poignée garderait un retard sur le doigt.
                val ecart = poignee - appui.position.x
                val deplacer: (Float) -> Unit = { x ->
                    val p = accrocher((x + ecart) / size.width * 100).coerceIn(((niveauActuel ?: 0) + 1).coerceAtMost(100), 100)
                    if (p != dernier) {
                        dernier = p
                        vibrer(p, versCible = true)
                        changerCible(p)
                    }
                }
                deplacer(debut.position.x)
                val valide = horizontalDrag(debut.id) {
                    deplacer(it.position.x)
                    it.consume()
                }
                tenue = AUCUNE
                lacher?.invoke(valide)
            }
        } else Modifier
        .systemGestureExclusion()
        .pointerInput(suivi) {
            fun abscisse(pourcent: Int) = size.width * pourcent / 100f
            awaitEachGesture {
                val appui = awaitFirstDown()
                val x0 = appui.position.x
                val versDepart = abs(x0 - abscisse(departActuel))
                val versCible = abs(x0 - abscisse(cibleActuelle))
                val prendDepart = if (versDepart == versCible) x0 < abscisse(departActuel) else versDepart < versCible
                tenue = if (prendDepart) GAUCHE else DROITE
                // Retenu ici : deux mouvements peuvent arriver avant que l'écran se redessine.
                var dernier = if (prendDepart) departActuel else cibleActuelle
                val deplacer: (Float) -> Unit = { x ->
                    val vise = x / size.width * 100
                    val p = if (prendDepart) vise.roundToInt().coerceIn(0..99) else accrocher(vise).coerceIn(1..100)
                    if (p != dernier) {
                        dernier = p
                        vibrer(p, versCible = !prendDepart)
                        if (prendDepart) changerDepart(p) else changerCible(p)
                    }
                }
                // Doigt posé près de la poignée : elle garde son écart au doigt, donc elle ne saute pas.
                val poignee = abscisse(if (prendDepart) departActuel else cibleActuelle)
                val ecart = if (abs(x0 - poignee) <= PRISE.toPx()) poignee - x0 else 0f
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

            if (niveau == null) {
                // Trois morceaux, séparés par un intervalle où se logent les poignées.
                val demi = INTERVALLE.toPx() + POIGNEE.toPx() / 2
                val (xd, xc) = x(depart.toFloat()) to x(cible.toFloat())
                morceau(silhouette, 0f, xd - demi, haut, bas, Couleurs.bleu)
                morceau(silhouette, xd + demi, xc - demi, haut, bas, Couleurs.rose)
                morceau(silhouette, xc + demi, size.width, haut, bas, Couleurs.nuit1)
                barre(xd, haut, bas, epaisseur(tenue == GAUCHE))
                barre(xc, haut, bas, epaisseur(tenue == DROITE))
            } else {
                // Une seule batterie qui se remplit, et un repère là où elle s'arrêtera.
                val entiere = Path().apply { addRoundRect(RoundRect(Rect(0f, haut, size.width, bas), CornerRadius(16.dp.toPx()))) }
                clipPath(entiere) {
                    drawPath(silhouette, Couleurs.nuit2)
                    clipRect(right = x(rempli)) { drawPath(silhouette, Couleurs.rose) }
                }
                if (onLacher != null) {
                    barre(x(cible.toFloat()), haut, bas, epaisseur(tenue == DROITE))
                } else if (cible < 100) { // à 100 %, le bord de la batterie suffit
                    barre(x(cible.toFloat()), haut, bas, REPERE.toPx())
                }
            }

            val b = mesure.measure("$cible\u00A0%", Textes.repere)
            if (niveau == cible) {
                drawText(b, Couleurs.lune, Offset((x(cible.toFloat()) - b.size.width / 2f).coerceIn(0f, size.width - b.size.width), 0f))
            } else {
                val premier = niveau ?: depart
                val a = mesure.measure(if (niveau == null) AnnotatedString("$premier\u00A0%") else environ(premier), Textes.repere)
                val (xa, xb) = ecarter(a, x(premier.toFloat()), b, x(cible.toFloat()), 12.dp.toPx())
                drawText(a, Couleurs.lune, Offset(xa, 0f))
                drawText(b, if (niveau == null) Couleurs.lune else Couleurs.brume, Offset(xb, 0f))
            }
        }

        if (niveau == null) {
            // Les poignées dessinées n'existent pas pour TalkBack : on les décrit ici.
            val pas = (maxWidth - Espaces.toucher) / 100
            Poignee("Batterie actuelle", depart, 0f..99f, Modifier.offset(x = pas * depart), onDepart)
            Poignee("Charger jusqu'à", cible, 1f..100f, Modifier.offset(x = pas * cible), onCible)
        } else {
            Box(Modifier.fillMaxSize().semantics { contentDescription = "Batterie à $niveau % environ, sur $cible %" })
            if (onLacher != null) {
                val pas = (maxWidth - Espaces.toucher) / 100
                Poignee("Charger jusqu'à", cible, (niveau + 1f).coerceAtMost(100f)..100f, Modifier.offset(x = pas * cible)) {
                    onCible(it.coerceIn((niveau + 1).coerceAtMost(100), 100))
                    onLacher(true)
                }
            }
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

/** Une poignée s'épaissit quand on la tient. */
private fun DrawScope.epaisseur(tenue: Boolean) = POIGNEE.toPx() + if (tenue) 3.dp.toPx() else 0f

/** Un trait vertical qui dépasse de la batterie : une poignée, ou le repère de la cible. */
private fun DrawScope.barre(x: Float, haut: Float, bas: Float, largeur: Float) {
    val gauche = (x - largeur / 2).coerceIn(0f, size.width - largeur)
    val depassement = DEPASSEMENT.toPx()
    drawRoundRect(
        Couleurs.lune,
        Offset(gauche, haut - depassement),
        Size(largeur, bas - haut + depassement * 2),
        CornerRadius(largeur / 2),
    )
}

/** La cible la plus courante : la poignée s'y accroche. */
private const val CRAN = 80
private const val DEMI_CRAN = 1.5f
private const val AUTOUR = 5f

/**
 * Le pourcentage visé par le doigt, avec un cran à 80 % : il occupe presque quatre fois la place d'un
 * autre. Ses voisins se resserrent un peu, donc 79 et 81 % restent accessibles et rien ne saute.
 */
internal fun accrocher(vise: Float): Int {
    val ecart = vise - CRAN
    if (abs(ecart) >= AUTOUR) return vise.roundToInt()
    val reste = (abs(ecart) - DEMI_CRAN).coerceAtLeast(0f) * AUTOUR / (AUTOUR - DEMI_CRAN)
    return (CRAN + if (ecart < 0) -reste else reste).roundToInt()
}

/** « environ 43 % » : le niveau est calculé, pas lu dans la voiture. */
private fun environ(niveau: Int): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(color = Couleurs.brume, fontSize = Textes.note.fontSize)) { append("environ ") }
    append("$niveau\u00A0%")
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
private val PLAT = FloatArray(101) { 1f }

/**
 * Le contour pour ce type de borne, de 0 à 1. La courbe réelle est en escalier : on l'adoucit pour l'œil.
 * Un socle garde à la batterie sa forme de batterie, même quand la puissance devient très faible.
 * Sur une borne lente, seuls les 3 derniers pourcents ralentissent : trop étroit pour être dessiné.
 */
internal fun contour(type: TypeRecharge): FloatArray {
    if (!type.continu) return PLAT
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

/** Passe en douceur d'un contour à l'autre quand on change de borne ou qu'on lance la recharge. */
@Composable
private fun contourAnime(vise: FloatArray): (Int) -> Float {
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
