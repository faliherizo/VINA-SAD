# Registre des correctifs de sécurité

> Tenu selon la [politique de gestion des vulnérabilités et des correctifs](03_gestion_des_vulnerabilites_et_correctifs.md)
> (Devis 16.4, 16.5). Une entrée par vulnérabilité ou groupe de vulnérabilités d'un même composant,
> retenue au triage. Les entrées ne sont jamais effacées : une entrée close garde ses dates.

## 1. Gabarit d'une entrée

| Champ | Contenu |
|---|---|
| Identifiant | `C-AAAA-NNN` |
| Sources | Avis (CVE, GHSA), outil qui l'a relevé, date de publication |
| Composant | Paquet, version touchée, application (API, interface, mobile, image), chemin de dépendance |
| Classe | Classe de départ (CVSS ou outil) → classe retenue, **avec la justification** du relèvement ou de l'abaissement |
| Échéance | Date de publication + délai de la classe (critique : 72 h visé, 21 jours au plus) |
| Correctif | Version corrigée, demande de fusion, version livrée |
| Validation | Date et environnement (Test/Formation), essais exécutés |
| Production | Date de déploiement, délai obtenu (jours) |
| Mesure compensatoire | Nature, approbateurs, date, échéance de revue — ou « aucune » |
| État | Ouvert · Triage à valider · Corrigé · Clos (mesure compensatoire levée) |

## 2. Entrées

### C-2026-001 — `@angular/router` 21.2.20 (interface web)

| Champ | Contenu |
|---|---|
| Sources | GHSA-ff3f-86qr-9cv3, GHSA-62vg-58rm-qff7, GHSA-57xq-rjx2-v5xh — relevées par `npm audit` le 2026-11-20 |
| Composant | `@angular/router` 21.2.20 (`telesoin-ui`, dépendance directe), versions touchées 21.0.0 à 21.2.24 |
| Classe | Élevée (outil) → **Faible proposée** : les trois avis visent un déni de service du **rendu côté serveur (SSR)**. L'interface est compilée en fichiers statiques et servie par nginx (`telesoin-ui/Dockerfile`); ni `@angular/ssr` ni configuration SSR (`angular.json`) — le code vulnérable ne s'exécute pas côté serveur. |
| Échéance | Élevée : 2026-12-04 (14 jours); faible si l'abaissement est approuvé : prochaine version planifiée |
| Correctif | `@angular/common`, `compiler`, `compiler-cli`, `core`, `forms`, `platform-browser`, `router` montés ensemble de 21.2.20 à **21.2.26** (révision corrective; ADR-0106, US-458) |
| Validation | 2026-11-24, poste de l'équipe : Karma 1 082 essais réussis, couverture 98,15 % des lignes; `npm audit --omit=dev` : **0 vulnérabilité**; image de l'interface reconstruite. E2E et axe-core sur l'environnement de Test/Formation : à faire au déploiement |
| Production | — (aucune production) |
| Mesure compensatoire | Aucune |
| État | **Corrigé** (2026-11-24) — l'abaissement proposé devient sans objet. |

### C-2026-002 — Chaîne d'outils Expo (application mobile)

