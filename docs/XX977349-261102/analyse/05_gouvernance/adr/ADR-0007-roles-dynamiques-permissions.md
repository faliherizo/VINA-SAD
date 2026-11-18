# ADR-0007 — Rôles dynamiques sur permissions déclarées par les modules

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-204, US-102, US-105

## Contexte et problème

DYN-TA-05 : rôles = ensembles de permissions des modules actifs, avec portée. Écart G-12 et §3.2 :
l'énumération `Role` (`domain/partage/Role.java`, 10 rôles `ROLE_TS_*`) est référencée par **63
fichiers API et 8 fichiers UI**; l'UI recopie les rôles (`ROLES_ACCORDABLES` dans
`administration/administration.ts`, `ROLES_CONNUS` dans `noyau/session.ts`). Ajouter un métier ou un
profil d'accès impose une livraison. Contrat 10.23.03 d) i) : accès limité au besoin d'en connaître.

## Facteurs de décision

- Granularité fine (permission par action), portée (équipe, territoire, relation de soins).
- Le super-admin ne doit jamais obtenir d'accès santé (garantie actuelle de `ROLE_TS_SUPER_ADMIN`).
- Migration progressive des 63 fichiers.
- Calcul de la licence d'intervenant (Contrat 9.04 / bons de commande).

## Options envisagées

1. **Permissions déclarées par les modules (`permission_catalogue`), rôles composés par le tenant, attributions avec portée datée** (retenue).
2. Garder `Role` et ajouter des « profils » configurables par-dessus.
3. ABAC pur par politiques (OPA/Rego) saisies par le tenant.
4. Rôles gérés dans le fournisseur d'identité (Keycloak / Entra ID).

## Décision

Option 1, schéma [06 §6.5](../../02_architecture/06_modele_dynamique_parametrage.md). Les cas
d'utilisation exigent une **permission** (`visite.planifier`), plus jamais un rôle. Le modèle de
paramétrage fournit les rôles actuels comme rôles de départ (ex. « Intervenant » = permissions de
`ROLE_TS_INTERVENANT`) pour une migration à comportement constant. `plateforme.administrer` reste hors
catalogue tenant. La licence est consommée par un rôle dont `consomme_licence = true`.

Option 3 écartée : un administrateur d'établissement ne peut pas raisonnablement écrire du Rego, et
l'erreur de politique est invisible. Option 4 : couple la sécurité métier au fournisseur d'identité
(non imposé par l'AO) et rend la portée par équipe difficile.

## Conséquences

**Positives** : nouveaux profils sans livraison; désactiver un module suspend ses permissions.
**Négatives** : risque d'escalade (un admin s'accorde des permissions santé) → séparation : la
permission `role.administrer` ne permet pas de s'attribuer un rôle à soi-même; journalisation de toute
attribution (US-301).

## Conformité

- ArchUnit : aucune référence à `Role.ROLE_TS_*` dans `application` après migration.
- Test : un rôle ne peut contenir une permission d'un module inactif; auto-attribution refusée.
- Test d'architecture : aucun cas clinique n'accepte `plateforme.administrer`.
- E2E : retirer une permission retire l'entrée de navigation correspondante (ADR-0008).

## Mise en œuvre (élément 4, 2026-11-17)

- **Migration** : toutes les vérifications `exigerUnDes(Role…)` des cas d'utilisation d'établissement
  sont devenues `exigerPermission("module.action", rôles de départ)`; cliquet `PermissionsDesModelesTest`
  à 0. Restent 23 lectures `possede(Role…)` qui *qualifient la personne* au regard de l'usager
  (l'usager lui-même, son proche, son milieu de vie, l'exploitation) — second cliquet, à 23.
- **Portée** : `PorteeDuRole` = `ETABLISSEMENT` | `EQUIPE`, sur les rôles personnalisés seulement
  (Liquibase 053). La portée la plus large détenue l'emporte. Appliquée au traitement des alertes
  (équipe responsable de l'alerte). Le territoire n'est pas offert : aucune donnée d'usager ne le porte.
  Options écartées : portée sur l'attribution (plus fine, mais double l'écran d'attribution sans besoin
  exprimé) ; portée sur chaque permission (illisible pour une administration d'établissement).
- **Adresses** : passées à `authenticated()` seulement quand chacun de leurs cas d'utilisation décide
  par permission; les autres gardent leur filtre par rôle (voir `ConfigurationSecurite`).

## Portée sur les listes et les lectures (FONC-T01, 2026-11-17)

- **Règle** : celle du traitement d'une alerte — la personne est membre de l'équipe responsable, et
  l'équipe est active. `PorteeDesEquipes` lit ses équipes actives une fois par requête et en fait une
  `PorteeDeLecture`, donnée au dépôt qui filtre **dans la requête** : la page, son total et les
  indicateurs ne portent que sur ce qu'elle peut ouvrir (filtrer la page en mémoire ferait mentir
  la pagination).
- **Appliquée à** : la file d'alertes et ses indicateurs (équipe portée par l'alerte, celle que
  vérifie son traitement), la cohorte (équipe de l'épisode), la file des tâches et ses compteurs
  (équipe porteuse de la tâche), la lecture du dossier de télésuivi et des alertes d'un usager
  (équipe de l'épisode ouvert : l'adresse saisie à la main est refusée, 403).
- **Sans équipe responsable** : la donnée relève de l'établissement entier; elle reste fermée à qui
  ne tient sa permission que d'un rôle d'équipe. L'ouvrir ferait de « sans équipe » une équipe dont
  tout le monde est membre. La portée la plus large détenue l'emporte toujours : un rôle de départ
  (portée établissement) n'est pas affecté.
- **Restent hors portée** : les autres lectures d'un dossier (dossier de santé, chronologie, notes,
  messagerie, interprétations), la volumétrie (agrégats de l'établissement) et la simulation d'un
  protocole (configuration de l'établissement).

## Liens

ADR-0005, ADR-0008 · US-204.
