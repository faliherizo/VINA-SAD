# Plan — US-634 : iOS, APNs et FCM (appel vidéo natif et sonnerie application fermée)

Établi le 2026-12-14. Le code est fait et éprouvé contre un simulateur fidèle aux contrats APNs et FCM v1
(ADR-0251, Liquibase 390/391). Ce qui reste dépend de comptes et d'outils, pas de code.

## Exigences visées

- 7.x (communication usager–intervenante) et critère 10.1 : l'usager répond à un appel vidéo sur son téléphone,
  application ouverte **et** application fermée (sonnerie).
- 18.x : aucune donnée clinique dans la poussée (déjà garanti : la poussée fait relire l'appel sous session).

## Constats

| Élément | État |
|---|---|
| Xcode sur ce Mac | **Hors d'usage** : Xcode 16.2 sur macOS 26.7.3 (`CoreDevice` : `_XPCTypeBool` introuvable). Ni construction iOS ni simulateur. |
| Construction Android | Fonctionne (dossier `android/`, émulateur, Maestro). |
| Compte EAS (Expo) | Non connecté sur ce poste. |
| Compte Apple Developer | ⛔ Aucun (organisme ou VINA). Requis pour un appareil réel et la clé APNs VoIP `.p8`. |
| Projet Firebase | ⛔ Aucun. Requis pour `google-services.json` (Android) et le compte de service FCM (API). |
| Parcours Maestro 13 et 14 sur OVH | À rejouer (doublure faite). |

## Étapes

### Étape 1 — Android, sonnerie réelle (le plus démontrable, ≈ ½ jour)

1. **Vous** : créer un projet Firebase de démonstration au nom de VINA (console Firebase, 5 min) ; y déclarer
   l'application Android (identifiant de paquet de `app.json`) ; télécharger `google-services.json` ; créer une clé de
   compte de service (rôle « Firebase Cloud Messaging API Admin »).
2. **Moi** : ranger la clé de service dans le coffre (OpenBao sur OVH, jamais dans le dépôt) ; brancher
   `PasserelleFcm` en profil `ovh` ; `google-services.json` hors dépôt, injecté à la construction.
3. **Moi** : construction Android `essai` vers l'API OVH ; émulateur avec Google Play ; Maestro 13 et 14 sur OVH
   (appel reçu application ouverte, puis tuée : sonnerie, répondre, refuser, manqué), filmés.

### Étape 2 — iOS en simulateur (interface et appel au premier plan, ≈ ½ jour)

PushKit ne livre rien à un simulateur : la sonnerie application fermée n'y est pas démontrable. L'appel au premier
plan (LiveKit natif, CallKit déclenché par l'application) l'est.

- **Voie A** — **vous** : installer Xcode 26 (Xcodes.app est présent ; identifiant Apple requis), puis **moi** :
  `expo run:ios` en simulateur, parcours Maestro iOS.
- **Voie B** — **vous** : `npx eas login` (compte Expo de VINA), puis **moi** : construction EAS « simulateur » dans le
  nuage, sans Xcode local ni compte Apple payant.

### Étape 3 — iOS réel, sonnerie VoIP (⛔ organisme ou VINA)

1. Compte Apple Developer (99 $ US/an) : identifiant d'équipe, identifiant d'application, capacités Push et VoIP.
2. Clé APNs `.p8` (autorisée VoIP) au coffre ; `PasserelleApnsVoip` en profil `ovh`.
3. Construction de développement sur un iPhone réel (EAS « internal » ou Xcode 26) ; appel application tuée.

Pour la production (Azure) : les comptes de l'organisme remplacent ceux de VINA, sans changement de code.

## Avancement

- 2026-12-14 : projet EAS `@vina-it-solution-inc/telesoin-mobile` créé; profil `simulateur-ovh` (API OVH).
  **Construction iOS réussie dans le nuage** (build `b66bc2c4-fdc4-4e78-9ef2-2af7fb32a6e5`) : l'application compile
  pour iOS avec LiveKit natif, CallKit et le module `sonnerie-voip`. Pour l'**exécuter**, il faut un simulateur iOS :
  Xcode 26 sur ce Mac, ou un simulateur hébergé (Appetize, avec accord). Étape 1 (Firebase) en attente des fichiers.

- 2026-12-16 : voie retenue pour un vrai iPhone, **sans Xcode local** : construction dans le nuage (EAS), signée par une clé
  d'API App Store Connect créée par le titulaire du compte, puis TestFlight. Attendu du titulaire : inscription au programme
  Apple Developer, clé d'API, connexion à Expo. Texte iOS/Android inscrit aux critères 23.7 et 23.8 du classeur de réponse
  (`../reponse/`, onglet « Conformité TI »; colonne « Oui / Non » encore vide).

## Ce qui reste écrit comme ⛔ au dépôt si les comptes manquent

- Sonnerie iOS application fermée sur appareil réel (compte Apple Developer, clé VoIP).
- Le reste est démontré : appel natif Android (et iOS au premier plan si l'étape 2 est faite), contrats APNs et FCM
  éprouvés contre le simulateur.
