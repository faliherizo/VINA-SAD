# ADR-0049 — Haute disponibilité de l'API : sessions partagées, verrous des tâches planifiées, quotas, versionnement et supervision

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis **17.5** (redondance, tolérance aux pannes — volet logiciel), **19.2** (API
  versionnées, supervisées, avec quotas), **13.8** (rapport opérationnel : données vérifiables),
  **14.4** (supervision proactive) — lot TI 13.
- **Dépend de** : ADR-0025 (sessions, réauthentification, limitation de débit de l'authentification),
  ADR-0022 (voie temps réel authentifiée par la session), ADR-0046 (registre des changements),
  architecture 08 § 8.2 et 10 § 10.3 (SLO/SLI).
- **Liquibase** : 093.

## Contexte et problème

L'architecture cible (08 § 8.4, 09 § 9.2) suppose plusieurs instances de l'API derrière un
répartiteur, sur plusieurs zones. Le logiciel ne le permettait pas :

- **sessions HTTP en mémoire du serveur** — une bascule ou un redéploiement déconnectait tout le
  monde, et un répartiteur sans affinité perdait la session d'une requête à l'autre;
- **six tâches planifiées sans verrou** — à N instances, chaque rappel, chaque détection de sécurité,
  chaque proposition d'épuration aurait été produit N fois;
- **limitation de débit de l'authentification comptée par instance** (reste du lot 2, ADR-0025) —
  à N instances, la pulvérisation gagnait un facteur N;
- **aucune métrique** (ni Micrometer/Prometheus) : ni latence ni taux d'erreur par point d'entrée,
  donc aucun SLI calculable, aucune donnée vérifiable pour le rapport mensuel (13.8);
- **ni quota ni versionnement** des API (19.2).

Le dépôt Maven local n'avait ni Spring Session JDBC, ni ShedLock, ni le registre Prometheus; le
réseau était disponible au moment du lot : ils ont été téléchargés une fois (versions gérées par
Spring Boot 3.5.16, ShedLock 6.10.0 — branche Spring 6), et la construction reste hors ligne ensuite.

## Facteurs de décision

- Aucune nouvelle infrastructure à exploiter : PostgreSQL est déjà la seule dépendance avec état.
- Ne casser ni les adresses existantes, ni le témoin de session, ni les centaines d'essais.
- Démontrer le partage sur PostgreSQL réel, entre deux applications distinctes.
- Ne rien stocker en clair qui n'ait à l'être (adresses, identifiants) dans les tables techniques.
- Les métriques ne doivent ni s'ouvrir à tous ni porter de renseignement personnel.

## Options envisagées

### A. Sessions
1. **Spring Session JDBC sur PostgreSQL** (tables créées par Liquibase 093). Retenue.
2. Spring Session Redis — une infrastructure de plus à exploiter, sauvegarder, sécuriser.
3. Affinité de session au répartiteur — ne survit pas à la perte d'une instance; écartée.
4. Jetons sans état (JWT) — refonte de l'authentification, de la révocation et de la réauthentification
   (ADR-0025); disproportionné.

### B. Tâches planifiées
1. **ShedLock, fournisseur JDBC, horloge de la base**. Retenue.
2. Verrou maison (`select … for update`) — même effet, plus de code à prouver.
3. Une instance « ordonnanceur » désignée — point unique de défaillance.

### C. Quotas et compteur des freins d'authentification
1. **Fenêtres fixes, compteur en base par `insert … on conflict … returning`** (une instruction
   atomique par requête), clé condensée (SHA-256). Retenue, choisie par configuration
   (`telesoin.debit.compteur=partage`, défaut) avec une implantation en mémoire pour le développement
   et les essais (`instance`).
2. Bucket4j sur JCache/Redis — dépendance et infrastructure supplémentaires.
3. Seau à jetons en mémoire par instance — limite multipliée par N; écartée en production.

### D. Versionnement
1. **En-tête `Api-Version`** (réponse toujours; demande facultative, version non servie → 400). Retenue.
2. Préfixe `/api/v1/**` — casse toutes les adresses de l'interface, du mobile, des intégrations et
   du contrôle des adresses orphelines (`verifier-adresses`), ou exige deux jeux d'adresses.
3. Type de média (`application/vnd.telesoin.v1+json`) — invisible dans les journaux, mal outillé.

### E. Exposition des métriques
1. **`/actuator/prometheus` dans une chaîne de sécurité dédiée, au seul porteur d'un jeton tiré de
   l'environnement** (`TELESOIN_SUPERVISION_JETON`; sans jeton, l'adresse reste fermée). Retenue.
