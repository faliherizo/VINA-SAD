# ADR-0036 — Conservation, gel et épuration : calendrier versionné par catégorie, gel motivé, épuration proposée puis approuvée par une autre personne, journal épuré par son début sous ancre

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **16.19** et **16.14** (politique de rétention du journal), lot TI 9; Contrat
  10.12.01 (journaux conservés au moins 12 mois), 10.23.06 a) (destruction en cours de contrat, rendre
  compte), annexe 10.23.06 A (journal d'effacement conservé 3 ans).
- **Dépend de** : ADR-0013 (journal chaîné SHA-256), ADR-0015 (destruction et effacement), ADR-0004 et
  ADR-0006 (référentiels), ADR-0031 (journalisation complète), ADR-0035 (scénarios BDD).
- **Questions liées** : Q-16.19 (qui fournit les calendriers approuvés, sous quel format?).

## Contexte et problème

Le critère 16.19 exige que la SOLUTION « applique les calendriers approuvés de conservation, archivage,
gel et épuration par type de donnée ou document, avec rapports d'exécution ». Le critère 16.14 et le
Contrat 10.12.01 exigent des journaux « conservés pour une période minimale de DOUZE (12) mois ».

Avant ce lot : aucune notion de durée de conservation, aucun gel, aucune épuration. Seule existait la
destruction **sur instruction de l'organisme** (`DetruireLesDonnees`, `EffaceurDeDonneesJdbc`,
`JournalDEffacement`, Liquibase 051 et 052), exécutée par l'exploitation. Le journal d'utilisation,
scellé par chaînage d'empreintes (ADR-0013), était en ajout seul absolu : conservation de fait
illimitée, sans politique.

## Facteurs de décision

- **Aucune durée légale inventée** : la plateforme applique un calendrier approuvé par l'établissement
  (calendrier de conservation, BAnQ), elle ne l'écrit pas. Le défaut ne détruit rien.
- Catégories administrables (référentiel), sans liste métier en dur.
- Gel (« legal hold ») posé et levé avec motif et autorité, journalisé, qui l'emporte sur l'échéance.
- **Aucune destruction sans approbation**, et jamais par la personne qui a proposé.
- **Réutiliser le moteur de destruction**, ses preuves et son journal d'effacement, sans le dupliquer.
- Rapport d'exécution conservé.
- Rétention du journal ≥ 12 mois **sans perdre la vérifiabilité** du chaînage.
- Dates au fuseau de l'établissement; horloge et identifiants injectés.

## Options envisagées

### A. Granularité de l'épuration
1. Par ligne de chaque table, selon le type de document.
2. **Par dossier d'usager entier**, au moyen du moteur de destruction existant (portée USAGER).
3. Par table, avec un effaceur dédié.

### B. Décision de détruire
1. Épuration automatique à l'échéance.
2. **Proposition automatique (ordonnanceur) ou manuelle, puis approbation humaine par une autre personne.**

### C. Épuration du journal chaîné
1. Re-sceller la chaîne restante depuis l'origine.
2. **Retirer le début de la chaîne et poser une ancre (rang et empreinte de la dernière entrée retirée)
   d'où repart la vérification.**
3. Ne jamais épurer le journal.

## Décision

### Modèle (domaine `conservation`)
- **Catégorie** : valeur du référentiel administrable `categorie-de-conservation` (module socle
  « conservation »). Son attribut `objetConserve` la rattache à ce que la plateforme sait épurer :
  `DOSSIER_DE_L_USAGER` (moteur de destruction) ou `JOURNAL_D_UTILISATION` (épurateur du journal), ou
  `AUCUN` (la catégorie se documente au calendrier sans rien épurer). Deux valeurs semées : « Dossier
  de l'usager » et « Journal d'utilisation ». **Aucune règle semée** : durée « à fixer par
  l'établissement ».
