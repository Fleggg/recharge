# Recharge e-2008

Application Android privée, jamais publiée sur le Play Store, installée sur deux téléphones. Elle répond à une question : à quelle heure cette Peugeot e-2008 aura-t-elle fini de charger ?

Le [README](README.md) décrit l'usage, l'organisation du code, l'origine de chaque chiffre, le design system et la publication. Le lire avant de modifier. Ce fichier contient ce que le README ne dit pas : les règles, les décisions déjà prises et les pièges.

## Règles de travail

- Répondre en français, direct et sans flatterie. Signaler un mauvais choix, même s'il vient d'être demandé.
- Pas de tiret long dans les textes en français : virgules ou parenthèses. Pas de titres numérotés.
- Faire ce qui est demandé, rien de plus. Une idée en plus se propose, elle ne s'implémente pas.
- Dire clairement ce qui n'a pas pu être vérifié.
- Quand une version est prête (tests au vert, captures regardées), la pousser sur GitHub sans attendre qu'on le demande. On travaille directement sur `main`, avec un message comme « Version 3.6 : ce qui change ».
- Le dépôt est public : aucun prénom, adresse, lieu de recharge ni secret, y compris dans les tests et les messages de commit.

## L'esprit de l'application

Sobre et simple. Dans le doute, retirer plutôt qu'ajouter. Un seul écran, plus une page Préférences derrière un engrenage, bleu nuit de jour comme de nuit, le rose réservé à l'énergie.

Retiré à la demande du propriétaire. Ne pas le remettre ni le proposer, sauf s'il le redemande lui-même :

- la météo, la localisation et la température de la batterie ;
- les heures de branchement et de débranchement ;
- la saisie des pourcentages au clavier : les poignées suffisent ;
- le titre « Recharge e-2008 » dans l'application ;
- les phrases d'explication, comme « Vitesse constante », « Branchée à » ou « Notification à » ;
- le prix mis en avant : il reste discret ;
- les quatre couleurs du suivi : une batterie qui se remplit et un repère à la cible les remplacent.

Déjà proposé et non retenu à ce jour. Ne plus le proposer spontanément. S'il demande des idées, en chercher d'autres :

- choisir une heure de départ et en déduire la cible ;
- recaler le niveau réel pendant la recharge, ou corriger un départ oublié ;
- apprendre des recharges passées ;
- boutons « Débranchée » et « Rappeler dans 10 min » dans la notification ;
- alerte qui sonne même en silencieux ;
- lien qui arrête aussi le chrono de l'autre téléphone ;
- avertissement sur les frais d'occupation la nuit (la 1.1 les calculait, retirés avec l'heure de débranchement) ;
- autonomie en kilomètres : écartée, la voiture l'affiche mieux ;
- niveau de départ retenu d'une fois à l'autre, phrase d'avertissement au-delà de 80 % ;
- mise à jour installée sans passer par le navigateur ;
- cacher la borne 7,4 kW : écarté, c'est la puissance de la plupart des bornes de rue bruxelloises.

Une préférence n'a sa place que si les deux téléphones peuvent vouloir une valeur différente, ou si elle évite une nouvelle version. Le reste se décide dans le code.

## Commandes

JDK 21 et SDK Android 36. Android Studio crée `local.properties`, qui donne le chemin du SDK.

    ./gradlew :app:testDebugUnitTest -Proborazzi.test.record=true
    ./gradlew :app:assembleRelease

La première lance les tests et dessine les écrans dans `app/build/captures/`. **Regarder ces images après tout changement visuel** : les tests ne voient pas un écran laid. L'APK sort dans `app/build/outputs/apk/release/`.

## Publier

Suivre « Publier une nouvelle version » dans le README. À ne pas oublier :

- `apk/derniere-version.txt` est lu par les téléphones. L'APK, ce fichier et le README partent dans le même push.
- Chaque APK reste dans `apk/`. Ne jamais en remplacer un déjà publié : changer de numéro.
- Chaque publication ajoute 1 à `versionCode` et 0.1 à `versionName`. Un nouveau premier chiffre marque une refonte.
- Si l'apparence ou un chiffre visible change, refaire `docs/ecrans.png` (`1-reglage-rue`, `2-reglage-rapide` et `3-chrono`, côte à côte sur fond blanc) et `docs/design-system.png`, à partir de `app/build/captures/`.
- Une correction qui ne touche pas à l'application (README, ce fichier) se pousse sans nouvelle version.

