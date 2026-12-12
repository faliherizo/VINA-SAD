# ADR-0245 — Tests d'intrusion rejoués en CI : projet node assertif, inventaire tiré du code, sous-ensemble statique en porte

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : US-640 (ligne « 26 undecies » de `03_roadmap_stories/05_stories_restantes.md`)
- **Exigences** : 18.x (sécurité applicative), 16.x (protection des renseignements), 13.x (cloisonnement)
- **S'appuie sur** : ADR-0090 (cloisonnement RLS PostgreSQL), ADR-0145 (balayage d'intrusion piloté par OpenAPI,
  harnais Java `BalayageDesPointsDEntreeSurPostgresTest` / `BalayageZapSurPostgresTest`), ADR-0049 (quota par compte),
  ADR-0106 (durcissement des en-têtes après ZAP), ADR-0240 (administration du tenant sans accès clinique),
  ADR-0007 (rôles dynamiques sur permissions)
- **Migrations** : aucune.

## Contexte et problème

US-640 demande des tests d'intrusion **par profil et par rôle**, côté API et interface, rejoués en **non-régression**.
Le dépôt porte déjà un harnais d'intrusion Java (ADR-0145) qui balaie chaque opération OpenAPI sur PostgreSQL réel
avec Testcontainers, en configuration de production, et lance ZAP sur une pile éphémère — exécuté à chaque
construction Maven. Restait à décider :

