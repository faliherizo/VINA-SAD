# VINA TÉLÉSOIN — socle du projet

Plateforme de soins virtuels et de télésurveillance en soutien à domicile, en réponse à l'appel
d'intérêt [20260459AI](../docs/appel-interet-20260459AI.md).

Ce dépôt met en œuvre l'[architecture de solution](../docs/architecture-solution.md) et amorce les
lots 0 à 3 de la [feuille de route](../docs/roadmap-implantation.md).

| Composant | Pile | État |
|---|---|---|
| [`telesoin-api/`](telesoin-api/) | Java 21 · Spring Boot 3.5 · PostgreSQL · Maven multi-module hexagonal | Domaine, tranche verticale, REST, persistance et tests |
| [`telesoin-ui/`](telesoin-ui/) | Angular 21 · composants autonomes · signaux · sans Zone.js | Conception, tableau de bord, dossier de télésuivi, espace de l'usager |
| [`telesoin-mobile/`](telesoin-mobile/) | React Native 0.86 · Expo 57 · TypeScript strict | Application du domicile — connexion par mot de passe, file d'envoi hors connexion, six écrans |
| [`docker-compose.banc-objets.yml`](docker-compose.banc-objets.yml) | VINA Banc d'objets connectés (produit séparé, `~/project/vina-banc-objets`) | Objets connectés simulés — protocoles et formats réels; remplace l'ancien `simulateur-objets/` |
| [`docker-compose.yml`](docker-compose.yml) | PostgreSQL 16 · JRE 21 · nginx non privilégié · LiveKit | Pile complète en conteneurs |
| [`docker-compose.relais.yml`](docker-compose.relais.yml) | coturn 4.6 · TLS seul | Relais TURN sur 443/TLS des appels, ajouté à la pile en production (ADR-0048) |

**État vérifié** — **786 essais côté serveur**, couverture agrégée **94,4 % de lignes** sous porte
de qualité automatisée ; **553 scénarios de bout en bout** sur interface simulée, dont
accessibilité WCAG et mise en page à quatre largeurs ; **18 vérifications sur la pile en
conteneurs**, où seul le vrai serveur peut refuser ; **1 démonstration filmée**, qui est un
scénario exécuté et non une maquette.

### Accès

| Adresse | Quoi |
|---|---|
| <http://localhost:4200/accueil> | L'application, après connexion |
| <http://localhost:4200/> | La page publique du produit et la démonstration filmée |

Comptes de démonstration : `inf.tremblay`, `louise.tremblay`, `proche.demonstration`,
`rpa.demonstration`, `partenaire.demonstration`, `agent.inscription`, `dr.gagnon`, `magasin.capitale`,
`admin.capitale` —
mot de passe commun `Telesoin2026!`. Ils n'existent que sous le contexte de démonstration de la
base, jamais en production.

### Identité et cloisonnement multi-locataire

L'identité voyageait auparavant dans des en-têtes `X-Telesoin-*`. Le cloisonnement était donc
rigoureux dans l'application — chaque table porte son établissement, chaque requête le filtre — et
**ouvert à la porte** : il suffisait de changer un en-tête pour lire les dossiers d'un autre établissement.

Désormais : un compte, un mot de passe, une session côté serveur dont le témoin est `HttpOnly`.
L'établissement vient du compte, personne ne le choisit. Les en-têtes ne subsistent que sous le
drapeau `telesoin.securite.entetes-de-developpement`, faux partout sauf en développement et dans
les essais — et un essai vérifie qu'à faux, aucun en-tête n'authentifie quoi que ce soit.

En profondeur, PostgreSQL applique lui-même le cloisonnement (sécurité au niveau des lignes, ADR-0090) : une requête
qui oublierait son filtre ne verrait que l'établissement de la personne, et un traitement sans contexte ne verrait
rien.

---

## 1. Angular ou React — décision et justification

**Angular 21 est retenu.** La question méritait d'être posée ; voici pourquoi la réponse penche
nettement d'un côté.

