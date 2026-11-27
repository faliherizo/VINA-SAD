# ADR-0144 — Reprise des tracés manquants des plans antérieurs au tracé

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigences** : Devis **6.3** (routes sur une carte, avec la séquence, les distances et les temps de déplacement),
  **6.6** (la route planifiée se relit telle qu'elle a été proposée)
- **Dépendances externes** : E-11 (service cartographique et moteur d'itinéraires hébergés au Canada, question 6.1)
- **S'appuie sur** : ADR-0049 (ordonnanceur sous verrou, OpenAPI engendrée), ADR-0062 (routes sur moteurs libres,
  plans en ajout seul), ADR-0090 (cloisonnement par sécurité au niveau des lignes), ADR-0104 (tracé conservé avec la
  version), ADR-0125 (noms des voies)
- **Story** : US-539
- **Migration** : Liquibase 196 (`196-traces-reconstituees.sql`)

## Contexte et problème

Depuis l'ADR-0104 (2026-11-24), chaque route optimisée ou modifiée porte son tracé sur le réseau routier, gardé avec
la version du plan. Les versions planifiées **avant** — et toute route que le moteur n'a pas pu tracer parce qu'il ne
répondait pas à ce moment — n'en ont pas : la carte les relie en segments droits, qui traversent le fleuve ou un pâté
de maisons. C'est le dernier reste logiciel de la ligne 6.3 de la matrice.

Le retour de route (`retour_de_route`, Liquibase 106 et 144) est **en ajout seul** : un déclencheur refuse toute
mise à jour hors de la destruction de fin de contrat. Le tracé manquant ne peut donc pas y être écrit après coup.

## Facteurs de décision

- **Ne rien changer à ce qui a été planifié** (6.6) : séquence, heures, trajets, distances et version restent tels
  quels; seule la géométrie s'ajoute, et elle se distingue d'un tracé calculé à la planification.
- **Idempotente et reprenable** : relancer la reprise ne refait rien; un passage interrompu (arrêt de l'instance,
  moteur qui cesse de répondre) reprend où il s'est arrêté, sans perdre plus que la route en cours.
- **Bornée** : le moteur d'itinéraires n'est jamais sollicité sans limite.
- **Journalisée** : chaque passage laisse un bilan (qui, quand, quoi); le geste d'une personne passe aussi au journal
  d'utilisation.
- **Autorisation en refus par défaut** : une permission propre, qu'aucun rôle de départ ne contient.
- **Sans moteur, rien** : un environnement sans service d'itinéraires ne doit ni échouer ni inventer de chemin; la
  reprise le dit.
- **Minimisation** : seules des coordonnées partent vers le moteur, et le géocodeur n'est pas rappelé.

## Options considérées

### Où ranger le tracé reconstitué

1. **Table `trace_reconstituee` à côté du retour de route, en ajout seul** (retenue) : une ligne par route reprise,
   clé `(version_id, intervenant)`, avec son issue (`RECONSTITUE`, `SANS_CHEMIN`, `LIEUX_INCONNUS`), la géométrie et
   les points de passage en polyligne encodée de précision 5 (comme Liquibase 144) et l'instant de la reprise. La
   lecture du plan prend le tracé gardé avec la version, à défaut celui-ci.
2. Lever l'ajout seul de `retour_de_route` pour une mise à jour unique de `trace` : écartée; elle affaiblit la garantie
   de 6.6 sur la table même qu'elle protège, et effacerait la différence entre un tracé planifié et un tracé
   reconstitué.
3. Ajouter une nouvelle version du plan, identique mais tracée : écartée; une version est un geste de planification
   (origine, auteur, motif), et la « dernière version » changerait sous les yeux du répartiteur, avec ses
   notifications.

### Comment rendre la reprise idempotente et reprenable

1. **Consigner chaque route aussitôt, quelle qu'en soit l'issue** (retenue) : la sélection est « routes sans tracé
   et jamais consignées », des plus anciennes aux plus récentes (`jour`, `le`, version, intervenant), limitée au lot.
   Une route sans chemin ou aux lieux inconnus est consignée aussi : elle ne se redemande pas à chaque passage. Une
   insertion concurrente (`on conflict do nothing`) ne consigne rien de plus et ne se compte pas.
2. Curseur de reprise (dernière version traitée) : écartée; un état de plus à tenir cohérent avec les données, et une
   route ajoutée en arrière du curseur serait oubliée.

### Qui la déclenche

1. **Les deux** (retenue) : l'exploitation de l'établissement, par l'écran des routes (`POST
   /api/planification/routes/traces/reprise`, permission `planification.traces.reconstituer`); l'ordonnanceur, chaque
   heure, un lot par établissement actif, sous verrou en base. Un passage qui ne trouve rien ne coûte qu'une lecture.
2. Exploitation seule : écartée; des milliers de routes anciennes demanderaient des dizaines de clics.
3. Ordonnanceur seul : écartée; l'exploitation ne pourrait ni hâter la reprise ni constater qu'elle ne fait rien faute
   de moteur.
4. Permission réservée à la plateforme (super-administration, hors établissement) : écartée; la reprise lit les
   plans, les équipes et les lieux de l'établissement — elle reste dans son cloisonnement (ADR-0090).

### Les points de passage

1. **Ceux que la planification aurait pris, lus dans les lieux déjà localisés** (retenue) : le point de service du
   port d'attache de l'intervenant, à défaut celui de son équipe; les lieux des visites dans l'ordre planifié — toutes
   les occurrences du jour, réalisées ou annulées comprises —; le retour au départ. Un lieu absent du cache donne
   `LIEUX_INCONNUS` : aucun chemin ne s'invente.
2. Géocoder de nouveau les adresses : écartée; des adresses partiraient vers le géocodeur pour une donnée passée, et
   un lieu introuvable à la planification ne doit pas le devenir après coup.

## Décision

- **Domaine** (`domain/route`) : `RouteSansTrace` (version, équipe, jour, route sans tracé), `ReconstitutionDeTrace`
  (issue, tracé seulement si reconstitué — invariant), `TailleDeLot` (1 à 1000, 100 par défaut), `BilanDeReprise`
  (déclencheur, auteur, instants, compte par issue; statut décidé par `sansMoteur` ou `conclure` : `MOTEUR_ABSENT`,
  `MOTEUR_EN_DEFAUT`, `A_POURSUIVRE` si le lot était plein, `TERMINEE`); `TraceDeRoute.reconstitution`
  (`Optional<Instant>`, vide pour un tracé de planification). Port `DepotTracesReconstituees` (`sansTrace`,
  `consigner`, `journaliser`). Refus par clés de traduction (ADR-0123).
- **Application** : `ReconstituerLesTraces.reconstituer(contexte)` (`@Journalise(RECONSTITUER_LES_TRACES)`,
  permission `planification.traces.reconstituer`, déclarée par le module de planification et contenue par aucun
  modèle de rôle) et `.pourLOrdonnanceur()` (chaque établissement actif, contexte système). Le service d'itinéraires
  est `ServiceDItineraires` : absent ou le port `TraceDeRoute.Calcul`. Un moteur qui lève `IllegalStateException`
  arrête le passage sans consigner la route en cours. `VueRoute.traceReconstitueLe` (instant ISO ou `null`).
- **Infrastructure** : `DepotTracesReconstitueesJdbc` (requêtes liées, `on conflict do nothing`), `DepotRoutesJdbc`
  lit le tracé reconstitué par jointure externe; `RepriseDesTracesController`; `ConfigurationDesRoutes.serviceDesTraces`
  (OSRM à l'adresse de `telesoin.routes.itineraires`, absent sans adresse); `OrdonnanceurDeLaRepriseDesTraces`
  (`@HorsCloisonnement(ORDONNANCEUR)`, chaque heure, verrou `reprendre-les-traces`; réglages
  `telesoin.ordonnanceur.reprise-des-traces-*` et `telesoin.routes.reprise-des-traces.lot`).
- **Liquibase 196** : `trace_reconstituee` et `reprise_des_traces` (journal des passages), contraintes de cohérence
  (tracé si et seulement si reconstitué; comptes positifs; fin après début), déclencheurs d'ajout seul et de refus de
  troncature (`routes_en_ajout_seul`, qui laisse passer la destruction de fin de contrat), cloisonnement
  `telesoin_cloisonner`. Classées à la destruction : effacées avec l'établissement (elles ne nomment aucun usager).
- **Web** (`/routes`) : sous chaque route dont le tracé a été reconstitué, « Tracé reconstitué le <date> »; pour la
  personne qui détient la permission, une carte « Reprise des tracés manquants » — un bouton, et un message d'état
  pour chaque statut (ce qui a été fait, ce qui reste, ou qu'aucun service n'est configuré). Le plan affiché est relu
  après la reprise. La carte et sa légende (ADR-0104) dessinent déjà le tracé dès qu'il existe.
- **OpenAPI** : engendrée des contrôleurs (ADR-0049) — le point d'entrée et `VueRoute.traceReconstitueLe` y paraissent
  dans le même changement.

## Essais

- Domaine : `RepriseDesTracesTest` (100 % des lignes et branches des nouvelles classes), `TraceDeRouteTest`.
- Application : `RoutesApplicationTest` › reprise (reconstitution et idempotence, sans moteur, lots bornés et reprise,
  moteur en défaut puis rétabli, sans chemin, lieux inconnus, port d'attache et équipe disparue, reprise concurrente,
  refus par défaut, ordonnanceur et établissement non actif).
- BDD : `US-539-reprise-des-traces-des-plans-anterieurs.md` puis `reprise-des-traces.feature` (six cas).
- PostgreSQL réel : `RoutesSurPostgresTest` › reprise (sélection par lots, cloisonnement, consignation unique,
  relecture du tracé reconstitué et de son instant, version inchangée, ajout seul, contrainte) et › reprise refusée
  (API, 403); `DestructionSurPostgresTest` (tables protégées classées).
- OSRM réel : `RoutesSurBacASableTest` › reprise (tracé par les rues d'une route d'un plan antérieur; moteur
  injoignable → passage arrêté, rien de consigné).
- Points d'entrée et câblage : `RepriseDesTracesControllerTest`, `ConfigurationDesRoutesTest`,
  `OrdonnanceurDeLaRepriseDesTracesTest`; inventaires `FonctionsOffertesArchitectureTest`,
  `JournauxTechniquesArchitectureTest`, `ListesMetierArchitectureTest`.
- Web : Karma `routes.spec.ts` (mention de la reconstitution, permission, quatre statuts, relecture, refus); e2e
  `reprise-des-traces.spec.ts` (cas `reprise-des-traces.cas.md`, données `reprise-des-traces.json` : sans permission, lots, tracé reconstitué, sans service; axe et quatre largeurs).

## Conséquences

- Positives : les plans anciens se dessinent par les rues sans qu'aucune version soit réécrite; la différence entre
  un tracé planifié et un tracé reconstitué reste visible; la reprise s'arrête d'elle-même quand il n'y a plus rien à
  faire, et rattrape aussi une route dont le moteur était indisponible à la planification.
- Négatives : le point de départ est celui **d'aujourd'hui** (port d'attache ou équipe actuels) : un intervenant qui
  a changé de port d'attache depuis voit un tracé qui part du nouveau — l'écran le dit « reconstitué ». Une route
  consignée sans chemin ou aux lieux inconnus ne se retente pas (il faudrait une nouvelle décision pour les
  rejouer). Une requête au moteur par route reprise.
- Le moteur réel de production attend son hébergement au Canada (E-11, question 6.1) : sans lui, la reprise ne fait
  rien et le dit.

## Restes

1. **Hébergement au Canada** du moteur d'itinéraires et des tuiles (E-11, question 6.1) : ⛔ externe.