| Champ | Contenu |
|---|---|
| Sources | `npm audit --omit=dev` le 2026-11-20 : 15 paquets vulnérables (1 critique, 7 élevés, 7 modérés) |
| Composant | `telesoin-mobile` : `shell-quote` 1.8.4–1.10.0 (critique, GHSA-pqg4-j6r4-53mv, via `react-devtools-core`); `node-forge` ≤ 1.4.2 (élevée, 21 avis, via `@expo/cli`, `@expo/code-signing-certificates`); `zod` < 4.6.6, `compression` < 1.8.2 (via `@expo/cli`); `js-yaml` (via `@expo/xcpretty`); `source-map-js` (via `postcss`); `brace-expansion`, `glob`, `minimatch` (via `@expo/fingerprint`) |
| Classe | Critique / élevée (outil) → **Moyenne proposée** : tous ces paquets appartiennent à l'outillage de construction et au serveur de développement Expo (CLI, Metro, DevTools, signature de code) exécutés sur le poste ou en CI, **pas au paquet installé sur l'appareil** de l'intervenant. Exposition : poste du développeur et chaîne de construction. À confirmer par la nomenclature de l'application compilée (EAS Build) avant approbation. |
| Échéance | Critique : 2026-11-23 (72 h) / 2026-12-11 (21 jours) tant que l'abaissement n'est pas approuvé |
| Correctif | `npm audit fix` sans rupture pour les avis corrigeables; `@expo/fingerprint` exige une décision (correctif proposé = `expo@52`, régression majeure : **refusée**, attendre le correctif de la ligne Expo en usage) |
| Validation | À faire : `npm run verifier` (mobile), E2E mobile natif |
| Production | — |
| Mesure compensatoire | Proposée en attendant : aucune construction mobile hors de la CI; serveur de développement Expo jamais exposé hors du poste (`localhost`) |
| État | **Corrigé en partie** (2026-11-24, ADR-0106) : `npm audit fix` sans rupture (verrou seul; `expo` 57.0.16 → 57.0.34, `shell-quote` 1.12.0, `node-forge` 1.4.4, `js-yaml` 4.3.2, `compression` 1.8.2, `source-map-js` 1.2.4, `zod` retiré de l'arbre); `tsc`, contrôle des fonctions orphelines et 11 fichiers d'essais (100 % des lignes) réussis. **Restent 3 avis modérés** (`minimatch` via `@expo/fingerprint`, `expo`) dont le seul correctif proposé est `expo@52` (régression majeure, refusée) : non bloquants pour la porte (modérés), suivis ici. |

### C-2026-003 — Spring Framework 6.2.19 (`spring-webmvc`, API)

| Champ | Contenu |
|---|---|
| Sources | CVE-2026-47884, CVE-2026-47890 — relevées par Trivy 0.58.1 sur l'image de l'API le 2026-11-24 |
| Composant | `org.springframework:spring-webmvc` 6.2.19, géré par Spring Boot 3.5.16 (dernière 3.5); 6.2.19 est la dernière 6.2 publiée librement |
| Classe | Critique (outil) → **Faible retenue** : CVE-2026-47884 exige une vue `XsltView` rendue sur une association « /** »; CVE-2026-47890 exige des événements serveur (SSE) avec fragments de vue. L'API ne rend que du JSON : aucun `XsltView`, `ModelAndView`, `SseEmitter`, `FragmentsRendering` ni moteur de gabarits dans le code (recherche du 2026-11-24). |
| Échéance | Revue au **2027-01-31** (date portée au registre des exceptions; passée, la porte redevient rouge) |
| Correctif | Spring Framework 7.0.9 — **montée majeure** (Spring Boot 4) : à planifier, non faite ici |
| Validation | — |
| Production | — |
| Mesure compensatoire | Code vulnérable non atteignable; toute introduction d'une vue serveur ou de SSE rouvre l'entrée |
| État | **Corrigé** (2026-12-18, US-655, ADR-0276) : Spring Boot 4.0.11, Spring Framework 7.0.12; exceptions retirées de `telesoin/outils/securite/exceptions.tsv` |

### C-2026-004 — Dépendances de l'API et image de l'interface (Trivy, première exécution)

| Champ | Contenu |
|---|---|
| Sources | Trivy 0.58.1, base du 2026-11-24 : image de l'API (48 vulnérabilités dont 11 critiques et 17 élevées corrigeables), image de l'interface (217 dont 3 critiques et 65 élevées), dépôt (POM, verrous) |
| Composant | API : Bouncy Castle 1.78/1.78.1, Key Vault Keys 4.10.0, pgjdbc 42.7.11, Tomcat 10.1.55, Jackson 2.21.4, Netty 4.1.135, HttpCore 5.3.6, POI 5.3.0 (moyenne). Interface : image `nginx-unprivileged:1.27-alpine` (Alpine 3.21 : OpenSSL, curl, expat, libpng, libxml2, musl, zlib…) |
| Classe | Critiques et élevées (outil), retenues telles quelles |
| Échéance | Critique : 2026-11-27 (72 h) |
| Correctif | Bouncy Castle **1.87**, Key Vault Keys **4.10.7**, pgjdbc **42.7.13**, Tomcat **10.1.62**, Jackson **2.21.9**, Netty **4.1.141.Final**, HttpCore 5 **5.4.4**, POI **5.4.1**; interface sur `nginx-unprivileged:1.31-alpine` + `apk upgrade` (ADR-0106) |
| Validation | 2026-11-24, poste : 214 essais ciblés réussis (OpenPGP, déchiffrement GnuPG, Key Vault sur émulateur, fédération OIDC, assistant, extraction classeur/PDF/JSON, signatures, archivage et intrusion HTTP sur PostgreSQL, parcours HTTP complet); images reconstruites : API 5 constats restants (2 acceptés, C-2026-003; 3 moyens), interface **0** |
| Production | — |
| Mesure compensatoire | Aucune |
| État | **Corrigé** (2026-11-24) |

### C-2026-005 — Politique de contenu : `style-src 'unsafe-inline'` (interface web)

| Champ | Contenu |
|---|---|
| Sources | OWASP ZAP 2.16.1, règle 10055 (« CSP: style-src unsafe-inline »), balayage de base du 2026-11-24 |
| Composant | `telesoin-ui/entetes-securite.conf` et `point-entree.sh` (politique de contenu servie par nginx) |
| Classe | Moyenne (outil) → **Faible retenue** : la directive n'ouvre que les styles; `script-src` reste `'self'` sans `'unsafe-inline'` ni `'unsafe-eval'`, l'exécution de script injecté reste fermée. Exposition résiduelle : exfiltration par CSS injecté, alors qu'Angular échappe déjà tout texte rendu (PT-C03). |
| Échéance | Prochaine version planifiée |
| Correctif | Nonce par requête (`ngCspNonce` sur la racine, nonce posé par nginx) et reprise des styles en ligne des gabarits; à éprouver par l'ensemble des scénarios E2E et axe-core |
| Validation | — |
| Production | — |
| Mesure compensatoire | Règle ZAP abaissée à INFO avec justification (`telesoin/outils/securite/zap-regles.tsv`) : l'alerte reste au rapport à chaque exécution |
| État | **Ouvert** |

### C-2026-006 — Écriture au dossier d'un usager d'un autre établissement (API, intégrité)

| Champ | Contenu |
|---|---|
| Sources | Balayage d'intrusion maison, matrice d'autorisation (`BalayageDesPointsDEntreeSurPostgresTest`, TI-AC-03), 2026-11-27 (ADR-0145) |
| Composant | `application/suivi/PorteeDuDossier` (portée du dossier) : elle vérifie l'équipe, pas l'inscription de l'usager dans l'établissement de la session. Observé sur `POST /api/usagers/{id}/sante/problemes` et `POST /api/interventions/usagers/{usager}/brouillons`; toute écriture qui ne s'appuie que sur cette portée est présumée touchée |
| Classe | **Faible retenue** : un compte habilité de l'établissement B crée une ligne **de B** rattachée à l'identifiant d'un usager de A (ou à un identifiant inexistant). Aucune donnée de A n'est lue ni modifiée (sécurité au niveau des lignes, éprouvée par la même matrice) ; atteinte à l'intégrité (ligne orpheline), pas à la confidentialité |
| Échéance | Lot « écriture et objets » (2026-11-27) |
| Correctif | ADR-0155 : preuve `UsagerInscrit` (constructeur privé) rendue par `PorteeDAccesAuDossier.exigerLEcriture`, lue au port étroit `InscriptionsDesUsagers` (`DepotUsagers` l'étend); les écritures construisent leur ligne depuis la preuve (problèmes, allergies, médication, consultations, notes, brouillons, remises de fiches); actes de soin hors lectures déclarées soumis à l'inscription; refus `UsagerHorsDeLEtablissement` → 404. Doubles d'essai mis à jour; `ECARTS_CONNUS` vidé |
| Validation | 2026-11-27, poste, sans conteneurs : essais unitaires de la portée et des cas d'utilisation touchés (domaine et application). **Reste** : rejouer `BalayageDesPointsDEntreeSurPostgresTest` (PostgreSQL) — attendu : 0 écart, les deux écritures en 404 |
| Production | — |
| Mesure compensatoire | Aucune requise pour la confidentialité (RLS); écart rapporté à chaque exécution de la matrice |
| État | **Corrigé** (2026-11-27; validation par la matrice PostgreSQL à rejouer) |

### C-2026-007 — Dépendances de l'API (Dependency-Check, première exécution avec la clé NVD)

| Champ | Contenu |
|---|---|
| Sources | OWASP Dependency-Check 12.1.3, base NVD interrogée avec clé d'API, chaîne de livraison du 2026-12-04 (exécution sur 4067fff0) : 42 constats bloquants (CVSS ≥ 7) sur 15 bibliothèques de l'API |
| Composant | HttpClient 5.5.2 (client Anthropic), log4j-api 2.24.3 (pont vers SLF4J), Key Vault Keys 4.10.7, SDK Azure (azure-core, azure-core-http-netty, azure-identity, azure-json), kotlin-stdlib 2.2.21 et kotlin-stdlib-common 1.9.10 depuis US-655 (client Anthropic), Spring Framework 6.2.19 (`spring-core`, `spring-web`), Spring Security 6.5.11 (`core`, `web`, `oauth2-resource-server`) |
| Classe | Critiques et élevées (outil). Triage : **corrigeables** — CVE-2026-71290 (HttpClient), CVE-2026-34479 (log4j-api), CVE-2026-85922 (Key Vault Keys); **atteignable, mitigée dans le code** — CVE-2026-59282 (déni de service par chemins de propriétés de la liaison de données Spring MVC : seul `RapportController` liait implicitement un objet, désormais lu nommément); **non atteignables** (code vulnérable absent, recherche du 2026-12-04) — Spring Framework : CVE-2026-47884 (XsltView), -47885 (multipart WebFlux), -47886 (SpEL fourni par l'appelant), -47888 (RSocket), -47889 (WebFlux sur Jetty), -47890 (SSE à fragments), -47891 (WebFlux avec Aalto), -47892 (points d'entrée fonctionnels WebFlux), -47893 (WebSocket WebFlux), -59283 (compilateur de `SimpleEvaluationContext`), -59313 (SSE fonctionnel MVC) : aucun WebFlux, WebClient, RSocket, Jetty, Aalto, `RouterFunction`, `SseEmitter` ni analyseur SpEL dans le code; Spring Security : CVE-2026-59270 (serveur LDAP UnboundID embarqué), -41707 (rejeu DPoP), -47841 (WebAuthn) : aucun des trois n'est employé; Kotlin : CVE-2026-53914 vise le cache de construction du compilateur, pas la bibliothèque d'exécution; **faux positifs** — CVE-2026-33117 rattachée par la CPE `azure_sdk_for_java < 4.10.6` à tout artefact du SDK selon son propre numéro de version (azure-core 1.60.0 < 4.10.6), alors qu'elle vise Key Vault Keys avant 4.10.6; CVE-2023-36415 (azure-identity) corrigée en Java depuis 1.10.2 |
| Échéance | Critique : 2026-12-07 (72 h) pour les corrigeables; revue des acceptations au **2027-01-31**, comme C-2026-003 |
| Correctif | HttpClient **5.6.5**, log4j **2.25.6**, nomenclature du SDK Azure **1.3.9** (Key Vault Keys **4.11.3**, azure-core 1.60.0, azure-identity 1.18.7, azure-storage-blob 12.36.0; Netty reste en 4.1.141); `RapportController.Demande.depuis` remplace la liaison implicite (essai `DemandeDeRapportTest`). Spring Framework 6.2.20 et Spring Security 6.5.12 ne sont publiés que sous support commercial : la correction libre passe par Spring Boot 4 (**montée majeure**, à planifier, non faite ici) |
| Validation | 2026-12-04, poste : essais unitaires ciblés (rapports, Key Vault sur Lowkey Vault, coffre des ancrages Azure Blob, immuabilité Azure); puis familles d'essais une à une avant la fusion |
| Production | — |
| Mesure compensatoire | Code vulnérable non atteignable; toute introduction de WebFlux, d'une vue serveur, de SSE, de SpEL alimenté par l'appelant, de LDAP embarqué, de DPoP ou de WebAuthn rouvre l'entrée; toute nouvelle liaison implicite d'un objet depuis l'adresse rouvre CVE-2026-59282 |
| État | **Corrigé** pour les corrigeables et CVE-2026-59282; Spring Framework et Spring Security **corrigés** le 2026-12-18 par Spring Boot 4.0.11 (Spring Framework 7.0.12, Spring Security 7.0.10; US-655, ADR-0276), leurs 33 exceptions retirées; **accepté jusqu'au 2027-01-31** pour le reste (SDK Azure, Kotlin), triage à valider (responsable de la sécurité) — `telesoin/outils/securite/exceptions.tsv` |

### C-2026-008 — Netty lu en 4.1.135 par l'analyse statique du dépôt (Trivy)

| Champ | Contenu |
|---|---|
| Sources | Trivy 0.58.1 sur le dépôt (`telesoin/telesoin-api/pom.xml`), chaîne de livraison du 2026-12-05 (exécution sur 4131826a, relancée après une indisponibilité de la NVD, code 524) : 5 constats bloquants nouvellement publiés — CVE-2026-75595 (`netty-handler`, critique), CVE-2026-59901 (`netty-codec`), CVE-2026-55831, -55833, -56745 (`netty-codec-http`) |
| Composant | Netty 4.1.135.Final, version gérée par la nomenclature du SDK Azure 1.3.9 (C-2026-007) |
| Classe | **Faux positif de résolution** : Maven retient `netty.version` = **4.1.141.Final** (parent Spring Boot), version où toutes ces CVE sont corrigées (correctifs 4.1.136 et 4.1.137); `mvn dependency:tree` le montre pour chaque module Netty. La lecture statique du POM suivait la nomenclature Azure |
| Échéance | Critique : 2026-12-08 (72 h) |
| Correctif | `io.netty:netty-bom:${netty.version}` importée dans la gestion des dépendances de l'API **avant** la nomenclature Azure : la version déclarée et la version résolue coïncident pour tout lecteur du POM. Arbre de dépendances Maven inchangé (32 artefacts Netty en 4.1.141.Final). **Reprise sur f65fb9d3+1 (82d68224)** : la même lecture a donné Jackson **2.21.4** (défaut de Spring Boot; CVE-2026-68497, -91776, -91777, -89407, -89425) au lieu de 2.21.9 livré — la lecture statique n'applique pas la propriété à la nomenclature importée par le parent, et ses résultats varient d'une exécution à l'autre selon ce que le dépôt central rend. Toutes les versions relevées par propriété sont désormais déclarées en tête de la gestion des dépendances : nomenclatures Netty, Jackson et log4j, Tomcat embarqué, pilote PostgreSQL, HttpClient et HttpCore. Arbre résolu comparé avant/après : 287 artefacts identiques |
| Validation | 2026-12-05, poste : arbre Maven comparé avant/après, construction complète sans essais; la porte de sécurité de la chaîne fait foi pour Trivy (le dépôt Maven central refuse les lectures répétées depuis le poste, code 429) |
| Production | — |
| Mesure compensatoire | Sans objet : la version livrée n'est pas vulnérable |
| État | **Corrigé**, à confirmer par la porte de sécurité de la chaîne sur la révision fusionnée |

### C-2026-009 — Images de la base et de l'outillage (Trivy, étape « Images » de la chaîne)

| Champ | Contenu |
|---|---|
| Sources | Trivy 0.58.1 sur les images poussées au registre, chaîne de livraison du 2026-12-05 (exécution sur f65fb9d3, première à franchir la porte de sécurité) : 43 constats bloquants, 40 dans `telesoin-base`, 3 dans `telesoin-outillage` |
| Composant | `telesoin-base` (PostgreSQL 16 officiel sur Alpine 3.24) : `gosu` compilé avec Go 1.24.6 (31 CVE de la bibliothèque standard, dont une critique), OpenSSL 3.5.9, libxml2 2.13.9-r2, BusyBox 1.37.0-r31. `telesoin-outillage` (Alpine 3.20) : musl 1.2.5-r3; client objet `mc` (golang.org/x/net 0.60.0, CVE-2026-78661) |
| Classe | Critiques et élevées, correctif publié — sauf CVE-2026-78661 : déni de service par HTML malveillant dans `x/net/html`, sans reconstruction corrigée publiée du client |
| Échéance | Critique : 2026-12-08 (72 h) |
| Correctif | `apk upgrade` à la construction des deux images; `gosu` retiré (couche distincte) au profit de `su-exec`, paquet signé d'Alpine en C, appelé sous le même nom par le point d'entrée officiel (`gosu postgres <commande>`); empreinte du client objet portée à la reconstruction Chainguard du 2026-12-05. CVE-2026-78661 acceptée pour la seule image d'outillage (`exceptions.tsv`) |
| Validation | 2026-12-05, poste : images reconstruites et réanalysées (base : 0 constat critique ou élevé; outillage : CVE-2026-78661 seule), décision de la porte rejouée (réussite, 1 acceptée); base démarrée en root, servie par `postgres` (uid 70); essais d'hébergement `SauvegardesImmuablesEtRestaurationTest` (4), `AncrageDuJournalSurMinioTest` (7), `EntrepotDeDocumentsSurMinioTest` (10) : aucun échec |
| Production | — |
| Mesure compensatoire | `mc` ne sert qu'aux tâches ponctuelles de préparation et d'épreuve du coffre de sauvegarde, qui ne joignent que le stockage objet de l'établissement; aucun service exposé |
| État | **Corrigé** pour la base et musl; CVE-2026-78661, d'abord acceptée jusqu'au 2026-12-31, **corrigée le 2026-12-16** par C-2026-011 (exception retirée) |

### C-2026-010 — Injection SQL signalée par ZAP sur des refus anonymes (règle 40018)

| Champ | Contenu |
|---|---|
| Sources | OWASP ZAP 2.16.1, balayage actif anonyme de l'API (`zap-api-scan.py`), chaîne de livraison du 2026-12-05 (exécution sur ae29ab1b) : 21 instances « SQL Injection » (risque élevé, confiance moyenne) sur des écritures `POST` (`/api/demandes`, `/api/aide/questions`, `/api/conservation/calendrier`, `/api/administration/…`) |
| Composant | Réponses de refus de la chaîne de sécurité : jeton anti-rejeu absent ou périmé → 403 rendu par la page d'erreur générique, horodatée à la milliseconde |
| Classe | **Faux positif, intermittent** (absent des exécutions précédentes sur le même code). Anonymes, ces écritures sont refusées avant tout contrôleur : 401 vide quand le jeton accompagne la requête, 403 horodaté quand il manque. ZAP compare la réponse d'origine, celle de « AND 1=1 » et celle de « AND 1=2 » : il suffit qu'une seule bascule de 401 à 403 pour qu'il conclue à une réponse manipulée. Aucune requête SQL n'est atteinte; les injections authentifiées sont éprouvées sur PostgreSQL réel par `BalayageDesPointsDEntreeSurPostgresTest` et `IntrusionHttpSurPostgresTest` (PT-C01) |
| Échéance | Élevée : avant la prochaine livraison |
| Correctif | Refus d'accès rendus en problème RFC 9457 invariable (`ConfigurationSecurite` → `ReponseProbleme`, 403 « Accès refusé », sans horodatage ni détail — l'interface garde son message traduit). Deux refus identiques sont désormais identiques à l'octet. La règle 40018 reste bloquante, sans exception |
| Validation | 2026-12-05 : `AuthentificationHttpTest › Refus d'accès` (deux charges « AND 1=1 » / « AND 1=2 » → corps identiques), `IntrusionHttpSurPostgresTest` (15), `SecondFacteurParHttpTest` (8); scénario US-508 CE-02 ajusté (« rien du registre n'est rendu » vérifie l'absence des champs du registre, non plus celle du mot « tentatives », que l'adresse reprise en `instance` contient); puis familles d'essais une à une; la porte de sécurité de la chaîne fait foi pour ZAP |
| Production | — |
| Mesure compensatoire | Sans objet |
| État | **Corrigé**, à confirmer par la porte de sécurité de la chaîne |

### C-2026-011 — Client objet de l'image d'outillage (Trivy, étape « Images » de la chaîne)

| Champ | Contenu |
|---|---|
| Sources | Trivy 0.58.1 sur l'image poussée au registre, chaîne de livraison du 2026-12-16 (exécution sur 982a8533e) : 7 constats bloquants dans `telesoin-outillage`, publiés le 2026-12-10 — CVE-2026-97044 et -97047 (`golang.org/x/net` et bibliothèque standard de Go), -97048, -97049, -97053 (bibliothèque standard) |
| Composant | Client objet `mc`, reconstruction Chainguard du 2026-12-05 : Go 1.27.4, `golang.org/x/net` 0.60.0 |
| Classe | Élevées, correctif publié (Go 1.27.5, `x/net` 0.64.0). La reconstruction Chainguard du 2026-12-15 ne corrige que la bibliothèque standard |
| Échéance | Élevée : avant la prochaine livraison |
| Correctif | `mc` compilé dans `outils/sauvegarde/Dockerfile` depuis la même révision des sources, avec Go 1.27.5 et les bibliothèques corrigées, toutes versions figées et vérifiées par la base d'empreintes de Go. L'exception CVE-2026-78661 est retirée du registre |
| Validation | 2026-12-16, poste : image reconstruite et réanalysée, 0 constat toutes sévérités confondues; essais d'hébergement `SauvegardesImmuablesEtRestaurationTest` (4), `AncrageDuJournalSurMinioTest` (7), `EntrepotDeDocumentsSurMinioTest` (10) : aucun échec |
| Production | — |
| Mesure compensatoire | Sans objet : `mc` ne sert qu'aux tâches ponctuelles du coffre de sauvegarde, sans service exposé |
| État | **Corrigé**, à confirmer par la porte de sécurité de la chaîne |

### Analyse API du 2026-11-20 — aucune entrée ouverte

OWASP Dependency-Check 12.1.3 sur les dépendances livrées de l'API (106 fichiers analysés) : **aucune
vulnérabilité**. Réserve : base NVD locale datée du 2026-10-26 (exécution hors mise à jour); la
tâche `dependances-api` de la CI rejoue l'analyse avec une base à jour.

## 3. Exemple de rapport mensuel remis à l'organisme

> **Rapport des vulnérabilités et correctifs — novembre 2026** (période du 2026-11-01 au 2026-11-30;
> état au 2026-11-20, premier rapport depuis la mise en service de l'outillage)

| Indicateur | Valeur |
|---|---|
| Analyses exécutées | API (Dependency-Check), interface et mobile (`npm audit`); images : à la première exécution de la CI |
| Nouvelles vulnérabilités retenues | 2 entrées (C-2026-001, C-2026-002) couvrant 16 paquets vulnérables |
| Critiques ouvertes | 1 paquet (`shell-quote`, outillage mobile) — échéance 72 h : 2026-11-23 |
| Corrigées pendant la période | 0 |
| Délai moyen de correction (critiques / élevées) | — (aucune fermeture) |
| Dépassements du plafond de 21 jours | 0 |
| Mesures compensatoires en vigueur | 0 approuvée; 1 proposée (C-2026-002) |
| Décisions demandées à l'organisme | Aucune; décisions internes : abaissements C-2026-001 et C-2026-002 |

Le rapport critique (dans les 24 h du triage) reprend la fiche de l'entrée concernée, l'exposition
réelle, la mesure en place et l'échéance.
