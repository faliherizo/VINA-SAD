# Cas e2e — langue de l'interface (critère 1.2)

Scénarios de `scenarios/langue-de-l-interface.spec.ts`; données attendues dans `donnees/langue-de-l-interface.json`.
Chaque état est éprouvé : axe-core sans violation, aucun débordement ni recouvrement, cibles ≥ 24 px (44 px sur la
connexion), aux quatre largeurs.

| Cas | Story | Situation | Geste | Attendu |
|---|---|---|---|---|
| CE-13 | US-484 | Aucune session, navigateur en français | Ouvrir `/connexion`, choisir « English » | Libellés de l'écran en anglais (« Sign in », « Identifier », métiers des comptes), `<html lang="en">`, hôte de l'écran `lang="en"`; retour « Français » |
| CE-14 | US-483, US-492 | Personne connectée, « Mon compte » | Choisir « English » dans « Langue de l'interface » | Langue retenue au profil (`PUT /api/mon-compte/langue`), écran en anglais, liste des métiers relue en anglais (ADR-0123); une nouvelle connexion sur un navigateur en français sert l'anglais |
| CE-15 | US-486 | Intervenante connectée, chronologie d'un dossier (dates « d MMMM y, HH:mm ») | Choisir « English » | Les mois passent du français à l'anglais sans rechargement |
| CE-16 | US-492 | Second facteur à enrôler, anglais retenu au profil, navigateur sans choix | Ouvrir `/second-facteur-requis` | Écran d'enrôlement en anglais (« Activate your second factor »), `<html lang="en">` (ADR-0123) |
| CE-17 | US-487 | Intervenante, `/aide?ecran=/tableau-bord` en français | Choisir « English » | Mode d'emploi relu en anglais sans rechargement : titre « User guide », section « In the “Population dashboard” screen », même écran déplié, contenu annoncé `lang="en"`, aucune section en repli français; retour « Français » |
| CE-18 | US-488 | Administration, `/dictionnaire-de-donnees` puis `/gouvernance-ia` | Choisir « English » | Écrans en anglais (`main lang="en"`, portées et natures de colonnes traduites); descriptions des tables (commentaires de la base), rubriques saisies par l'organisme et fiches non traduites annoncées `lang="fr"`; l'écran du dictionnaire dit que ses descriptions sont en français |
| CE-19 | US-489 | Pilote, `/nouveautes` | Choisir « English » | Écran en anglais (`main lang="en"`); notes de livraison (historique en français) et note de version sans version anglaise annoncées `lang="fr"`; retour « Français » |
