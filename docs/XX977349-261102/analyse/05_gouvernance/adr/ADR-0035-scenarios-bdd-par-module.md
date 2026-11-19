# ADR-0035 — Scénarios BDD par module, cas d'essai écrits d'abord

- **Statut** : accepté
- **Date** : 2026-11-19
- **Décideurs** : responsable du produit, équipe de réalisation
- **Exigences** : Définition de « terminé » (critères d'acceptation automatisés); Devis, grille de
  conformité (démonstration de chaque critère).

## Contexte et problème

Les critères du Devis se démontrent devant l'organisme; les essais JUnit existants les prouvent, mais
ils se lisent mal hors de l'équipe et ne disent pas, avant le code, quels cas une story doit couvrir.
Demande du responsable du produit (2026-11-19) : pour chaque nouvelle story et chaque nouveau point
d'entrée, des essais BDD rangés dans un répertoire au niveau de `src/main` de chaque module back-end,
et la liste des cas d'essai écrite dans un fichier Markdown **avant** l'implémentation des essais.

## Facteurs de décision

- Lisibilité par l'organisme et traçabilité vers le critère officiel.
- Aucune dépendance téléchargée : le build tourne hors ligne (`mvn -o`).
- Compatibilité avec JUnit Platform 1.12 imposé par Spring Boot 3.5.
- Mêmes portes : couverture JaCoCo, PostgreSQL réel pour l'intégration.

## Options considérées

1. **Cucumber 7.22 (Gherkin en français) avec la suite JUnit Platform, répertoire `src/bdd` par module** —
   retenue.
2. Cucumber 7.34 — écartée : exige JUnit Platform 1.13 (`DiscoveryIssueReporter` absent de 1.12.2),
   incompatible avec Spring Boot 3.5 sans forcer la version de JUnit.
3. JGiven ou des noms d'essais « étant donné / quand / alors » en JUnit — écartées : pas de
   spécification lisible indépendamment du code, et rien d'écrit avant le code.
4. Scénarios dans `src/test` — écartée : la demande place les scénarios au niveau de `src/main`, et un
   répertoire distinct les sépare visiblement des essais unitaires.

## Décision

- **Arborescence** (chaque module) : `src/bdd/cas-d-essai/*.md` (cas d'essai, écrits d'abord),
  `src/bdd/resources/bdd/<module>/**/*.feature` (fonctionnalités en français), `src/bdd/java` (étapes et
  lanceur `Scenarios…BddTest`).
- **Build** : `build-helper-maven-plugin` ajoute `src/bdd/java` et `src/bdd/resources` aux sources
  d'essai depuis le pom parent; `cucumber-java`, `cucumber-junit-platform-engine` et
  `junit-platform-suite` y sont déclarés en portée test; `cucumber-spring` dans le module de démarrage.
- **Niveaux** : domaine (règles pures), application (cas d'utilisation sur doubles en mémoire),
  infrastructure (adaptateurs isolés), démarrage (**points d'entrée HTTP** de bout en bout, contexte
  `ContexteDesScenarios` = celui de `SurPostgresReel`, PostgreSQL réel, MockMvc à travers les filtres
  de sécurité).
- **Premiers scénarios** : cycle de vie d'une demande (domaine, 7), traitement selon les droits
  (application, 4), lignes CSV du paquet (infrastructure, 6), point d'entrée `/api/demandes`
  (démarrage, 5).
- La convention complète et le gabarit sont dans `telesoin/telesoin-api/SCENARIOS-BDD.md`.

## Conséquences

- Positives : chaque story livre une spécification lisible, rattachée au critère, rédigée avant le
  code; les refus (403, 404, validation) deviennent des scénarios nommés; les scénarios comptent dans
  la couverture.
- Négatives : une couche de colle à maintenir; un lanceur sans fonctionnalité fait échouer le build
  (chaque module a donc au moins une fonctionnalité); le module de démarrage exige Docker.
- Suivi : le passage à Cucumber 7.34 suivra la montée de JUnit Platform (Spring Boot 4.x, 13.10).
