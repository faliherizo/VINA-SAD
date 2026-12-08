# Cas e2e — pagination des tableaux (ADR-0198)

- **Exigence** : tout tableau qui peut dépasser dix lignes se pagine; WCAG 2.2 AA / SGQRI 008 3.0 (1.3.1, 2.1.1,
  2.4.3, 2.5.8, 4.1.3); lisible sur téléphone (ADR-0195).
- **Écran témoin** : `/exploitation/jours-feries` (compte « exploitation »). Le composant `ts-pagination` est le même
  sur chaque tableau paginé; ses règles sont aussi couvertes par `pagination.spec.ts` et `pagination-locale.spec.ts`.
- **Point d'entrée** : `GET /api/exploitation/jours-feries`, simulé par la liste de `e2e/donnees/pagination-des-tableaux.json`
  (23 jours, un toutes les deux semaines). Données fictives.
- **Contrôles à chaque état** : axe-core sans violation, aucun débordement, aucun recouvrement, cibles ≥ 44 px pour
  les commandes de pagination, aux largeurs 360 (S21), 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-PAG-01 | Dix jours inscrits | — | dix lignes, aucune navigation « Pages : Jours inscrits » |
| CE-PAG-02 | Vingt-trois jours inscrits | — | dix lignes; navigation « Pages : Jours inscrits »; état « Lignes 1 à 10 sur 23 »; « Page 1 » porte `aria-current="page"`; « Précédente » `aria-disabled="true"` |
| CE-PAG-03 | Page 1 | « Page 3 » | trois lignes, « Fermeture de service 21 » en tête; état « Lignes 21 à 23 sur 23 »; « Suivante » `aria-disabled="true"` |
| CE-PAG-04 | Page 3, focus sur « Suivante » | Entrée au clavier | rien ne change, le focus reste sur « Suivante » |
| CE-PAG-05 | Page 3 | « Précédente » au clavier | page 2 : « Fermeture de service 11 » en tête, état « Lignes 11 à 20 sur 23 » |
| CE-PAG-06 | Chaque largeur | — | les commandes passent à la ligne sans déborder ni se recouvrir; chacune mesure 44 px au moins |
| CE-PAG-07 | Tableau de coordination (compte « pilote », `/accueil`), douze intervenants dans la charge de l'équipe | — puis « Suivante » | dix intervenants et la ligne « Non assignées »; navigation « Pages : Charge par intervenant »; page 2 : « inf.11 », « inf.12 », puis « Non assignées » au pied |
| CE-PAG-08 | Historique de la fiche (`/usagers/{fiche}/fiche/historique`), douze versions | — puis « Suivante » | dix versions, la plus récente en tête; navigation « Pages : Versions de la fiche »; page 2 : « Version 2 » et « Version 1 » |
