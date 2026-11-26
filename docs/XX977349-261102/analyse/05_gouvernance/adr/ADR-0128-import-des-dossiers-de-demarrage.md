# ADR-0128 — L'importation initiale des dossiers de démarrage : un format Télésoin, un contrôle rejoué, un rapport conservé

- **Statut** : Proposé
- **Date** : 2026-11-26
- **Exigence** : Devis **19.13** (« importation initiale des dossiers, configurations et données nécessaires au
  démarrage avec contrôles de qualité et rapprochement »), partie logicielle de **13.13** (migration)
- **S'appuie sur** : ADR-0007 (permissions), ADR-0013 (journal), ADR-0065 (rapprochement et doublons d'usagers),
  ADR-0090 (sécurité au niveau des lignes), ADR-0092 (dossiers archivés en lecture seule), ADR-0123 (refus traduits),
  DYN-03 (échange CSV des référentiels)
- **Migration** : Liquibase 170 (`import_de_demarrage`, `ligne_d_import_de_demarrage`); 171, réservé, n'a pas servi
- **Story** : US-501 (US-502 et US-503, réservées, n'ont pas servi)

## Contexte et problème

Le démarrage d'un établissement exige de reprendre ses usagers et ce qui fait leur dossier de départ. L'existant ne le
permettait qu'en morceaux : l'import CSV des référentiels (aperçu, simulation, tout ou rien) et les modèles de
paramétrage reprennent la **configuration**; l'import de fichier du registre (`GererLesUsagers.importerUnFichier`)
reprend des **identités** — mais il écrase une fiche existante sans la comparer, n'a pas de simulation, n'ouvre aucun
suivi et ne garde aucun rapport. Rien ne reprenait le **suivi** (épisode, protocole, équipe responsable), ni ne
permettait de rejouer un fichier sans risque.

Les systèmes sources de l'organisme ne sont pas connus (Q-13.13) : on ne peut pas écrire un connecteur par source.

## Décision

1. **Le format est celui de Télésoin, documenté et publié en gabarit** (`ColonneDeDemarrage`) : `nam`, `nom`, `prenom`,
   `date_de_naissance` (requis), `telephone`, `courriel` (facultatifs), `protocole`, `version_protocole`, `equipe`
   (ensemble, pour ouvrir un suivi). Chaque extraction source se ramène à ces colonnes; l'inventaire des sources et
   leur extraction restent externes (⛔ Q-13.13). Le gabarit se télécharge (`GET …/gabarit`, CSV UTF-8 avec BOM) et
   les colonnes se lisent à l'écran (`GET …/format`). **Une colonne inconnue fait refuser le fichier entier** : une
   colonne « adresse » ignorée en silence laisserait croire que les adresses ont été reprises.
2. **Lecture CSV partagée avec l'échange des référentiels** (`CsvDesReferentiels.lire` : séparateur deviné, RFC 4180,
   apostrophe anti-formule retirée) et **décodage partagé avec l'import du registre** (`RegistreUsagersController.decoder`
   : UTF-8 puis Latin-1). Une colonne sans nom (séparateur final d'un tableur) est ignorée.
3. **Contrôle pur, dans le domaine** (`ControleDuDemarrage`, port de lecture `ConnaissancesDuDemarrage`), ligne par
   ligne : champs requis, longueurs du registre (Liquibase 017), NAM par l'objet valeur `NumeroAssuranceMaladie`
   (structure et chiffre de contrôle), date AAAA-MM-JJ réelle et non future (jour de l'établissement), **NAM unique
   dans le fichier** (la seconde occurrence nomme la première), suivi complet désignant un **protocole publié**
   (`DepotRedactionProtocoles.version`) et une **équipe active** (`DepotOrganisation.equipe`).
4. **Rapprochement par `RapprochementUsager.comparer`, réutilisé tel quel** : NOUVEAU → la fiche sera créée;
   IDENTIQUE → rien n'est réécrit; DIVERGENT → **la ligne est à trancher, rien n'est écrit**, les champs qui diffèrent
   sont nommés et la fiche désignée. Côté suivi : aucun ouvert → ouverture; le même (protocole, version, équipe) →
   « déjà ouvert », non rouvert; un autre → à trancher; dossier archivé (ADR-0092) → refusé.
5. **Simulation puis exécution, le même contrôle dans les deux** (`ImporterLesDonneesDeDemarrage`). La simulation
   n'écrit rien (ni fiche, ni suivi, ni rapport); l'exécution **rejoue le contrôle** — le registre a pu changer — puis
   écrit, **en une transaction** (port `EcritureAtomique`, implanté sur la transaction unique de l'ADR-0044), les
   fiches nouvelles (`SourceUsager.FICHIER`), les épisodes (`EpisodeSuivi.activer`) et le rapport. **Idempotence** :
   rejouer le même fichier retrouve chaque personne par son NAM et chaque suivi identique; il ne crée rien de plus.
6. **Rapport conservé** (Liquibase 170) : comptes (lues, nouvelles, retrouvées, à trancher, refusées, suivis ouverts
   et déjà ouverts; la base vérifie que les quatre issues somment les lues), et une ligne par ligne du fichier :
   numéro, issue, suivi, fiche désignée (`usager_id`), raison en français, champs divergents. **Aucun NAM ni identité
   lue** n'y est copié : le numéro de ligne renvoie au fichier que l'établissement détient. Le rapport se relit
   (`GET …/rapports`, `GET …/rapports/{id}`) et se télécharge en CSV (`GET …/rapports/{id}/csv`).
7. **Permission propre, en refus par défaut** : `telesurveillance.demarrage.importer`, au seul modèle
   « Administration de l'établissement »; contexte `demarrage` du module « telesurveillance » (qui requiert « usager » :
   l'import lit le registre et ouvre des épisodes). La porte du transport laisse décider la permission
   (`/api/administration/import-de-demarrage/**`). Chaque geste est journalisé :
   `SIMULER_UN_IMPORT_DE_DEMARRAGE`, `IMPORTER_LES_DONNEES_DE_DEMARRAGE`, `CONSULTER_LES_RAPPORTS_DE_DEMARRAGE`.
8. **Cloisonnement** : lectures et écritures sous l'établissement du contexte; les deux tables sont sous la politique
   `cloisonnement_par_etablissement` (ADR-0090). Elles portent `etablissement` : l'export complet les emporte et la
   destruction de fin de contrat les efface; `ligne_d_import_de_demarrage.usager_id` part avec l'usager à une
   destruction ciblée.
9. **Écran d'administration** `/import-de-demarrage` (format, dépôt, simulation, exécution offerte après la simulation
   du même fichier, lignes à revoir avec lien vers la fiche, imports exécutés consultables et téléchargeables), aide
   (module télésurveillance), navigation et libellés fr/en.

## Ce que l'import ne reprend pas, et pourquoi

- **Consentements** : un consentement se **recueille** auprès de la personne (moyen, date, finalité); en fabriquer
  un depuis un tableur créerait une preuve que personne n'a recueillie. Reprendre ceux que l'organisme a déjà
  recueillis exige de convenir avec lui de la forme de leur preuve (⛔ Q-13.13); d'ici là, ils se saisissent au
  dossier ou depuis l'espace de l'usager.
- **Adresses** : la fiche les structure par référentiel (`type-d-adresse`) et en dérive le territoire; les reprendre
  exige une table de correspondance des codes de l'organisme, inconnue (Q-13.13). Elles se saisissent à la fiche.
- **Seuils personnalisés et occurrences de mesure attendues** : l'import ouvre l'épisode (protocole, version, équipe),
  ce qui fait le dossier de départ; il ne fixe ni seuil propre à la personne ni fréquence — des décisions cliniques que
  le fichier ne porte pas et que l'outil n'invente pas. Leur planification reste celle de l'inscription au suivi
  (`InscrireUsagerAuSuivi`); la planification depuis les fréquences du protocole publié est une évolution possible.
- **Historique clinique** (mesures, notes, plans) : hors du démarrage; la réversibilité JSON Lines / FHIR (critères
  22.2, 3.8) couvre l'échange de dossiers complets entre instances Télésoin.

## Options écartées

- **Un connecteur par système source** : les sources ne sont pas connues (Q-13.13); un connecteur écrit à l'aveugle
  serait faux. Le format pivot documenté reste valable quel que soit l'outil d'extraction.
- **Étendre `GererLesUsagers.importerUnFichier`** : il écrase une fiche divergente et n'a ni simulation ni rapport;
  changer son comportement casserait l'écran du registre qui s'en sert. Le nouvel outil réutilise ses briques
  (décodage, rapprochement) sans en changer le contrat.
- **Tout ou rien, comme les référentiels** : sur une cohorte de plusieurs centaines de personnes, une ligne fautive
  bloquerait toutes les autres. Ici, une ligne refusée ou à trancher n'écrit rien d'elle-même et n'empêche pas les
  autres; l'idempotence permet de rejouer le fichier corrigé.
- **Écraser une fiche divergente sur confirmation globale** : l'arbitrage champ par champ appartient au registre
  (rapatriement, fiche); un bouton « tout écraser » perdrait, sans trace, ce que l'équipe a corrigé.
- **Conserver le rapport de simulation** : la simulation n'écrit rien, c'est son contrat; elle se relance à volonté.
- **Copier le NAM dans le rapport** : il dupliquerait un renseignement personnel hors du registre, qu'une destruction
  ciblée devrait retrouver; le numéro de ligne et la fiche désignée suffisent.
- **Permission du module « usager »** : le contexte qui ouvre des épisodes ne peut appartenir qu'à un module qui
  requiert « telesurveillance » (`ModulesDeclaresArchitectureTest`).

## Conséquences

- 19.13 a son outil logiciel, prouvé par des essais automatisés (domaine, application, BDD US-501, PostgreSQL réel
  sous RLS, web, Karma, e2e aux quatre largeurs). L'importation réelle — inventaire et extraction des sources,
  données de l'organisme, validation des rapports par l'organisme — reste externe (⛔ Q-13.13).
- Les équipes se désignent par leur identifiant (UUID), faute de code d'équipe au modèle : l'outil d'extraction doit
  disposer de la liste des équipes (écran Organisation). Un code d'équipe serait une évolution du modèle d'organisation.
- Un épisode clôturé entre deux exécutions serait rouvert par le même fichier : l'idempotence porte sur les suivis
  **ouverts** (l'invariante « un seul épisode ouvert » reste garantie).
- La raison d'une ligne est conservée en français, comme le journal; l'écran et l'aide sont traduits (fr/en).
