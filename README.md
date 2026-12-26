# Recharge e-2008

**[Télécharger la dernière version : 3.1](https://github.com/Fleggg/recharge/raw/main/apk/Recharge-e2008-3.1.apk)** (Android 8 ou plus récent)

Application Android privée qui répond à une question : à quelle heure la Peugeot e-2008 aura-t-elle fini de charger ?

![Le réglage sur une borne de rue, puis sur une borne rapide, et le chrono en cours](docs/ecrans.png)

1. Régler le niveau actuel et le niveau voulu en glissant les deux poignées de la batterie.
2. Choisir la borne.
3. Toucher « J'ai lancé la recharge ! ».

Pendant la charge, l'heure de fin et le temps restant s'affichent sur l'écran verrouillé. Le téléphone prévient 10 minutes avant la fin, même si l'application est fermée ou si le téléphone a redémarré. « Partager l'heure de fin » envoie un message avec un lien. L'ouvrir lance le même chrono, et donc la même alerte, sur l'autre téléphone.

Prévue pour la version 156 ch (batterie de 54 kWh, 51 kWh utiles) avec le chargeur embarqué 11 kW. L'application ne se connecte pas à internet et n'envoie aucune donnée.

## Installer

L'application n'est pas sur le Play Store : ouvrir le lien ci-dessus sur le téléphone, puis l'APK téléchargé, et autoriser l'installation depuis cette source. Une nouvelle version s'installe par-dessus la précédente et garde les réglages.

## Versions

| Version | Date | Changements |
|---|---|---|
| [3.1](apk/Recharge-e2008-3.1.apk) | 26 décembre 2026 | Le lien partagé fait sonner l'autre téléphone |
| [3.0](apk/Recharge-e2008-3.0.apk) | 26 décembre 2026 | Nouveau design system, batterie redessinée, retour tactile sur les poignées |
| [2.1](apk/Recharge-e2008-2.1.apk) | 26 décembre 2026 | Temps restant sur l'écran verrouillé, partage de l'heure de fin, écran encore allégé |
| [2.0](apk/Recharge-e2008-2.0.apk) | 26 décembre 2026 | Refonte en bleu nuit, chrono, notification 10 minutes avant la fin |
| [1.1](apk/Recharge-e2008-1.1.apk) | 26 décembre 2026 | Heure de débranchement, frais d'occupation, météo (retirés depuis) |
| 1.0 | 26 décembre 2026 | Première version, APK non conservé |

Android refuse de revenir à une version plus ancienne : il faut d'abord désinstaller l'application.

## Modifier les prix ou les puissances

Tout est dans [`ChargeModel.kt`](app/src/main/java/be/recharge/e2008/ChargeModel.kt), énumération `TypeRecharge`.

| Borne | Vers la batterie | Pertes | Prix |
|---|---|---|---|
| Prise renforcée | 2,74 kW | 13 % | 0,40 €/kWh |
| 7,4 kW | 6,56 kW | 10 % | 0,62 €/kWh |
| 11 ou 22 kW | 9,66 kW | 8 % | 0,62 €/kWh |
| 50 kW | 43 kW au plus | 4 % | 0,71 €/kWh |
| 100 kW ou plus | courbe, 91 kW au plus | 4 % | 0,78 €/kWh |

## Origine des données

- **Temps** : tarif Peugeot Belgique du 1er mai 2026, temps de 20 à 80 % (11 h 10 sur prise renforcée, 4 h 40 en 7,4 kW, 3 h 10 en 11 kW, 27 min en rapide). Les puissances vers la batterie en sont déduites.
- **Forme de la courbe rapide** : EVKX, ramenée au temps officiel Peugeot (facteur 0,907).
- **Borne 50 kW** : plafond de 43 kW choisi pour tomber entre les temps publiés par EV Database et Fleet News (56 et 50 min de 10 à 80 %).
- **Pertes** : choisies d'après les mesures ADAC de 2022 et 2026 sur d'autres modèles. Aucune mesure trouvée pour la e-2008.
- **Prix des bornes** : enquête Testachats publiée le 4 décembre 2026. Pour « 100 kW ou plus », milieu entre 0,71 € (jusqu'à 150 kW) et 0,84 € (au-delà).
- **Prix sur prise** : estimation d'un tarif ménager wallon, taxes et réseau compris.

Limite connue : par temps froid, une recharge rapide dure plus longtemps qu'annoncé, et l'alerte arrive donc trop tôt. Une borne de 22 kW ou moins n'est presque pas concernée.

## Organisation du code

| Fichier | Rôle |
|---|---|
| `ChargeModel.kt` | Bornes, courbe de charge, durée, énergie, coût |
| `Chrono.kt` | Recharge en cours, temps restant, alerte, reprise après redémarrage |
| `EcranRecharge.kt` | L'unique écran |
| `Jauge.kt` | La batterie : curseur à deux poignées, puis avancement |
| `Composants.kt`, `Design.kt` | Le design system |
| `LienPartage.kt` | Le lien qui lance le même chrono sur l'autre téléphone |
| `Format.kt` | Durées, heures, montants, message à partager |

## Lien partagé

Exemple : `https://fleggg.github.io/recharge/#20-80-RUE_11-1798301403-190`, soit départ, cible, borne, début en secondes Unix, durée en minutes. Tout est après le `#`, que le navigateur n'envoie jamais au serveur.

- Avec l'application installée, Android l'ouvre directement. Sinon, une page affiche l'heure de fin et un bouton vers l'application.
- La recharge lancée en dernier l'emporte. Toucher deux fois le même lien, ou son propre lien, ne change rien.
- Les deux chronos sont ensuite indépendants : arrêter l'un n'arrête pas l'autre.

La page et l'association avec l'application sont dans le dépôt [Fleggg.github.io](https://github.com/Fleggg/Fleggg.github.io). Il contient l'empreinte publique de la clé de signature : si la clé change, il faut la mettre à jour.

## Design system

![Couleurs, textes, icônes et composants](docs/design-system.png)

- **Une réponse par écran.** La durée d'abord, l'heure de fin ensuite, le reste en retrait. Les unités s'effacent devant les chiffres.
- **Une teinte, une couleur vive.** Le bleu nuit en paliers, et le rose pour une seule chose : l'énergie qu'on ajoute. Il ne sert ni aux boutons ni aux liens.
- **Cinq styles de texte.** Barlow étroit pour les chiffres, Barlow pour les mots.
- **Des multiples de 8.** Marges de 24, zones à toucher de 48 au moins.
- **Du mouvement pour montrer un changement**, jamais pour décorer.

Un écran n'utilise que ce que définissent `Design.kt` et `Composants.kt`. `DesignTest.kt` vérifie les contrastes, et `PlancheTest.kt` redessine la planche ci-dessus dans `app/build/captures/`.

## Compiler

Ouvrir le dossier dans Android Studio, ou, avec un JDK 21 et le SDK Android 36 :

    ./gradlew :app:testDebugUnitTest :app:assembleRelease

## Publier une nouvelle version

1. Augmenter `versionCode` et `versionName` dans `app/build.gradle.kts`.
2. Compiler avec la clé de signature.
3. Copier l'APK dans `apk/`, sous le nom `Recharge-e2008-<version>.apk`.
4. Dans ce fichier, mettre à jour le lien du haut et ajouter une ligne au tableau des versions.

## Clé de signature

La clé n'est pas dans ce dépôt. Pour signer une mise à jour, placer le dossier `signature/` (fichiers `recharge.p12` et `signature.properties`) à la racine. Android refuse une mise à jour signée avec une autre clé.

Sans ce dossier, la compilation fonctionne mais l'APK release n'est pas signé.

## Police

Barlow, de Jeremy Tribby, licence SIL Open Font License 1.1.
