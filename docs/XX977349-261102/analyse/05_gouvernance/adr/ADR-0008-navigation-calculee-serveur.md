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

## Liens

ADR-0005, ADR-0007 · US-105.