| Critère | Angular | React |
|---|---|---|
| Réutilisation de l'actif [`angular-tra`](../angular-tra/) | Validation du NAM, masques de saisie, directives de rôles, magasins d'état, intercepteurs, chargement de configuration à l'exécution : tout se transpose ligne à ligne | Tout est à réécrire ; le socle devient une simple documentation |
| Alignement avec le réseau | SIGCT (Info-Santé / Info-Social 811) est en Angular ; les développeurs du réseau et l'équipe le sont aussi | Rupture d'écosystème, sans bénéfice pour l'Établissement |
| Ce dont une application clinique interne a besoin | Routage, formulaires, HTTP, injection de dépendances, internationalisation et accessibilité fournis en standard et versionnés ensemble | Assemblage de bibliothèques tierces, à maintenir et à auditer séparément |
| Modernité disponible | Angular 21 apporte les composants autonomes, les signaux, la détection de changements sans zone et le nouveau contrôle de flux : la refonte visée est atteignable **sans** changer d'écosystème | Aucun gain décisif ici |

L'argument décisif est le troisième : le besoin ne comporte aucune contrainte qui favorise React
(ni rendu serveur, ni écosystème de composants tiers, ni recrutement plus large dans ce contexte),
alors qu'Angular apporte la continuité avec le socle du réseau. Nous restons sur la **version 21.2**,
celle de `angular-tra`, afin que les bibliothèques et les personnes demeurent interchangeables entre
les deux dépôts.

**Ce qui change tout de même**, et c'est l'essentiel : le style de code et l'apparence n'ont rien à
voir avec l'existant. Voir les sections 4 et 5.

## 2. Démarrage

### Prérequis

JDK 21, Maven 3.9+, Node 20+.

### Serveur

```bash
cd telesoin-api
mvn package                                     # compile, teste, produit l'exécutable
java -jar telesoin-bootstrap/target/telesoin-bootstrap-0.1.0-SNAPSHOT.jar \
     --spring.profiles.active=dev               # base H2 en mémoire + jeu de démonstration
```

L'API écoute sur `http://localhost:8080`. Le profil `dev` charge cinq usagers répartis sur les deux
établissements, deux protocoles et un historique de dix jours — dont une passerelle qui revient en
ligne et retransmet une mesure ancienne, afin que la distinction « mesure non prise » / « mesure prise
mais non transmise » soit visible dès l'ouverture.

```bash
curl -H "X-Telesoin-Utilisateur: inf.tremblay" \
     -H "X-Telesoin-Etablissement: SQ-CN" \
     -H "X-Telesoin-Roles: ROLE_TS_INTERVENANT" \
     http://localhost:8080/api/tableau-bord/alertes
```

### Interface

```bash
cd telesoin-ui
npm install
npm start                                       # http://localhost:4200, mandataire vers le port 8080
```

### Vérifications

```bash
cd telesoin-api    && mvn verify        # tests + porte de couverture agrégée (> 90 % de lignes)
cd telesoin-ui     && npx ng build      # compilation stricte de l'interface
cd telesoin-ui     && npm run e2e       # scénarios, accessibilité et mise en page (Chrome installé)
cd telesoin-mobile && npm run verifier  # typage strict + aucune fonction d'API qu'aucun écran n'appelle
cd telesoin-ui     && npm run e2e:mobile-natif  # mise en page de l'application mobile (rendu web)
cd telesoin-ui     && npm run verifier-jetons   # aucun jeton de conception invoqué sans être défini
cd telesoin-ui     && npm run verifier-classes  # aucune classe du système de conception employée sans être définie
cd telesoin-ui     && npm run verifier-adresses # aucune adresse d'API orpheline
cd telesoin-ui     && npm run verifier-methodes # aucune méthode de service qu'aucun écran n'appelle
cd telesoin-ui     && npm run verifier-libelles # textes visibles en dur : plafond par écran qui ne fait que baisser (ADR-0108)
cd telesoin-ui     && npm run verifier-fenetres # aucune fenêtre native (prompt, confirm, alert) : saisie dans le flux (ADR-0146)
outils/produire-sbom.sh [--reseau]               # nomenclature CycloneDX → livrables/sbom (ADR-0046)
cd telesoin-api    && mvn -P vulnerabilites -DskipTests verify   # OWASP Dependency-Check, échec à CVSS ≥ 7
cd telesoin-ui     && npm run audit:vulnerabilites               # npm audit (idem dans telesoin-mobile)
```

