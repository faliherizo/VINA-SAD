# Cas e2e — pagination des tableaux (ADR-0198, ADR-0205)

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
| CE-PAG-09 | Registre des usagers (compte « intervenant », `/registre-usagers`), 23 fiches servies par pages (ADR-0205) | — puis « Page 3 » | dix fiches, état « Lignes 1 à 10 sur 23 »; page 3 : trois fiches, « Caron, Usager » en tête, état « Lignes 21 à 23 sur 23 »; seules `page=0 taille=10` et `page=2 taille=10` sont demandées |
| CE-PAG-11 | File des demandes (compte « pilote », `/demandes`), 23 demandes servies par pages (ADR-0205) | « Page 3 » | dix demandes, puis trois, « Usager 21 » en tête, état « Lignes 21 à 23 sur 23 »; seules `page=0 taille=10` et `page=2 taille=10` sont demandées |
| CE-PAG-10 | File des alertes (compte « intervenant », `/tableau-bord`), 34 alertes servies par pages (ADR-0205) | « Suivante » au clavier | dix alertes; page 2 : « Alerte numéro 11 » en tête, état « Lignes 11 à 20 sur 34 », les dix premières ne restent pas dessous; le focus reste sur « Suivante » |

Les dix-sept listes que le serveur découpe (registre, cohorte, tâches, alertes, questionnaires, protocoles, objets
connectés, parc, messagerie, notes d'intervention, file des demandes, listes d'attente, recherche détaillée, sélecteurs
d'usager des plans, des rattachements et des consentements, chronologie et historique du dossier) passent par le même
`PaginationServeur`; CE-PAG-09 à 11 en sont les témoins,
et `pagination-serveur.spec.ts` comme le spec de chaque service en couvrent les règles (page bornée, page montrée relue
après un geste, dernière page restante si le geste a vidé celle qu'on regardait).
