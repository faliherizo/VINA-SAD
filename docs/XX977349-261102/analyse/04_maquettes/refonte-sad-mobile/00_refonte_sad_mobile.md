# Refonte de l'application mobile autour des besoins du SAD — principes, architecture et inventaire des écrans

> Révision 2026-12-07. Maquette **cible** de l'application mobile (`telesoin/telesoin-mobile`, Expo 57) refondue
> autour des besoins fonctionnels du soutien à domicile (Devis, sections 1 à 12; addenda no 1). Elle prolonge la
> refonte web ([`../refonte-sad/00_refonte_sad.md`](../refonte-sad/00_refonte_sad.md)), qui laisse au téléphone la
> tournée de l'intervenante (6.4, 6.8, 6.9) et l'espace de la personne suivie. Elle part des exigences, non des écrans
> existants : chaque écran dit quelles exigences il sert.
>
> | Document | Contenu |
> |---|---|
> | Ce document | Pourquoi refondre, profils, architecture d'information, système visuel, règles, inventaire |
> | [`01_ecrans_intervenante.md`](01_ecrans_intervenante.md) | M01 à M10 : journée, tournée, carte, visite, documenter, confirmer, signatures, tâches, messages, envois |
> | [`02_ecrans_usager_et_proche.md`](02_ecrans_usager_et_proche.md) | M11 à M16 : accueil, mesures, messages et appels, santé, documents, proche aidant |
> | [`03_validation.md`](03_validation.md) | Traçabilité exigence → écran → point d'entrée → essai, écarts avec l'application actuelle |
> | [`svg/`](svg/) | Un schéma par écran, cadre téléphone **390 × 844**, produit par [`outils/`](outils/) |
>
> Les maquettes de l'application actuelle ([`../maquettes_mobile.md`](../maquettes_mobile.md) et suivantes) restent la
> description de l'existant jusqu'à l'intégration de chaque écran.

## 1. Pourquoi refondre

L'application mobile a été construite pour l'**usager** (mesures, questionnaires, messages, santé, fiches) et ne
donne à l'**intervenante** que deux onglets : « Tournée » et « Compte ». Or le SAD se vit d'abord **sur la route** :

1. **L'intervenante n'a pas sa journée dans la poche.** Ses tâches (5.6, 5.7), les documents à signer ou cosigner
   (4.8), les messages de l'équipe (10.1) et les changements de dernière minute (6.5) ne sont que sur le web, qu'elle
   n'ouvre pas entre deux domiciles. La refonte lui donne un **tableau du jour** et ces trois listes.
2. **La visite est le cœur du travail terrain**, et elle est aujourd'hui une fiche dépliée dans une liste. La refonte
   en fait un **écran à part**, dans l'ordre réel d'une visite : arriver, lire les consignes (3.5), faire et documenter
   (4.1, 4.3 à 4.5), faire signer (7.6), confirmer le service (7.1 à 7.3).
3. **La personne suivie veut savoir quand on vient.** L'usager voit ses mesures et ses messages, jamais sa prochaine
   visite (5.8). La refonte ouvre son application sur un **accueil** : prochaine visite, ce qui est attendu de lui, ce
   qui est nouveau.

Rien de ce qui est conforme n'est retiré : les règles métier, les droits et le chiffrement de la tournée (16.11)
restent ceux d'aujourd'hui. Un seul point d'entrée manque (§ 7, M11).

## 2. Profils et journées types

| Profil (`ROLE_TS_…`) | Personne | Ce qu'elle fait d'abord | Écran d'ouverture |
|---|---|---|---|
| `INTERVENANT` | Infirmière, TS, ergothérapeute, ASSS en tournée | Voir sa journée, partir vers la première visite, documenter sur place | M01 Ma journée |
| `USAGER` | Personne suivie à domicile, souvent âgée | Savoir quand on vient, envoyer ses mesures, écrire à l'équipe | M11 Accueil |
| Proche aidant (consentement, 16.18) | Proche qui accompagne une ou plusieurs personnes | Choisir la personne, puis comme l'usager, dans les limites du consentement | M16 puis M11 |

Les onglets offerts restent décidés par le serveur (`/api/navigation?surface=MOBILE`, modules et permissions,
US-105) : la maquette décide de l'**organisation**, le serveur de ce qui est **offert**. Le partenaire (EÉSAD, RPA)
garde le portail web, responsive à 390 px (refonte web, E13).

## 3. Architecture d'information

