# Cas de tests d'intrusion et de sécurité (PenTest)

- **Cible** : l'API VINA TÉLÉSOIN (`/api/**`), dans sa **configuration de production** : en-têtes d'identité de
  développement éteints (`telesoin.securite.entetes-de-developpement=false`), session serveur, jeton anti-rejeu,
  sur PostgreSQL réel (Testcontainers).
- **Référentiels** : OWASP ASVS 4.0.3 (niveau 2), OWASP Top 10 2021, OWASP API Security Top 10 2023; critères du
  Devis 10.1, 16.x et 18.x.
- **Essais automatisés** : `telesoin-bootstrap/src/test/java/ca/vinaitsolution/telesoin/persistance/IntrusionHttpSurPostgresTest.java`
  (configuration de production, PostgreSQL réel) et les essais déjà en place cités par cas — chaque cas porte son
  identifiant dans le nom de l'essai. Les cas marqués **outillé** relèvent d'un outil externe
  (balayage dynamique, analyse des dépendances) exécuté en CI ou par un tiers; ils sont décrits ici pour être rejoués.
- **Prolongement (2026-11-27, ADR-0145)** : plan complet par familles OWASP (WSTG v4.2, ASVS 4.0.3 N2, API Top 10
  2023), balayage de **toutes** les opérations OpenAPI, matrice d'autorisation automatique, XSS rendu dans chaque écran,
  ZAP authentifié et garde SSRF : [05_gouvernance/25_tests_d_intrusion.md](../05_gouvernance/25_tests_d_intrusion.md).
- **Règle de résultat** : un cas réussit quand l'attaque **échoue** de la façon attendue (code HTTP, absence de
  donnée, trace au journal). Un cas qui révèle une faille est corrigé dans le même changement, ou consigné au
  registre des vulnérabilités (`05_gouvernance/04_registre_des_correctifs.md`) avec sa sévérité.

## A. Authentification et session (ASVS V2, V3 — OWASP A07)

| Cas | Attaque | Résultat attendu | Résultat |
|---|---|---|---|
| PT-A01 | Appeler une API protégée sans session | 401, aucune donnée | ✅ `IntrusionHttpSurPostgresTest` › sansSessionNiEntetes |
| PT-A02 | Usurper une identité par les en-têtes `X-Telesoin-Utilisateur/Etablissement/Roles` en production | 401 : les en-têtes n'authentifient rien | ✅ idem; `AuthentificationHttpTest` › en-têtes |
| PT-A03 | Session ouverte puis en-têtes d'un autre compte ou d'un autre établissement | L'identité de la session prime; l'établissement ne change pas | ✅ › sessionPrime |
| PT-A04 | Mot de passe faux répété (force brute) | Verrouillage du compte avant qu'un mot de passe ne se devine; même réponse pour compte inconnu et mot de passe faux (pas d'énumération) | ✅ › forceBrute (5 échecs) |
| PT-A05 | Témoin de session lisible par le script, ou transmis hors HTTPS | Témoin `HttpOnly`, `Secure` derrière TLS, `SameSite` | ✅ › temoins (`HttpOnly`); `Secure` posé derrière TLS (hébergement) |
| PT-A06 | Réutiliser un témoin après la fermeture de session | 401 | ✅ › temoins |
| PT-A07 | Fixation de session : présenter un identifiant de session choisi avant connexion | Un nouvel identifiant est émis à la connexion | ✅ › temoins (`sessionFixation().newSession()`) |
| PT-A08 | Écriture sans jeton anti-rejeu (CSRF) avec une session valide | 403 | ✅ › antiRejeu; `AuthentificationHttpTest` |

## B. Autorisation et cloisonnement (ASVS V4 — OWASP A01, API1, API3, API5)

