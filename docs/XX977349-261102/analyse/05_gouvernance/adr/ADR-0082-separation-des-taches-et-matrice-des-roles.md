# ADR-0082 — La séparation des tâches entre permissions, et la matrice des rôles exportable

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **18.8** (attribution des droits par rôles, groupes ou attributs; moindre privilège et
  séparation des tâches applicables)
- **S'appuie sur** : ADR-0007 (rôles dynamiques composés de permissions), ADR-0036 (proposer et approuver une
  épuration : deux personnes), FONC-T05 (configuration versionnée et signée)
- **Migration** : Liquibase 123

## Contexte et problème

Depuis l'ADR-0007, un établissement compose librement ses rôles à partir des permissions que déclarent les modules,
et les attribue aux comptes. Rien n'empêchait pourtant de réunir, dans un même rôle ou chez une même personne par le
cumul de ses rôles, deux permissions que l'organisme veut confier à deux personnes différentes (proposer et approuver,
administrer les rôles et extraire les données…). L'organisme n'avait pas non plus de vue d'ensemble des rôles à
relire pour vérifier le moindre privilège.

## Décision

1. **Incompatibilités déclarées par l'établissement.** L'administration (permission `identite.roles.administrer`)
   déclare une paire de permissions composables et un motif (`IncompatibiliteDePermissions`, table
   `incompatibilite_permissions`). La paire est rangée dans l'ordre des points de code, donc unique quel que soit
   l'ordre choisi. **Aucune règle n'est semée** : la base livrée reste valide, l'organisme déclare les siennes.
   Une règle se **lève** sans s'effacer (`levee_par`, `levee_le`); déclarations et levées sont journalisées
   (`ADMINISTRER_LA_SEPARATION_DES_TACHES`).
2. **Vérification à la composition et à l'attribution** (`SeparationDesTaches`, domaine) : un rôle créé ou recomposé
   ne réunit aucune paire en vigueur; une attribution ne fait pas réunir une paire au **cumul** des rôles de la
   personne — rôles de départ (par ses rôles codés) et rôles personnalisés, **désactivés compris**, puisqu'une
   réactivation ne repasse par aucune vérification. La création d'un compte confronte de même ses rôles codés.
   Recomposer un rôle déjà attribué vérifie aussi le cumul de
   chacun de ses titulaires. Le refus est une exception métier typée (`PermissionsIncompatibles`, 422) dont le
   message nomme les deux permissions, qui les réunirait et le motif.
3. **Pas de règle déjà violée.** Déclarer une paire qu'un rôle de l'établissement réunit déjà est refusé, en nommant
   le rôle : la règle serait violée dès sa naissance sans que personne ne le voie.
4. **Matrice des rôles exportable** (`MatriceDesRoles`, domaine; `ExporterLaMatriceDesRoles`, application) : un CSV
   (RFC 4180, cellules neutralisées pour le tableur) avec une ligne par permission composable — y compris celles
   qu'aucun rôle n'accorde —, une colonne par rôle (de départ ou personnalisé, désactivé signalé), un « X » quand le
   rôle accorde la permission, et la liste des permissions qui lui sont déclarées incompatibles. L'export est
   journalisé (`EXPORTER_LA_MATRICE_DES_ROLES`).

Adresses : `GET /api/administration/roles/incompatibilites`, `POST /api/administration/roles/incompatibilites`,
`POST /api/administration/roles/incompatibilites/{id}/levee`, `GET /api/administration/roles/matrice` (CSV). Écran :
« Rôles » › bouton « Exporter la matrice des rôles (CSV) » et section « Séparation des tâches ».

## Options écartées

- **Règles codées en dur** (par exemple proposer × approuver l'épuration) : le choix des tâches à séparer appartient
  à l'organisme et varie d'un établissement à l'autre; un code en dur ne se modifie que par livraison. Les règles
  déjà exigées par le domaine (ADR-0036 : on n'approuve pas sa propre proposition) restent, elles, codées.
- **Semer des règles par défaut** : le rôle de départ « Administration de l'établissement » réunit déjà proposer et
  approuver l'épuration; une règle semée serait violée dès la livraison, ou forcerait à recomposer les rôles de
  départ, qui doivent rester équivalents aux rôles codés (ADR-0007).
- **Contrôle seulement à la résolution des permissions** (à chaque requête) : refuserait l'accès à une personne
  déjà habilitée, au lieu d'empêcher l'administration de créer la situation; l'erreur arriverait à la mauvaise
  personne, au mauvais moment.
- **Exclusion mutuelle entre rôles** plutôt qu'entre permissions : contournable en composant un nouveau rôle aux mêmes
  permissions; la permission est l'unité que vérifient les cas d'utilisation.
- **Matrice en PDF ou en écran seulement** : l'organisme la relit et la croise dans un tableur; le CSV suit le patron
  des dictionnaires et du journal.

## Conséquences

- Positives : la séparation des tâches devient une donnée de l'établissement, vérifiée là où elle peut être violée
  (composition, attribution, recomposition); la matrice donne à l'organisme une preuve relisible du moindre privilège
  (`SeparationDesTachesTest`, `SeparationDesTachesApplicationTest`, `SeparationDesTachesControllerTest`,
  `IncompatibilitesDePermissionsSurPostgresTest`, `DestructionSurPostgresTest`, BDD US-434, Karma `roles.spec.ts` et
  `separation-des-taches.spec.ts`, e2e `separation-des-taches.spec.ts`).
- Les rôles codés donnés à la création d'un compte sont confrontés aux mêmes règles (`CumulDesRolesDeDepart`), sans
  semer les rôles quand aucune règle n'est en vigueur.
- Négatives : les rôles de départ ne se recomposant pas, une paire qu'ils réunissent ne peut pas être déclarée. La correspondance groupe IdP → rôle (attribution par groupe) reste à faire, selon le modèle de gestion
  des accès que l'organisme retiendra. La table suit l'établissement : effacée avec lui au terme du contrat, comme
  toute table qui porte `etablissement`.
