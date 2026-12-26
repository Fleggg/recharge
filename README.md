# Recharge e-2008

**[Télécharger la dernière version : 3.8](https://github.com/Fleggg/recharge/raw/main/apk/Recharge-e2008-3.8.apk)** (Android 8 ou plus récent)

Application Android privée qui répond à une question : à quelle heure la Peugeot e-2008 aura-t-elle fini de charger ?

![Le réglage sur une borne de rue, puis sur une borne rapide, et le chrono en cours](docs/ecrans.png)

1. Régler le niveau actuel et le niveau voulu en glissant les deux poignées de la batterie. Celle de droite s'accroche légèrement à 80 %.
2. Choisir la borne.
3. Toucher « J'ai lancé la recharge ! ».

Pendant la charge, une seule notification suit la recharge sur l'écran verrouillé : l'heure de fin et le temps restant, une alerte qui sonne et vibre 10 minutes avant la fin, puis « Charge finie ». Elle fonctionne même si l'application est fermée ou si le téléphone a redémarré. Sur une prise renforcée, où personne n'attend la place, elle change sans sonner.

Pour changer d'avis pendant la charge, glisser le repère de la cible : l'heure de fin et l'alerte suivent. L'autre téléphone ne le sait pas, il faut lui renvoyer le lien.

« Arrêter » se rattrape pendant 10 secondes avec « Reprendre ». Douze heures après la fin, l'application revient d'elle-même au réglage.

« Partager l'heure de fin » envoie un message avec un lien. L'ouvrir lance le même chrono, et donc la même alerte, sur l'autre téléphone.

Prévue pour la version 156 ch (batterie de 54 kWh, 51 kWh utiles) avec le chargeur embarqué 11 kW.

L'application ne se connecte à internet que pour lire sur GitHub le numéro de la dernière version, à chaque ouverture. Elle n'envoie rien sur la voiture ni sur les recharges.

## Préférences

L'engrenage en haut à droite s'affiche tant qu'aucune recharge n'est en cours. Tout prend effet aussitôt, et reste propre à chaque téléphone.

| Réglage | Par défaut |
|---|---|
| Avance de l'alerte, sur prise et dans la rue | 10 min (de 5 à 30) |
| Avance de l'alerte, sur borne rapide | 10 min (de 5 à 20) |
| Sonner aussi à la fin | Non |
| Sonner sur prise renforcée | Non |
| Prix du kWh de chaque borne | Voir [plus bas](#modifier-les-prix-ou-les-puissances) |

La page permet aussi de choisir le son et la vibration, de tester l'alerte, de lever les restrictions de batterie d'Android, de chercher une nouvelle version et de tout remettre par défaut.

Sans « Sonner sur prise renforcée », rien ne sonne sur une prise, même à la fin.

## Installer

L'application n'est pas sur le Play Store : ouvrir le lien ci-dessus sur le téléphone, puis l'APK téléchargé, et autoriser l'installation depuis cette source. Une nouvelle version s'installe par-dessus la précédente et garde les réglages.

À partir de la 3.2, un point en haut de l'écran signale une version plus récente. Le toucher télécharge l'APK. Il ne s'affiche pas pendant une recharge, et GitHub peut mettre 5 minutes à diffuser une nouvelle version.

## Versions

| Version | Date | Changements |
|---|---|---|
| [3.8](apk/Recharge-e2008-3.8.apk) | 26 décembre 2026 | Page Préférences, cible modifiable pendant la charge, alerte qui vibre, silence sur prise renforcée |
| [3.7](apk/Recharge-e2008-3.7.apk) | 26 décembre 2026 | Une seule notification, du lancement à « Charge finie », retour automatique au réglage, « Reprendre » après un arrêt par erreur |
| [3.6](apk/Recharge-e2008-3.6.apk) | 26 décembre 2026 | Titre de l'alerte raccourci : il n'est plus coupé sur l'écran verrouillé |
| [3.5](apk/Recharge-e2008-3.5.apk) | 26 décembre 2026 | Un cran à 80 % sur la poignée de droite |
| [3.4](apk/Recharge-e2008-3.4.apk) | 26 décembre 2026 | Nouvelle version cherchée à chaque ouverture, au lieu d'une fois par heure |
| [3.3](apk/Recharge-e2008-3.3.apk) | 26 décembre 2026 | Suivi de la recharge plus lisible : une batterie qui se remplit, un repère à la cible |
| [3.2](apk/Recharge-e2008-3.2.apk) | 26 décembre 2026 | Durées, pertes et prix recalés sur des mesures, signalement des nouvelles versions |
| [3.1](apk/Recharge-e2008-3.1.apk) | 26 décembre 2026 | Le lien partagé fait sonner l'autre téléphone |
| [3.0](apk/Recharge-e2008-3.0.apk) | 26 décembre 2026 | Nouveau design system, batterie redessinée, retour tactile sur les poignées |
| [2.1](apk/Recharge-e2008-2.1.apk) | 26 décembre 2026 | Temps restant sur l'écran verrouillé, partage de l'heure de fin, écran encore allégé |
| [2.0](apk/Recharge-e2008-2.0.apk) | 26 décembre 2026 | Refonte en bleu nuit, chrono, notification 10 minutes avant la fin |
| [1.1](apk/Recharge-e2008-1.1.apk) | 26 décembre 2026 | Heure de débranchement, frais d'occupation, météo (retirés depuis) |
| 1.0 | 26 décembre 2026 | Première version, APK non conservé |

Android refuse de revenir à une version plus ancienne : il faut d'abord désinstaller l'application.

## Modifier les prix ou les puissances

Un prix se change dans les Préférences, pour un seul téléphone. Les valeurs d'origine sont dans [`ChargeModel.kt`](app/src/main/java/be/recharge/e2008/ChargeModel.kt), énumération `TypeRecharge`. Un prix laissé à sa valeur d'origine suit les versions suivantes.

| Borne | Vers la batterie | Pertes | Prix |
|---|---|---|---|
| Prise renforcée | 2,74 kW | 14 % | 0,41 €/kWh |
| 7,4 kW | 6,56 kW | 11,5 % | 0,62 €/kWh |
| 11 ou 22 kW | 9,66 kW | 11,5 % | 0,62 €/kWh |
| 50 kW | 43 kW au plus | 9 % | 0,71 €/kWh |
| 100 kW ou plus | courbe, 94 kW au plus | 9 % | 0,78 €/kWh |

Sur les trois premières, la puissance tombe à 2,7 kW à partir de 97 %.

## Origine des données

Vérifiées le 26 décembre 2026. « Mesuré » veut dire chronométré ou compté par un essai indépendant.

| Donnée | Valeur | Source | Solidité |
|---|---|---|---|
| Prise, borne de 7,4 kW, borne de 11 kW, de 20 à 80 % | 11 h 10, 4 h 40, 3 h 10 | Tarif Peugeot Belgique du 1er août 2026 | Bonne, chiffres officiels |
| Borne rapide, de 10 à 80 % | 29 min | ADAC, mesuré sur la e-2008 156 ch | Très bonne |
| Borne rapide, de 80 à 100 % | 44 min | Bevolt, mesuré : 43 min (e-308), 46 min (e-208) | Moyenne : 62 min sur la Jeep Avenger |
| Borne 50 kW, de 10 à 80 % | 50 min | Estimations publiées de 46 à 56 min | Moyenne, aucune mesure trouvée |
| Borne de rue, de 97 à 100 % | environ 35 min | Deux propriétaires, Jeep Avenger et e-208 | Faible |
| Énergie d'une charge complète dans la rue | 57,6 kWh | ADAC, mesuré sur la e-2008 156 ch | Très bonne |
| Pertes sur borne rapide | 9 % | Énergie mesurée par l'ADAC (e-2008) et Bevolt (e-208, e-308) | Bonne |
| Pertes sur prise renforcée | 14 % | 3,2 kW pendant 11 h 10, chiffres Peugeot | Bonne |
| Prix des bornes | 0,62, 0,71 et 0,78 €/kWh | Testachats, prix réellement payés sur 72 bornes, décembre 2026 | Moyenne nationale |
| Prix sur prise | 0,41 €/kWh | Testachats, moyenne wallonne de septembre 2026 | Dépend du contrat |

- Pour « 100 kW ou plus », le prix est le milieu entre 0,71 € (jusqu'à 150 kW) et 0,84 € (au-delà).
- Jusqu'à 78 %, la courbe rapide vient d'EVKX. Un facteur de 0,94 la cale sur les relevés de l'ADAC : 39 % après 10 minutes, 64 % après 20 minutes, 80 % après 29 minutes, en partant de 10 %. Elle donne 26 minutes de 20 à 80 %, contre 27 annoncées par Peugeot.
- `ChargeModelTest.kt` compare le modèle à ces mesures à chaque compilation.

### Ce que l'application ne sait pas

- **Le froid.** Par 0 °C, la e-308 a mis 33 minutes au lieu de 28 de 10 à 80 % (Bevolt). En hiver, sur une borne rapide, l'alerte peut donc arriver 5 à 10 minutes trop tôt.
- **La borne.** Une borne partagée par deux voitures, ou bridée, donne moins que sa puissance affichée.
- **L'usure de la batterie.** Le calcul suppose 51 kWh utiles, comme neuve.

## Organisation du code

| Fichier | Rôle |
|---|---|
| `ChargeModel.kt` | Bornes, courbe de charge, durée, énergie, coût |
| `Chrono.kt` | Recharge en cours, temps restant, alerte, reprise après redémarrage |
| `EcranRecharge.kt` | L'écran principal : réglage, puis suivi |
| `EcranPreferences.kt`, `Preferences.kt` | La page Préférences, et ce qu'elle retient |
| `Jauge.kt` | La batterie : curseur à deux poignées, puis avancement |
| `Composants.kt`, `Design.kt` | Le design system |
| `LienPartage.kt` | Le lien qui lance le même chrono sur l'autre téléphone |
| `MiseAJour.kt` | Le signalement d'une version plus récente |
| `Format.kt` | Durées, heures, montants, message à partager |

## Lien partagé

Exemple : `https://fleggg.github.io/recharge/#20-80-RUE_11-1798301403-190`, soit départ, cible, borne, début en secondes Unix, durée en minutes. Tout est après le `#`, que le navigateur n'envoie jamais au serveur.

- Avec l'application installée, Android l'ouvre directement. Sinon, une page affiche l'heure de fin et un bouton vers l'application.
- La recharge lancée en dernier l'emporte. Toucher deux fois le même lien, ou son propre lien, ne change rien.
- Si la cible a changé depuis, le nouveau lien remplace l'ancien chrono. Un téléphone resté en 3.7 ou avant l'ignore.
- Les deux chronos sont ensuite indépendants : arrêter l'un n'arrête pas l'autre.

La page et l'association avec l'application sont dans le dépôt [Fleggg.github.io](https://github.com/Fleggg/Fleggg.github.io). Il contient l'empreinte publique de la clé de signature : si la clé change, il faut la mettre à jour.

## Design system

![Couleurs, textes, icônes et composants](docs/design-system.png)

- **Une réponse par écran.** La durée d'abord, l'heure de fin ensuite, le reste en retrait. Les unités s'effacent devant les chiffres.
- **Une teinte, une couleur vive.** Le bleu nuit en paliers, et le rose pour une seule chose : l'énergie. Pendant le réglage, celle qu'on va ajouter. Pendant la recharge, celle de la batterie. Il ne sert ni aux boutons ni aux liens.
- **Cinq styles de texte.** Barlow étroit pour les chiffres, Barlow pour les mots.
- **Des multiples de 8.** Marges de 24, zones à toucher de 48 au moins.
- **Du mouvement pour montrer un changement**, jamais pour décorer.

Un écran n'utilise que ce que définissent `Design.kt` et `Composants.kt`. `DesignTest.kt` vérifie les contrastes, et `PlancheTest.kt` redessine la planche ci-dessus dans `app/build/captures/`.

## Compiler

Ouvrir le dossier dans Android Studio, ou, avec un JDK 21 et le SDK Android 36 :

    ./gradlew :app:testDebugUnitTest :app:assembleRelease -Proborazzi.test.record=true

La dernière option dessine les écrans dans `app/build/captures/`.

## Publier une nouvelle version

1. Augmenter `versionCode` et `versionName` dans `app/build.gradle.kts`.
2. Dans `apk/derniere-version.txt`, écrire `<versionCode> <versionName>`. C'est ce fichier que lisent les téléphones : un test échoue s'il ne correspond pas à la version compilée.
3. Lancer les tests et compiler avec la clé de signature.
4. Copier l'APK dans `apk/`, sous le nom `Recharge-e2008-<version>.apk`.
5. Dans ce README, mettre à jour le lien du haut et ajouter une ligne au tableau des versions.
6. Pousser le tout en une seule fois, pour que l'APK soit en ligne quand il est signalé.

## Clé de signature

La clé n'est pas dans ce dépôt. Pour signer une mise à jour, placer le dossier `signature/` (fichiers `recharge.p12` et `signature.properties`) à la racine. Android refuse une mise à jour signée avec une autre clé.

Sans ce dossier, la compilation fonctionne mais l'APK release n'est pas signé.

## Police

Barlow, de Jeremy Tribby, licence SIL Open Font License 1.1.
