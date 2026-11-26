# ADR-0132 — Démonstration de l'application native sur simulateur iOS et émulateur Android, par Maestro

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigences** : Devis 4.5, 6.4, 6.8, 6.9, 16.11, 23.1, 23.6, 23.8, 23.9 (US-513 à US-515)
- **S'appuie sur** : ADR-0050 (tournée hors ligne), ADR-0078 (coffre chiffré), ADR-0085 (orientations), ADR-0118
  (effacement sur révocation), ADR-0129 (configuration gérée)
- **Migration** : aucune (Liquibase 178 et 179 réservés, non utilisés)

## Contexte et problème

L'application Expo (`telesoin-mobile`) n'était éprouvée que sous Node (logique, adaptateurs d'essai) et par le rendu
web d'Expo sous Playwright. Rien n'avait jamais tourné sur un système iOS ou Android : ni le trousseau réel
(`expo-secure-store`), ni AES-GCM sur Hermes, ni NetInfo, ni le module natif Kotlin `configuration-geree`, ni les zones
sûres et le clavier logiciel. Les critères qui exigent une démonstration (4.5, 6.8, 6.9, 16.11, 23.6, 23.9) restaient
« démonstration sur appareil réel ». Aucun appareil physique n'est disponible ici; un simulateur iOS (Xcode) et
l'émulateur Android le sont.

## Options considérées — outil de parcours

1. **Maestro** (retenue) : boîte noire par l'arbre d'accessibilité, sans rien ajouter à l'application; parcours YAML
   lisibles par l'équipe; mêmes parcours sur les deux systèmes; lecture de la hiérarchie (libellés, tailles réelles)
   pour l'accessibilité; installé sur le poste.
2. Detox : écartée — instrumente l'application (dépendance et configuration de construction), synchronisation à
   adapter à chaque version de React Native (0.86, nouvelle architecture), et les sélecteurs par `testID` ajoutent au
   code ce que les libellés accessibles disent déjà.
3. Appium : écartée — serveur, pilotes XCUITest et UiAutomator2, WebDriverAgent à signer; plus lourd pour le même
   résultat en boîte noire.
4. XCUITest et Espresso natifs : écartées — deux suites dans deux langages pour les mêmes parcours.

## Options considérées — serveur

1. **Doublure HTTP Node** (`outils/api-de-demonstration.mjs`, retenue) : ne sert que les adresses de l'intervenant,
   aux formes des contrats TypeScript; coupe ses connexions sur commande (réseau absent vu par `fetch`); dit ce
   qu'elle a reçu (une fois, à quelle heure de saisie). Les essais Playwright simulent l'API dans le navigateur
   (`page.route`), crochet qu'une application native n'a pas : il fallait un vrai serveur.
2. Pile réelle (`docker compose`, PostgreSQL, Keycloak) : écartée pour cette démonstration — elle éprouverait de
   nouveau le serveur, déjà couvert sur PostgreSQL (`TourneeSurPostgresTest`, BDD), au prix de plusieurs gigaoctets et
   minutes par passe; l'objet ici est l'appareil.

## Décision

- **Projets natifs non versionnés** (Continuous Native Generation) : `expo prebuild` les produit à chaque passe,
  `android/` et `ios/` sont ignorés; le plugin `configuration-geree.js` et le module local sont donc éprouvés tels que
  livrés. Construction de développement locale (Debug), sans signature de distribution. Sur Android, le code
  JavaScript est **embarqué dans l'APK** (`expo export:embed`) et aucune redirection vers Metro n'est posée : en mode
  avion, la construction de développement perdait Metro et affichait « Unable to load script » au lieu de l'écran
  hors ligne. iOS lit Metro (le simulateur garde le réseau de l'hôte, la coupure se fait dans la doublure).
- **Parcours Maestro** `telesoin-mobile/.maestro/*.yaml`, données `donnees/demonstration.json`, cas d'essai
  `cas-d-essai/US-513..515`. Le script `outils/demontrer-sur-appareils.sh` démarre doublure, Metro et appareil,
  installe, joue les parcours et fait entre eux ce qu'un parcours ne peut pas faire :
  - **réseau** : Android — vrai mode avion (`cmd connectivity airplane-mode`), l'application joignant l'hôte par
    `10.0.2.2`, chemin que le mode avion coupe; iOS — le simulateur n'a pas de mode avion : la doublure ferme chaque
    connexion sans répondre (même échec de `fetch`);
  - **configuration gérée** : iOS — `defaults write <paquet> com.apple.configuration.managed -dict …`, la clé où
    AppConfig dépose les valeurs; Android — le fichier des restrictions d'application que `DevicePolicyManager` écrit
    pour une console (`/data/system/users/0/res_<paquet>.xml`), écrit en `adb root` sur l'image `google_apis`, lu par
    `RestrictionsManager` dans le module natif;
  - **stockage** : copie du conteneur de l'application (AsyncStorage, préférences) et recherche des marqueurs de santé
    en clair (nom de l'usager, consigne, brouillon, note hors ligne); la clé du coffre doit être hors d'AsyncStorage;
  - **accessibilité** : `maestro hierarchy` à chaque état, `outils/verifier-hierarchie-maestro.mjs` exige un nom
    accessible et au moins 44 points de côté pour chaque élément touchable.
- Résultats, captures, journaux : `.maestro/resultats/<horodatage>/`, hors dépôt.

## Conséquences

- Positives : premier passage réel du trousseau, du chiffrement sur Hermes, de NetInfo, du module Kotlin et des zones
  sûres; rejouable par quiconque a Xcode, le SDK Android et Maestro.
- Négatives : un simulateur n'est pas un appareil — ni enclave sécurisée, ni Keystore matériel, ni vrai mode avion iOS,
  ni console MDM ni inscription; les critères qui exigent l'appareil réel restent 🟡, leur reste réduit à
  « appareil physique ». L'injection Android exige une image d'émulateur `google_apis` (root), non `google_play`.
- Constat d'exécution : voir la section « Exécution » ci-dessous.

## Exécution

À compléter par la passe du jour (chiffres réels dans la matrice).
