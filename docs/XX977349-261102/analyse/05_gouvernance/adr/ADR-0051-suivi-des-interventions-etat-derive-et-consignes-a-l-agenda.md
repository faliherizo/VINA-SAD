# ADR-0051 — Suivi des interventions : état dérivé de l'occurrence, des participants et du dernier constat, décompte par état; consignes de sécurité à l'agenda par un port

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis **5.6** (suivre les interventions planifiées, réalisées, partiellement réalisées,
  refusées, reportées, annulées et non assignées) et **3.5** (reste : mettre en évidence les consignes de
  sécurité à l'agenda) — lot E5, US-411 (5.6) et US-402 (3.5)
- **S'appuie sur** : ADR-0026 (consignes de sécurité, lecture en lot `enVigueurPour`), ADR-0040 (occurrences,
  participants, agenda), ADR-0043 (services rendus, version en vigueur, sept natures), ADR-0044 (suspension,
  remplacement), ADR-0045 (lecture de la planification par un port, période bornée), ADR-0007 (permissions et
  portée d'équipe), ADR-0031 (journalisation), ADR-0035 (scénarios BDD)

## Contexte et problème

Les natures du critère 5.6 existent déjà, mais dispersées : l'occurrence planifiée est prévue, déplacée, annulée ou
suspendue, et n'a parfois aucun participant (ADR-0040, ADR-0044); le service rendu de l'occurrence porte l'une des
sept natures du critère 7.2 (ADR-0043). Aucune vue ne les réunit, et « non assignée » n'est lisible nulle part
sinon dans l'agenda d'équipe. Le critère 3.5 restait partiel : les consignes de sécurité en vigueur figuraient en
bandeau sur la fiche et les dossiers (ADR-0026) et dans la tournée mobile (ADR-0050), pas à l'agenda.

## Facteurs de décision

- Rien de saisi en double : l'état d'une intervention se lit de ce qui existe déjà; il ne se tient pas à jour à la
  main.
- Modules indépendants : la vue ne lit ni les tables de la planification ni celles des consignes; elle passe par
  des ports.
- Règle du domaine, déterministe et entièrement essayée (100 % lignes et branches).
- Accessibilité : chaque état et chaque consigne en toutes lettres, jamais la seule couleur.
- Lecture nominative (usagers et consignes) : journalisée (ADR-0031), refus par défaut, portée d'équipe.

## Options envisagées

### A. L'état d'une intervention

1. **État dérivé, à la lecture, par une règle du domaine (`InterventionSuivie.etat`)** (retenue).
2. Une colonne « état » sur l'occurrence, mise à jour par chaque geste (assigner, annuler, suspendre, confirmer).
3. Un cycle de vie configurable (DYN-08) pour l'occurrence.

### B. Module qui porte la vue

1. **Le module `services-rendus` (contexte `servicerendu`), permission `services-rendus.interventions.suivre`**
   (retenue).
2. Le module `charges` (pilotage de la charge, ADR-0045).
3. Le module `planification`.

### C. Consignes à l'agenda

1. **Port `ConsignesEnVigueur` du module `usager`, implanté sur `GererLesConsignesDeSecurite.enVigueurPour`, lu une
   fois par lecture d'agenda; l'occurrence (`VueOccurrence`) porte la catégorie et le texte** (retenue).
2. L'écran web appelle `GET /api/registre-usagers/{usager}/consignes-de-securite` pour chaque usager affiché.
3. La planification lit `DepotConsignesDeSecurite` directement.

## Décision

**A1.** Règle (`domain/servicerendu/InterventionSuivie.etat`) : le **constat prime** — si le service rendu de
l'occurrence a une version en vigueur, l'état est celui de sa nature (`REALISEE`, `PARTIELLEMENT_REALISEE`,
`NON_REALISEE`, `REFUSEE`, `REPORTEE`, `ANNULEE`, `REMPLACEE`); une correction en attente ne compte pas encore.
Sans constat : occurrence annulée → `ANNULEE`; suspendue avec les services de l'usager → `SUSPENDUE`; prévue sans
aucun participant → `NON_ASSIGNEE`; sinon `PLANIFIEE` (la mention « déplacée » accompagne l'occurrence déplacée).
`SuiviDesInterventions` donne le décompte de **tous** les états, zéro compris, et filtre par intervenant et par
état. Énumérations techniques classées (`ListesMetierArchitectureTest`) : `EtatDeLIntervention` (états dérivés,
jamais saisis), `SituationALaPlanification` (prévue, suspendue, annulée). Option A2 écartée : un état recopié
divergerait de ses sources (une correction approuvée, une reprise de services) et exigerait une migration; option
A3 écartée : le critère nomme des natures fixes, que le code doit lire pour les compter.

**Lecture.** Port `InterventionsASuivre` (domaine `servicerendu`), adaptateur `InterventionsASuivreDeLaPlanification`
sur `DepotInterventionsPlanifiees` (occurrences de l'équipe, assignées ou non, et celles où un de ses membres est
assigné — même périmètre que la charge de travail, ADR-0045); les services rendus sont ceux du module. Période :
92 jours au plus, défaut le mois en cours; une occurrence compte au jour où elle est prévue. Le décompte suit le
filtre d'intervenant, non celui d'état.

**B1.** Le dernier constat, qui décide la plupart des états, appartient aux services rendus; le module requiert
déjà la planification et l'usager. Un établissement qui tient ses services rendus sans suivre la charge de cas a
le suivi. Option B2 écartée : le suivi n'est pas une charge, et il ajouterait au module `charges` une dépendance
de plus pour rien; option B3 écartée : la planification ne connaît pas les services rendus (sens des dépendances).
Permission `services-rendus.interventions.suivre` (modèle « Pilotage clinique », portée d'équipe), acte
`SUIVRE_LES_INTERVENTIONS` (ajouté en fin d'énumération), contexte `servicerendu` déjà classé « de santé ».

**C1.** `ConsignesEnVigueurDeLaFiche` (application `usager`) applique la même règle que la fiche — même jour de
l'établissement, même droit `usager.consignes.consulter` — et rend une table vide à qui ne peut pas les lire,
plutôt qu'un agenda refusé. `SourcesDeLaPlanification.Dossiers` reçoit le port; `LectureDeLAgenda` le lit une
fois pour tous les usagers de la requête; `VueOccurrence.consignes` (catégorie, texte) sert l'agenda web, et la
même lecture sert le suivi. Option C2 écartée : une requête par usager, et une adresse appelée hors de son écran;
option C3 écartée : la règle « en vigueur » et le droit seraient dédoublés.

**Accessibilité.** Composant `ts-consignes-signalees` : encadré d'avertissement, mot « Attention » et icône, liste
« catégorie : texte »; état écrit « État : … (constat : …) »; liste plutôt que tableau (rien ne défile à 390 px).

**Aucune table** (Liquibase 095 non utilisé). **Adresse** : `GET /api/services-rendus/suivi-des-interventions?
equipe&du&au&etat&intervenant` (200, 400, 403, 404, 422). **Écran** : `/suivi-des-interventions`.

**Tournée mobile (3.5).** Déjà livrée au lot F (ADR-0050) : `AdaptateursDeLaTournee.dossiers` joint les consignes
en vigueur au paquet, `telesoin-mobile/src/ecrans/MaTournee.tsx` les affiche en premier, encadrées
(`accessibilityRole="alert"`); preuve : `TourneeSurPostgresTest` (« Chien en liberté dans la cour »).

## Conséquences

- Positives : 5.6 démontrable — chaque état du critère, plus « suspendue » et « remplacée », avec le décompte, du
  domaine (100 %) au point d'entrée sur PostgreSQL et à l'écran (axe-core dans chaque état, quatre largeurs); 3.5
  démontrable à l'agenda, au suivi, à la fiche, aux dossiers et dans la tournée mobile.
- Négatives : la route (lot H) n'existe pas encore — les consignes y restent à mettre en évidence; une occurrence
  déplacée reste « planifiée » (seul un constat « reporté » la dit reportée); la règle « intervention à deux » n'est
  pas un contrôle d'assignation (lot E2); les tâches de télésurveillance (`/taches`) gardent leurs propres natures.
- L'adaptateur reprend la collecte « équipe et membres » de `ActivitesDeTravailDeLaPlanification` (ADR-0045) : une
  mise en commun reste possible sans changer de contrat.

## Décisions à faire valider

1. Le constat prime sur la planification (une visite refusée puis annulée est « refusée »).
2. Une occurrence déplacée n'est pas « reportée » tant qu'aucun constat ne le dit.
3. « Suspendue » et « remplacée » sont suivies en plus des sept natures du critère.
4. Les consignes sont tues, non refusées, à qui ne peut pas les lire.
5. Période de 92 jours au plus, défaut le mois en cours (comme la charge de travail).
