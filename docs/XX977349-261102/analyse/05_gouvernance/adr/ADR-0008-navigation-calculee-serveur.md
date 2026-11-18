# ADR-0008 — Navigation calculée par le serveur

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-105

## Contexte et problème

DYN-TX-04. Écart **G-07** : `telesoin-ui/src/app/noyau/plan-de-navigation.ts` déclare
`PLAN_DE_NAVIGATION` constant, dont le commentaire précise que « la liste reproduit celle qu'applique
le serveur ». Double source de vérité, qui ignore les modules activés par tenant.

## Facteurs de décision

- Une seule source : modules actifs + permissions détenues.
- Libellés traduisibles (i18n) sans chaîne en dur.
- Routes Angular protégées même en accès direct par URL.
- Performance au chargement.

## Options envisagées

1. **`GET /api/moi/navigation` construit à partir des `EntreeDeNavigation` déclarées par les descripteurs de modules, filtrées par permissions** (retenue).
2. Garder le plan statique côté UI, filtré par un appel « modules actifs ».
3. Navigation stockée en base, éditable par l'administrateur du tenant.

## Décision

Option 1. Le serveur renvoie groupes et entrées (clé i18n du libellé, chemin, précision). L'UI rend le
menu et une garde de route générique consulte la même réponse (mise en cache par session) : une route
absente renvoie la page « Module indisponible » (pas d'erreur technique). Les routes Angular restent
déclarées par chargement paresseux, mais leur accès est décidé par la réponse serveur.

Option 2 écartée : maintient la duplication des permissions côté client. Option 3 : utile plus tard
pour l'ordre ou le regroupement, mais une entrée ne doit pas pouvoir pointer vers une capacité absente.

## Conséquences

**Positives** : désactiver un module ou retirer une permission met à jour le menu sans livraison UI.
**Négatives** : un appel supplémentaire au démarrage; les tests E2E doivent simuler la réponse.

## Conformité

- Test unitaire : `PLAN_DE_NAVIGATION` supprimé; aucun tableau de rôles dans `noyau/`.
- E2E Playwright + axe-core : menu correct selon trois jeux (module inactif, permission retirée, complet), à 4 largeurs.
- Script « adresses orphelines » : chaque point d'entrée déclaré est appelé par une interface.

## Incrément 2 — navigation par permission (2026-11-17)

Un écran dont toutes les adresses décident par permission déclare les permissions qui l'ouvrent
(`EcranDeNavigation.ouvertPar`) : avec des permissions résolues, elles seules décident; sinon ses rôles.
`NavigationParPermissionTest` exige que les modèles de ces permissions soient exactement ses rôles
(menu inchangé pour les rôles de départ). L'interface suit la réponse du serveur — menu et
`gardeEcranOuvert` — et les routes du plan ne recopient plus de rôles; les rôles du plan ne servent
plus que de repli quand la réponse manque. Option écartée : recopier les permissions dans l'interface
(seconde source de vérité, précisément ce que cet ADR voulait éviter).

## Incrément 3 — écrans restants (2026-11-17)

Les adresses qui ne décidaient qu'à la porte du transport décident désormais dans leur cas
d'utilisation, pour exactement les rôles que la porte admettait : format d'import du registre,
types de question, « mes équipes », trames archivées, catalogue des appareils (nouvelle permission
`objets-connectes.catalogue.consulter`, administration comprise), lecture d'une synthèse
d'interprétation, extraction (refusée avant l'envoi en flux), permissions exigibles d'un cycle de vie
(servies par l'écran lui-même). Les compteurs de tâches et la charge d'intervention n'admettent plus
l'extraction, que la porte refusait déjà : on aligne la décision sur ce qui s'appliquait, sans rien
rouvrir. Ces adresses passent à `authenticated()`, et 11 écrans de plus s'ouvrent par permission
(registre, interprétations, tâches, messagerie, organisation, questionnaires, parc, objets connectés,
intégration, extraction, cycles de vie).

Restent par rôle, avec leur raison : `/utilisation` (sa permission est celle du module plateforme,
l'écran appartient au module rapports), `/rapports` (le catalogue des rapports s'ouvre plus large
que sa porte), `/console-objets` (aucune permission n'est détenue par exactement ses quatre rôles),
les écrans de l'exploitation et les onglets mobiles — qui suivent déjà la navigation servie, mais
dont l'ouverture qualifie la personne au regard de l'usager (l'usager, son proche, son milieu de vie)
plutôt qu'elle ne lui accorde un droit.

## Liens

ADR-0005, ADR-0007 · US-105.