```
Intervenante                                         Usager et proche aidant
┌──────────────────────────────────────┐             ┌──────────────────────────────────────┐
│ Titre de l'écran (h1)   ◉ Envois ✓   │             │ Titre de l'écran (h1)                │
│ ──────────────────────────────────── │             │ ──────────────────────────────────── │
│ Contenu défilant                     │             │ Contenu défilant                     │
│   M04 Visite ← poussée depuis M01/M02│             │                                      │
│   (bouton « Revenir à la tournée »)  │             │                                      │
├──────────────────────────────────────┤             ├──────────────────────────────────────┤
│ Journée│Tournée│Tâches│Messages│Compte│             │Accueil│Mesures│Messages│Santé│Docs│Compte│
└──────────────────────────────────────┘             └──────────────────────────────────────┘
```

- **Intervenante : cinq onglets** — Journée (M01), Tournée (M02, M03), Tâches (M08), Messages (M09), Compte. La
  **visite** (M04) et ses sous-écrans (M05 à M07) s'ouvrent par-dessus la tournée, avec un retour nommé; les
  signatures à faire (M07) sont aussi offertes depuis la journée. L'état des envois (M10) est un **témoin permanent**
  en haut à droite, jamais caché.
- **Usager : six onglets** — Accueil (M11), Mesures (M12), Messages (M13), Santé (M14), Documents (M15, qui réunit
  fiches, questionnaires et plans remis), Compte. C'est le maximum déjà retenu pour une personne âgée (ADR-0149) :
  pas d'imbrication au-delà d'un niveau.
- **Proche aidant** : mêmes onglets, sur la personne choisie (M16); le nom de la personne affichée est toujours
  écrit sous le titre.
- En **paysage** et sur tablette, la barre passe sur le côté (US-515, déjà en place); rien ne change d'ordre.

## 4. Système visuel

La refonte **reprend les jetons** de `src/theme.ts`, alignés sur ceux du web et dont les contrastes sont calculés :
fond `#f5f7f9`, surface `#ffffff`, texte `#16242e`, texte atténué `#4d626f`, accent `#0d6270`, limite des contrôles
`#7b8c99` (3,5:1), états `vigilance`, `urgente`, `critique`, `succes` toujours accompagnés d'un mot.

- **Cibles de 56 points** (`cibleMinimale`) pour l'usager et le proche, au-delà des 44 px de la refonte web; **48
  points** au moins pour l'intervenante, qui travaille debout et parfois gantée.
- **Texte de 18 points** (`tailleTexte`), titres de 28; chiffres des heures et des mesures en 34 (`tailleValeur`).
- **Un geste principal par écran**, en bas de l'écran ou de la carte concernée, plein accent; les gestes secondaires
  sont des boutons à contour.
- **Couleur jamais seule** : « ⚠ Consigne », « En retard », « Non envoyé » écrits en toutes lettres.

## 5. Règles communes à tous les écrans (non négociables)

1. **WCAG 2.2 AA et SGQRI 008 3.0** : nom accessible à chaque élément touchable, rôle et état annoncés (TalkBack,
   VoiceOver), annonces polies pour les changements (`accessibilityLiveRegion`), focus jamais piégé.
2. **Aucune superposition** : aucun élément n'en recouvre un autre, en portrait comme en paysage, du petit téléphone
   (568 × 320 couché) à la tablette; le contenu défile, rien n'est figé hors de l'écran.
3. **États déclarés** : chargement, vide (une phrase qui dit pourquoi), hors ligne (ce qui reste possible), erreur
   (quoi faire, saisie conservée), refus (motif du serveur).
4. **Hors ligne d'abord pour l'intervenante** : tout ce qui sert la visite (M01 à M07) se lit et se saisit sans
   réseau; la saisie part d'elle-même au retour (6.8, 6.9). Les listes qui exigent le serveur (M08, M09) disent
   « à jour à 08 h 12 » et restent lisibles.
5. **Langue** : tout texte vient des libellés (1.1, 1.2); français d'abord, anglais par les mêmes clés.
6. **Consigné par** : toute écriture au dossier dit après coup qui l'a faite et quand.
7. **Aucune permission inutile** (reste-à-faire § 4.1) : photo par le sélecteur du système, position une seule fois
   à la demande (ADR-0103), ni caméra ni micro.

## 6. Conventions des schémas SVG

- Un fichier par écran : `svg/Mxx-nom.svg`, cadre **390 × 844**; textes réels en français, couleurs des jetons
  (thème clair), police `system-ui`, annotations ① ② … renvoyant au texte du document.