1. faut-il un second projet, et sous quelle forme, pour couvrir ce que le harnais Java ne couvre pas (l'interface
   Angular livrée, l'application mobile, et une cible HTTP **vive** — la vraie pile derrière le relais nginx) ;
2. d'où vient l'**attente d'accès par profil**, pour ne pas la deviner ;
3. comment rejouer cela en CI sans faire exploser le temps de la chaîne (la pile complète met plusieurs minutes à
   démarrer, et les balayages jouent des milliers d'appels).

## Options considérées

### Forme du projet

1. **Étendre le harnais Java seul.** Écartée : il tourne dans la JVM contre Tomcat et PostgreSQL, il ne traverse ni le
   relais nginx (en-têtes, CSP, cartes source) ni l'interface livrée, et ne lit pas le code Angular / Expo. US-640
   exige explicitement l'interface et le mobile.
2. **Un projet node:test assertif distinct (`telesoin/telesoin-pentest/`), sur le modèle de
   `urgences-sante-pentest` (retenue).** Chaque test décrit une attaque, l'exécute contre la pile locale vive
   (`http://localhost:4200`, profil `prod`), et **échoue si la vulnérabilité existe**. Il double le harnais Java côté
   HTTP vif et ajoute l'interface (contrôle statique Angular + CSP servie) et le mobile (stockage, trousseau, liens
   profonds). Référentiels : OWASP WSTG v4.2, ASVS L2, API Security Top 10 2023, PTES ; triage CVSS 3.1.

### D'où vient l'attente d'accès par profil

1. **L'écrire à la main, opération par opération.** Écartée : 737 opérations × 11 rôles, impossible à tenir à jour, et
   une devinette là où le code fait foi.
2. **La tirer du code (retenue).** `outils/inventaire.mjs` lit la description OpenAPI (US-637 — 737 opérations) et
   attache à chaque opération l'attente **grossière** reproduite **ligne à ligne** de
   `ConfigurationSecurite.chaineDeSecurite` (filtre de sécurité). La matrice (`03-matrice-autorisation`) est **pilotée
   par les données** : elle joue chaque opération sous chaque profil et distingue ce que le code garantit de ce que
   lui seul tranche :
   - **anonyme** : toute opération non publique doit être refusée — dur ;
   - **accès vertical** : un profil hors du jeu de rôles exigé par le filtre (p. ex. `/api/exploitation/**` →
     super-admin) doit être refusé — dur, c'est le cœur de l'anti-élévation ;
   - **aucune 5xx ni fuite technique** sous aucun profil — dur ;
   - routes `.authenticated()` (la majorité : la décision fine vit dans le cas d'utilisation, DYN-04/DYN-09, rôles
     dynamiques compris) : la matrice **rapporte** les accès 2xx sans échouer, car seul le domaine connaît l'usager
     visé et le consentement. Le cloisonnement fin A/B avec données marquées reste tenu par le harnais Java (ADR-0145).

   L'inventaire **suit le code** : une opération ajoutée demain entre dans le balayage sans qu'on l'y inscrive ; une
   règle de filtre déplacée doit l'être aussi dans `REGLES` (chaque entrée cite la ligne du fichier Java).

### Rejeu en CI

1. **Démarrer la pile complète à chaque PR et tout rejouer.** Écartée pour la porte ordinaire : la pile (base, API,
   interface, antivirus, média) met plusieurs minutes, et les balayages jouent des milliers d'appels — hors du budget
   de 20 min d'une PR.
2. **Sous-ensemble statique en porte + suite dynamique en tâche dédiée (retenue).** Deux niveaux :
   - **Porte ordinaire** (`pentest-statique`, à chaque PR touchant l'interface, le mobile ou ce projet) : l'inventaire
     se régénère et se compare, et la suite **statique** (`09-frontend-statique`, `10-application-mobile`) s'exécute
     **sans pile** — puits XSS Angular hors liste justifiée, CSP (`default-src 'self'`, pas d'`unsafe-inline` pour les
     scripts, `frame-ancestors 'none'`), absence de carte source en production, aucun secret en stockage, coffre
     mobile chiffré avec clé au trousseau lié à l'appareil. Rapide, déterministe.
   - **Tâche dédiée** (`pentest-dynamique`, manuelle et nocturne) : démarre la pile en service, attend « healthy »,
     puis `CIBLE=… npm test`. Un échec = vulnérabilité introduite.

   Le harnais Java d'intrusion (ADR-0145) reste exécuté par la construction Maven ordinaire : il n'est pas déplacé.

## Conception

- **Projet** `telesoin/telesoin-pentest/` : `PLAN-TESTS-INTRUSION.md`, `RAPPORT-TESTS-INTRUSION-<date>.md`,
  `outils/inventaire.mjs`, `tests/01…10`, `scripts/` (en-têtes, secrets, dépendances, conteneurs), `lancer-tout.sh`,
  `secrets-essai/` (ignoré par git). La connexion passe par la vraie porte de production (`POST /api/session`, témoin
  de session `HttpOnly` + jeton anti-rejeu renvoyé dans `X-XSRF-TOKEN`).
- **Profils** : les onze rôles incarnés par les comptes de démonstration (contexte `demo` de la base, changeset
  022/028/246), tous dans SQ-CN ; l'isolation vise SQ-AT.
- **Débit et verrou** : les appels sont espacés sous le quota (ADR-0049) ; un 429/503 est rejoué une fois. Les
  balayages par compte peuvent **verrouiller** ce compte (quota, protection des actions sensibles) — un contrôle, non
  une faille : la suite tourne en `--test-concurrency=1`, les tests courts avant les balayages, avec refroidissement
  entre deux passes complètes.
- **CI** : fichier `.github/workflows/pentest.yml` — tâche `pentest-statique` (porte) et `pentest-dynamique` (dédiée).

## Conséquences

- La non-régression de sécurité est **rejouable** (`lancer-tout.sh`, `npm test`) et **automatisée** à deux niveaux :
  statique en porte, dynamique en tâche dédiée.
- L'attente d'accès par profil n'est plus une devinette : elle est dérivée du code et se périme avec lui (la règle de
  filtre citée par sa ligne).
- La passe du 2026-12-12 (`RAPPORT-TESTS-INTRUSION-2026-12-12.md`) : **0 critique, 0 élevé, 0 moyen** nouveau sur la
  surface éprouvée ; anonyme refusé partout hors routes publiques déclarées, aucune élévation verticale, aucune 5xx ni
  fuite, en-têtes et CSP conformes, interface et mobile sans puits ni secret en clair. Constats informatifs au rapport.
- Ce que cette passe **n'a pas** couvert est dit au rapport (OVH — accord écrit requis, non donné ; TLS local ; le
  balayage A/B semé reste au harnais Java) : jamais présenté comme couvert.