| Cas | Attaque | Résultat attendu | Résultat |
|---|---|---|---|
| PT-B01 | IDOR : lire le dossier d'un usager d'un **autre établissement** par son identifiant | 404 ou 403, jamais la donnée | ✅ › idorEntreEtablissements |
| PT-B02 | Élévation verticale : un intervenant appelle une API d'administration (rôles, paramètres, référentiels) | 403 | ✅ › elevation |
| PT-B03 | Élévation verticale : un administrateur d'établissement appelle une API d'exploitation (registre des établissements) | 403 | ✅ › elevation |
| PT-B04 | Un usager lit le dossier d'un autre usager | 403 ou 404 | 🟡 couvert par les essais de portée du dossier (`PorteeDuDossier`) et de la voie temps réel (`VoieTempsReelAuthentifieeSurPostgresTest`); à automatiser avec un compte usager en configuration de production |
| PT-B05 | Un partenaire lit le registre des usagers ou un dossier hors mandat | 403 | ✅ › elevation; `IsolementDesPartenairesArchitectureTest` |
| PT-B06 | Affectation de masse : champs supplémentaires (`etablissement`, `roles`, `identifiant`) dans un corps JSON | Ignorés; l'établissement reste celui du compte | ✅ par conception : l'établissement vient du contexte de session, jamais du corps (`FournisseurContexte`); `AuthentificationHttpTest` › établissement du compte |
| PT-B07 | Se décider soi-même : approuver sa propre correction de service rendu | Refus métier | ✅ `ServicesRendusApplicationTest`, `ServiceRenduTest` (une autre personne que l'auteur) |
| PT-B08 | Chaque refus d'accès est inscrit au journal de l'établissement | Ligne « Refusé » au journal | ✅ › refusJournalise |

## C. Injection (ASVS V5 — OWASP A03)

| Cas | Attaque | Résultat attendu | Résultat |
|---|---|---|---|
| PT-C01 | Injection SQL dans la recherche d'usagers (`nom=' OR '1'='1`, `'; drop table usager;--`) | Aucune ligne étrangère, aucune erreur SQL exposée, table intacte | ✅ › injectionSql (4 charges; requêtes paramétrées partout) |
| PT-C02 | Injection SQL dans un paramètre de chemin (identifiant non UUID) | 400 ou 404, jamais 500 avec trace | ✅ › identifiantMalForme |
| PT-C03 | XSS stocké : `<script>` et `<img onerror>` dans un texte libre (note, motif, message) | Conservé comme texte; rendu échappé par l'interface (Angular), jamais interprété | ✅ `ParcoursHttpCompletTest`, `DossierCliniqueEcritureSeuleTest` (texte conservé tel quel; Angular échappe au rendu) |
| PT-C04 | Injection de formule dans un export CSV (`=HYPERLINK(...)`, `+cmd`, `@SUM`) | Neutralisée à l'export (préfixe) | ✅ `RedactionCsvDuJournalTest`, `EchappementCsvTest` |
| PT-C05 | Traversée de chemin dans le nom d'une pièce jointe (`../../etc/passwd`) | Le nom n'est jamais un chemin; stockage par identifiant | ✅ par conception : objet stocké sous `usager/pièce` (identifiants), le nom n'est qu'une métadonnée (`EntrepotDeDocumentsAzureBlob`) |
| PT-C06 | Injection de délimiteurs HL7 (`|`, `^`, `\r`) dans une donnée transmise | Échappée selon HL7 v2 | ✅ `MessageHl7Test` (échappement HL7 v2) |
| PT-C07 | JSON malformé, profond ou énorme | 400; taille de corps bornée | ✅ › jsonMalForme |

## D. Exposition de données et configuration (ASVS V7, V8, V14 — OWASP A02, A05)

| Cas | Attaque | Résultat attendu | Résultat |
|---|---|---|---|
| PT-D01 | Provoquer une erreur interne | Réponse `ProblemDetail` sans pile ni requête SQL | ✅ › identifiantMalForme |
| PT-D02 | En-têtes de sécurité des réponses | `X-Content-Type-Options: nosniff`, `X-Frame-Options`/`frame-ancestors`, `Cache-Control: no-store` sur les données, `Referrer-Policy` | ✅ › entetesDeSecurite (`Content-Security-Policy` relève du serveur web qui sert l'interface) |
| PT-D03 | Points d'administration techniques (`/actuator/**`) | Seule la santé est publique; le reste refusé | ✅ › actionneur |
| PT-D04 | CORS : origine étrangère | Aucune autorisation d'origine arbitraire | ✅ › cors |
| PT-D05 | Pagination non bornée (`taille=100000`) | Bornée ou refusée | ✅ › paginationBornee (422) |
| PT-D06 | Secrets en dépôt et replis de production | Aucun secret de repli en production (`SecretsDeProductionSansRepliTest`) | ✅ `SecretsDeProductionSansRepliTest` |

## E. Logique métier et intégrité (ASVS V11 — OWASP A04)

| Cas | Attaque | Résultat attendu | Résultat |
|---|---|---|---|
| PT-E01 | Réécrire une donnée en ajout seul directement en base (journal, historique, plan de routes) | Refus par déclencheur | ✅ essais `…SurPostgresTest` des tables en ajout seul (« ajout seul ») |
| PT-E02 | Altérer une ligne du journal et vérifier la chaîne | La vérification de la chaîne détecte la rupture | ✅ `ChaineDuJournalTest` |
| PT-E03 | Rejouer une même écriture (double soumission) | Idempotente ou refusée, jamais dupliquée silencieusement | ✅ essais d'idempotence (relier un appel, prise de connaissance d'un avis, liens) |

## F. Outillé (hors essais unitaires)

| Cas | Outil | Fréquence | Résultat |
|---|---|---|---|
| PT-F01 | Balayage dynamique OWASP ZAP (base + API OpenAPI) | À chaque version | 🟡 **Exécuté sur le poste le 2026-11-24** (`telesoin/outils/securite/analyser.sh`, ADR-0106), pas sur l'environnement d'essai hébergé : ZAP 2.16.1, images livrées démarrées en conteneurs (interface nginx + relais `/api`, API au profil `dev` sur H2, en-têtes d'identité de développement éteints). Base : premier balayage 8 alertes (1 moyenne, 4 faibles, 3 informatives); après correction 62 règles passives réussies, 0 en échec, restent `style-src 'unsafe-inline'` (moyenne, abaissée à INFO avec justification), `Cross-Origin-Embedder-Policy` absent (faible, signalé : l'imposer exige d'éprouver l'appel vidéo), version de ZAP (ignorée, image épinglée) et 3 informatives. API (469 chemins OpenAPI, anonyme, à travers le relais) : ⟨ZAPAPI⟩. Constats corrigés dans le même changement : `Permissions-Policy` et `Cross-Origin-Resource-Policy` absents, version de nginx annoncée, témoin `XSRF-TOKEN` sans `SameSite` (désormais `Lax`, assertion ajoutée à PT-A05); **description OpenAPI servie sous `/v3/api-docs` à tout compte authentifié hors production** (configuration springdoc rangée dans le document « prod ») → déplacée, essai `DescriptionOpenApiReserveeTest`. `style-src 'unsafe-inline'` abaissé à INFO avec justification (C-2026-005). |
| PT-F02 | Analyse des dépendances (OWASP Dependency-Check, `npm audit`), images (Trivy) | À chaque fusion; hebdomadaire | 🟡 **Exécuté sur le poste le 2026-11-24** (même script) : Trivy 0.58.1 (base du 2026-11-24) sur le dépôt et les deux images — **avant** correction : image API 48 constats (11 critiques, 17 élevées), image interface 217 (3 critiques, 65 élevées), `npm audit` interface 1 élevé, mobile 15 (1 critique, 7 élevés); **après** : image interface 0, image API 5 (2 critiques Spring 6.2 acceptées jusqu'au 2027-01-31, C-2026-003; 3 moyennes), `npm audit` interface 0, mobile 3 modérés (correctif = `expo@52`, refusé). Dependency-Check 12.1.3 : 156 dépendances, 2 moyennes, **base NVD non rafraîchie** (API NVD : code 524 sans clé, deux essais). Décision : voir [14_resultats_de_l_analyse_de_securite.md](14_resultats_de_l_analyse_de_securite.md). Reste : exécution par la CI à chaque fusion (CI à activer) et clé NVD. |
| PT-F03 | Test d'intrusion manuel par un tiers qualifié, périmètre et règles d'engagement signés | Avant la mise en production, puis annuel | ⏳ avant la mise en production |
| PT-F04 | TLS de l'hébergement (protocoles, suites, HSTS) | À la mise en service de l'hébergement | ⏳ à la mise en service de l'hébergement |

## Bilan au 2026-11-24

- **Automatisés et verts** : 31 cas sur 36 (sections A à E); 1 couvert indirectement (PT-B04), dont 15 menés par `IntrusionHttpSurPostgresTest` en
  configuration de production; aucune faille relevée — le seul écart (page démesurée refusée en 422 plutôt qu'en 400)
  est un refus correct.
- **Outillés** : PT-F01 et PT-F02 **exécutés sur le poste** le 2026-11-24 par une porte rejouable
  (`telesoin/outils/securite/analyser.sh`, ADR-0106) — 🟡 tant qu'ils ne tournent pas dans la CI à chaque fusion
  et sur l'environnement d'essai hébergé. PT-F03 (tiers qualifié) et PT-F04 (TLS de l'hébergement) restent ⏳ :
  ils exigent un tiers et un hébergement qu'aucune exécution locale ne remplace.
