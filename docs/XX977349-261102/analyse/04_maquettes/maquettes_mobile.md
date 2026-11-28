# Maquettes de l'application mobile — index, conventions et écrans communs

> Révision 2026-11-27 (US-551, ADR-0149). Fils de fer ASCII de **chaque écran** de l'application Expo
> `telesoin/telesoin-mobile` (Android et iOS, une seule application), **un document par profil** :
>
> | Document | Profil | Rôle(s) | Onglets |
> |---|---|---|---|
> | **Ce document** | Tous | — | Connexion, second facteur, mot de passe provisoire, avis de révocation et d'effacement, « Mon compte », mode d'emploi, barre d'onglets |
> | [maquettes_mobile_usager.md](maquettes_mobile_usager.md) | Usager suivi à domicile | `ROLE_TS_USAGER` | Mesures · Questions · Messages · Santé · Fiches · Compte |
> | [maquettes_mobile_proche.md](maquettes_mobile_proche.md) | Proche aidant, personnel d'un milieu de vie | `ROLE_TS_PROCHE`, `ROLE_TS_MILIEU_VIE` (tout rôle hors usager et intervenant) | « Qui accompagnez-vous ? », puis les six onglets de l'usager au nom de la personne choisie |
> | [maquettes_mobile_intervenant.md](maquettes_mobile_intervenant.md) | Intervenant(e) en tournée | `ROLE_TS_INTERVENANT` | Tournée · Compte |
> | [maquettes_mobile_validation.md](maquettes_mobile_validation.md) | — | — | Traçabilité exigence → écran → essai, écarts, ce qui reste |
>
> Ces maquettes décrivent **l'application telle qu'elle est** (statut « existant », lien vers le fichier) et ce qui
> manque (« à faire »). Les écrans web de gestion (agenda, dossier, partenaires, administration) n'y figurent pas :
> l'application ne s'adresse qu'à l'usager, au proche et à la tournée de l'intervenant
> ([`17_architecture_client.md`](../05_gouvernance/17_architecture_client.md) § 5.1). Les maquettes web sont dans
> [maquettes_pages.md](maquettes_pages.md); la tournée y figurait comme proposition (SAD-06), elle est ici détaillée
> telle que réalisée.

Chemin des sources : `M/` = [`telesoin/telesoin-mobile/`](../../../../telesoin/telesoin-mobile/).

## Conventions communes à tous les écrans mobiles

