# ADR-0190 — Vue d'ensemble des établissements pour l'exploitation, lue par des ports de lecture sous la portée de chaque établissement

- **Statut** : Accepté (2026-12-02); **réalisé** par US-587 (2026-12-02), à vérifier à la passe finale.
- **Date** : 2026-12-02
- **Exigences** : Devis **13.8** (rapport opérationnel : capacité, incidents significatifs), **13.2** (exploitation et
  administration de la plateforme); DYN-SA-02 (cycle de vie d'un établissement), DYN-SA-08 (licences au regard du
  plafond du contrat); 13.9 (isolation logique entre locataires)
- **S'appuie sur** : ADR-0090 (sécurité au niveau des lignes, portée par emprunt, contournement « exploitation »),
  ADR-0100 (incidents d'exploitation de la plateforme), ADR-0105 (billetterie du soutien), ADR-0148 (espace
  d'exploitation : contrat, préparation, journal), ADR-0049 (quotas de débit)
- **Intention reprise** : VINA Urgences-Santé (`~/project/urgences-sante`), écrans du superadministrateur
  `GET /api/saas/tenants/{id}/usage` (dénombrements d'un organisme par mois) et `GET /api/saas/consommation`
  (consommation d'avis par organisme, plafonds, dépassements). L'idée — une ligne par organisme, ce qu'il consomme au
  regard de ce qu'il a le droit de consommer — est reprise; le code ne l'est pas (voir « Écarts »).
- **Migration** : aucune · **Story** : US-587

## Contexte et problème

L'exploitation tient le registre des établissements, leur contrat, leurs modules, leurs administrateurs et la
billetterie du soutien, mais chaque renseignement est sur son écran, établissement par établissement. Pour le rapport
opérationnel (13.8) et l'exploitation courante (13.2), il manque la vue qui répond d'un coup à « lequel demande mon
attention ? » : un établissement en préparation sans administrateur, un autre à son plafond de licences, un troisième
avec un incident en cours.

Deux contraintes de structure : la vue lit des données de **cinq modules** (registre, contrat, identité, plateforme,
billetterie), et elle **passe d'un établissement à l'autre** alors que la base cloisonne chaque ligne par établissement
(ADR-0090).

## Facteurs de décision

- Un module ne lit jamais les tables ni les entités d'un autre : chaque colonne arrive par un port de lecture qui rend
  un DTO.
- Seule l'exploitation (`ROLE_TS_SUPER_ADMIN`) traverse les établissements; un autre rôle est refusé avant toute
  lecture, à la chaîne de sécurité comme au cas d'utilisation, et la base le confirme.
- Aucun usager, aucun nom de personne, aucun texte saisi par un demandeur ne paraît.
- Ne pas montrer un chiffre qui n'existe pas : un quota absent n'a pas de consommation.
- Une lecture qui traverse les établissements laisse une trace.

## Options envisagées

### Où lire

1. **Une requête SQL d'agrégation** sur les tables des cinq modules, sous le contournement `exploitation`. Écartée :
   elle lirait les tables d'autres modules, contournerait la sécurité au niveau des lignes pour toute la plateforme
   en une requête, et dupliquerait des règles du domaine (licence consommée, module actif, demande résolue).
2. **Réutiliser les cas d'utilisation existants** (`GererLesContrats.consulter`, `ConsulterLaPreparation`…) depuis un
   nouvel agrégateur. Écartée : chacun journalise sa propre lecture et rend sa propre vue; la vue d'ensemble
   inscrirait une trace par établissement et par colonne, et dépendrait des formes d'écran des autres.
3. **Des ports de lecture étroits, propres à la vue, réalisés par des adaptateurs qui traduisent les ports des
   modules propriétaires en DTO** (retenue).

### Les quotas

A. **Montrer une consommation de quota d'envois et de stockage**, comme Urgences-Santé. Écartée : Télésoin ne fixe
   **aucun quota par établissement**. Les seuls quotas sont ceux du débit (ADR-0049), par compte et par adresse,
   sur des fenêtres de quelques secondes : rien qui se rapporte à un établissement ni à un contrat.
B. **Créer des quotas d'envois et de stockage par établissement** pour pouvoir les montrer. Écartée : ni le Devis ni
   le contrat ne les prévoient; ce serait une règle commerciale inventée.
C. **Le dire** (retenue) : la note de l'écran, l'aide et la description OpenAPI disent qu'aucun quota par
   établissement n'existe.

## Décision

1. **Contexte `exploitation`**, du module socle `plateforme` (`ConfigurationModules`) : il ne dépend que de ses propres
   ports et du noyau partagé, ce que vérifie `ModulesDeclaresArchitectureTest`.
2. **Domaine** (`domain.exploitation`) : `EtablissementInscrit`, `UsageDesLicences` (règle d'alerte du contrat : alerte
   au seuil, plafond atteint dès qu'égalé, « sans plafond » sans contrat), `DernierIncident`, `LigneDeLaVueDEnsemble`,
   `FiltreDeLaVueDEnsemble` (état, recherche sans casse ni accents de 100 caractères au plus, licences en alerte,
   sans administrateur actif — cumulables). Cinq **ports de lecture** : `ListeDesEtablissements`,
   `LicencesDesEtablissements`, `ModulesDesEtablissements`, `AdministrateursDesEtablissements`,
   `IncidentsDesEtablissements`.
3. **Adaptateurs** (`infrastructure.exploitation`), un par port, chacun sur le port du module propriétaire, jamais sur
   sa table : le registre (`DepotEtablissements`), le contrat et le compteur de licences (`DepotContrats`,
   `CompteurDeLicences`), l'état des modules au calendrier de l'établissement, hors socle (`DepotModulesDuTenant`,
   `CatalogueDesModules`, `CalendrierDesEtablissements`), l'annuaire des administrateurs (un nombre, jamais un nom), le
   suivi de la billetterie (la plus récente demande d'**incident de service** ou de **sécurité** : numéro, catégorie,
   ouverture, résolue ou non — ni objet ni description).
4. **Passage d'un établissement à l'autre sous la sécurité au niveau des lignes** : le cas d'utilisation
   `ConsulterLaVueDEnsembleDesEtablissements` exige `ROLE_TS_SUPER_ADMIN`; son contexte ne restreint rien
   (`AspectDuCloisonnement`). Chaque port reçoit l'établissement de la ligne en premier paramètre : l'aspect restreint
   chaque lecture à **cet** établissement. Une restriction ne fait jamais changer d'établissement : sous la portée de
   B, une lecture de A ne rend rien — `VueDEnsembleDesEtablissementsSurPostgresTest` le prouve sur PostgreSQL, comme le
   refus d'un non-opérateur à la chaîne de sécurité (403) et au cas d'utilisation (`AccesRefuse`).
5. **Points d'entrée** : `GET /api/exploitation/vue-d-ensemble` (filtres en paramètres) et
   `GET /api/exploitation/vue-d-ensemble/export` (CSV RFC 4180, mêmes filtres, en-têtes de colonnes **stables** et non
   traduits, cellules neutralisées contre les formules). Lecture et export journalisés sous un acte propre,
   `CONSULTER_LA_VUE_D_ENSEMBLE_DES_ETABLISSEMENTS`.
6. **Écran** `/exploitation/vue-d-ensemble` (menu Administration, exploitation seulement) : filtres en listes
   déroulantes (cibles de 44 px), tableau à légende, badges qui disent l'état en toutes lettres, export, note sur les
   quotas; libellés et aide en français et en anglais.

## Écarts avec Urgences-Santé

| Urgences-Santé | Télésoin | Pourquoi |
|---|---|---|
| Un écran par organisme (`/tenants/{id}/usage`) et un par mois (`/consommation?mois=`) | Une seule vue, une ligne par établissement, à l'instant | 13.8 demande l'état de la plateforme; l'historique des incidents a son rapport mensuel (ADR-0100) |
| Quotas de textos (en segments) et de courriels, plafonds modifiables (`PUT …/quotas`) | Aucun quota : la note le dit | Télésoin n'a pas de quota par établissement (option C) |
| Plafond de licences (`maxTeachers`) au quota | Plafond et seuil d'alerte du **contrat** (ADR-0148) | Le contrat porte déjà le plafond (DYN-SA-08) |
| `Map<String, Object>` traversant les couches, contrôleur qui vérifie le rôle | Records typés, ports de lecture, rôle exigé au cas d'utilisation et à la chaîne | Architecture hexagonale du projet; refus par défaut |
| Lecture non journalisée | Lecture et export journalisés | 18.13 |
| Marque Urgences-Santé | Marque VINA TÉLÉSOIN | Produit distinct |

## Conséquences

- 13.8 et 13.2 gagnent une vue d'ensemble exportable; le rapport opérationnel peut citer l'export.
- Coût : quatre lectures par établissement (dizaines d'établissements au plus) : chacune passe par l'index de son
  module. Si le nombre d'établissements devait croître de plusieurs ordres de grandeur, un port par lot remplacerait
  la lecture par établissement sans toucher au domaine ni à l'écran.
- Les incidents de la **plateforme** (supervision, sans établissement) n'entrent pas dans « dernier incident » : ils
  touchent tous les établissements et restent au rapport des incidents d'exploitation (ADR-0100).
- Les modules sont montrés par leur clé, non par leur libellé traduit : la vue est un outil d'exploitation, et la clé
  est celle des autres écrans de l'exploitation.
- Si un quota par établissement était un jour décidé, il entrerait par un sixième port, sans changer les autres.
