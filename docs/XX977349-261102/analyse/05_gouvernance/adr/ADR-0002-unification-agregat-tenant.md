# ADR-0002 — Unifier `Etablissement` et `Locataire` en un seul agrégat `Tenant`

- **Statut** : Proposé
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

## Conséquences

**Positives** : une seule règle d'ouverture de session; cycle de vie extensible sans code; région
d'hébergement validée par référentiel plateforme.
**Négatives** : migration de données et d'API (`/api/registre`, administration) ; tests existants à
réécrire (`GererLesEtablissementsTest`, `GardesDeRoleTest`).

## Conformité

- ArchUnit : aucune classe nommée `Locataire` ou `Etablissement` dans `domain` après l'étape (c).
- Test : une session ne s'ouvre pas si l'attribut `ouvre_sessions` de l'état du tenant est faux.
- `gitnexus detect-changes` joint à la revue de chaque étape.

## Liens

ADR-0001, ADR-0004 · US-101, US-102.
