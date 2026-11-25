# ADR-0106 — Porte de sécurité exécutée : un script, un registre des exceptions, la CI alignée

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **13.11** (SBOM), **16.3** (inventaire), **16.4** (gestion des vulnérabilités);
  cas d'intrusion **PT-F01** (ZAP) et **PT-F02** (dépendances, images) — dépendance externe E-14.
- **Story** : US-458.
- **Prolonge** : ADR-0046 (outils choisis, politique des correctifs). Ne la remplace pas.

## Contexte et problème

ADR-0046 a choisi les outils (Dependency-Check, `npm audit`, Trivy, Dependabot) et écrit une CI qui n'a
jamais tourné. Trivy n'avait jamais analysé une image, ZAP n'avait jamais balayé l'application, et chaque
outil portait son propre mécanisme d'acceptation (suppressions XML de Dependency-Check; rien pour npm,
Trivy ni ZAP). Une vulnérabilité acceptée l'était donc dans quatre formats, ou pas du tout. Il fallait
une porte **exécutable sur le poste comme en CI**, qui produise une preuve datée et rejouable.

## Facteurs de décision

- La même décision sur le poste et en CI : la CI ne doit pas porter de règle à elle.
- Une seule liste des vulnérabilités acceptées, chacune justifiée, liée au registre des correctifs et
  **échue** à une date — une acceptation sans échéance est une vulnérabilité oubliée.
- Versions d'outils fixées et dates des bases de vulnérabilités inscrites au rapport : un « 0 » sans la date
  de la base ne prouve rien.
