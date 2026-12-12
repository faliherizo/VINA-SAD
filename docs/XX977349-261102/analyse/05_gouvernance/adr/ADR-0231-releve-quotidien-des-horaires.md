# ADR-0231 — Relevé quotidien des horaires : lecture par l'API externe et client installé chez l'organisme

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-622 (Devis 17.6, ajouté par l'addenda no 3)
- **S'appuie sur** : ADR-0090 (cloisonnement), ADR-0096 (API d'échange externe OAuth2), ADR-0183 (catégories
  d'essais), ADR-0229 (accès ordinaires par Spring Data JPA)
- **Guide** : [26_releve_quotidien_des_horaires.md](../26_releve_quotidien_des_horaires.md)
- **Migrations** : aucune (le scope se range dans la colonne texte existante des clients externes)
- **Attente externe** : aucune pour la démonstration; chez l'organisme, son émetteur OAuth2 (QR-29) et le poste ou
  serveur qui accueille le client

## Contexte et problème

Le critère 17.6 exige que l'organisme puisse **récupérer automatiquement, au moins une fois par 24 heures**, tous les
horaires de rendez-vous **en vigueur et planifiés** — affectations, dates, heures, adresse des clients, tâches
associées — **par une API ou un client installé chez lui**, dans un **format structuré et documenté**, exploitable
**sans la solution**, et **stocké dans un environnement qu'il contrôle, sans étape manuelle**; documentation et
composants fournis pour toute la durée du contrat.

L'intention est la continuité : si Télésoin devient indisponible, l'organisme doit encore savoir qui va chez qui,
quand, où, et pour quoi faire. Le relevé doit donc vivre **hors de la plateforme**, être lisible par un tableur ou un
navigateur, et se produire seul.

Télésoin expose déjà une API d'échange externe (ADR-0096) : jetons OAuth2 « client credentials » d'un émetteur
configuré, clients enregistrés par l'établissement avec leurs scopes, refus par défaut, journal de chaque appel. Les
horaires vivent dans le contexte « planification » (interventions planifiées, occurrences, participants, retraits),
l'adresse dans la fiche de l'usager, les tâches dans la prise en charge.

## Options considérées

1. **Pousser un fichier par SFTP vers l'organisme.** Télésoin produirait le fichier chaque nuit et le déposerait sur
   un serveur SFTP de l'organisme. Simple à expliquer, mais : Télésoin détiendrait un secret d'écriture dans
   l'environnement de l'organisme (sens inverse de la confiance voulue); une panne de Télésoin à l'heure du dépôt
   prive justement l'organisme du relevé dont il a besoin, sans qu'il puisse le redemander; chaque organisme exige un
   compte, une clé, un chemin, une règle de pare-feu sortante, à tenir pour toute la durée du contrat; le format
   n'aurait pas d'adresse documentée, interrogeable à la demande.
2. **Réplique de la base chez l'organisme** (réplication logique PostgreSQL, ou copie de sauvegarde restaurée). Tout y
   serait, mais : la réplique emporte bien plus que les horaires (dossier clinique, journal, données d'autres
   établissements si le cloisonnement n'est pas reproduit); son schéma est interne, change à chaque version et n'est
   pas un format documenté; l'exploiter exige un SGBD, des compétences et des requêtes que l'organisme n'a pas; le
   flux de réplication ouvre un accès réseau à la base, contraire au modèle de sécurité (ADR-0090, ADR-0116).
3. **Export manuel à l'écran.** Exclu par le critère (« aucune étape manuelle »).
4. **Lecture par l'API externe, client installé chez l'organisme (retenue).** Une ressource versionnée de l'API
   externe sert le relevé en JSON (format publié par JSON Schema) et en CSV; un client sans dépendance, fourni en
   conteneur, la relève chaque jour sous un scope dédié et dépose JSON, CSV et HTML hors ligne dans un dossier de
   l'organisme.

## Décision

Option 4.

### Côté Télésoin

- **Scope dédié** `telesoin.horaires.relever` (`ScopeDEchange.HORAIRES_RELEVER`), au catalogue des scopes : il se
  coche à l'écran « Clients externes » comme les autres, sans changement de l'interface. Un client qui n'a que ce scope
  ne lit rien d'autre; un partenaire qui ne l'a pas ne lit pas les horaires.
- **Trois adresses**, sous la chaîne de sécurité de l'API externe (`ConfigurationApiExterne`, refus par défaut) et
  `@PreAuthorize(ScopesExiges.HORAIRES_RELEVER)` :
  `GET /api/externe/v1/releve/horaires` (JSON), `GET /api/externe/v1/releve/horaires.csv` (CSV) et
  `GET /api/externe/v1/releve/horaires/schema` (JSON Schema 2020-12). Paramètres `du`, `au` (dates ISO, au plus 93
  jours), `page` (à partir de 0), `taille` (1 à 5000); par défaut, la veille à J+14 (`telesoin.releve.*`), 1000 par
  page.
- **Autorisation par le scope, non par un rôle.** Le compte de service d'un client externe ne porte que le rôle
  partenaire (ADR-0096), que `IsolementDesPartenairesArchitectureTest` interdit d'étendre. Le cas d'utilisation exige
  donc en paramètre une `AutorisationDeReleve` (établissement, client), que seule la façade construit, et seulement si
  l'authentification est celle d'un client externe portant `SCOPE_telesoin.horaires.relever` : la signature rend
  l'appel non autorisé impossible (ISP), et `AutorisationDeReleve.exigerPour` refuse un établissement autre que celui
  du contexte.
- **Cloisonnement** : l'établissement vient du contexte du client enregistré (ADR-0096), jamais d'un paramètre; les
  lectures passent par Spring Data JPA (ADR-0229) sous la RLS de PostgreSQL et la Security Policy de SQL Server.
- **Contenu** : par rendez-vous, l'occurrence (date, début, fin à l'heure de l'établissement et horodatage ISO avec
  décalage, durée, statut prévu/déplacé/suspendu/annulé), l'équipe, les intervenants affectés (sans les remplacés)
  et leur nom, l'usager et l'adresse de son lieu de prestation (à défaut, la première de sa fiche), le lieu prévu, le
  service et le mode, et les tâches **ouvertes** de l'usager (à faire, en cours). Le format porte son nom
  (`telesoin.releve-des-horaires`), sa version (`1.0`), l'établissement, le client, l'instant, le fuseau, la fenêtre et
  la pagination.
- **Versionnement du format** : une version `1.x` n'ajoute que des champs facultatifs; un retrait ou un changement de
  sens fait une version `2.0`, servie à côté de la `1.x` pour la durée annoncée au guide. Le client refuse une version
  majeure qu'il ne connaît pas plutôt que de déposer un fichier mal compris.
- **Journal** : chaque page relevée est un acte `RELEVER_LES_HORAIRES` au journal d'utilisation (client, fenêtre,
  page, volume), en plus de l'acte `APPELER_L_API_EXTERNE` de chaque appel.