La clé est dans `signature/`, ignoré par Git, donc absent de tout nouveau clone. Le propriétaire en garde une copie : la lui demander. **Ne jamais créer une autre clé de sa propre initiative** : les téléphones refuseraient la mise à jour. Si elle est vraiment perdue, il faut l'accord du propriétaire, une nouvelle empreinte dans `assetlinks.json`, puis désinstaller et réinstaller l'application sur les deux téléphones. Avant de publier, l'empreinte SHA-256 affichée par `apksigner verify --print-certs` doit commencer par `c486228d` et finir par `1fac09cf`.

## Chiffres de recharge

L'alerte, le partage et le compte à rebours reposent tous sur l'heure de fin.

- Ne changer une puissance, une perte ou un prix qu'avec une source, notée dans le README avec sa solidité. Un prix que le propriétaire a payé est une source suffisante.
- `ChargeModelTest.kt` compare le modèle à des mesures publiées et aux temps officiels de Peugeot. Un test qui échoue signale d'abord une erreur dans le modèle : ne pas élargir sa tolérance pour le faire passer.
- Aucune recharge réelle n'a encore été chronométrée sur cette voiture. Si le propriétaire donne un niveau de départ, une heure de lancement et une heure de fin réelle, comparer au modèle et lui dire l'écart. Un écart isolé peut venir de la borne (partagée, bridée, moins puissante qu'annoncé) : ne corriger le modèle que s'il se répète, puis l'ajouter au README et à `ChargeModelTest.kt`.

## Ce qui casse facilement

- **Liens partagés.** Leur format est lu par `LienPartage.kt` et par la page du dépôt [Fleggg.github.io](https://github.com/Fleggg/Fleggg.github.io). Changer l'un sans l'autre casse le partage, et les deux téléphones n'ont pas toujours la même version.
- **Noms de `TypeRecharge`** (`PRISE_14A`, `RUE_7`, `RUE_11`, `RAPIDE_50`, `RAPIDE_100`). Ils sont enregistrés sur les téléphones, écrits dans les liens et connus de la page web. Pour en renommer un, compléter `depuisNom` et faire accepter l'ancien nom par `LienPartage.lire`, qui exige aujourd'hui le nom exact. Un téléphone pas encore à jour refusera quand même le nouveau nom : le plus sûr est de ne pas renommer.
- **`applicationId`, clé, `assetlinks.json`.** Ces trois éléments vont ensemble : en changer un empêche les liens de s'ouvrir dans l'application, et changer l'un des deux premiers empêche aussi la mise à jour.
- **Dépôt privé.** Les versions 3.2 et suivantes cherchent les mises à jour ici, sans compte. Passer ce dépôt en privé les couperait en silence.
- **Catégories de notification.** Android fige le son, la vibration et l'importance d'une catégorie dès sa création. Pour les changer dans le code, il faut un nouvel identifiant et supprimer l'ancien, comme la 3.8 l'a fait (`fin-de-recharge` devenu `alerte`). Le choix fait par l'utilisateur dans Android est alors perdu.
- **État de l'écran.** Toutes les valeurs affichées se calculent ensemble, en haut de `EcranRecharge`. Un calcul dispersé dans les blocs a déjà fait planter une version.
- **Glissement des poignées.** Deux mouvements peuvent arriver avant que l'écran se redessine. Comparer à la dernière valeur retenue dans le geste, pas à celle affichée.
- **Tests qui ne se terminent pas.** Un test Robolectric reste bloqué tant qu'une boîte de dialogue est ouverte, ou si une activité lancée par `createAndroidComposeRule` reçoit un autre lien. `NavigationTest.kt` montre comment faire.

## Ce qui n'a pas été vérifié

Confirmé sur un vrai téléphone : le signalement d'une nouvelle version. Inutile de le retester dans un émulateur.

Jamais vérifié sur un vrai téléphone, à la connaissance de ce fichier : la force des vibrations, l'aspect de la notification sur l'écran verrouillé, l'ouverture automatique d'un lien reçu par message l'ouverture des réglages de notification et la levée des restrictions de batterie.