- Une analyse qui n'a pas pu s'exécuter fait échouer la porte (ce qui n'est pas mesuré ne passe pas).
- Rien à installer de plus que Docker, Node, npm et Maven.

## Options envisagées

### A. Emplacement du script
1. **`telesoin/outils/securite/`**, à côté de `outils/produire-sbom.sh` : outillage du produit, versionné
   avec lui, appelé par la CI du dépôt.
2. `.claude/outils/` : scripts de vérification des agents sur ce poste (chemins absolus, journaux locaux),
   absents de la livraison — la CI ne peut pas en dépendre.

### B. Décision et exceptions
1. Laisser chaque outil décider (`--audit-level`, `failBuildOnCVSS`, `exit-code`) avec ses propres
   exemptions — quatre registres, et `npm audit` n'en a aucun.
2. **Les outils produisent leurs rapports bruts (JSON); un évaluateur unique (`evaluer.mjs`) les lit et
   décide contre `exceptions.tsv` (vulnérabilités) et `zap-regles.tsv` (règles ZAP)**.
3. Un service tiers d'agrégation (DefectDojo, Dependency-Track) — à héberger; prématuré sans hébergeur.

### C. Cible du balayage dynamique (ZAP)
1. Serveur de développement Angular (`ng serve`) et API sur l'hôte — ne reflète ni nginx ni ses en-têtes.
2. **Les images livrées, démarrées dans un réseau Docker isolé** : interface servie par nginx (relais `/api`),
   API au profil `dev` (H2, bac à sable) **avec les en-têtes d'identité de développement éteints**, comme en
   production; balayage de base de l'interface, puis balayage actif de l'API d'après son OpenAPI à travers
   le relais.
3. L'environnement d'essai hébergé — n'existe pas encore (E-14, hébergeur).

### D. Images de base vulnérables
1. Attendre l'image de base suivante.
2. **Monter l'interface à nginx 1.31 (ligne principale) et appliquer `apk upgrade` dans l'étape
   d'exécution** : l'image publiée la plus récente (1.30 et 1.31) portait encore des vulnérabilités
   critiques et élevées déjà corrigées dans Alpine.
3. Image « distroless » ou construite à la main — changement d'exploitation hors sujet ici.

## Décision

- **A1**, **B2**, **C2**, **D2**.
- `telesoin/outils/securite/analyser.sh [--etapes trivy,npm,dependency-check,images,zap] [--nvd-hors-ligne]` :
  Trivy 0.58.1 (dépôt et images, + nomenclature CycloneDX de chaque image), `npm audit --omit=dev`
  (interface, mobile), Dependency-Check 12.1.3 (profil `vulnerabilites`, seuil porté à 11 :
  l'évaluateur décide), ZAP 2.16.1 (`zap-baseline.py` puis `zap-api-scan.py`). Rapport daté
  (`rapport.md`, `rapport.sarif`, `decision.json`, rapports bruts) dans `telesoin/livrables/securite/`
  (ignoré par git); `--reprendre` rejoue une étape interrompue dans le même dossier sans refaire les
  autres; `API_DELAI_S`, `ZAP_TAS`, `ZAP_DUREE_MAX_MIN`, `ZAP_API_ACTIF` bornent ZAP; résumé versionné dans
  [14_resultats_de_l_analyse_de_securite.md](../../02_architecture/14_resultats_de_l_analyse_de_securite.md).
- **Règles de décision** (`evaluer.mjs`, 18 essais, 100 % des lignes) : Trivy — critique ou élevée **avec
  correctif**; `npm audit` — critique ou élevée; Dependency-Check — CVSS ≥ 7; ZAP — risque moyen ou élevé,
  ou règle FAIL. Une exception couvre un identifiant pour un composant jusqu'à sa date de revue; IGNORE et
  INFO d'une règle ZAP exigent une justification; OUTOFSCOPE est refusé.
- **CI** : les tâches `dependances-api`, `dependances-npm` et `images` sont remplacées par une tâche
  `porte-de-securite` qui exécute le même script, publie le SARIF dans l'analyse de code et conserve le
  rapport 400 jours. `dependency-check-exemptions.xml` ne sert plus qu'aux faux positifs d'identification
  (CPE), jamais à accepter une vulnérabilité réelle.
- **Corrections appliquées** (révisions correctives ou mineures, essais ciblés verts) : Bouncy Castle 1.78 →
  1.87, Key Vault Keys 4.10.0 → 4.10.7, POI 5.3.0 → 5.4.1, pgjdbc → 42.7.13, Tomcat → 10.1.62, Jackson →
  2.21.9, Netty → 4.1.141, HttpCore 5 → 5.4.4 (API); `@angular/*` 21.2.20 → 21.2.26 (interface);
  `npm audit fix` sans rupture (mobile); nginx 1.27 → 1.31 et `apk upgrade` (image de l'interface).
- **Corrections relevées par ZAP** : en-têtes `Permissions-Policy` et `Cross-Origin-Resource-Policy`,
  `server_tokens off` (nginx); témoin `XSRF-TOKEN` en `SameSite=Lax`; configuration springdoc sortie du
  document « prod » (hors production, la description OpenAPI était servie sous `/v3/api-docs` à tout compte
  authentifié). Le balayage démarre l'API avec les réglages de témoin de production (`HttpOnly`,
  `SameSite=Lax`; `Secure` exige TLS, absent de la pile locale).

## Conséquences

- **Positives** : première exécution réelle de Trivy (images comprises) et de ZAP; une seule liste
  d'acceptations, datée; la CI et le poste décident pareil; nomenclature des images produite.
- **Négatives** : `apk upgrade` rend l'image de l'interface dépendante du jour de construction (deux
  constructions peuvent différer) — compensé par l'analyse de chaque image construite. La mise à jour
  NVD de Dependency-Check sans clé échoue (code 524 de l'API NVD, deux essais le 2026-11-24) : sans
  `NVD_API_KEY`, Dependency-Check lit une base locale partiellement rafraîchie; Trivy (base du jour)
  couvre les mêmes jars dans l'image.
- **Restent** : Spring Framework 6.2.19 (CVE-2026-47884, CVE-2026-47890) corrigé seulement en 7.0.9 —
  montée majeure (Spring Boot 4), acceptée jusqu'au 2027-01-31 (C-2026-003); trois paquets mobiles
  modérés dont le correctif exige `expo@52` (régression majeure, refusée).
- **Balayage actif de l'API** : deux essais le 2026-11-24 sur le poste partagé (machine Docker de 8 Go,
  une vingtaine de conteneurs d'autres projets) — le démon ZAP est mort en cours de balayage (après ~8 puis
  ~20 minutes, règles d'injection SQL en dépassement de délai), sans rapport. Le script offre donc un **mode
  sûr** (`ZAP_API_ACTIF=0`, option `-S` de `zap-api-scan.py`) : chaque requête de l'OpenAPI est envoyée et
  analysée passivement, sans charge d'attaque. La preuve du 2026-11-24 est en mode sûr; la CI garde le mode
  actif par défaut (hôte dédié). L'injection reste éprouvée par les essais PT-C01 à PT-C07.
- **Limite** : exécution sur le poste de l'équipe, pas dans la CI de l'hébergeur ni par un tiers qualifié
  (PT-F03); TLS de l'hébergement (PT-F04) non applicable sans hébergement.

## Options écartées

- **A2** : la CI ne peut dépendre d'un outil d'agent. **B1** : quatre registres, aucun pour npm.
  **B3** : un service de plus à héberger. **C1** : ne voit pas nginx. **C3** : pas encore d'environnement.
  **D1** : laisse partir des vulnérabilités critiques corrigées. **D3** : hors sujet.

## À valider

1. Acceptation C-2026-003 (Spring Framework) par le responsable de la sécurité, et plan de migration
   Spring Boot 4.
2. Clé `NVD_API_KEY` dans les secrets du dépôt.
3. Épinglage des actions et des images de base par empreinte (non fait, comme dans ADR-0046).
