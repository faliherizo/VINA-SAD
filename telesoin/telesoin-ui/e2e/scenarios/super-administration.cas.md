# Cas e2e — Espace de super-administration de l'établissement

- **Exigence** : demande du 2026-12-09 (« espace superadmin du tenant : gérer les modules, les demandes P1 … P4 des
  supports utilisateurs »); Devis 14.1 et 14.2 (demandes de soutien et priorités P1 à P4); critère 1.2 (configuration
  sans développement); ADR-0204. Les niveaux N1 à N4 ne figurent dans aucune exigence : ils ne sont pas couverts.
- **Écran** : `/super-administration`, compte « administration »; entrée « Super-administration de l’établissement »
  du menu Administration.
- **Données** : `e2e/donnees/super-administration.json` — quatre modules (un socle, une chaîne de dépendances), six
  demandes de soutien (chaque priorité, une à qualifier, une fermée), trois comptes (un verrouillé, un fermé). Le
  serveur simulé tient l'état des modules et refuse comme le domaine. Scénario : `scenarios/super-administration.spec.ts`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs 360, 768, 1280 et 1680 px, ni débordement, ni
  recouvrement, ni texte recouvert; cibles de l'écran d'au moins 44 px.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| SA-1 | administration de l'établissement | ouvrir le menu Administration | l'entrée « Super-administration de l’établissement » y figure et mène à l'écran |
| SA-2 | six demandes, dont une fermée et une à qualifier | ouvrir l'écran | P1 : 1, P2 : 2 (une prise en charge, une résolue), P3 : 0 (la seule est fermée), P4 : 1, à qualifier : 1 — la priorité comptée est celle du soutien, jamais la gravité déclarée |
| SA-3 | trois comptes | idem | « 2 comptes actifs sur 3 », « 1 verrouillés »; « Gérer les comptes » mène à `/administration` |
| SA-4 | « Contenu éducatif » requis par « Assistance par IA », active | « Désactiver — Contenu éducatif », confirmer | refus expliqué (module requis); l'état est relu, inchangé |
| SA-5 | idem | désactiver « Assistance par IA » (fenêtre de confirmation contrôlée), puis « Contenu éducatif » | chaque module passe « Inactif »; l'annonce « Modules mis à jour » paraît |
| SA-6 | « Rapports et indicateurs » inactif | « Activer — Rapports et indicateurs » | le module passe « Actif » |
| SA-7 | module socle « Plateforme » | — | « Socle, toujours actif », aucun bouton |
| SA-8 | compte « intervenant » | ouvrir `/super-administration` | « Écran non accessible », retour à l'accueil; aucune lecture des modules n'est tentée |
