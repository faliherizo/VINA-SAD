# ADR-0002 — Unifier `Etablissement` et `Locataire` en un seul agrégat `Tenant`

- **Statut** : Accepté, amendé le 2026-11-16 (voir « Amendement — incrément 1 »)
- **Date** : 2026-11-16
- **Stories** : US-101, US-102

## Contexte et problème

Écart **G-01** : `telesoin` contient deux agrégats pour la même notion :

| Agrégat | Fichier | Forme | Dépôt |
|---|---|---|---|
| `Etablissement` | `telesoin-domain/.../domain/tenant/Etablissement.java` | record immuable, `actif`, `inscritPar` | `DepotEtablissements` |
| `Locataire` | `telesoin-domain/.../domain/identite/Locataire.java` | classe **mutable**, `region` en texte libre | `DepotLocataires` |

gitnexus mesure 17 symboles impactés pour `Etablissement` (5 flux, risque CRITICAL) et 12 pour
`Locataire`. Deux sources de vérité pour « actif / suspendu » : un établissement peut être suspendu
dans le registre et ouvrir des sessions via le locataire. Le mandat exige en outre un cycle de vie
complet (DYN-SA-02, écart G-02), un contrat par tenant (G-03) et une région contrôlée (G-04).

## Facteurs de décision

- Une seule vérité pour l'état d'un tenant, lue par l'authentification.
- Immuabilité par défaut (standard d'ingénierie).
- Cycle de vie piloté par workflow (`etat-tenant`), pas par booléen.
- Rayon d'impact maîtrisé (gitnexus `impact` avant chaque étape).

## Options envisagées

1. **Nouvel agrégat `Tenant` dans un contexte `plateforme`, qui absorbe les deux** (retenue).
2. Garder `Etablissement` (registre) et faire de `Locataire` une vue en lecture.
3. Garder `Locataire` (identité) et supprimer le registre.
4. Statu quo avec synchronisation par événement entre les deux.

## Décision

Option 1. Créer `domain/plateforme/Tenant` (immuable, `TenantId`, `CodeTenant` immuable, nom,
`EtatTenant` = valeur de référentiel plateforme `etat-tenant`, `RegionHebergementId`), avec ses
transitions (`inscrire`, `activer`, `suspendre`, `reactiver`, `engagerCloture`, `clore`) et l'entité
`ContratTenant`. Migration en trois temps : (a) `Tenant` + adaptateurs des deux anciens dépôts,
(b) bascule des appelants identifiés par `gitnexus impact`, (c) suppression des anciens agrégats et
fusion des tables (`021-comptes-et-locataires`, `028-registre-des-etablissements`).

Option 4 écartée : la synchronisation crée une fenêtre d'incohérence sur une décision de sécurité.

## Amendement — incrément 1 (réalisé)

La mise en œuvre a montré que les deux registres n'étaient **pas seulement redondants mais
incohérents en production** : le super-administrateur inscrivait et suspendait dans `etablissement`,
alors que `OuvrirUneSession` et `SeConnecterParFederation` lisaient `locataire`. Défauts constatés
(journal, D-5a et D-5b) : un établissement suspendu ouvrait toujours des sessions; un établissement
nouvellement inscrit n'en ouvrait aucune.

Ce défaut de sécurité justifie de **séparer la correction du renommage** :

1. **Incrément 1 (fait)** — `domain/tenant/Etablissement` devient l'agrégat unique, déjà immuable.
   `Locataire`, `DepotLocataires`, `LocataireJpa` et `DepotLocatairesJpa` sont supprimés; la connexion
   (mot de passe et fédération) lit `DepotEtablissements`. Migration Liquibase
   `033-registre-unique-des-etablissements.sql` : colonne `region` ajoutée à `etablissement`,
   établissements présents seulement dans `locataire` recopiés, suspension de `locataire` reportée sur
   `actif`, puis suppression de `locataire`.
2. **Incrément 2 (US-101, suite)** — renommage `Etablissement` → `Tenant` dans un contexte
   `plateforme`, état porté par le référentiel `etat-tenant` (attribut `ouvre_sessions`) au lieu du
   booléen `actif`, `ContratTenant`, région en valeur de référentiel `region-hebergement`.

Le renommage est un changement de vocabulaire à fort rayon d'impact (CRITICAL), sans effet
fonctionnel; le faire dans le même changement que la correction de sécurité aurait noyé celle-ci.

## Conséquences

**Positives** : une seule règle d'ouverture de session; cycle de vie extensible sans code; région
d'hébergement validée par référentiel plateforme.
**Négatives** : migration de données et d'API (`/api/registre`, administration) ; tests existants à
réécrire (`GererLesEtablissementsTest`, `GardesDeRoleTest`).

## Conformité

- Fait : plus aucune classe `Locataire` dans le code (suppression vérifiée par compilation).
- ArchUnit (incrément 2) : aucune classe nommée `Etablissement` dans `domain` après le renommage.
- Test (fait) : `RegistreUniqueSurPostgresTest` — inscrit par le super-admin puis connecté; suspendu, plus de session; réactivé, de nouveau.
- Test (incrément 2) : une session ne s'ouvre pas si l'attribut `ouvre_sessions` de l'état du tenant est faux.
- `gitnexus detect-changes` joint à la revue de chaque étape.

## Liens

ADR-0001, ADR-0004 · US-101, US-102.
