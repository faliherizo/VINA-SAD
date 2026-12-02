# Scénarios BDD — convention du dépôt (ADR-0035)

Toute **nouvelle story** et tout **nouveau point d'entrée** d'API arrivent avec leurs scénarios BDD,
dans le module back-end où vit ce qu'ils essaient. Ordre de travail imposé :

1. **Lister les cas d'essai** dans `src/bdd/cas-d-essai/<STORY>-<sujet>.md`, *avant* tout code d'essai :
   exigence officielle visée (critère du Devis, clause du Contrat), objet essayé, puis un tableau
   « Cas · Situation de départ · Geste · Résultat attendu · Règle vérifiée ». Les cas couvrent le
   chemin nominal, chaque refus (droit, portée, établissement, validation) et chaque règle métier.
2. **Écrire la fonctionnalité** Gherkin en français (`# language: fr`) dans
   `src/bdd/resources/bdd/<module>/<contexte>/<sujet>.feature`; chaque scénario reprend le numéro de son
   cas (`Scénario: CE-03 — …`) et la fonctionnalité cite son fichier de cas d'essai en commentaire.
3. **Écrire les étapes** dans `src/bdd/java/…`, puis le code jusqu'à ce que les scénarios passent.

## Où ranger quoi

| Module | Ce que ses scénarios essaient | Ressources | Colle (étapes) | Lanceur |
|---|---|---|---|---|
| `telesoin-domain` | Règles métier pures, sans E/S | `bdd/domaine` | `…domain.bdd` | `ScenariosDuDomaineBddTest` |
| `telesoin-application` | Cas d'utilisation : droits, portée, orchestration, sur doubles en mémoire | `bdd/application` | `…application.bdd` | `ScenariosDeLApplicationBddTest` |
| `telesoin-infrastructure` | Adaptateurs isolés : formats externes, masquage, clients | `bdd/infrastructure` | tout le module (adaptateurs de visibilité paquet) | `ScenariosDeLInfrastructureBddTest` |
| `telesoin-bootstrap` | **Points d'entrée HTTP** de bout en bout : application démarrée, sécurité, PostgreSQL réel (Testcontainers) | `bdd/points-d-entree` | `ca.vinaitsolution.telesoin.bdd` | `ScenariosDesPointsDEntreeBddTest` |

Chaque module a son répertoire `src/bdd/` à côté de `src/main/` :

```
src/bdd/
├── cas-d-essai/        listes de cas d'essai (.md), écrites en premier
├── java/               étapes et lanceur
└── resources/bdd/      fonctionnalités Gherkin (.feature)
```

`build-helper-maven-plugin` (pom parent) ajoute `src/bdd/java` et `src/bdd/resources` aux sources
d'essai : les scénarios s'exécutent avec `mvn verify`, et JaCoCo compte ce qu'ils couvrent.

## Règles

- **Un scénario par cas d'essai**; un « Plan du scénario » quand seules les données varient.
- **Points d'entrée** : un scénario par réponse attendue — succès, 400 (validation), 403 (permission),
  404 (portée d'équipe ou autre établissement), 409 le cas échéant. L'identité passe par les en-têtes
  du profil `test-postgres`, comme les essais `*SurPostgresTest`; chaque scénario crée son propre
  établissement (`EtablissementsDEssai`).
- Les étapes ne lisent jamais l'horloge du système dans le domaine : instants fixes ou horloge injectée.
- Pas de données inventées présentées comme réelles; les semences de référentiels sont celles de la
  production.
- Les scénarios BDD **complètent** les essais unitaires et d'intégration; ils ne les remplacent pas.
- Mots-clés Gherkin français : `Fonctionnalité`, `Contexte`, `Scénario`, `Plan du scénario`,
  `Exemples`, `Étant donné`, `Quand`, `Alors`, `Et`, `Mais`. Annotations Java :
  `io.cucumber.java.fr.Etantdonné`, `Quand`, `Alors`.

## Exécuter

```bash
cd telesoin/telesoin-api
mvn -o verify                                                     # tout, porte de couverture comprise
mvn -o -pl telesoin-domain test -Dtest=ScenariosDuDomaineBddTest  # les scénarios d'un module
mvn -o -P essais-bdd test                                         # tous les scénarios, seuls (étape BDD de la chaîne)
```

Les lanceurs se nomment `*BddTest` : c'est ce nom qui les range dans l'étape BDD de la chaîne de livraison
(ADR-0183), et `CategoriesDesEssaisTest` le vérifie.

Le module de démarrage exige un démon Docker, comme les autres essais sur PostgreSQL.

## Gabarit de cas d'essai

```markdown
# Cas d'essai — US-xxx : <sujet> (<module>)

- **Exigence** : Devis x.y — « <texte du critère> ».
- **Objet essayé** : `<Classe.methode>` ou `<VERBE /api/...>` (ADR-xxxx).
- **Fonctionnalité** : `src/bdd/resources/bdd/<module>/<contexte>/<sujet>.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | … | … | … | … |
```
