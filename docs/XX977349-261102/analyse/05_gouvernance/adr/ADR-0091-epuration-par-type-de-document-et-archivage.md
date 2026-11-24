# ADR-0091 — L'épuration par type de document à l'intérieur du dossier, et l'archivage en conception

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **16.19** (appliquer les calendriers approuvés de conservation, archivage, gel et épuration
  **par type de donnée ou document**, avec rapports d'exécution)
- **S'appuie sur** : ADR-0036 (calendrier, gels, épuration planifiée et rapports), ADR-0061 (pièces jointes par
  catégorie documentaire), ADR-0080 (pièces ouvertes aux partenaires), FONC-S06 (moteur de destruction, journal
  d'effacement), ADR-0054 et ADR-0088 (export du dossier, ZIP et FHIR R4), ADR-0083 (archive chiffrée OpenPGP)
- **Migration** : Liquibase 131
- **Story** : US-442

## Contexte et problème

Le lot TI 9 (ADR-0036) applique le calendrier de conservation, mais n'épure qu'un **dossier entier** (ou le début du
journal d'utilisation). Une catégorie de conservation qui désigne un type de document « se consigne sans effet » :
rien, dans la plateforme, ne sait effacer une partie du dossier. Le Devis demande pourtant l'application du calendrier
« par type de donnée ou document », et nomme l'**archivage** (conservation semi-active) à côté de la destruction.

Deux contraintes fixent la conception :

- les tables du dossier sont en **ajout seul**, imposé par la base : leurs déclencheurs ne cèdent qu'aux destructions
  consignées — fin de contrat (`destruction_de_fin_de_contrat_en_cours`) ou usager entier
  (`destruction_d_usager_en_cours`, qui exige une instruction de portée `USAGER`, consignée, non exécutée, de cet
  établissement et de cet usager). Ouvrir ces verrous plus largement affaiblirait toutes les tables;
- rien n'est inventé : les durées viennent du calendrier approuvé de l'organisme (Q-16.19), et seuls les types de
  document que la plateforme sait dater et isoler peuvent être visés.

## Facteurs de décision

- Effacer **exactement** les éléments approuvés, et rien d'autre du dossier, de façon vérifiable par la base.
- Réutiliser le moteur de destruction (plan, effacement lot par lot avec empreinte SHA-256, recomptage, journal
  d'effacement conservé 3 ans) plutôt qu'en écrire un second.
- Garder les gels, l'approbation par une autre personne et le rapport d'exécution d'ADR-0036.
- Base de données toujours valide : rien de ce qui existe ne change de sens.

## Options envisagées

1. **Une nouvelle portée d'instruction, `PIECES_JOINTES`, qui nomme chaque pièce** (retenue).
2. Réutiliser la portée `USAGER` en restreignant le plan aux tables des pièces.
3. Une suppression applicative directe des pièces, hors du moteur de destruction.
4. Une colonne « effacée » sur la pièce (effacement logique).

## Décision

### 1. Types visés en premier

| Type de document ou de donnée | Visé | Motif |
|---|---|---|
| Pièces jointes, **par catégorie documentaire** (`categorie-de-piece-jointe`, ADR-0061) | **Oui** | Lignes isolées (`piece_jointe`), datées (`deposee_le`), déjà liées à une catégorie; contenu à part, à l'entrepôt |
| Notes d'intervention, addenda, brouillons | Non visé | Versions et addenda en ajout seul reliés aux interventions et aux plans; leur effacement partiel romprait l'historique clinique (FONC-T02) — à concevoir avec l'archiviste |
| Mesures, questionnaires, consultations, plans, services rendus | Non visé | Aucun calendrier par type n'est connu (Q-16.19); ils suivent le dossier entier |
| Pièces déposées par les partenaires en quarantaine (ADR-0089) | Non visé | Elles suivent le dossier entier; voir les conséquences |

Les types non visés sont **déclarés tels**, non inventés : leur catégorie de conservation se consigne au calendrier
sans effet, comme avant.

### 2. Le calendrier désigne une catégorie documentaire

- `ObjetConserve.PIECES_JOINTES` s'ajoute au dossier et au journal; il n'admet qu'un point de départ,
  `PointDeDepart.DATE_DU_DEPOT` (« Dépôt de la pièce jointe »).
- La catégorie de conservation (référentiel `categorie-de-conservation`, administré par l'établissement) désigne la
  catégorie documentaire par l'attribut **`categorieDePieceJointe`** : le **code** d'une catégorie de pièce jointe.
  C'est une donnée de l'établissement qui en relie deux autres (comme la profession responsable d'un type de plan);
  le code ne lit aucun code de valeur en dur (ADR-0004). Sans code désigné, rien n'est épuré, et le repérage le dit.
- Repérage (`RepereurDEcheances`, `PiecesEchues`) : par catégorie documentaire, toutes les catégories de conservation
  qui la désignent s'appliquent ensemble — la plus longue fixe le **seuil**, une seule à fixer, permanente ou gelée
  retient tout; une pièce **déposée avant le seuil** (au calendrier de l'établissement) est échue; le gel de son
  usager la retient. Un élément d'épuration `PIECES_JOINTES` nomme l'usager, la catégorie documentaire, le seuil et
  le nombre de pièces.

### 3. Une destruction ciblée, que la base vérifie elle-même

- `PorteeDeLaDestruction.PIECES_JOINTES` : l'instruction nomme l'usager **et chaque pièce**
  (`CibleDeLaDestruction.piecesJointes`; table `piece_visee_par_destruction`, en ajout seul, conservée comme preuve
  avec l'instruction, pour un usager comme à la fin du contrat).
- `DetruireLesDonnees.detruireDesPiecesSurApprobation` consigne l'approbation comme instruction de cette portée et
  l'exécute par le **même moteur** : `PerimetreDeLaDestruction` planifie `piece_jointe` et
  `partage_piece_partenaire` filtrés sur les pièces nommées, puis ce qui en dépend par clé étrangère
  (`piece_jointe_retrait`, `retrait_partage_piece`); l'effaceur annonce l'instruction par
  `telesoin.destruction_en_cours`, efface, recompte, et le journal d'effacement s'inscrit dans la même transaction.
  Les contenus des seules pièces effacées quittent ensuite l'entrepôt (`EffacementDesContenus.effacerDesPieces`).
- **Équivalent ciblé et sûr de `destruction_d_usager_en_cours`** : `destruction_de_pieces_en_cours(établissement,
  usager, pièce)` n'est vrai que si l'instruction annoncée est de portée `PIECES_JOINTES`, de cet établissement et
  de cet usager, non exécutée, **et nomme cette pièce**. Les déclencheurs `pieces_jointes_en_ajout_seul` et
  `partages_de_pieces_en_ajout_seul` (qui remplace `partenaires_en_ajout_seul` sur les deux tables de partages) y
  cèdent, pour la suppression seulement. Une instruction de pièces n'ouvre donc ni le reste du dossier
  (`destruction_d_usager_en_cours` exige la portée `USAGER`), ni une pièce qu'elle ne nomme pas; une modification
  n'est jamais admise.
- Une approbation d'épuration distingue désormais ce qu'elle vise : `DestructionApprouvee.vise` (dossier entier) et
  `viseDesPieces` (pièces seulement). Une proposition qui ne contient que des pièces d'un usager n'ouvre pas la
  destruction de son dossier.

### 4. Exécution, gels et rapport

À l'approbation, chaque élément de pièces est **revérifié** : retenu par un gel posé depuis la proposition, ou plus
échu au calendrier en vigueur, il est épargné, et le rapport dit pourquoi. Sinon, la liste des pièces est arrêtée à
cet instant — déposées avant le plus proche des deux seuils, celui de la proposition et celui en vigueur — puis
effacée. Le résultat porte l'instruction et le nombre de lignes effacées, et **nomme chaque pièce effacée**
(`RapportDEpuration.Resultat.effaces`; table `element_efface_d_epuration`, en ajout seul). L'écran `/conservation`
les liste sous « Éléments effacés »; l'écran des destructions dit « N pièce(s) jointe(s) de l'usager …, et elles
seules ».

### 5. Archivage (conservation semi-active) : conception, non livrée

> **Réalisé par l'ADR-0092** (Liquibase 132, US-443) : règle « archiver », paquet scellé, marque `element_archive`,
> relecture journalisée, filtre « archivés », et lecture seule par une garde centrale appliquée par aspect — le
> point qui motivait le report ci-dessous. Le versement à BAnQ reste externe.

Le second manque — un calendrier qui dit « **archiver** » à l'échéance — n'est **pas livré** dans ce lot; en voici la
conception, pour le lot qui le réalisera :

- **Calendrier** : une colonne `a_l_echeance` (`DETRUIRE` par défaut, `ARCHIVER`) sur la version de règle
  (`regle_de_conservation`), et la valeur dans `TermesDeLaRegle`; « conservation permanente » reste à part (rien
  n'échoit).
- **Paquet d'archive scellé** : réutiliser `ExporterLeDossier` (ADR-0054, ADR-0088) — ZIP ou FHIR R4 selon le
  paramètre de l'établissement — pour produire, sans contexte de personne mais sur l'approbation, le paquet du
  dossier ou des éléments visés; l'empreinte SHA-256 du paquet est inscrite; si une clé du destinataire est
  configurée, le paquet est chiffré en OpenPGP (ADR-0083).
- **Dépôt** : à l'entrepôt de documents existant (ADR-0061), sous un préfixe d'archives de l'établissement;
  l'élément de résultat nomme le paquet et son empreinte.
- **Semi-actif** : une table en ajout seul `element_archive` (élément, paquet, empreinte, approbation) marque les
  éléments archivés; les dépôts de lecture des listes courantes les écartent, les cas d'utilisation d'écriture les
  refusent (lecture seule), et une consultation « archives » les rend lisibles aux personnes autorisées, journalisée.
  Pour les pièces jointes, le filtre tient dans `DepotPiecesJointes`; pour un dossier entier, la garde doit être
  posée dans chaque module — c'est la raison principale du report.
- **Même chaîne** : proposition, approbation par une autre personne, gels, rapport d'exécution, comme la destruction.
- **Externe, jamais inventé** : le **versement réel à BAnQ** (format, bordereau, canal) et les **calendriers
  approuvés** eux-mêmes restent à obtenir de l'organisme (Q-16.19).

## Options écartées

- **Option 2 (portée `USAGER` restreinte)** : `destruction_d_usager_en_cours` ouvrirait toutes les tables de l'usager
  pendant la transaction; seule la discipline du plan empêcherait d'effacer davantage. La base ne vérifierait plus
  rien de ce qui est effacé — l'inverse de ce que les déclencheurs garantissent.
- **Option 3 (suppression applicative directe)** : contournerait le journal d'effacement, le recomptage et
  l'annonce à la base; `AucuneSuppressionPhysiqueArchitectureTest` l'interdit d'ailleurs hors de l'effaceur.
- **Option 4 (effacement logique)** : le contenu et sa description resteraient en base et à l'entrepôt; ce n'est
  pas une destruction au sens du calendrier.
- **Lier la catégorie de conservation par l'identifiant de la catégorie de pièce** : un UUID à recopier à la main dans
  un attribut; le code, déjà visible à l'écran Référentiels, se saisit et se relit sans erreur.

## Conséquences

- Positives : le calendrier s'applique désormais à un type de document à l'intérieur du dossier; chaque pièce
  effacée est nommée au rapport et au registre des destructions; la base refuse toute suppression d'une pièce non
  nommée; les gels et l'approbation par une autre personne s'appliquent sans changement.
- Négatives : les instructions de portée `PIECES_JOINTES` apparaissent aussi au registre des destructions de
  l'exploitation (elles y ont leur libellé); un élément de pièces se repère par usager, ce qui peut produire une
  proposition longue dans un grand établissement.
- Limites assumées : la décision d'acceptation d'une pièce déposée par un partenaire (`decision_piece_deposee`,
  ADR-0089) garde l'identifiant de la pièce effacée, et la copie en quarantaine du dépôt suit le dossier entier, non
  la catégorie; les notes d'intervention et les autres types ne sont pas visés; l'archivage n'est qu'en conception.
- **À fixer par l'organisme** : les calendriers approuvés par type de document et leurs durées (Q-16.19); la règle
  d'archivage et le versement à BAnQ; la validation par l'archiviste de « déposée avant le seuil » comme point de
  départ des pièces.