Les scénarios de bout en bout répondent sur des **fixtures JSON** (`telesoin-ui/e2e/donnees`) plutôt
que sur un serveur : ils échouent quand l'interface régresse, jamais parce qu'une base a changé. La
connexion est isolée dans une [bibliothèque indépendante](telesoin-ui/e2e/librairie/connexion.ts) —
le jour où OpenID Connect remplacera les en-têtes de développement, ce seul fichier changera.

## 2 bis. Pile complète en conteneurs

```bash
cp .env.exemple .env               # puis renseigner le mot de passe de la base
docker compose up --build          # PostgreSQL + serveur + interface
```

L'interface est alors sur `http://localhost:4200`. Quatre choix méritent d'être connus :

- **Le serveur n'est pas publié** hors du réseau de la pile. L'interface l'atteint par le relais
  nginx, sur son propre domaine : le navigateur n'émet aucune requête inter-origine, il n'y a donc
  pas de configuration CORS à maintenir, et le témoin de session restera de première partie lorsque
  l'authentification OpenID Connect sera en place.
- **Aucun secret dans le dépôt.** `docker-compose.yml` exige `TELESOIN_BD_MOTDEPASSE` et refuse de
  démarrer s'il est absent, plutôt que de retomber sur une valeur par défaut. Le fichier `.env` est
  ignoré par Git ; seul le modèle `.env.exemple` est versionné.
- **Chaque environnement déclare sa nature** (`TELESOIN_ENVIRONNEMENT` : `production`, `recette`, `formation`,
  `developpement` par défaut). L'interface en tire son bandeau; l'API l'inscrit dans la base au premier démarrage,
  et refuse ensuite de démarrer sur une base de l'autre côté de la production — une sauvegarde de production
  restaurée en recette ou en formation, par exemple (Devis 16.12, ADR-0086; procédure
  [`05_gouvernance/19`](../docs/XX977349-261102/analyse/05_gouvernance/19_environnements_de_test_et_de_formation.md)).
- **La base cloisonne elle-même les établissements** (Devis 13.9, ADR-0090). La migration 130 crée le rôle
  `telesoin_application`, non propriétaire des tables et sans `BYPASSRLS`, et une politique de sécurité au niveau des
  lignes sur chaque table qui porte `etablissement`. L'API se connecte avec le compte de la base
  (`TELESOIN_BD_UTILISATEUR`), qui applique les migrations, puis endosse ce rôle à chaque emprunt de connexion avec
  l'établissement de la personne. Rien à configurer : `TELESOIN_BD_ROLE_APPLICATIF` vaut `telesoin_application` par
  défaut. Une API dont la connexion échapperait à la RLS (rôle absent, valeur vidée avec un compte propriétaire)
  refuse de démarrer.
- **La configuration de l'interface est écrite au démarrage du conteneur**, pas à la compilation
  ([`point-entree.sh`](telesoin-ui/point-entree.sh)) : le même artefact passe de la recette à la
  formation puis à la production sans être reconstruit. C'est le principe déjà retenu par le socle
  existant, appliqué au conteneur.

| Conteneur | Base | Durcissement |
|---|---|---|
| `base` | `postgres:16-alpine` | Volume nommé, sonde `pg_isready`, jamais exposée hors du réseau interne |
| `api` | `eclipse-temurin:21-jre-alpine` | Utilisateur non privilégié, système de fichiers en lecture seule, `no-new-privileges`, sonde sur `/actuator/health/readiness` — le conteneur n'est déclaré prêt qu'une fois les migrations Flyway appliquées |
| `ui` | `nginxinc/nginx-unprivileged:1.27-alpine` | Serveur non root sur le port 8080, en-têtes de sécurité et politique de contenu stricte, mise en cache longue sur les fichiers empreintés et jamais sur la configuration |

