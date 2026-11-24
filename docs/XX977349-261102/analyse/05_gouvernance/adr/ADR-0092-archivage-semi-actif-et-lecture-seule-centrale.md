# ADR-0092 — L'archivage du dossier à l'échéance (conservation semi-active) et sa lecture seule centrale

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **16.19** (appliquer les calendriers approuvés de conservation, **archivage**, gel et
  épuration par type de donnée ou document, avec rapports d'exécution)
- **Complète** : ADR-0091 § 5 (archivage en conception), qu'il réalise
- **S'appuie sur** : ADR-0036 (calendrier, gels, épuration, rapport), ADR-0054 et ADR-0088 (export du dossier, ZIP
  et FHIR R4), ADR-0083 (paquet chiffré OpenPGP pour la clé du destinataire), ADR-0060 et ADR-0061 (chiffrement au
  repos, entrepôt de documents), ADR-0031 (actes journalisés), US-104 (garde des modules par aspect)
- **Migration** : Liquibase 132
- **Story** : US-443

## Contexte et problème

L'ADR-0091 a conçu l'archivage sans le livrer, pour une raison nommée : « pour un dossier entier, la garde doit être
posée dans chaque module ». Un dossier archivé est en **lecture seule** : aucune écriture ne doit plus l'atteindre.
Or plus d'une centaine de méthodes de cas d'utilisation désignent un usager (`IdentifiantUsager`), dont une
trentaine écrivent; les recopier une à une, avec un port de plus dans chaque constructeur, multiplierait les points
d'oubli — et un cas ajouté demain sans la garde ne se verrait pas.

## Facteurs de décision

- Une garde **centrale** : un seul point qui refuse l'écriture, par une exception métier typée, et qu'un cas
  d'utilisation nouveau reçoit sans qu'on y pense.
- Une preuve **exécutable** qu'aucun cas d'écriture sur un usager n'y échappe.
- Réutiliser ce qui existe : le calendrier, l'épuration approuvée par une autre personne, les gels, le rapport
  d'exécution (ADR-0036); l'export du dossier (ADR-0088); le chiffrement pour le destinataire (ADR-0083);
  l'entrepôt de documents (ADR-0061). Rien n'est inventé, BAnQ comprise.
- Base de données toujours valide : une règle, un élément ou un résultat existants gardent leur sens (détruire).

## Options envisagées pour la garde de lecture seule

1. **Un aspect sur les actes journalisés qui désignent un usager**, appliquant une garde de la couche application
   (retenue).
2. Le port de garde injecté et appelé dans chaque cas d'utilisation d'écriture.
3. La résolution de l'usager « pour écrire » (`DepotUsagers`) comme point central.
4. Un déclencheur PostgreSQL sur chaque table qui porte `usager_id`.

## Décision

### 1. Le calendrier dit « archiver »

- `ActionALEcheance` (`DETRUIRE`, `ARCHIVER`) s'ajoute aux termes d'une version (`TermesDeLaRegle.aLEcheance`,
  colonne `regle_de_conservation.a_l_echeance`, `DETRUIRE` par défaut). Seule une catégorie du **dossier de
  l'usager** peut dire « archiver » : ni le journal, ni une catégorie de pièces jointes (refus métier, contrainte
  en base sur l'élément).
- Repérage : une seule des règles du dossier dit « archiver » et le dossier échu s'archive — prudence, l'archivage
  conserve ce que la destruction efface. Un dossier **déjà archivé** n'est pas proposé de nouveau (la raison le
  dit); il ne redevient destructible que si toutes ses règles en vigueur disent « détruire ». Le gel d'un usager ou
  d'une catégorie retient l'archivage comme la destruction.
- L'élément d'épuration porte son sort (`ElementDEpuration.aLEcheance`, colonne `element_d_epuration.a_l_echeance`).
  Une approbation d'élément « archiver » **n'ouvre jamais** la destruction (`EpurationApprouvee.vise` faux); elle
  ouvre le paquet d'archive (`ArchivageApprouve.archive`).

### 2. Le paquet scellé, par les ports existants

À l'approbation par une autre personne, chaque élément « archiver » est revérifié (gel posé, règle changée, dossier
déjà archivé ou détruit : épargné, avec la raison), puis `ArchivageDesDossiers` passe par trois ports du domaine de
la conservation — `ProducteurDuPaquetDArchive`, `EntrepotDesArchives`, `NomsDesUsagers` —, réalisés dans
l'infrastructure : la conservation est un module du **socle**, et ne dépend ni du module de l'usager (export) ni du
dossier de santé (entrepôt des pièces). Le module de l'usager requiert désormais la conservation (son registre
écarte les archives, son export reçoit l'approbation d'archivage) :

1. produit l'export du **dossier entier** par `ExporterLeDossier.archiver(ArchivageApprouve, …)` — sans personne
   connectée, la signature exige l'approbation qui désigne ce dossier; un contexte d'archivage tient tous les rôles
   de l'établissement, pour que le paquet emporte le dossier et non ce qu'une personne en voit. Le format (ZIP
   lisible par défaut, ou FHIR R4) est une donnée de configuration (`telesoin.conservation.archivage.format`);
2. le chiffre en **OpenPGP** pour la clé du destinataire en vigueur, s'il y en a une (ADR-0083), nommé `.gpg`;
3. prend l'**empreinte SHA-256** des octets ainsi scellés, puis le dépose à l'**entrepôt de documents**, chiffré au
   repos par la clé de l'établissement, rangé sous l'usager (sa destruction future l'emportera);
4. inscrit l'archivage, en **ajout seul** : `element_archive` (paquet, usager, proposition et rang, format, taille,
   empreinte, clé du destinataire, auteur, instant), dont le déclencheur ne cède qu'aux destructions consignées de
   l'usager ou de l'établissement.