2. Port de gestion séparé — dépend du réseau de l'hébergeur; reste possible en plus.
3. Métriques ouvertes — divulgue la topologie et les volumes; écartée.

## Décision

1. **Sessions partagées** — `spring-session-jdbc`, tables `spring_session` et
   `spring_session_attributes` (Liquibase 093, `initialize-schema: never`), écriture des attributs par
   `insert … on conflict` (`PostgreSqlJdbcIndexedSessionRepositoryCustomizer`). Le témoin garde son nom
   `JSESSIONID`. Actives par défaut (production); les profils `dev` et `test-postgres` les excluent
   (`spring.autoconfigure.exclude`) : une seule instance, et des essais qui déposent des sessions
   simulées. Ce qui entre en session est sérialisable — `UtilisateurTelesoin` (nommé par son seul
   identifiant), `IdentifiantEtablissement`, les attributs simples du cadre (ADR-0025).
2. **Voie temps réel** — la validité de la session d'une connexion WebSocket se demande au magasin
   (`ValiditeDesSessions`) : relue en base quand les sessions sont partagées (une déconnexion reçue par
   une autre instance ferme la voie), au conteneur sinon.
3. **Verrous** — chaque `@Scheduled` porte `@SchedulerLock` (table `verrou_ordonnanceur`, colonnes
   françaises, horloge de la base). `lockAtLeastFor` est fixé juste sous la période de chaque tâche :
   deux instances déphasées ne la doublent pas.

   | Tâche | Période | Verrou minimal |
   |---|---|---|
   | `detecter-les-evenements-de-securite` | 5 min | 4 min |
   | `faire-echoir-les-occurrences` | 5 min | 4 min |
   | `notifier-les-mesures-manquees` | 15 min | 14 min |
   | `clore-les-appels-sans-reponse` | 1 min | 50 s |
   | `proposer-les-epurations` | 24 h | 22 h (au plus 23 h) |
   | `oublier-les-fenetres-de-quota-closes` (nouvelle) | 1 min | 50 s |

   Le nettoyage des sessions expirées de Spring Session tourne sur chaque instance : une suppression
   idempotente, sans verrou nécessaire.
4. **Quotas (19.2)** — `FiltreDeQuota`, après l'authentification, sur `/api/**` seulement (ni sondes,
   ni métriques, ni voie temps réel) : client connecté compté par **compte** (1 200 requêtes / min par
   défaut), anonyme par **adresse** (600 / min). Chaque réponse porte `RateLimit-Limit`,
   `RateLimit-Remaining`, `RateLimit-Reset`; au-delà : **429**, `Retry-After` et un `ProblemDetail`
   (RFC 9457) qui ne nomme ni le client ni le quota. Le frein des tentatives d'authentification
   (ADR-0025) passe par le même compteur et devient commun aux instances.