Les deux images sont construites en plusieurs étapes : ni Maven, ni Node, ni sources ne subsistent
dans les images d'exécution.

**Vérifié à l'exécution.** Les deux images sont construites, la pile démarre, les trois conteneurs
passent leurs sondes, et les codes de refus ont été contrôlés à travers le relais :

| Scénario | Attendu | Obtenu |
|---|---|---|
| Identifié, rôle non habilité | 403 | 403 |
| Aucune identité | 401 | 401 |
| Rôle habilité | 200 | 200 |
| Cloisonnement inter-établissements | 404 | 404 |
| Usager dans son propre espace | 200 | 200 |
| Usager sur l'espace d'un autre usager | 403 | 403 |
| Proche aidant consenti | 200 | 200 |
| Proche aidant sans consentement | 403 | 403 |

Trois défauts ont été trouvés et corrigés à cette occasion — aucun n'était visible autrement que sur
la pile réelle :

1. **Tout refus de droits se présentait comme un défaut d'authentification.** Après un refus, Tomcat
   réexpédie la requête vers `/error` ; le filtre d'identité ne rejoue pas sur cette répartition, la
   requête redevient anonyme, et le 401 de `/error` écrasait le 403 légitime. Un intervenant sans
   permission était donc invité à se reconnecter indéfiniment. Corrigé en exemptant les
   réexpéditions internes, et couvert par
   [`CodesDeRefusSurServeurReelTest`](telesoin-api/telesoin-bootstrap/src/test/java/ca/vinaitsolution/telesoin/CodesDeRefusSurServeurReelTest.java) —
   MockMvc n'exécute pas cette réexpédition, seul un serveur réel la produit.
2. **Les en-têtes de sécurité n'étaient pas servis.** nginx n'hérite les `add_header` du niveau
   parent que si le niveau courant n'en déclare aucun : chaque `location` fixant son `Cache-Control`
   effaçait silencieusement toute la politique de sécurité. Corrigé par un fragment inclus
   explicitement dans chaque bloc.
3. **La sonde de l'interface échouait** alors que le service répondait : `localhost` résout en `::1`
   dans le conteneur, où nginx n'écoutait qu'en IPv4.

## 3. Ce qui a été récupéré de `angular-tra`

Le socle existant a été exploité pour ce qu'il vaut : sa connaissance du métier et du réseau, non son
code tel quel. Chaque élément repris est cité en commentaire à l'endroit où il est réutilisé.

| Élément d'origine | Devient | Nature de la reprise |
|---|---|---|
| `sigct-ui-ng-lib/utils/nam-validator.ts` | [`partage/nam.ts`](telesoin-ui/src/app/partage/nam.ts) et [`NumeroAssuranceMaladie.java`](telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/partage/NumeroAssuranceMaladie.java) | **Algorithme RAMQ conservé à l'identique**, réécrit sans variables mutables ni parcours linéaire de la table. Porté aussi côté serveur : la validation ne peut plus être contournée depuis le navigateur |
| `directives/sigct-nam-mask` · `pipes/nam-pipe` | `partage/nam.ts` | Masque et formatage, en une seule unité cohérente |
| `utils/telephone-utils.ts` · `pipes/code-postal-pipe` | [`partage/formats.ts`](telesoin-ui/src/app/partage/formats.ts) | Règles de formatage identiques, sans mutation |
| `auth/authentication-utils.ts` · `directives/has-any-roles` | [`noyau/contexte-utilisateur.ts`](telesoin-ui/src/app/noyau/contexte-utilisateur.ts) · [`noyau/a-un-role.ts`](telesoin-ui/src/app/noyau/a-un-role.ts) | Même modèle de rôles. L'état passe de `sessionStorage` à un signal : l'affichage se corrige seul quand les habilitations changent, ce que la version d'origine ne faisait pas |
| `http/http-app-intercetor.ts` | [`noyau/intercepteurs.ts`](telesoin-ui/src/app/noyau/intercepteurs.ts) | Intercepteurs fonctionnels. Les 180 lignes de traitement d'erreur d'origine, chargées de cas particuliers, se réduisent à une traduction de `problem+json` — le serveur rédige désormais le message destiné à l'utilisateur |
| `store/abstract-store.ts` (`Store<T>` sur `BehaviorSubject`) | Signaux et `computed` | Les indicateurs dérivés se recalculent seuls, sans abonnement à gérer |
| `main.ts` : `portail-host` → `window.env` | [`noyau/configuration.ts`](telesoin-ui/src/app/noyau/configuration.ts) | **Principe conservé** — aucune URL compilée dans le paquet, le même artefact va de la recette à la production. La variable globale non typée devient un module typé |
| `ROLE_US_PILOTAGE` (convention de nommage) | `ROLE_TS_*` | Convention du réseau respectée pour le nouveau module |
| Modèle des alertes usager, journalisation, pilotage des tables de référence | Contextes `alerte` et `protocole` du domaine | Inspiration fonctionnelle |

