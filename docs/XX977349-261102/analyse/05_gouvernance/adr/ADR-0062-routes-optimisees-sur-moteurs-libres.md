# ADR-0062 — Routes optimisées sur moteurs libres (géocodage, OSRM, VROOM)

- **Statut** : Proposé
- **Date** : 2026-11-22
- **Exigences** : Devis **6.1** (générer et optimiser les routes), **6.2** (modifier, verrouiller, relancer),
  **6.3** (carte, séquence, distances, temps), **6.5** (réaffectation rapide), **6.6** (route planifiée conservée),
  **6.7** (interventions impossibles signalées)
- **Story** : US-423 (lot H)
- **Migration** : Liquibase 106
- **Questions ouvertes** : service cartographique hébergé au Canada; ensemble minimal de critères de 6.1 et volume
  représentatif (registre des questions, 6.1)

## Contexte et problème

Les interventions planifiées (lot E2) portaient un lieu en texte, une fenêtre, une durée et des compétences, mais
aucune route ne se calculait : ni coordonnées, ni moteur d'itinéraires, ni optimiseur. Le service cartographique de
l'organisme n'est pas choisi.

## Facteurs de décision

- Moteurs libres, hébergeables au Canada, sans licence par appel.
- Aucun renseignement de l'usager ne quitte la plateforme : des coordonnées et des durées seulement.
- Chaque moteur derrière son port : le choix final de l'organisme ne touche ni le domaine ni l'application.
- Éprouvable aujourd'hui, sur des données réelles.

## Options considérées

1. **Géocodage au format Nominatim, matrice OSRM, optimisation VROOM** (retenue), éprouvés en conteneur sur le
   réseau routier réel de Rimouski (OpenStreetMap, ODbL).
2. Google Maps / HERE : écartée; hébergement et facturation hors du contrôle de l'organisme, données de lieux
   envoyées à l'étranger.
3. OR-Tools embarqué : écartée pour l'instant; VROOM s'emploie en service et accepte la matrice telle quelle, et le
   port `PlanDeRoutes.Optimiseur` admettrait OR-Tools par un adaptateur de plus.

## Décision

Option 1.

- **Domaine** (`D/route/`) : `Coordonnees`, `AdresseNormalisee`, `ProblemeDeRoutes` (ressources : quart, compétences,
  départ et arrivée; arrêts : lieu, durée, fenêtre, compétences, priorité, verrou), `MatriceDeDeplacements`,
  `PlanDeRoutes` (routes, étapes, retours; non affectées et leur `RaisonDeNonAffectation`), `VersionDePlan` (en
  ajout seul : optimisation, relance, réaffectation motivée); ports `Geocodeur`, `MatriceDeDeplacements.Calcul`,
  `PlanDeRoutes.Optimiseur`, `DepotLieux`, `DepotRoutes`.
- **Application** : `PlanifierLesRoutes` — interventions prévues du jour de l'équipe, quart de chaque membre tiré de
  sa disponibilité effective (absences retirées : un absent n'est plus routé, 6.5), point de départ au point de
  service de son port d'attache (à défaut, celui de l'équipe), priorité tirée du rang du référentiel; lieux localisés
  une fois (cache); verrous du répartiteur respectés (6.2); une version ajoutée à chaque optimisation (6.6); les
  non-affectées nommées avec leur raison (6.7).
- **Infrastructure** : `GeocodeurNominatim`, `MatriceOsrm` (service `table`), `OptimiseurVroom` (un verrou devient
  une compétence que seul l'intervenant verrouillé tient); `DepotLieuxJdbc`, `DepotRoutesJdbc` (Liquibase 106).
- **Interface** : écran « Routes de l'équipe » (`/routes`) : optimiser, relancer, réaffecter avec un motif,
  verrouiller par visite; schéma SVG numéroté (fond clair propre, contrastes calculés > 4,5:1) et tableau qui en est
  l'alternative textuelle, empilé en fiches sur téléphone; liste des interventions non affectées.

### Bac à sable

- **OSRM** et **VROOM** en conteneur (`RoutesSurBacASableTest`), OSRM sur le réseau routier réel de Rimouski
  (`rimouski.osm.bz2`, extrait OpenStreetMap). L'essai prouve : matrice sur le réseau routier, fenêtres tenues,
  compétences, verrou, raison d'une visite impossible.
- **Géocodage** : simulateur du service `search` de Nominatim (`SimulateurNominatim`, données publiques de
  Rimouski). Héberger un Nominatim complet exigerait toutes les adresses du territoire; une instance réelle s'y
  substitue sans changement de code.
- `telesoin/bac-a-sable/docker-compose.yml` démarre les quatre émulateurs (coffre, stockage, OSRM, VROOM).

## Conséquences

- Positives : 6.1, 6.2, 6.3, 6.5 et 6.7 démontrables sur bac à sable; la route planifiée est conservée (6.6).
- Négatives : un schéma sans fond de carte (tuiles à héberger au Canada); quart d'un intervenant pris d'un seul
  tenant (pauses non transmises à l'optimiseur).
- Hors portée (à faire) : **route exécutée** et motifs d'écarts (6.6), application d'un plan aux assignations,
  transmission de la route à l'intervenant sur mobile (6.4), notification poussée au répartiteur (6.7).

## Décisions à faire valider

1. Service cartographique et géocodeur hébergés au Canada (Nominatim, OSRM, VROOM autohébergés, ou autre).
2. Ensemble minimal de critères de 6.1 démontrés et volume représentatif.
3. Points de départ : point de service du port d'attache, ou domicile de l'intervenant.
