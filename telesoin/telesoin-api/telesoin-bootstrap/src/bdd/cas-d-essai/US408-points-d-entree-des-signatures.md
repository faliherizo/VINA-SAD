# Cas d'essai — US-408 (lot A4) : points d'entrée de la signature des documents (démarrage)

- **Exigence** : Devis 4.8 — « La SOLUTION permet la signature électronique, l'approbation et la
  cosignature selon le rôle, le type de document et les règles configurées. » Devis 16.13 — journaliser
  les signatures.
- **Objet essayé** : `GET /api/signatures/usagers/{usager}/documents/{type}/{document}`, `POST …/signature`,
  `POST …/cosignature`, `POST …/approbation`, `POST …/refus`, `GET /api/signatures/a-traiter`,
  `GET /api/signatures/regles`, `POST /api/signatures/regles` (ADR-0041), application démarrée sur
  PostgreSQL; identité par les en-têtes du profil `test-postgres`.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/signature/points-d-entree-des-signatures.feature`.

Situation commune : un établissement neuf, un usager, une version de plan rédigée par « inf.bdd »
(intervenante). Les rôles de départ sont ceux de l'établissement : « PILOTAGE » sert de rôle exigé.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune règle | L'autrice lit l'état du plan | 200, « NON_SIGNE », action SIGNER | Lecture par la permission de consulter |
| CE-02 | — | Lire avec un identifiant d'usager mal formé | 400 | Validation de l'adresse |
| CE-03 | — | L'inscription lit l'état du plan | 403 | Permission exigée |
| CE-04 | — | Lire depuis un autre établissement | 404 | Cloisonnement : l'usager n'y existe pas |
| CE-05 | — | L'autrice signe | 200, « SIGNE », empreinte de 64 caractères; journal « SIGNER_UN_DOCUMENT » nommant l'usager | Signature consignée et journalisée (16.13) |
| CE-06 | — | Le pilotage signe | 403 | Permission de signer |
| CE-07 | — | L'autrice signe un type inconnu | 404 | Type sans source |
| CE-08 | Plan signé | L'autrice signe de nouveau | 409 | Un document signé ne se signe pas deux fois |
| CE-09 | Règle : cosignature « PILOTAGE »; signé | Le pilotage cosigne | 200, « SIGNE » | Cosignature par le rôle exigé |
| CE-10 | Même règle; signé | Une autre intervenante cosigne | 403 | Le rôle exigé décide |
| CE-11 | Même règle | Le pilotage cosigne une version inexistante | 404 | Document introuvable |
| CE-12 | Même règle, non signé | Le pilotage cosigne | 409 | Rien ne s'ajoute avant la signature |
| CE-13 | Règle : approbation « PILOTAGE »; signé | Le pilotage approuve | 200, « SIGNE » | Approbation par le rôle exigé |
| CE-14 | Même règle; signé | L'inscription approuve | 403 | Permission d'approuver |
| CE-15 | Même règle; signé | Approuver depuis un autre établissement | 404 | Cloisonnement |
| CE-16 | Même règle; approuvé | Le pilotage approuve de nouveau | 409 | Une étape décidée ne se redécide pas |
| CE-17 | Règle : cosignature « PILOTAGE »; signé | Le pilotage refuse au motif « Objectif imprécis » | 200, « REFUSE » | Refus motivé |
| CE-18 | Même règle; signé | Refuser sans motif | 400 | Un refus se motive |
| CE-19 | Même règle; signé | L'inscription refuse | 403 | Permission de cosigner |
| CE-20 | Même règle; signé | Refuser un type inconnu | 404 | Type sans source |
| CE-21 | Même règle; refusé | Le pilotage refuse de nouveau | 409 | Un refus clôt le circuit |
| CE-22 | Règle : cosignature « PILOTAGE »; signé | Le pilotage lit sa file | 200, le plan « COSIGNATURE » | File à cosigner |
| CE-23 | — | L'inscription lit la file | 403 | Permission exigée |
| CE-24 | — | L'administration lit les règles | 200, quatre types (fiche, version de plan, note, addenda), rôles actifs | Configuration lisible |
| CE-25 | — | L'intervenante lit les règles | 403 | Réservé à l'administration |
| CE-26 | — | L'administration publie une règle | 201, version 1 en vigueur | Configuration versionnée et datée |
| CE-27 | — | Publier sans motif | 400 | Validation |
| CE-28 | — | L'intervenante publie une règle | 403 | Réservé à l'administration |
| CE-29 | — | Publier pour un type inconnu | 404 | Type sans source |

### US-444 — vérification de la signature (ADR-0093)

Objet de plus : `GET /api/signatures/usagers/{usager}/documents/{type}/{document}/verification`. Le profil d'essai
scelle par la signature authentifiée interne (fournisseur par défaut); le vrai VinaSign est éprouvé par
`SignatureVinaSignContratTest` (infrastructure).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-30 | « inf.bdd » a signé le plan | Elle vérifie la signature | 200, contenu intact, un sceau « interne » valide; journal « VERIFIER_UNE_SIGNATURE » | L'acte est scellé et sa vérification journalisée |
| CE-31 | Plan non signé | Vérifier la signature | 409 | Rien à vérifier avant la signature |
| CE-32 | Plan signé | L'inscription vérifie | 403 | Permission de consulter les signatures |
| CE-33 | Plan signé | Vérifier depuis un autre établissement | 404 | Cloisonnement |