**Deux constats relevés sur le socle**, documentés dans l'[architecture §7.1](../docs/architecture-solution.md) :
le dépôt ne contient que le répertoire `projects/` d'un espace de travail Angular (ni `angular.json`,
ni `package.json`, ni `tsconfig.json` à la racine), et la couverture de tests y est d'environ 5 %
(69 fichiers de test pour 1 374 fichiers TypeScript).

## 4. Ce qui change dans le code

| Sujet | `angular-tra` | VINA TÉLÉSOIN |
|---|---|---|
| Composants | NgModule, `standalone: false`, un module par application déclarant tous ses écrans | Composants autonomes, chargement différé par fonctionnalité |
| État | `BehaviorSubject` enveloppé, abonnements manuels | Signaux et valeurs dérivées |
| Détection de changements | Zone.js, détection systématique | `provideZonelessChangeDetection()` |
| Contrôle de flux | `*ngIf`, `*ngFor` | `@if`, `@for`, `@else` |
| Entrées de composant | `@Input()` | `input()` et `input.required()`, typées |
| Nommage | Anglais et français mêlés | Français, aligné sur le langage métier de l'avis |
| Tests | ~5 % du code | Domaine à 100 % en lignes et branches, règles d'architecture exécutables |

Côté serveur, l'architecture hexagonale est vérifiée mécaniquement plutôt que par revue :
[`ReglesArchitectureTest`](telesoin-api/telesoin-bootstrap/src/test/java/ca/vinaitsolution/telesoin/architecture/ReglesArchitectureTest.java)
échoue si le domaine touche Spring, JPA ou HTTP, si l'horloge est appelée directement, si une entité
de persistance franchit la frontière de l'API, ou si un contrôleur accède à la base sans passer par un
cas d'utilisation.

**Accès aux données : JPQL / HQL par Spring Data, portable sur PostgreSQL, SQL Server et Oracle**
([ADR-0229](../docs/XX977349-261102/analyse/05_gouvernance/adr/ADR-0229-acces-ordinaires-par-spring-data-jpa.md),
[ADR-0267](../docs/XX977349-261102/analyse/05_gouvernance/adr/ADR-0267-residu-sql-en-jpql-et-liste-fermee-finale-de-la-couche-sql-par-sgbd.md)).
Toute nouvelle requête s'écrit en JPQL / HQL 6 dans un dépôt Spring Data (une entité par table dans
`infrastructure.persistance`, un dépôt par fichier à côté d'elle) : requête dérivée, `@Query` JPQL, projection ou
Criteria. Une écriture qui doit tenir sous concurrence suit les patrons portables de l'ADR-0267 : `update … set n = n + 1`
puis lecture dans la même transaction, `insert … on conflict do nothing` pour créer une ligne absente, sans lecture verrouillante avant elle, et essayé sous
concurrence sur SQL Server avant d'être admis. Aucune requête
native (`nativeQuery`, `@NativeQuery`, `createNativeQuery`) ni `JdbcTemplate` / `JdbcClient` hors de la **liste fermée**
de la couche SQL par SGBD
([`securite-sgbd.txt`](telesoin-api/telesoin-bootstrap/src/test/resources/architecture/acces-jdbc-admis/securite-sgbd.txt),
douze classes : variables de session, catalogue de la base, rôles et vues analytiques, amorce de la chaîne du journal,
ShedLock) :
`AccesJdbcReserveArchitectureTest` fait échouer la construction sinon, et une classe de plus exige son ADR.

