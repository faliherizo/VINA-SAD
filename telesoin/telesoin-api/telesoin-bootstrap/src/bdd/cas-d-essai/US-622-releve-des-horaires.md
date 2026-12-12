# Cas d'essai — US-622 : le relevé quotidien des horaires par l'API externe (démarrage, PostgreSQL)

- **Exigence** : Devis **17.6** (ajouté par l'addenda no 3) : récupération automatisée, au moins une fois par
  24 heures, des horaires en vigueur et planifiés — affectations, dates, heures, adresse des clients, tâches associées —
  par API, dans un format structuré et documenté; Devis 19.2 (API sécurisées, documentées). Voir ADR-0230 et ADR-0096.
- **Objets essayés** : `ConfigurationApiExterne` (scope de chaque adresse), `ApiExterneDuReleveController`,
  `PointDeReleveDesHoraires`, `CsvDuReleve`, `ReleverLesHoraires`, `HorairesPlanifiesJpa`, `TachesAssocieesJpa`,
  `AdministrerLesClientsExternes` (scope `telesoin.horaires.relever`), l'aspect de journalisation — sur la vraie base
  PostgreSQL, chaîne de sécurité et cloisonnement compris.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/planification/releve-des-horaires.feature`.
- **Émetteur** : l'émetteur d'essai des scénarios (`EmetteurDeJetonsDEssai`), comme US-447.
- **Contexte** : un établissement neuf préparé par le portail d'essai d'US-447 (`PortailDEssai`) — son compte de
  service `svc.externe.<établissement>` (rôle partenaire seul) et Louise Tremblay inscrite au registre —; la fiche de
  Louise, écrite par son point d'entrée, porte son lieu de prestation au 12, rue des Érables; l'intervenante
  `inf.<établissement>` (« Julie Tremblay »); demain à 09:00 (heure de Toronto), une visite de Louise par l'équipe
  « Secteur Nord », assignée à l'intervenante; une tâche ouverte et une tâche faite pour Louise; un second
  établissement porte, lui aussi, une visite demain. Étapes : `bdd/planification/EtapesDuReleveDesHorairesHttp.java`.

| Cas | Situation | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | L'administration consulte les clients externes | Le catalogue des scopes offre `telesoin.horaires.relever` | Le scope se choisit à l'écran d'administration |
| CE-02 | Client enregistré avec le seul scope `telesoin.horaires.relever` | `GET /api/externe/v1/releve/horaires` avec un jeton à ce scope | 200; format `telesoin.releve-des-horaires` 1.0; la visite de demain avec l'heure, l'intervenante et son nom, l'adresse de Louise et sa seule tâche ouverte | Contenu exigé par 17.6 |
| CE-03 | Même client | Même appel | La visite du second établissement n'y est pas | Cloisonnement par établissement (ADR-0090) |
| CE-04 | Même client | `GET …/releve/horaires.csv` | 200, `text/csv`, en-tête de colonnes, une ligne avec l'adresse; en-têtes `X-Releve-Total` | Variante CSV lisible sans la solution |
| CE-05 | Même client | `GET …/releve/horaires/schema` | 200, JSON Schema 2020-12 du format | Format documenté, publié |
| CE-06 | Client enregistré avec le seul scope `telesoin.demandes.lire` | Relever avec un jeton à ce scope | 403, `insufficient_scope` | Refus par défaut sans le scope |
| CE-07 | Client enregistré avec le scope du relevé | Relever avec un jeton qui ne demande que `telesoin.demandes.lire` | 403 | Le jeton doit demander le scope, l'établissement l'accorder |
| CE-08 | Même client | Relever sans jeton | 401, `WWW-Authenticate: Bearer` | Authentification exigée |
| CE-09 | Même client | Relever du 2026-01-01 au 2026-12-31 | 422 | Fenêtre bornée à 93 jours |
| CE-10 | Relevés des cas précédents | Lire le journal d'utilisation | Une entrée `RELEVER_LES_HORAIRES` avec le client, la fenêtre et le volume | Chaque relevé est journalisé |