5. **Versionnement (19.2)** — version majeure **1**. Toute réponse `/api/**` porte `Api-Version: 1`;
   un client peut exiger une version par le même en-tête. Politique : changement compatible (ajout de
   champ, de point d'entrée) sans changement de version; changement incompatible → nouvelle version
   majeure servie **sur les mêmes adresses**, côte à côte avec l'ancienne, annoncée dans les notes de
   version (ADR-0038) avec les en-têtes `Deprecation` et `Sunset` sur l'ancienne pendant au moins
   12 mois. La description OpenAPI reste la référence du contrat.
6. **Métriques (13.8, 14.4, 19.2)** — `micrometer-registry-prometheus`; `http.server.requests` par
   gabarit d'adresse, méthode et statut, en histogramme, avec des seuils alignés sur les SLO
   (200 ms, 500 ms, **800 ms**, **1,5 s**, 2 s); étiquette `application=telesoin-api`. Aucune étiquette
   ne porte d'identifiant de personne ni d'établissement.
7. **Sondes** — `liveness` (processus) et `readiness` (processus **et base** : une instance sans base
   sort de la rotation sans être redémarrée), publiques et sans détail; sonde synthétique de bout en
   bout `outils/supervision/sonde-synthetique.py`; règles d'enregistrement et d'alerte
   `outils/supervision/regles-prometheus.yml`; exploitation décrite dans
   `02_architecture/11_supervision_et_rapport_operationnel.md`.

## État en mémoire entre requêtes — recensement

| État | Où | Traitement |
|---|---|---|
| Session HTTP (contexte de sécurité, cadre ADR-0025, demande de fédération, compte en attente de second facteur) | conteneur | **Partagé** en base (décision 1) |
| Compteur des tentatives d'authentification | `CompteurDeTentativesEnMemoire` | **Partagé** (`partage`); l'implantation mémoire reste pour `dev` et les essais |
| Compteur des quotas | `CompteurParFenetreEnMemoire` | **Partagé** (`partage`), idem |
| Exécution des tâches planifiées | ordonnanceur Spring | **Verrouillée** en base (décision 3) |
| Métadonnées OIDC et clés JWKS | `MetadonneesOidc` | **Justifié** : antémémoire de documents publics, relue à l'expiration ou sur clé inconnue; chaque instance la reconstruit seule |
| Connexions WebSocket, abonnements, présence | `ConnexionsTempsReel`, `RegistreDePresenceEnMemoire`, courtier STOMP simple | **Non traité — reste à faire** : une diffusion n'atteint que les connexions de l'instance qui l'émet, et la présence est vue par instance. Il faut un relais de courtier (STOMP sur un courtier externe) ou PostgreSQL `LISTEN/NOTIFY`, et d'ici là une affinité au répartiteur pour `/ws/**` |
| Catalogues (modules, référentiels) | domaine | Immuables, reconstruits au démarrage : sans effet |

## Conséquences

- **Positives** : plusieurs instances servent sans perte de session, sans double exécution, avec des
  quotas et un frein d'authentification communs; démonstration sur PostgreSQL réel par deux
  applications distinctes (`HauteDisponibiliteSurPostgresTest`); latence et erreurs par point
  d'entrée mesurables; SLI-1, 3, 4 calculables depuis les métriques; adresses inchangées.
- **Coûts** : une écriture en base par requête `/api/**` (compteur) et par requête authentifiée
  (dernier accès de la session) — à mesurer à l'essai de charge (`performance/`) avant la mise en
  service; une relecture de session par trame temps réel en mode partagé.
- **Limites** : fenêtres fixes — jusqu'à deux quotas consécutifs de part et d'autre d'une frontière;
  quotas uniformes (non paramétrés par établissement ni par intégration); requêtes refusées par le
  filtre de quota sans gabarit d'adresse dans les métriques (`uri="UNKNOWN"`, statut 429).
- **Ne relève pas du logiciel** (🏗️) : répartiteur, zones, seconde région, Prometheus, Alertmanager,
  exportateur de sondes, astreinte — à fournir par l'hébergeur; rien de cela n'est déclaré fait.

## Reste à faire

- Diffusion temps réel entre instances (voir le recensement).
- Authentification **de système à système** (OAuth2 *client credentials* ou mTLS) : non faite dans ce
  lot. Elle dépend du choix d'émetteur de jetons de l'organisme (QR-29) et du moteur d'interface
  (lot TI 5); le jeton porteur de supervision n'en tient pas lieu.
- Quotas par intégration ou par établissement, si l'organisme le demande.
- Registre des incidents (outil ITSM), tableau de suivi des interfaces (19.12) : rubriques du
  rapport 13.8 encore sans source.
- Essai de charge avec sessions et compteur partagés; vérification des règles par `promtool`.