- **CSV** : UTF-8 avec marque d'ordre, point-virgule (séparateur de liste d'Excel en français canadien), CRLF,
  guillemets RFC 4180, préfixe « ' » devant une cellule qui ouvrirait une formule (injection CSV).

### Côté organisme : le client de relevé

- **Composant fourni** : `telesoin/outils/releve-des-horaires/` — Node 22, **aucune dépendance tierce** (rien à
  télécharger d'un registre npm, rien d'autre que l'image de base à auditer), image `node:22-alpine` sans privilège,
  système de fichiers en lecture seule hors du volume `/releves`.
- **Sans étape manuelle** : en continu, il relève chaque jour à l'heure réglée (fuseau de l'organisme) et **rattrape
  dès que le dernier relevé réussi a 24 heures** (poste éteint la nuit, panne de Télésoin); `--une-fois` sert au cron
  ou au planificateur de tâches Windows.
- **Jeton** OAuth2 « client credentials » auprès de l'émetteur de l'organisme; secret lu d'un fichier monté de
  préférence à une variable; ni le jeton ni le secret ne sont journalisés; https exigé hors essai local déclaré.
- **Reprises** : coupure réseau, délai dépassé, 408, 425, 429 et 5xx repris avec un délai qui double; un 401 sur jeton
  en cache le renouvelle une fois; un refus (403, 422) ne se reprend pas. Après un échec, nouvel essai 15 min plus
  tard.
- **Dépôt d'un bloc** : `historique/<instant>/` (JSON complet toutes pages, CSV, HTML, `manifeste.json` avec
  empreintes SHA-256) écrit à côté puis renommé; `dernier/` remplacé par renommage; `etat.json` et
  `telesoin_releve.prom` (collecteur « textfile » de node_exporter) disent le dernier succès et les échecs
  consécutifs; journal JSON par jour; conservation réglable (30 jours par défaut).
- **HTML hors ligne** : une page autonome, sans script ni ressource externe, en cartes par jour, conforme WCAG 2.2 AA
  et SGQRI 008 3.0 (contrastes calculés, clair et sombre; aucune superposition ni défilement latéral de 360 à 1680 px),
  vérifiée par axe-core dans les essais de bout en bout.

## Conséquences

- **Positives** : l'organisme détient son relevé dans son environnement, sans dépendre de Télésoin à l'heure où il en
  a besoin; le format est publié et versionné; aucune ouverture réseau vers l'organisme ni vers la base; le même
  mécanisme (client, scope, révocation, journal) que les partenaires, déjà éprouvé; le relevé se redemande à tout
  moment (fenêtre jusqu'à 93 jours).
- **Négatives** : l'organisme exploite un petit composant (conteneur ou Node) et doit superviser son `etat.json` ou
  sa métrique; le relevé est un instantané — un rendez-vous changé après 02 h 30 n'y figure qu'au relevé suivant (le
  client peut tourner plus souvent : chaque exécution est un relevé complet); l'adresse de l'usager quitte la
  plateforme : le dossier de dépôt est une donnée de santé à protéger par l'organisme (guide, § sécurité).
- **Essais** : domaine et application à 100 % (lignes et branches); BDD d'application (7 cas) et de points d'entrée
  sur PostgreSQL (10 cas : scope, contenu, cloisonnement, CSV, schéma, 401, 403, 422, journal); contrat JPA sur
  PostgreSQL et SQL Server réels; jeton réel du Keycloak de bac à sable; client : 66 essais `node --test`, porte de
  couverture par fichier (`essayer.sh`); bout en bout : scope coché à l'écran et page HTML contrôlée par axe-core aux
  cinq largeurs de référence.

## Liens

- Devis 17.6; addenda no 3; `questions/reponses_addenda_3.md` § 5.
- ADR-0096 (API d'échange externe), ADR-0229 (Spring Data JPA).
