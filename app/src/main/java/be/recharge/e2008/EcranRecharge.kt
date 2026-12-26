package be.recharge.e2008

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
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
private class Gabarit(
    val affiche: Int,
    val ligne: Dp,
    val ecart: Dp,
    /** Marge du haut pendant le réglage, puis descente du bloc vers le centre pendant le chrono. */
    val tete: Dp,
    val descente: Dp,
    val batterie: Dp,
    val batterieEnCours: Dp,
)

/** Le temps de rattraper un « Arrêter » touché par erreur. */
private const val REPRENDRE_MS = 10_000L
/** « Reprendre » prend la place d'« Arrêter » : un double appui ne doit pas toucher les deux. */
private const val DOUBLE_APPUI_MS = 500L

private val ORDINAIRE = Gabarit(104, ligne = 52.dp, ecart = Espaces.ecart, tete = 40.dp, descente = 64.dp, batterie = 80.dp, batterieEnCours = 128.dp)
private val COMPACT = Gabarit(88, ligne = 48.dp, ecart = Espaces.grand, tete = 24.dp, descente = 40.dp, batterie = 72.dp, batterieEnCours = 112.dp)
private val PETIT = Gabarit(72, ligne = 48.dp, ecart = Espaces.moyen, tete = 8.dp, descente = 8.dp, batterie = 56.dp, batterieEnCours = 80.dp)

/**
 * L'écran principal. Sans [recharge], on règle et on lance. Avec une [recharge], on suit le chrono :
 * la liste s'efface et l'essentiel descend vers le centre.
 */
@Composable
fun EcranRecharge(
    reglages: Reglages,
    recharge: Recharge?,
    preferences: Preferences,
    alerteAutorisee: Boolean,
    onRetenir: (Reglages) -> Unit,
    onLancer: (Recharge) -> Unit,
    onArreter: () -> Unit,
    onReprendre: (Recharge) -> Unit,
    onViser: (Recharge) -> Unit,
    onPartager: (Recharge) -> Unit,
    onAutoriserAlerte: () -> Unit,
    onPreferences: () -> Unit,
    nouveaute: Version? = null,
    onTelecharger: (Version) -> Unit = {},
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

    var arretee by remember { mutableStateOf<Recharge?>(null) }
    var reprendrePret by remember { mutableStateOf(false) }
    LaunchedEffect(arretee) {
        delay(DOUBLE_APPUI_MS)
        reprendrePret = true
        delay(REPRENDRE_MS - DOUBLE_APPUI_MS)
        arretee = null
    }

    // La cible que le doigt est en train de choisir pendant la recharge.
    var visee by remember(recharge) { mutableStateOf<Int?>(null) }

    // Tout est calculé ici, ensemble : les blocs de l'écran peuvent se redessiner séparément.
    val enCharge = recharge != null && maintenant < recharge.fin
    val vue = when {
        recharge == null -> vueReglage(depart, cible, type, maintenant, preferences)
        enCharge -> vueEnCours(visee?.let { recharge.viser(it, maintenant) } ?: recharge, maintenant, preferences)
            .copy(niveau = recharge.niveau(maintenant)) // la batterie ne bouge pas pendant qu'on déplace la cible
        else -> vueEnCours(recharge, maintenant, preferences)
    }
    val retour = LocalHapticFeedback.current

    val haut: @Composable (Gabarit) -> Unit = { gabarit ->
        val aReprendre = arretee
        val reglage = recharge == null
        val tete by animateDpAsState(if (reglage) gabarit.tete else Espaces.toucher + gabarit.descente, tween(Mouvements.MOYEN), label = "tete")
        val batterie by animateDpAsState(if (reglage) gabarit.batterie else gabarit.batterieEnCours, tween(Mouvements.MOYEN), label = "batterie")
        Column {
            Box(Modifier.fillMaxWidth().height(tete), contentAlignment = Alignment.TopEnd) {
                // Le texte s'aligne sur la marge de l'écran, sa zone à toucher déborde.
                Row(Modifier.offset(x = Espaces.moyen).wrapContentHeight(Alignment.Top, unbounded = true)) {
                    if (enCharge) {
                        Lien("Arrêter", { reprendrePret = false; arretee = recharge; onArreter() })
                    } else if (recharge == null && aReprendre != null) {
                        Lien("Reprendre", { if (reprendrePret) { arretee = null; onReprendre(aReprendre) } })
                    } else if (nouveaute != null) {
                        // Déborde vers le bas plutôt que de décaler l'écran. Sur un petit écran, il longe la durée.
                        val texte = if (gabarit === PETIT) "Version ${nouveaute.nom}" else "Version ${nouveaute.nom} disponible"
                        Lien(texte, { onTelecharger(nouveaute) }, point = true)
                    }
                    // Seulement pendant le réglage : le chrono reste seul à l'écran.
                    if (recharge == null && aReprendre == null) {
                        BoutonIcone(R.drawable.ic_reglages, "Préférences", Modifier.offset(x = -Espaces.petit / 2), onPreferences)
                    }
                }
            }
            AnimatedVisibility(!reglage) { Text(vue.etat, style = Textes.corps, color = Couleurs.brume) }
            Affiche(vue.valeur, vue.avantHeure, vue.heure, gabarit.affiche.sp)
            Spacer(Modifier.height(gabarit.ecart))
            Jauge(
                depart = vue.depart,
                cible = vue.cible,
                type = vue.type,
                niveau = vue.niveau,
                batterie = batterie,
                onDepart = {
                    depart = it.coerceIn(0, 99)
                    if (cible <= depart) cible = depart + 1
                },
                onCible = {
                    if (recharge != null) {
                        visee = it
                    } else {
                        cible = it.coerceIn(1, 100)
                        if (depart >= cible) depart = cible - 1
                    }
                },
                onLacher = if (recharge == null || !enCharge) null else { valide ->
                    val choisie = visee
                    if (valide && choisie != null && choisie != recharge.cible) onViser(recharge.viser(choisie, heure())) else visee = null
                },
            )
            Row(
                Modifier.fillMaxWidth().padding(top = Espaces.petit).heightIn(min = Espaces.grand),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (recharge != null) {
                    Icon(painterResource(vue.type.icone), null, Modifier.size(20.dp), tint = Couleurs.brume)
                    Spacer(Modifier.width(Espaces.petit))
                    Text(vue.type.nom, style = Textes.note, color = Couleurs.brume, modifier = Modifier.weight(1f))
                }
                Text(vue.energie, style = Textes.note, color = Couleurs.brume)
            }
        }
    }
    val bas: @Composable (Gabarit) -> Unit = { gabarit ->
        Column(Modifier.padding(top = Espaces.moyen)) {
            AnimatedVisibility(recharge == null, enter = fadeIn(tween(Mouvements.MOYEN)), exit = fadeOut(tween(Mouvements.COURT))) {
                Column(Modifier.selectableGroup()) {
                    TypeRecharge.entries.forEach {
                        LigneBorne(it, formaterDuree(estimer(depart, cible, it).minutes), it == type, gabarit.ligne) {
                            if (it != type) retour.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            type = it
                        }
                    }
                }
            }
            if (enCharge && !alerteAutorisee) {
                Message("Les notifications sont désactivées.", R.drawable.ic_cloche_barree, onAutoriserAlerte)
            }
        }
    }
    val action: @Composable () -> Unit = {
        when {
            recharge == null -> Bouton("J'ai lancé la recharge !", principal = true) {
                retour.performHapticFeedback(HapticFeedbackType.Confirm)
                onLancer(Recharge.lancer(depart, cible, type, heure()))
            }
            enCharge -> Bouton("Partager l'heure de fin", principal = false, icone = R.drawable.ic_partage) { onPartager(recharge) }
            else -> Bouton("Nouvelle recharge", principal = true, onClick = onArreter)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Couleurs.nuit).safeDrawingPadding()) {
        if (maxWidth >= 640.dp) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = Espaces.grand, vertical = Espaces.petit),
                Arrangement.spacedBy(Espaces.ecart),
            ) {
                Defilant(Modifier.weight(1f).fillMaxHeight()) { haut(PETIT) }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Defilant(Modifier.weight(1f)) { bas(PETIT) }
                    Box(Modifier.padding(vertical = Espaces.petit)) { action() }
                }
            }
        } else {
            val gabarit = when {
                maxHeight < 660.dp -> PETIT
                maxHeight < 780.dp -> COMPACT
                else -> ORDINAIRE
            }
            Column(Modifier.fillMaxSize().padding(horizontal = Espaces.grand)) {
                Defilant(Modifier.weight(1f)) {
                    haut(gabarit)
                    bas(gabarit)
                }
                Box(Modifier.padding(top = Espaces.moyen, bottom = Espaces.moyen)) { action() }
            }
        }
    }
}

