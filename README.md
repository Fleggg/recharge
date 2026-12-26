# Recharge e-2008

Application Android privée qui répond à une question : à quelle heure la Peugeot e-2008 aura-t-elle fini de charger ?

1. Régler le niveau actuel et le niveau voulu en glissant les deux poignées de la batterie.
2. Choisir la borne.
3. Toucher « J'ai lancé la recharge ! ». Le téléphone prévient 10 minutes avant la fin, même si l'application est fermée ou si le téléphone a redémarré.

Prévue pour la version 156 ch (batterie de 54 kWh, 51 kWh utiles) avec le chargeur embarqué 11 kW. Aucune connexion internet, aucune donnée envoyée.

## Installer

Android 8 ou plus récent. L'application n'est pas sur le Play Store : ouvrir l'APK sur le téléphone et autoriser l'installation depuis cette source.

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
| `Chrono.kt` | Recharge en cours, alarme, notification, reprise après redémarrage |
| `EcranRecharge.kt` | L'unique écran |
| `Batterie.kt` | La batterie : curseur à deux poignées, puis avancement |
| `Format.kt`, `Theme.kt` | Textes, couleurs, typographie |

## Compiler

Ouvrir le dossier dans Android Studio, ou, avec un JDK 21 et le SDK Android 36 :

    ./gradlew :app:testDebugUnitTest :app:assembleRelease

Augmenter `versionCode` dans `app/build.gradle.kts` à chaque nouvelle version.

## Clé de signature

La clé n'est pas dans ce dépôt. Pour signer une mise à jour, placer le dossier `signature/` (fichiers `recharge.p12` et `signature.properties`) à la racine. Android refuse une mise à jour signée avec une autre clé.

Sans ce dossier, la compilation fonctionne mais l'APK release n'est pas signé.

## Police

Barlow, de Jeremy Tribby, licence SIL Open Font License 1.1.