Le **rapport d'exécution** dit « Archivé » (`IssueDeLEpuration.ARCHIVE`) et **nomme** l'usager, le paquet et son
empreinte; le résultat relu de la base retrouve le paquet par le rang (`element_archive`).

### 3. Relire, filtrer, journaliser

- `ConsulterLesArchives` (permission `conservation.archives.consulter`, administration) liste les dossiers
  archivés et **relit** le paquet tel qu'il a été scellé, après en avoir revérifié l'empreinte; chaque relecture est
  journalisée, l'usager nommé (`TELECHARGER_UNE_ARCHIVE`), et ne compte pas comme « activité » du dossier.
- La **liste courante** du registre écarte les dossiers archivés; le filtre « archivés »
  (`GET /api/registre-usagers?archives=true`) les montre seuls, sous la même permission. Le registre lit les
  archives par un port de lecture étroit (`DossiersEnLectureSeule`), jamais par la table d'un autre module.

### 4. La lecture seule, en un point central (option 1)

- **Le port** : `DossiersEnLectureSeule.estArchive(établissement, usager)`, interrogé par
  `GardeDesDossiersArchives.exigerModifiable(acte, établissement, usager)`, qui lève
  `DossierArchiveEnLectureSeule` (exception métier typée, 422) si l'acte écrit au dossier d'un usager archivé.
- **Ce qui écrit** se lit sur l'acte journalisé, que chaque cas d'utilisation sur un usager déclare déjà
  (ADR-0031) : `LectureSeuleDesArchives.admet` laisse passer les actes nommés par un verbe de lecture (consulter,
  télécharger, exporter, lire, apercevoir, suivre, extraire) et les actes de gouvernance de la conservation (poser
  ou lever un gel) ou de lecture par l'assistant; **tout autre acte est une écriture**, refus par défaut.
- **Le point central** : `AspectLectureSeuleDesArchives` applique la garde à toute méthode de la couche application
  qui porte `@Journalise` et reçoit un `ContexteAutorisation` et un `IdentifiantUsager` — la même mécanique que la
  garde des modules (US-104). L'aspect s'exerce **sous** la journalisation : un refus est consigné comme tout autre.
  La garde ne commence pas par le contexte, pour que la garde des modules ne s'y applique pas.
- **La preuve** : `LectureSeuleDesArchivesArchitectureTest` énumère tout cas d'utilisation qui reçoit le contexte et
  un usager et **échoue** si l'un d'eux n'est pas gardé — ni annoté, ni appelé seulement par du code gardé — hors
  d'une liste d'exceptions nommées et motivées (gardes de lisibilité, lectures sans trace propre), elle-même
  vérifiée vivante. Il vérifie aussi que les actes admis portés par ces méthodes sont des lectures ou des actes de
  gouvernance connus, et que l'aspect est branché sur ce point d'application.

## Options écartées

- **Option 2 (garde recopiée dans chaque cas)** : une trentaine de constructeurs et de méthodes modifiés, et autant
  d'oublis possibles; le premier cas nouveau sans la garde ne serait vu que par la revue.
- **Option 3 (résolution de l'usager pour écrire)** : `parIdentifiant` sert aussi aux lectures; distinguer la
  résolution « pour écrire » exigerait de modifier chaque cas d'utilisation, et n'en garantirait pas l'usage.
- **Option 4 (déclencheur sur chaque table à `usager_id`)** : la garde serait la plus basse possible, mais le refus
  serait une erreur SQL, non une exception métier; le journal d'utilisation, les gels et les destructions, qui
  nomment aussi l'usager, devraient être exemptés un à un. Elle reste un renfort possible, non retenu dans ce lot.
- **Archiver le journal ou une catégorie de pièces** : le paquet et la garde portent sur le dossier entier; une
  partie archivée d'un dossier vivant n'a pas de sens au calendrier connu (Q-16.19).

## Conséquences

- Positives : le calendrier dit « archiver » et le fait, sur approbation d'une autre personne, gels respectés; le
  paquet est scellé par les ports existants (export, OpenPGP, entrepôt), son empreinte inscrite et revérifiée à
  chaque relecture journalisée; le rapport nomme chaque dossier archivé; un dossier archivé est en lecture seule par
  une garde unique, et un test d'architecture interdit qu'un cas d'écriture sur un usager y échappe.
- Négatives : la classification lecture/écriture repose sur le nom de l'acte journalisé — un acte d'écriture nommé
  « CONSULTER_… » serait laissé passer (l'essai d'architecture le signale pour les actes portés par un cas sur un
  usager); une écriture qui atteint le dossier par un autre identifiant (une alerte, une tâche, un rendez-vous) et
  non par `IdentifiantUsager` n'est pas gardée — périmètre de l'essai, à étendre si un tel cas apparaît. Seule la
  liste du registre écarte les dossiers archivés; les autres listes (cohorte, file d'alertes) n'en montrent
  d'ordinaire plus, l'échéance suivant la fin du dernier épisode.
- **Externe, jamais inventé** : le **versement réel à BAnQ** (format attendu — PDF/A, FHIR, autre —, bordereau de
  versement, canal de transfert, accusé de réception) et les **calendriers approuvés** eux-mêmes (Q-16.19). Le paquet
  se télécharge pour être versé hors de la plateforme; aucun format ni canal BAnQ n'est simulé.