/** Les textes et les niveaux à afficher, sans rien de graphique. */
internal data class Vue(
    val etat: String,
    val valeur: String,
    val avantHeure: String,
    val heure: String,
    val energie: String,
    val depart: Int,
    val cible: Int,
    val type: TypeRecharge,
    val niveau: Int?,
)

private fun energie(depart: Int, cible: Int, type: TypeRecharge, preferences: Preferences): String {
    val e = estimer(depart, cible, type, preferences.prixKwh(type))
    return "${formaterKwh(e.kwhBorne)}, environ ${formaterCout(e.cout)}"
}

internal fun vueReglage(depart: Int, cible: Int, type: TypeRecharge, maintenant: Long, preferences: Preferences = Preferences()): Vue {
    val minutes = estimer(depart, cible, type).minutes
    val fin = maintenant + minutes * MINUTE
    return Vue(
        etat = "",
        valeur = formaterDuree(minutes),
        avantHeure = "Fin ${avantHeure(maintenant, fin)}",
        heure = formaterHeure(fin),
        energie = energie(depart, cible, type, preferences),
        depart = depart, cible = cible, type = type, niveau = null,
    )
}

internal fun vueEnCours(r: Recharge, maintenant: Long, preferences: Preferences = Preferences()): Vue {
    val terminee = maintenant >= r.fin
    return Vue(
        etat = if (terminee) "Recharge terminée" else "Il reste",
        valeur = if (terminee) "${r.cible}\u00A0%" else formaterDuree(r.minutesRestantes(maintenant)),
        avantHeure = if (terminee) "Depuis" else "Fin ${avantHeure(maintenant, r.fin)}",
        heure = formaterHeure(r.fin),
        energie = energie(r.depart, r.cible, r.type, preferences),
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
