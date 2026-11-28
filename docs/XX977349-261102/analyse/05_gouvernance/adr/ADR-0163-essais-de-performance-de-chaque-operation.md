# ADR-0163 — Essais de performance de chaque opération : scénario JMeter engendré depuis l'OpenAPI, SLO par classe d'opération

- **Statut** : Accepté — plan engendré et éprouvé en fumée sur le profil `dev` (H2); essai de référence sur
  PostgreSQL à exécuter en pré-production
- **Date** : 2026-11-28
- **Exigences** : Devis **13.8** (capacité et performance), **14.4** et **19.2** (indicateurs de service, métriques
  par point d'entrée); Contrat 10.08 (disponibilité, SLA-06)
- **S'appuie sur** : ADR-0049 (indicateurs de service et supervision), ADR-0100 (règles Prometheus vérifiées par
  `promtool`), ADR-0145 (inventaire des opérations lu dans la description OpenAPI servie)
- **Documents** : [02_architecture/18 — SLI, SLO et SLA par classe d'opération](../../02_architecture/18_sli_slo_sla_par_classe_d_operation.md),
  [02_architecture/10 — essais de charge](../../02_architecture/10_sla_sli_slo_essais_de_charge.md),
  `telesoin/performance/README.md`
- **Migration** : aucune (le correctif H2 de la migration 199 ajoute une variante `dbms:h2`, sans toucher la
  modification PostgreSQL déjà appliquée)

## Contexte et problème

Le plan JMeter couvrait huit adresses sur 643 opérations. Les objectifs de latence ne distinguaient que les `GET`
et le reste : un export de dossier, un changement de mot de passe et une lecture de tableau de bord partageaient
le même seuil, et aucune opération ajoutée au code n'entrait d'elle-même dans un essai de performance. Il fallait
mesurer **chaque** opération, avec des objectifs qui tiennent compte de ce qu'elle fait, sans jamais altérer des
données qui n'appartiennent pas à l'essai, et sans que le plan dérive du code.

## Facteurs de décision

- L'inventaire suit le code, comme pour les essais d'intrusion (ADR-0145) : aucune liste maintenue à la main.
- Les seuils n'existent qu'à un endroit (`slo/slo.csv`); les documents sont vérifiés contre lui.
- Le scénario de charge réaliste reste la mesure de capacité : l'inventaire ne le remplace pas.
- Cloisonnement : toutes les requêtes dans l'établissement de la session, avec des identifiants recensés dans
  cet établissement.
- Aucune suppression ni acte sensible sur une donnée que le plan n'a pas créée lui-même.
- Le plan doit s'ouvrir dans l'interface de JMeter et se relire en revue de code.

## Options considérées

1. **Plan écrit à la main pour chaque opération** — écarté : 643 échantillonneurs, dérive certaine au premier
   contrôleur ajouté.
2. **Plan construit à l'exécution par un script JMeter (JSR223) lisant `/api/openapi`** — écarté : le plan ne dit
   plus rien en revue, chaque exécution exige un compte d'intégration, et un changement de l'API change
   silencieusement l'essai.
3. **Plan engendré depuis un instantané versionné de la description OpenAPI, avec une porte de couverture**
   — retenu.

## Décision

1. **Instantané** `telesoin/performance/openapi/telesoin-openapi.json` (description servie en profil `dev`, clés
   triées, sans `servers`). Il ne révèle rien que le code du dépôt ne contienne déjà; l'adresse servie reste
   réservée à l'intégration (`DescriptionOpenApiReserveeTest`).
2. **Générateur** `outils/generer-plan-inventaire.py` (bibliothèque standard seulement, paquet `outils/inventaire` :
   lecture OpenAPI, classement, données, éléments JMeter, assemblage). Sorties versionnées :
   `jmeter/telesoin-inventaire.jmx` et `jmeter/inventaire/operations.csv` (verbe, chemin, classe, SLO, domaine,
   stratégie). Sortie déterministe : `--verifier` échoue si les fichiers versionnés diffèrent.
3. **Classes d'opération** par règles déclarées (`jmeter/inventaire/classes.csv`, motif et raison), défaut par
   verbe : `lecture` (SLO-3), `ecriture` (SLO-4), `export` (SLO-13, ≤ 5 s), `authentification` (SLO-14, ≤ 1,2 s),
   `public` (SLO-15, ≤ 0,8 s). La classe d'un SLO est une colonne de `slo.csv`; la colonne `scenarios` dit quel
   scénario doit le mesurer.
4. **Stratégies de données**, décidées par la forme de l'opération :
   - lecture : identifiants **recensés** par un groupe de préparation (premier élément de la collection parente,
     champ du nom du paramètre, sinon `id`, `identifiant`, `code`), ou valeur nommée (`valeurs.csv`);
   - `POST` sur une collection : **création** (corps composé depuis le schéma), identifiant créé retenu;
   - écriture sur une ressource dont la collection se crée : **donnée créée par le plan** (création, puis
     modifications, puis suppressions, dans cet ordre);
   - autre écriture ciblée : **cible inexistante** (404 attendu); écriture sur un singleton (paramétrage) :
     **corps refusé** (type contraire, 400);
   - acte **sensible** (`sensibles.csv` : cycle de vie d'un établissement, épuration, imports massifs, second
     facteur et mot de passe du compte d'essai…) : cibles inexistantes ou corps refusé, toujours.
5. **Plan** : préparation, puis un groupe de fils par classe, exécutés en série, un contrôleur par domaine
   (étiquette OpenAPI), à faible cadence (`pauseInventaireMs`). Assertion : statut 1xx à 4xx (aucune erreur
   serveur, aucun échec réseau). Étiquette `SLO-n · classe · domaine · VERBE /gabarit` : l'analyse en tire la
   classe, le domaine et l'opération. Les deux modes d'authentification du plan de charge (`entetes`, `session`).
6. **Analyse** (`analyser-sli.py`) : indicateurs par classe (`sli-par-classe.csv`) et par domaine, part de 2xx
   (informative), profil `inventaire` (débit non jugé), ligne `COUVERTURE` (chaque opération de
   `operations.csv` échantillonnée), pannes connues de l'environnement énumérées avec leur raison
   (`pannes-h2.csv`, profil `dev` seulement).
7. **Portes** : `PlanDInventaireCouvreChaqueOperationTest` (Maven, profil `dev`) compare la description servie, l'instantané, l'inventaire
   et les échantillonneurs du plan — une opération ajoutée sans régénération fait échouer la construction;
   `performance/outils/verifier.sh` exécute les essais Python (couverture ≥ 96 % **par fichier**), la
   vérification de régénération et la concordance des documents 10 et 18 avec les CSV; il est appelé par
   `.claude/outils/verifier-develop.sh` après Maven.

## Conséquences

- **Positives** : chaque opération a une latence mesurée et une preuve d'absence d'erreur serveur; le premier
  passage a trouvé trois opérations en erreur 500 sur H2 (SQL propre à PostgreSQL) et une régression du mode
  `entetes` (401 sur témoin de session) qui faussait aussi le scénario de charge.
- **Négatives** : un contrôleur ajouté exige de rafraîchir l'instantané et de régénérer (commande dans le message
  d'échec); la part utile des écritures est faible (≈ 5 %) : l'inventaire mesure surtout leurs chemins de refus.
- **À faire** : SLI de production par classe dans les règles Prometheus (E-PERF-1) et alertes de consommation à
  6 et 1 (E-PERF-2), toutes deux à éprouver par `promtool`; essai de référence en pré-production sur PostgreSQL.
