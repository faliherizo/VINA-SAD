# ADR-0070 — Comparer la route exécutée à la route planifiée, et motiver les écarts

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **6.6** (conserver la route planifiée et la route exécutée, et les motifs des écarts)
- **Story** : US-426 (lot H, partie H4)
- **S'appuie sur** : ADR-0062 (plans de routes versionnés), ADR-0043 (services rendus confirmés)
- **Migration** : Liquibase 114

## Contexte et problème

Le plan de routes était conservé en versions (ADR-0062), mais rien ne disait ce qui avait réellement été fait : ni
les arrivées et départs réels, ni l'ordre des visites, ni pourquoi la journée s'était écartée du plan. Le critère 6.6
demande la route **exécutée** à côté de la route planifiée, et les **motifs des écarts**.

## Options considérées

1. **Tirer l'exécution du service rendu confirmé** (début et fin réels, ADR-0043), la comparer au plan par un calcul
   pur, et consigner les motifs des écarts en ajout seul (retenue).
2. Ajouter un pointage d'arrivée et de départ à l'application mobile : écartée pour l'instant — un second relevé du
   même fait, qui divergerait du service rendu que l'intervenant signe déjà; à réexaminer si l'organisme veut une
   géolocalisation au pointage.
3. Recopier l'exécution dans une table de « route exécutée » : écartée — une copie du service rendu, qui ne suivrait
   pas ses corrections approuvées.

## Décision

Option 1.

- **Domaine** (`D/route/`) : `RouteExecutee.comparer` (pur) — pour chaque étape, dans l'ordre prévu, l'arrivée réelle,
  l'écart signé à l'arrivée prévue, la ponctualité au regard de la tolérance (à l'heure, en retard, en avance, non
  constatée) et le rang réel parmi les visites faites (hors séquence s'il diffère). Une étape est à justifier si elle
  est hors tolérance, non constatée ou hors séquence. `JustificationDEcart` (motif du référentiel
  `motif-d-ecart-de-route`, précision ≤ 600 caractères, auteur, instant); ports `DepotJustificationsDEcart` et
  `ExecutionDesVisites`.
- **Application** : `SuivreLaRouteExecutee` — permission de planifier l'équipe; dernière version du plan du jour;
  exécution lue par le port, dont l'adaptateur `ExecutionDesVisitesParLesServicesRendus` prend la version **en
  vigueur** du service rendu (une correction approuvée remplace le réalisé); on ne motive qu'un écart; la plus récente
  justification fait foi. Tolérance : paramètre `routeToleranceDEcartMinutes` du module planification (0 à 240, 15 par
  défaut).
- **Infrastructure** : table `justification_d_ecart_de_route`, en ajout seul;
  `GET /api/planification/equipes/{equipe}/routes/execution?jour=`, `POST …/execution/justifications`; panneau
  « Route exécutée » de l'écran des routes (`route-executee.ts`).

## Conséquences

- Positives : planifié, exécuté et motifs se lisent côte à côte, sans double saisie; les corrections de services rendus
  s'y reflètent (`RouteExecuteeTest`, `RoutesApplicationTest` › route exécutée, `RouteExecuteeSurPostgresTest`,
  BDD US-426, Karma `route-executee.spec.ts`, e2e `routes.spec.ts`).
- Négatives : l'arrivée réelle est le début du service, non l'heure d'arrivée à la porte; le trajet réel (distance
  parcourue) n'est pas connu; une visite non confirmée paraît « non constatée » jusqu'à sa confirmation.

## Décisions à faire valider

1. La tolérance par défaut (15 minutes) et les motifs semés (circulation, urgence chez un usager, visite prolongée,
   usager absent ou en retard, autre).
2. Le besoin d'un pointage géolocalisé distinct du service rendu (option 2).