- Le SVG porte `role="img"`, `<title>` et `<desc>`; valide, sans script ni ressource externe.
- Produits par `outils/generer.py`, qui reprend les primitives de la refonte web (`../refonte-sad/outils/schema.py`) :
  chaque contrôle fait au moins 44 px de haut et chaque texte tient dans son cadre. Contrôle :
  `python3 -I ../refonte-sad/outils/verifier-svg.py svg/*.svg` (aucun texte hors cadre ni recouvrement).

## 7. Inventaire des écrans et des exigences servies

| Écran | Profil | Exigences du Devis | Points d'entrée (existants sauf mention) | Écran actuel |
|---|---|---|---|---|
| **M01** Ma journée | Intervenante | 6.4, 6.5, 6.9, 5.6, 4.8, 10.1 | `/api/terrain/tournee`, `/api/taches/compteurs`, `/api/signatures/a-traiter`, `/api/echanges` | — (nouveau) |
| **M02** Ma tournée (liste) | Intervenante | 6.3, 6.4, 6.6, 6.8 | `/api/terrain/tournee`, `/api/terrain/synchronisations` | MaTournee |
| **M03** Carte de la route | Intervenante | 6.3, 6.8 | tuiles PMTiles (E-11) | MaTournee (carte) |
| **M04** Visite | Intervenante | 3.2, 3.5, 3.6, 4.2, 6.4, 7.1 | paquet de tournée (fiche, consignes, plan, notes) | fiche dépliée |
| **M05** Documenter | Intervenante | 4.1, 4.3, 4.4, 4.5, 4.6, 4.7, 4.9, 3.7 | `/api/terrain/synchronisations`, `/api/profils/…` (photo) | FormulairesDeVisite, note |
| **M06** Confirmer le service | Intervenante | 7.1, 7.2, 7.3, 7.6 | `/api/terrain/synchronisations` (constat, preuve) | ConfirmerAvecPreuve |
| **M07** Signatures | Intervenante | 4.8, 4.2 | `/api/signatures/a-traiter`, `…/signature`, `…/cosignature`, `…/refus` | — (web seulement) |
| **M08** Mes tâches | Intervenante | 5.6, 5.7 | `/api/taches`, `…/transitions/{transition}`, `POST /api/taches` | — (web seulement) |
| **M09** Messages de l'équipe | Intervenante | 10.1, 6.5 | `/api/echanges/fils…` | — (web seulement) |
| **M10** Envois et hors ligne | Intervenante | 6.8, 6.9, 16.11 | `/api/terrain/synchronisations`, `/api/terrain/reconciliations` | bilan dans MaTournee |
| **M11** Accueil | Usager, proche | 5.8, 10.1, 4.3 | `/api/espace-usager/{id}`, rappels; **prochaines visites : à ajouter** | — (nouveau) |
| **M12** Mes mesures | Usager, proche | 4.1 (saisie par l'usager), 6.9 | `/api/espace-usager/{id}/mesures` | MesTaches |
| **M13** Messages et appels | Usager, proche | 10.1, 5.8 (téléconsultation) | `/api/communication/…`, `/api/appels…` | Messagerie |
| **M14** Ma santé | Usager, proche | 3.2, 4.1 (lecture) | `/api/espace-usager/{id}/sante` | MaSante |
| **M15** Documents | Usager, proche | 4.2 (plan remis), 4.3, 3.7 | `/api/education/…/remises`, questionnaires, `/api/plans-d-intervention/…/remise` | MesFiches, MesQuestionnaires |
| **M16** Proche aidant : la personne accompagnée | Proche | 16.18, 10.1 | `/api/espace-usager/mes-acces`, consentements | ChoisirLaPersonne, MesConsentements |

Les écrans communs (ouverture, connexion, second facteur, mot de passe, Mon compte, questions de récupération, mode
d'emploi) gardent leurs maquettes ([`../maquettes_mobile.md`](../maquettes_mobile.md), MOB-C01 à MOB-C08).

## 8. Suite

1. Écrans M01 à M16 (documents 01 et 02, avec leurs SVG), puis validation (document 03).
2. **ADR** de la refonte mobile (organisation par profil, onglets de l'intervenante, visite en écran poussé, point
   d'entrée des prochaines visites) et ses stories, une par écran ou groupe d'écrans.
3. **Intégration** dans `telesoin-mobile`, écran par écran, chacun avec ses essais : unitaires (`npm test`, logique
   sous `src/local` et `src/intervenant`), rendu web (`e2e:mobile-natif`, axe-core et superposition en portrait et
   paysage) et parcours Maestro sur émulateur contre la démonstration.