## 5. Ce qui change dans l'apparence

Le socle repose sur un thème gris hérité, dense et peu contrasté, avec des grilles de données
compactes. La refonte part d'ailleurs — les jetons sont dans
[`styles/jetons.css`](telesoin-ui/src/styles/jetons.css) :

- **Palette calme à accent unique** — neutres à sous-ton bleuté, un seul bleu pétrole comme accent,
  et quatre teintes sémantiques réservées aux niveaux d'alerte. Thèmes clair et sombre complets,
  suivant le réglage du système ou le choix explicite de l'utilisateur.
- **Liste de triage plutôt que tableau** — chaque alerte est une ligne avec un liseré de priorité
  latéral, lisible en balayage vertical rapide. La valeur déclenchante et **le seuil qui s'appliquait
  au moment de la génération** figurent côte à côte : c'est la comparaison qui porte le sens clinique.
- **La couleur ne porte jamais seule l'information** — chaque badge de niveau associe un libellé écrit
  et une graduation à quatre segments, lisible sans perception des couleurs.
- **Chiffres à chasse fixe** pour les valeurs cliniques, qui s'alignent alors en colonne ; texte
  ordinaire pour les libellés, y compris dans les tuiles d'indicateur.
- **Accessibilité intégrée** — cibles de 44 px, anneau de focus jamais supprimé, lien d'évitement,
  respect de `prefers-reduced-motion`, cible WCAG 2.2 AA et SGQRI 008 3.0.
- **Rien de collé** — 8 px au moins entre deux contrôles voisins, entre un bouton et un libellé ou un
  titre, et entre un bouton et le bord de sa boîte; l'anneau de focus n'est ni rogné ni masqué par
  l'en-tête. Vérifié sur chaque écran, aux quatre largeurs, dans les deux thèmes (ADR-0146).
- **Bandeau d'environnement** hors production, pour qu'un intervenant ne saisisse jamais de données
  réelles en croyant être ailleurs.

## 6. Structure

```
telesoin-api/
├── telesoin-domain/          cœur métier pur — aucune dépendance de production
│   ├── partage/              NAM, identifiants, contexte d'autorisation, fenêtre temporelle
│   ├── suivi/                épisode de suivi et ses onze états (§17.4 de l'avis)
│   ├── mesure/               mesure, occurrence attendue et sa machine à états (AD-04)
│   ├── alerte/               alerte, transitions, dispositions, faux positif
│   └── protocole/            paramètres, seuils versionnés, règles déclaratives, moteur de règles
├── telesoin-application/     cas d'utilisation — une classe invocable par cas
├── telesoin-infrastructure/  adaptateurs : JPA, REST, contexte de sécurité
└── telesoin-bootstrap/       assemblage, migrations Flyway, ordonnanceur, tests d'architecture

telesoin-ui/src/
├── styles/                   jetons, base, classes partagées
└── app/
    ├── noyau/                configuration, contexte utilisateur, intercepteurs, notifications
    ├── partage/              NAM, formats, modèles, badge de niveau, tuile d'indicateur
    └── fonctionnalites/      tableau-bord/ · dossier-usager/
```

## 7. Les trois décisions structurantes, et où les lire

Ce sont celles qui ne se rattrapent pas après coup ; elles sont donc implantées et testées d'emblée.

