# ADR-0124 — Le plan d'intervention lié à sa demande de services, par deux ports de lecture

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigence** : Devis **4.2** (produire et suivre les plans requis au SAD)
- **S'appuie sur** : ADR-0029 (demandes de services), ADR-0030 (plans d'intervention), ADR-0042 (chronologie du dossier),
  AD-36 (aucun agrégat ne quitte son contexte)
- **Migration** : aucune — Liquibase 166, réservé, n'a pas servi (voir « Options écartées »)
- **Story** : US-493

## Contexte et problème

Depuis le lot D1, un plan pouvait porter la demande de services d'où il découle, mais comme un **identifiant opaque** :
saisi tel quel, jamais vérifié, jamais nommé. Un identifiant saisi à la main rattachait un plan à la demande d'un autre
usager, voire d'un autre établissement; l'écran ne proposait aucune demande, ne montrait que l'identifiant, et la
demande ignorait les plans qui en découlaient. La matrice laissait 4.2 en 🟡 pour cette raison.

Le lien doit être réel — choisi parmi les demandes de l'usager, validé au serveur, nommé et navigable des deux côtés —
sans que le module des plans lise les tables des demandes, ni l'inverse.

## Décision

1. **Deux ports de lecture, chacun propre au module qui lit, implantés au démarrage** (`LiensEntrePlansEtDemandes`,
   paquet d'amorçage, comme les ports de la tournée) sur la lecture que le module qui tient la donnée offre en DTO.
   Les modules « demandes » et « dossier-sante » s'activent séparément : aucun ne requiert l'autre, et une classe de
   l'un ne référence pas un type de l'autre (`ModulesDeclaresArchitectureTest`) — d'où l'écart avec le modèle
   `ProblemesPourLesPlans`, interne au seul module « dossier-sante » :
   - `domain.plan.DemandesDOrigine` (lu par les plans), sur `application.demande.DemandesPourLesPlans` :
     `deLUsager(contexte, usager)` et `lisible(contexte, demande)` rendent un DTO `DemandeDOrigine` (identifiant,
     usager, libellé « service — objet abrégé à 80 caractères », état, réception), **sous les droits de la propre
     lecture des demandes** : permission `demandes.demandes.consulter`, portée d'équipe, établissement du contexte
     (le dépôt lit sous RLS; l'établissement est revérifié — défense en profondeur).
   - `domain.demande.PlansIssusDesDemandes` (lu par les demandes), sur
     `application.plan.PlansPourLesDemandes` : `issusDe(contexte, usager, demande)` rend un DTO `PlanIssu`
     (identifiant, usager, type, titre), sous les droits de la lecture des plans (`dossier-sante.plans.consulter`,
     portée du dossier). Sans ces droits, la liste est vide.
2. **Validation à l'ouverture** (`RedigerLesPlansDIntervention.ouvrir`) : la demande choisie doit être *lisible* par la
   personne (sinon 422 « introuvable dans votre établissement ou hors de votre portée ») et **concerner le même
   usager** (sinon 422 « concerne un autre usager »). Le port peut fuir : les plans revérifient l'usager eux-mêmes, à
   l'ouverture comme à la liste des demandes proposées.
3. **Lecture** : `VuePlan.demandeDeService` devient `VueDemandeDOrigine` (identifiant, libellé, état, réception,
   `lisible`). Une demande devenue illisible pour la personne — ou que le port attribuerait à un autre usager — garde
   son identifiant, sans libellé. `VueDetail` d'une demande porte `plans` (`VuePlanIssu`).
4. **Point d'entrée** : `GET /api/plans-d-intervention/usagers/{usager}/demandes-possibles` (permission de rédaction,
   acte journalisé `CONSULTER_LES_DEMANDES_D_ORIGINE_POSSIBLES`); `POST …/usagers/{usager}` accepte
   `demandeDeService` parmi elles.
5. **Interface** : liste de choix « Demande de services d'origine (facultatif) » à l'ouverture; le plan lu nomme sa
   demande par un lien vers `/demandes/{id}`; la demande liste « Plans d'intervention issus de la demande », chaque
   lien menant à `/plans-d-intervention?usager=…&plan=…`, que l'écran des plans ouvre directement (usager lu par
   `GET /api/registre-usagers/{id}`, sous ses propres droits). Libellés en français et en anglais (critère 1.2).

## Options écartées

- **Clé étrangère `plan_intervention.demande_service_id → demande_service`** (Liquibase 166) : la règle de 077 tient —
  aucune clé entre contextes, la destruction ciblée d'un usager ne suit que des clés d'une colonne. Le lien est vérifié
  à l'écriture par le port; une demande détruite laisse un identifiant que la lecture rend « illisible », sans erreur.
- **Index `(etablissement, demande_service_id)` pour lire les plans issus** : les plans d'un usager sont peu nombreux et
  déjà indexés par usager; filtrer en mémoire ceux de l'usager de la demande suffit. À revoir si la volumétrie le dit.
- **Les plans lisent `DepotDemandes` directement** : contournerait la portée d'équipe des demandes et ferait circuler
  l'agrégat hors de son contexte (AD-36).
- **Passer le nom de l'usager dans l'adresse du lien demande → plan** : un renseignement personnel dans une URL
  (journaux, historique); l'écran relit l'usager par son identifiant, sous ses droits.

## Conséquences

- Un plan ne peut plus découler d'une demande d'un autre usager ou d'un autre établissement, ni d'une demande que la
  personne ne peut pas lire.
- Les constructeurs sans port (`Annuaires` à deux annuaires, `ConsulterLesPlansDIntervention` et
  `ConsulterLesDemandes` sans port) gardent le comportement des autres lots — aucune demande, aucun plan nommés — et ne
  servent qu'aux essais des lots voisins; la configuration de production branche les deux ports.
- Essais : `DemandesDOrigineTest`, `PlansIssusDesDemandesTest` (domaine), `PlansDInterventionApplicationTest` ›
  « Lien avec la demande de services », `DemandesDeServicesApplicationTest` › « Lien avec les plans d'intervention », `LiensEntrePlansEtDemandesTest`,
  BDD de bout en bout US-493 (PostgreSQL réel, RLS : CE-01 à CE-07), Karma (écran et service des plans), e2e
  `exigences` EF-4.2-5 (axe-core et mise en page dans chaque état).