- **Règle de conservation** (`RegleDeConservation`) : une version par catégorie — durée (mois, à
  fixer, ou permanente), point de départ, date d'entrée en vigueur, **référence d'approbation**,
  consignée par qui et quand. Versions numérotées, en ajout seul; une version ne prend pas effet avant
  celle qu'elle remplace. Points de départ que le code sait dater (`PointDeDepart`) : inscription,
  dernière activité (inscription, dernière modification de la fiche, dernière entrée du journal qui
  désigne l'usager, hors gestes de gel), fin du dernier épisode de suivi (absente si un épisode est
  ouvert), date de l'entrée (journal). Le décès n'y est pas : la plateforme ne le consigne pas.
- **Journal ≥ 12 mois** : une règle du journal en mois est refusée sous 12 (Contrat 10.12.01).
- **Gel** (`GelDeConservation`) : sur un usager ou une catégorie, exactement l'un des deux; pose et
  levée avec motif, autorité, personne et instant (`ActeDeGel`); une levée au plus.
- **Repérage** (`RepereurDEcheances`, pur) : un dossier est échu quand **toutes** les règles des
  catégories qui le visent le sont (la plus longue l'emporte); une seule catégorie à fixer, permanente
  ou gelée suspend tout l'objet; un gel d'usager retient son dossier. Pour le journal : seuil =
  aujourd'hui moins la durée; **tout gel actif suspend l'épuration du journal**, qui ne sait pas
  épargner une entrée au milieu de sa chaîne. Les raisons de ne rien proposer sont rendues en clair.
- **Proposition** (`PropositionDEpuration`) puis **décision** : l'approbation par une autre personne
  produit `EpurationApprouvee`, seul objet qui ouvre le moteur de destruction hors instruction de
  l'organisme; refus motivé; une décision par proposition; une seule proposition en attente par
  établissement.
- **Rapport** (`RapportDEpuration`) : élément par élément, détruit / épargné / échec, motif, instruction
  de destruction et volume.

### Exécution
- `EpurerSelonLeCalendrier.approuver` inscrit la décision **avant** toute destruction, recalcule ce qui
  est échu (un gel posé, une règle allongée, un dossier déjà détruit depuis la proposition **épargnent**
  l'élément), puis :
  - dossier : `DetruireLesDonnees.detruireSurApprobation(DestructionApprouvee, usager)` consigne une
    instruction de portée USAGER (« Épuration … approuvée par … », échéance le jour même) et l'exécute
    par le même effaceur, la même transaction, le même journal d'effacement 3 ans;
  - journal : `EpurateurDuJournalJdbc` retire les entrées antérieures au seuil (min du seuil approuvé et
    du seuil en vigueur).
- Une panne d'effacement est un **échec** au rapport (transaction annulée), sans message technique.
- `OrdonnanceurDesEpurations` propose chaque jour (premier passage une heure après le démarrage) dans
  chaque établissement actif sans proposition en attente. **Il ne détruit jamais.**

### Journal : rétention et vérifiabilité (ADR-0013)
- Le rang retenu R est celui qui précède la **première entrée scellée au seuil ou après** : tout ce qui
  est retiré (rangs ≤ R, plus les entrées antérieures au scellement de 041 sous le seuil) forme le
  **début** de la chaîne.
- Dans une seule transaction : l'**ancre** (`ancre_du_journal` : R, empreinte de l'entrée R, seuil,
  épuration) est inscrite, la transaction s'annonce par `telesoin.epuration_du_journal_en_cours`, les
  entrées sont retirées.
- Le déclencheur du journal (`journal_en_ajout_seul`, remplacé en 082) n'admet cette suppression que si
  la base vérifie : ancre de l'établissement de la ligne, **posée dans la même transaction**
  (`txid_current()`), rattachée à une proposition **approuvée** et **non encore exécutée** (aucun
  rapport), entrée antérieure au seuil et de rang ≤ R. Retirer une entrée au milieu reste impossible.
- `VerifierLIntegriteDuJournal` repart de la dernière ancre (`RegistreDesAncres`) : la première entrée
  restante doit désigner l'empreinte de l'ancre. La tête et l'ancre se notent hors de la plateforme
  pour l'ancrage externe (reste à faire). La vue d'intégrité rend `entreesEpurees`.

### Persistance (Liquibase 082, PostgreSQL et H2)
Neuf tables en ajout seul, toutes portant l'établissement, `COMMENT ON` partout :
`regle_de_conservation`, `gel_de_conservation`, `levee_de_gel`, `proposition_d_epuration`,
`element_d_epuration`, `decision_d_epuration`, `rapport_d_epuration`, `resultat_d_epuration`,
`ancre_du_journal`. Déclencheur `conservation_en_ajout_seul` (PostgreSQL) : seule la destruction de fin
de contrat les efface. La destruction d'un usager conserve gels et éléments d'épuration qui le nomment
(preuves de la décision, `PerimetreDeLaDestruction`).

### Adresses, permissions, écran
- `GET/POST /api/conservation/calendrier`, `GET/POST /api/conservation/gels`,
  `POST /api/conservation/gels/{id}/levee`, `GET/POST /api/conservation/epurations`,
  `GET /api/conservation/epurations/{id}`, `POST …/{id}/approbation`, `POST …/{id}/refus`.
- Permissions du module : `conservation.calendrier.consulter`, `conservation.calendrier.administrer`,
  `conservation.gels.gerer`, `conservation.epurations.proposer`, `conservation.epurations.approuver`,
  au seul modèle « Administration de l'établissement ». La séparation des tâches est vérifiée par le
  domaine (403), non par la permission.
- Actes journalisés (fin d'énumération) : `CONSULTER_LA_CONSERVATION`, `ADMINISTRER_LA_CONSERVATION`,
  `POSER_UN_GEL`, `LEVER_UN_GEL`, `PROPOSER_UNE_EPURATION`, `APPROUVER_UNE_EPURATION`,
  `REFUSER_UNE_EPURATION`.
- Écran `/conservation` : calendrier, gels, épurations; approbation précédée d'un avertissement
  d'irréversibilité et d'une case à cocher.

## Conséquences

- **Positives** : 16.19 logiciel couvert pour le dossier de l'usager et le journal (calendrier daté et
  versionné, gel, épuration approuvée, rapport); 16.14 gagne une politique de rétention paramétrable
  ≥ 12 mois sans perte de vérifiabilité; aucune destruction possible sans approbation; aucun second
  moteur de destruction.
- **Négatives / limites** :
  - granularité : la plateforme épure un **dossier entier**, non un type de document à l'intérieur
    d'un dossier; une catégorie « document » se consigne au calendrier sans effet (`AUCUN`);
  - **archivage** (versement, conservation semi-active) non réalisé : seule la conservation
    permanente se déclare; aucun versement à BAnQ;
  - tout gel actif suspend l'épuration du journal entier;
  - un gel ne bloque pas une **instruction** de destruction de l'organisme (Contrat 10.23.06 a) : c'est
    l'organisme qui donne l'une et pose l'autre;
  - « dernière activité » compte les consultations journalisées; à valider avec l'archiviste;
  - l'épuration n'existe pas sur H2 (développement), comme la destruction;
  - le journal d'effacement (3 ans) et le registre de sécurité ne sont pas épurés par ce lot;
  - ancrage externe des têtes et des ancres : à faire (copie WORM, hébergeur).

## Options écartées

- **A1** (par ligne et par type de document) : exigerait un second effaceur et une classification de
  chaque table par type de document que le Devis ne fournit pas; risque de destruction partielle
  incohérente. **A3** : duplication du moteur, interdite.
- **B1** (épuration automatique) : contraire à « aucune destruction sans approbation » et à la
  prudence attendue d'une destruction irréversible.
- **C1** (re-scellement) : réécrire les empreintes efface la preuve; un attaquant pourrait faire de même.
  **C3** : contraire à une politique de rétention et à la minimisation.