| Décision | Exigence de l'avis | Où |
|---|---|---|
| **Matérialiser les mesures attendues** avant l'événement — sans quoi l'absence d'une mesure est invisible | Question 5 : distinguer une mesure non prise d'une mesure non transmise | [`MesureAttendue`](telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/mesure/MesureAttendue.java) · [test](telesoin-api/telesoin-domain/src/test/java/ca/vinaitsolution/telesoin/domain/mesure/MesureAttendueTest.java) |
| **Recopier le seuil dans l'alerte**, faits en écriture seule, paramétrage versionné | Question 15 : historique intact après modification des paramètres | [`Alerte`](telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/alerte/Alerte.java) · [`JeuDeSeuils`](telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/protocole/JeuDeSeuils.java) · [test](telesoin-api/telesoin-application/src/test/java/ca/vinaitsolution/telesoin/application/mesure/EnregistrerMesureRecueTest.java) |
| **Cloisonner par établissement** au niveau du domaine et de la persistance, pas à l'affichage | Question 13 : plusieurs établissements, données séparées | [`ContexteAutorisation`](telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/partage/ContexteAutorisation.java) · [règles d'architecture](telesoin-api/telesoin-bootstrap/src/test/java/ca/vinaitsolution/telesoin/architecture/ReglesArchitectureTest.java) |

## 8. Ce qui n'est pas encore fait

Énoncé explicitement, dans le même esprit que la réponse à l'avis.

- **Authentification** : l'identité transite par des en-têtes, ce qui convient au développement et
  ne doit jamais atteindre la production. La cible est OpenID Connect selon le patron « backend for
  frontend » à témoin HttpOnly — lot 7.2 de la feuille de route. Les deux points concernés sont
  marqués dans le code ([`FournisseurContexte`](telesoin-api/telesoin-infrastructure/src/main/java/ca/vinaitsolution/telesoin/infrastructure/securite/FournisseurContexte.java),
  [`intercepteurs.ts`](telesoin-ui/src/app/noyau/intercepteurs.ts)).
- **Écrans restants** : inscription au suivi (lot 3.4), gestion du parc (3.5), éditeur de protocoles
  (3.6), extraction d'évaluation (lot 6). Le dossier de télésuivi (3.3) est livré.
- **Adaptateurs d'appareils** : le point d'entrée d'ingestion accepte des mesures normalisées ; les
  adaptateurs par famille d'appareils viennent au lot 4, avec leur jeu de tests de contrat commun.
- **Interopérabilité** : les ressources FHIR R4 et les flux HL7 v2 sont prévus par la conception mais
  non implantés — le pilote fonctionne sans intégration au dossier clinique, conformément à la
  section 16 de l'avis.
- **Base de production** : PostgreSQL est configuré, les migrations sont portables et
  [quatre tests d'intégration](telesoin-api/telesoin-bootstrap/src/test/java/ca/vinaitsolution/telesoin/persistance/PersistanceSurPostgresTest.java)
  s'exécutent sur une **vraie base PostgreSQL** via Testcontainers. Ils sont ignorés — et non en
  échec — sur un poste sans démon Docker.
- **Second SGBD (US-609, ADR-0213)** : SQL Server 2022 / Azure SQL, choisi par
  `telesoin.persistance.sgbd` (`postgresql` par défaut, `sqlserver`). Les modules portés gardent leur SQL par SGBD
  (`infrastructure.sgbd.SqlParSgbd`), et leurs essais tournent aussi sur un vrai SQL Server
  (`SurSqlServerReel`, journal `db/sqlserver/db.changelog-sqlserver.yaml`). Seul le compteur de débit est porté
  pour l'instant. L'API entière ne démarre pas encore sur SQL Server : l'inventaire
  ([19](../docs/XX977349-261102/analyse/02_architecture/19_inventaire_sql_propre_a_postgresql.md)) liste les lots
  qui restent.
- **Internationalisation** : les libellés sont en français dans le code. Le mécanisme de
  `msgbundles` servis par le serveur, utilisé par le socle, sera repris au lot 3.
