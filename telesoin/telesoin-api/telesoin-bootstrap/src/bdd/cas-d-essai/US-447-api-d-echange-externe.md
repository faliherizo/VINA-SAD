# Cas d'essai — US-447 : l'API d'échange externe, de système à système, par jeton OAuth2 (démarrage, PostgreSQL)

- **Exigences** : Devis **8.4** (échanges bidirectionnels avec les partenaires autorisés) et **19.2** (API sécurisées,
  authentifiées, autorisées, versionnées, supervisées et documentées) — voir ADR-0096; dépendance externe E-05 (QR-29).
- **Objets essayés** : `ConfigurationApiExterne` (chaîne de sécurité de `/api/externe/**`), `DecodeurDesJetonsExternes`,
  `ConversionDuJetonExterne`, `CertificatDuClient`, `FiltreDuJournalDesAppelsExternes`,
  `ApiExterneDesPartenairesController`, `ClientsExternesController`, `AdministrerLesClientsExternes`,
  `AuthentifierLesClientsExternes`, `DepotClientsExternesJdbc` — sur la vraie base, chaîne de sécurité comprise.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/clientexterne/api-d-echange-externe.feature`.
- **Émetteur** : l'émetteur d'essai `EmetteurDeJetonsDEssai` (serveur HTTP local qui publie sa découverte et ses clés,
  jetons RS256), seul capable de forger les cas de refus (audience, échéance, durée, liaison au certificat). L'essai
  contre un **Keycloak réel** est `ApiExterneSurKeycloakTest` (royaume `bac-a-sable/keycloak`).
- **Contexte** : un établissement neuf où la demande de Louise est orientée vers l'EÉSAD de la Côte, dont le compte de
  service `svc.externe.<établissement>` (rôle partenaire seul) est rattaché (`PortailDEssai`).
- **Repères** : `{client}` (identifiant de client propre au scénario), `{compte}`, `{orientation}`, `{identifiant}`
  (client enregistré).

| Cas | Situation | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | L'administration enregistre `{client}` sous le compte de service, scopes lire et répondre, puis consulte | 201; la liste le montre actif, avec l'émetteur exigé | Client → établissement → scopes, imputable |
| CE-02 | — | Enregistrer : par l’intervenante; sous un compte d’intervenant; sous un compte inconnu; un identifiant déjà pris; un corps illisible | 403; 422; 404; 422; 400 | Refus par défaut; compte de service au seul rôle partenaire; unicité sur la plateforme |
| CE-03 | `{client}` enregistré | Appeler `GET /api/externe/v1/portail` sans jeton; avec un jeton d'une autre audience; expiré; de trois heures; d'un client inconnu; avec les en-têtes d'identité de développement | 401 chaque fois, `WWW-Authenticate: Bearer`, corps ProblemDetail | Émetteur, audience, échéance, durée courte, client enregistré; les en-têtes de développement n'ouvrent jamais l'API externe |
| CE-04 | `{client}` enregistré | Jeton au scope lire : `GET /api/externe/v1/portail`; puis `POST …/orientations/{orientation}/reponse` | 200 avec l'orientation de Louise; 403 (`insufficient_scope`) | Lecture sous le compte de service; un scope manquant au jeton refuse |
| CE-05 | `{client}` enregistré | Jeton aux scopes lire et répondre : accepter l'orientation; jeton au scope « déposer » (non accordé) : lire les dépôts | 200, un mandat confié au compte de service; 403 | Le portail, ses règles et son consentement s'appliquent; un scope non accordé par l'établissement n'ouvre rien |
| CE-06 | `{client}` exige la liaison au certificat | Jeton non lié; jeton lié avec le certificat présenté par le relais; jeton lié avec un autre certificat | 401; 200; 401 | RFC 8705 : `cnf.x5t#S256` comparé à l'empreinte du certificat présenté |
| CE-07 | `{client}` enregistré | Révoquer sans motif; révoquer; rappeler l'API avec un jeton encore valide; révoquer de nouveau | 400; 200; 401; 422 | Révocation immédiate, motivée, une fois |
| CE-08 | Appels des cas précédents | Lire le journal d'utilisation de l'établissement | Une entrée `APPELER_L_API_EXTERNE` par appel admis, client, méthode, adresse et statut en précision | Chaque appel externe est journalisé |