- **Navigation** : barre d'onglets écrite à la main ([`M/src/navigation.tsx`](../../../../telesoin/telesoin-mobile/src/navigation.tsx)),
  **six onglets au plus** (borne atteinte; une fonction nouvelle rejoint l'écran auquel elle appartient). En bas en
  portrait et sur tablette; **sur le côté droit** d'un téléphone couché, défilante si six onglets n'y tiennent pas
  (ADR-0085). Les onglets offerts viennent du serveur (`/api/navigation`, modules et permissions, US-105, FONC-T06);
  « Compte » demeure toujours (c'est par lui qu'on se déconnecte). Aucune pile d'écrans : un écran secondaire
  (fiche ouverte, questionnaire, mode d'emploi) remplace le contenu de l'onglet et porte son bouton « Revenir ».
- **Cibles** : 56 points pour chaque bouton (`GrosBouton`), onglet, bouton radio et champ — au-delà des 44 points
  exigés pour un public âgé (WCAG 2.5.8 et règle du projet); vérifié par `ecrans-en-paysage.test.ts`, les essais e2e
  du rendu web et la hiérarchie Maestro (`verifier-hierarchie-maestro.mjs`, ADR-0132, ADR-0146).
- **Libellés** : chaque contrôle a un nom accessible; un libellé court (« Fiches ») a son nom complet pour le lecteur
  d'écran (« Mes fiches »); un libellé qui se répète (« Continuer », « Marquer comme lu ») porte un nom qui le distingue
  (US-552, US-553). Libellés de la tournée centralisés dans `M/src/intervenant/libelles.ts`.
- **Ordre de lecture** = ordre visuel : titre (`header`), avis d'état, contenu, actions, puis la barre d'onglets —
  après le contenu, en bas comme sur le côté.
- **États** — chaque écran déclare les siens; légende utilisée dans chaque section :
  - **Chargement** : texte « … » ou indicateur, jamais un écran blanc;
  - **Vide** : une phrase qui dit qu'il n'y a rien *et pourquoi* (« Aucune personne ne vous a donné accès… »);
  - **Hors ligne** : ce qui reste possible sur l'appareil, dit en clair, annoncé (`alert` ou `accessibilityLiveRegion`);
  - **Erreur** : ce qu'il faut corriger ou réessayer, la saisie conservée;
  - **Conflit** : seulement pour ce qui se synchronise (tournée) : rien n'est écrasé, l'état est écrit.
- **Couleur** : jamais seule porteuse de sens (pastille chiffrée, puce ◉/○ écrite, « (choisi) », criticité en mots).
- **Orientation** : portrait et paysage (Devis 23.6, WCAG 1.3.4). Un schéma paysage n'est donné que lorsque la
  disposition diffère du portrait au-delà de la barre passée à droite.
- **Ce que le schéma ne montre pas** : la zone sûre (encoche, barre de gestes) est déduite par
  `react-native-safe-area-context`; le texte suit l'agrandissement système.

Légende : `[ Bouton ]` (56 pt) · `( ) radio` / `(◉) choisi` · `[____]` champ · `▌` avis encadré · `⚠` consigne ·
`(3)` pastille chiffrée · `▸` onglet actif.

### Schéma de référence de la barre

```
Portrait (téléphone 390 pt)               Paysage (téléphone couché 844 × 390)
+--------------------------------------+  +-------------------------------------------------------+--------+
| <contenu de l'onglet>                |  | <contenu, borné à 720 pt et centré>                   |📋Mesur.|
|                                      |  |                                                       |📝Quest.|
|                                      |  |                                                       |💬Mess.(2)
+--------------------------------------+  |                                                       |🩺Santé |
| 📋    📝    💬(2)  🩺    📖    👤     |  |                                                       |📖Fiches|
|Mesur Quest Messa Santé Fiche Compte  |  |                                                       |👤Compte|
+--------------------------------------+  +-------------------------------------------------------+--------+
   ▸ trait d'accent au-dessus de l'actif        ▸ trait d'accent à gauche de l'actif; rail défilant
```

---

# Écrans communs

## MOB-C01 — Ouverture (restauration de la session)

- **Statut** : existant — [`M/src/App.tsx`](../../../../telesoin/telesoin-mobile/src/App.tsx) (`enRestauration`).
- **But** : rouvrir la session gardée sans redemander le mot de passe; lire d'abord la configuration gérée (MDM).
- **Données** : aucune; l'appareil interroge le serveur sur l'état de la session (ouverte, échue, révoquée, inconnue).
- **Actions** : aucune.
- **États** : chargement (« Ouverture… »); hors ligne → l'application s'ouvre sur ce que l'appareil garde (session
  « inconnue »); session échue → connexion; révoquée → effacement puis connexion avec avis (MOB-C05); session d'un
  autre établissement que celui imposé par le MDM → effacée.
- **Navigation** : → MOB-C02 ou → premier onglet du profil.
- **Accessibilité** : indicateur doublé d'un texte.
- **Exigences** : 16.11, 23.8, 23.9 (ADR-0118, ADR-0129).

```
+--------------------------------------+
|                                      |
|                 ◌                    |
|            Ouverture…                |
|                                      |
+--------------------------------------+
```

## MOB-C02 — Connexion

- **Statut** : existant — [`M/src/ecrans/Connexion.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/Connexion.tsx).
- **But** : ouvrir une session par identifiant et mot de passe; la session vit dans un témoin `HttpOnly`.
- **Données** : adresse du serveur (repliée sous « Adresse du serveur », ou imposée par le MDM et dite), avis de
  révocation ou d'effacement s'il y a lieu.
- **Actions** : « Me connecter »; « Adresse du serveur » (dépliable, absent si imposé).
- **États** : en cours (« Connexion… », bouton occupé); erreur (refus du serveur en clair, rôle `alert`); hors ligne
  (le serveur ne répond pas, dit); réglage MDM écarté (« Réglage de votre organisation écarté — racineApi : … »);
  compte d'un autre établissement refusé.
- **Navigation** : → MOB-C03 si un second facteur est inscrit; → MOB-P01 pour un accompagnant; → MOB-C04 si le mot
  de passe est provisoire; sinon → premier onglet.
- **Accessibilité** : champs étiquetés (« Votre identifiant », « Votre mot de passe »); ordre : titre, consigne, avis,
  champs, bouton, adresse; e2e « l'écran de connexion tient » à cinq formats, cibles confortables.
- **Exigences** : 18.4, 18.5, 18.14 (serveur), 23.7, 23.8.

```
Portrait                                  Paysage (contenu borné, centré)
+--------------------------------------+  +---------------------------------------------------------------+
| VINA TÉLÉSOIN                        |  |            VINA TÉLÉSOIN                                      |
| Entrez l'identifiant et le mot de    |  |            Entrez l'identifiant et le mot de passe que        |
| passe que votre équipe vous a remis. |  |            votre équipe vous a remis.                         |
| ▌Serveur réglé par votre organisation|  |            Votre identifiant  [_____________________]         |
| Votre identifiant                    |  |            Votre mot de passe [_____________________]         |
| [__________________________________] |  |            [            Me connecter              ]          |
| Votre mot de passe                   |  |            Adresse du serveur ▾                               |
| [__________________________________] |  +---------------------------------------------------------------+
| [          Me connecter            ] |
| Adresse du serveur ▾                 |
+--------------------------------------+
```

## MOB-C03 — Second facteur

- **Statut** : existant — `Connexion.tsx` (étape `secondFacteurAttendu`).
- **But** : saisir le code de l'application d'authentification, ou un code de secours.
- **Données** : consigne selon la voie choisie.
- **Actions** : « Continuer »; « Je n'ai pas mon application : utiliser un code de secours » (bascule);
  « Recommencer la connexion ».
- **États** : vérification en cours; code refusé (`alert`); bouton inactif tant que le champ est vide.
- **Navigation** : remplace l'écran du mot de passe (ne s'y ajoute pas); → suite de la connexion.
- **Accessibilité** : pavé numérique pour six chiffres, clavier complet pour un code de secours; `oneTimeCode`.
- **Exigences** : 18.4, 18.5.

```
+--------------------------------------+
| Votre code de sécurité               |
| Ouvrez votre application             |
| d'authentification et recopiez le    |
| code affiché.                        |
| Code à six chiffres                  |
| [______]                             |
| [            Continuer             ] |
| [ Je n'ai pas mon application :    ] |
| [ utiliser un code de secours      ] |
| [   Recommencer la connexion       ] |
+--------------------------------------+
```

## MOB-C04 — Mot de passe provisoire à changer

- **Statut** : existant — [`M/src/ecrans/ChangerMotDePasse.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/ChangerMotDePasse.tsx).
- **But** : barrer l'application, sans onglets, tant que le mot de passe remis par l'établissement n'est pas changé.
- **Actions** : « Enregistrer mon mot de passe ».
- **États** : règles du mot de passe dites avant la saisie; confirmation différente et mot de passe inchangé dits
  pendant la frappe (annoncés poliment depuis US-552); refus du serveur (`alert`); en cours.
- **Navigation** : → premier onglet du profil.
- **Exigences** : 18.11.

```
+--------------------------------------+
| Choisissez votre mot de passe        |
| Bonjour Madame Tremblay. Le mot de   |
| passe remis doit être remplacé …     |
| Le mot de passe qui vous a été remis |
| [__________________________________] |
| Votre nouveau mot de passe           |
| [__________________________________] |
| Une seconde fois                     |
| [__________________________________] |
| Les deux ne sont pas identiques.     |  ← annoncé poliment pendant la frappe
| [   Enregistrer mon mot de passe   ] |  ← inactif tant que ce n'est pas complet
+--------------------------------------+
```

## MOB-C05 — Avis de révocation et d'effacement (sur l'écran de connexion)

- **Statut** : existant — `Connexion.tsx` (`revoquee`, `effacee`), `App.tsx` (`VEILLE_DE_REVOCATION`, effacement MDM).
- **But** : dire pourquoi la session s'est fermée et ce qui a été effacé de l'appareil.
- **États** : session révoquée par le serveur (compte désactivé, établissement suspendu) — tournée, saisies en
  attente, mesures, clés et session effacées; ordre d'effacement sélectif de l'organisation (MDM).
- **Exigences** : 16.11, 23.8, 23.9 (ADR-0118, ADR-0129). Essais : `etat-de-session.test.ts`,
  `configuration-geree.test.ts`, Maestro MG-03, MG-05.

```
+--------------------------------------+
| VINA TÉLÉSOIN                        |
| ▌Votre organisation a effacé de cet  |
| ▌appareil la tournée, les saisies en |
| ▌attente et la session.              |
| Votre identifiant  [______________]  |
| …                                    |
+--------------------------------------+
```

## MOB-C06 — Mon compte

- **Statut** : existant — [`M/src/ecrans/MonCompte.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/MonCompte.tsx);
  bouton « Changer de personne accompagnée » **créé** (US-553, profil proche seulement).
- **But** : qui je suis, ce que je peux faire, **qui d'autre voit mes données** (et le retrait de cet accès), mes
  questions de récupération, la version en service, le mode d'emploi, le mot de passe, la déconnexion.
- **Données** : nom, photo, métier, établissement, identifiant; rôles et portée; équipes; accès accordés (actifs et
  retirés, marqués tels); version et commit; état des mesures en attente.
- **Actions** : « Ajouter / Changer / Retirer ma photo » (photothèque seulement); « Modifier mon nom et mon métier »;
  « Retirer cet accès » → motif → « Retirer l'accès » / « Annuler »; « Rédiger / Changer mes questions »;
  « Lire le mode d'emploi »; « Changer mon mot de passe »; « Me déconnecter »;
  **proche** : « Changer de personne accompagnée » → MOB-P01.
- **États** : hors ligne (« Ces informations viennent du serveur et ne sont pas disponibles hors connexion. »; la
  version aussi); vide (« Aucun droit particulier. »); échec du retrait ou de la photo (`alert`); retrait en cours.
- **Navigation** : onglet « Compte » (toujours présent); sous-écrans MOB-C07, MOB-C08 et mot de passe en place.
- **Accessibilité** : sections titrées dans l'ordre des questions qu'on se pose; motif de retrait étiqueté.
- **Exigences** : 16.18 (retrait d'un accès, consentement), 18.6, 21.6 (choix de l'aide automatisée, dans « Ma santé »),
  FONC-S10, FONC-S12. Essais : e2e `mise-en-page-mobile.spec.ts` › « Mon compte », `etats-des-ecrans-mobiles.spec.ts` PA-01, PA-03.

```
+--------------------------------------+
| Mon compte                           |
| Qui je suis                          |
|  (photo) Madame Tremblay             |
|  Établissement : Capitale-Nationale  |
| [        Ajouter ma photo          ] |
| [ Modifier mon nom et mon métier   ] |
| [ Changer de personne accompagnée  ] |  ← proche seulement (US-553)
| Ce que je peux faire                 |
|  Usagère — votre propre dossier      |
| Mes équipes                          |
| Qui a accès à mes données            |
|  Marc Tremblay — Fils                |
|  [      Retirer cet accès          ] |
|  Roger G. — accès retiré le 2026-…   |
| Si j'oublie mon mot de passe         |
| [      Rédiger mes questions       ] |
| Version de la plateforme  0.1.0 …    |
| Mode d'emploi                        |
| [     Lire le mode d'emploi        ] |
| Fermer la session                    |
| [   Changer mon mot de passe       ] |
| [        Me déconnecter            ] |
+--------------------------------------+
| 📋  📝  💬  🩺  📖  ▸👤              |
+--------------------------------------+
```

## MOB-C07 — Questions de récupération

- **Statut** : existant — [`M/src/ecrans/QuestionsDeRecuperation.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/QuestionsDeRecuperation.tsx).
- **But** : rédiger ses questions; l'écran dit **avant** la saisie qu'elles ne rouvrent pas le compte.
- **Actions** : « Rédiger / Changer mes questions », « Enregistrer mes questions », « Annuler ».
- **États** : définies ou non; enregistrement en cours; refus du serveur.
- **Exigences** : 18.x (récupération encadrée). Essai : e2e `mise-en-page-mobile.spec.ts` (plus petit téléphone).

```
+--------------------------------------+
| Si j'oublie mon mot de passe         |
| Ces questions ne rouvrent pas votre  |
| compte : l'établissement le fait     |
| après vous avoir reconnue.           |
| Question 1 [_______________________] |
| Réponse 1  [_______________________] |
| …                                    |
| [   Enregistrer mes questions      ] |
| [             Annuler              ] |
+--------------------------------------+
```

## MOB-C08 — Mode d'emploi

- **Statut** : existant — [`M/src/ecrans/ModeDEmploi.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/ModeDEmploi.tsx).
- **But** : le mode d'emploi servi par le serveur, réduit aux onglets du mobile et aux parcours du domicile.
- **États** : chargement; hors ligne (« … pas disponible hors connexion »); contenu.
- **Actions** : « Fermer le mode d'emploi ».
- **Exigences** : 1.1, FONC-S10. Essai : e2e `mode-d-emploi-mobile.spec.ts`.

```
+--------------------------------------+
| Mode d'emploi                        |
| Mes mesures — …                      |
| Messages — …                         |
| Questions courantes — …              |
| [    Fermer le mode d'emploi       ] |
+--------------------------------------+
```
