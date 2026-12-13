# Cas e2e — File des demandes d'accès au portail (US-650)

- **Exigence** : Devis 18.13, 16.18; ADR-0244 — une demande faite par l'usager qu'aucune fiche n'a rapprochée d'office
  attend dans une file; le personnel d'inscription ou d'intervention la rapproche d'une fiche et l'accepte (l'accord
  est consigné, l'invitation part au courriel **de la fiche**), ou la rejette avec un motif.
- **Écran** : `/demandes-d-acces-au-portail`, rubrique « Usagers »; rôles TS_INSCRIPTION et TS_INTERVENANT.
- **Données** : `e2e/donnees/demandes-d-acces-au-portail.json` — deux demandes (Rita Tremblay, Gérald Côté), deux
  fiches homonymes proposées, un motif de rejet, un refus 422 « fiche sans courriel ». Double :
  `e2e/librairie/demandes-d-acces-simulees.ts`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence, aucun débordement ni
  recouvrement, cibles d'au moins 24 px.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CF-1 | Deux demandes en attente | Ouvrir l'écran | Tableau légendé, une ligne par demande; « Rapprocher et accepter » et « Rejeter » nomment la personne |
| CF-2 | Ligne de Rita | « Rapprocher et accepter », saisir « Trem », choisir la première fiche, « Accepter et inviter » | Le focus passe au titre du rapprochement; le bouton reste désactivé sans fiche; `POST …/acceptation {usager}`; « Demande acceptée »; la ligne quitte la file |
| CF-3 | La fiche n'a pas de courriel (422) | Accepter | Le détail du refus est affiché; la demande reste; « Annuler » rend le focus au bouton d'origine |
| CF-4 | Ligne de Gérald | « Rejeter », confirmer sans motif, puis avec le motif | Le motif est exigé; `POST …/rejet {motif}`; « Demande rejetée »; la ligne quitte la file |
| CF-5 | File vide | Ouvrir l'écran | « Aucune demande en attente. » |
