# ADR-0183 — Chaîne de construction de l'API par étapes parallèles

- **Statut** : Accepté (2026-12-02)
- **Date** : 2026-12-02
- **Exigences** : doc 06 (DevSecOps) § 2, doc 05 (livraison par paliers) § 2; règles de couverture de l'organisation
  (≥ 96 % agrégé et par classe, 100 % sur le domaine)
- **S'appuie sur** : ADR-0162 (livraison par paliers; gabarits GitHub et Azure DevOps équivalents), ADR-0035
  (scénarios BDD par module)

## Contexte et problème

La construction de l'API tenait en une seule commande, `mvn -B -ntp verify`, dans une seule tâche de la chaîne :
compilation, 1 800 classes d'essai (dont environ 190 sur PostgreSQL et services réels par Testcontainers), quatre
lanceurs Cucumber, puis les portes JaCoCo. Environ 26 minutes, pour un seul verdict : une faute de compilation se
voyait aussi tard qu'un essai d'intégration en échec, et une seule tranche lente retardait tout. L'utilisateur a demandé
des étapes distinctes — construction, essais unitaires, essais d'intégration, BDD — sans affaiblir aucune porte.

Deux contraintes : (1) la porte de couverture mesure l'**agrégé** de toutes les suites (une classe de domaine est
largement exercée par les essais d'intégration); la découper par étape la rendrait fausse; (2) aucun essai ne doit
pouvoir tomber entre deux étapes sans que la construction le dise.

## Options envisagées

1. **Garder `mvn verify` d'un bloc**. Écartée : c'est le problème.
2. **Surefire pour les unitaires, Failsafe pour l'intégration, par convention de nom (`*IT`)**. Écartée : il faudrait
   renommer près de 200 classes; et une classe mal nommée change d'étape en silence — ou disparaît, si elle ne suit
   plus aucun motif.
3. **Un module Maven par catégorie**. Écartée : les essais vivent à côté du code qu'ils éprouvent (paquets privés), et
   les déplacer casserait l'accès aux classes de paquet.
4. **Étiquette JUnit 5 héritée, profils Maven par complément, porte de couverture qui réunit les données des étapes**
   (retenue).

## Décision

1. **Catégories** : *intégration* = essais marqués `@EssaiDIntegration` (méta-annotation héritée portant
   `@Tag("integration")`, posée sur le socle `SurPostgresReel` et sur chaque essai qui démarre un conteneur ou un
   contexte Spring complet); *BDD* = lanceurs Cucumber, classes `@Suite` nommées `*BddTest`; *unitaires* = le reste.
2. **Sélection par complément** (profils du pom parent) : `essais-unitaires` exclut l'étiquette et `*BddTest`;
   `essais-integration` retient l'étiquette sans `*BddTest`; `essais-bdd` retient `*BddTest`. L'union est l'ensemble
   des essais par construction : un essai mal classé change d'étape, il ne disparaît pas.
3. **Classement vérifié** : `CategoriesDesEssaisTest` (architecture) échoue si un essai qui emploie Testcontainers
   (directement ou par un utilitaire d'essai) ou démarre un contexte Spring n'est pas marqué, si une `@Suite` n'est pas
   nommée `*BddTest` ou l'inverse, ou si un lanceur BDD est aussi marqué d'intégration.
4. **Tranches** : l'étape d'intégration est répartie en trois tâches parallèles par `TrancheDEssais`, filtre JUnit
   (`PostDiscoveryFilter`) qui range chaque classe dans la tranche de l'empreinte de son nom — chaque classe dans
   exactement une tranche, prouvé par `TrancheDEssaisTest`. Sans propriété de tranche, il laisse tout passer.
5. **Couverture** : chaque profil écrit ses données sous un nom propre (`jacoco-unitaires.exec`,
   `jacoco-integration-<n>.exec`, `jacoco-bdd.exec`); la tâche « porte de couverture » les télécharge, vérifie que
   chaque étape a rendu les siennes, puis exécute `mvn verify -DskipTests` : `telesoin-couverture` fusionne et applique
   **les mêmes règles, seuils et exclusions nominatives qu'avant** (agrégé 96,5 % lignes / 94 % branches, domaine
   100 %, chaque classe ≥ 96 %). Seuls les motifs d'inclusion des fichiers de données changent.
6. **Classes partagées** : la tâche de construction compile une fois et transmet `target/classes`, `test-classes` et
   l'état du compilateur; les étapes d'essai et la porte travaillent sur ces mêmes octets, auxquels JaCoCo rattache ses
   données.
7. **Local** : `mvn verify` sans profil reste la passe complète, au même résultat (`jacoco.exec`, mêmes portes).
8. **Équivalence** : `gabarit-construction-et-essais.yml` (GitHub) et `.azure-pipelines/gabarits/construction-et-essais.yml`
   portent le même découpage (ADR-0162). L'orchestrateur de livraison dépend du gabarit entier : il attend toujours
   toutes ses tâches.

## Conséquences

- Retour rapide : une faute de compilation se voit à la construction (quelques minutes); les étapes d'essai tournent en
  parallèle, l'intégration en trois tranches.
- Plus de minutes d'exécution au total (cinq machines démarrent Maven et téléchargent le dépôt local, mis en cache),
  contre un temps d'horloge plus court.
- Les noms de tâches changent (« API (Maven verify) » devient « API — construction », « — essais unitaires »,
  « — essais d'intégration n/3 », « — scénarios BDD », « — porte de couverture »). Les règles de protection de
  `develop` et `main`, encore à poser (doc 05 § 3), devront exiger « API — porte de couverture » et
  « Interface (essais Karma) ».
- Un nouvel essai d'intégration doit porter `@EssaiDIntegration` (ou étendre `SurPostgresReel`) : l'essai
  d'architecture le rappelle à la construction. Un nouveau lanceur BDD doit être nommé `*BddTest`.
- Une tranche peut s'alourdir avec le temps (répartition par nom, non par durée) : changer le nombre de tranches se fait
  dans la matrice et dans `TRANCHES_INTEGRATION` (GitHub) ou la liste des tranches (Azure), et dans la vérification des
  données de la porte.
