# Cas d'essai — US-624 : second facteur obligatoire des comptes de partenaires (application)

- **Exigence** : Devis 8.2 et 8.3, précisés par l'addenda no 3 (Q16) — les comptes des partenaires externes sont
  « gérés dans la solution, hors service institutionnel d'identité; **authentification multifacteur obligatoire** ».
- **Objets essayés** : `PolitiqueDAuthentification`, `ReglesDeConnexion` (enrôlement imposé, suspension),
  `ReglesDuTypeDePartenaire` et `SecondFacteurExige` appliqués par `PortailDuPartenaire`, `AdministrerLesReglesDesTypes`
  (ADR-0234), sur doubles en mémoire (`MondeDesPartenaires`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/partenaire/second-facteur-des-partenaires.feature`.
- **Principe** : refus par défaut — aucun compte de partenaire n'ouvre quoi que ce soit sans second facteur actif, quel
  que soit son type; le réglage par type nomme le facteur, il ne peut pas l'écarter.
- **Bout en bout** : la session limitée à l'enrôlement (toute autre adresse refusée) s'éprouve sur PostgreSQL
  (`ReglesDAuthentificationSurPostgresTest` › `partenaireConduitALEnrolement`); l'écran d'enrôlement guidé par Karma
  (`second-facteur-requis.spec.ts`) et e2e (`scenarios/second-facteur.spec.ts`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un compte de partenaire sans second facteur | Il se connecte | L'enrôlement du second facteur lui est imposé avant toute autre chose | MFA obligatoire, enrôlement à la première connexion |
| CE-02 | L'exploitation a suspendu l'enrôlement imposé pour sept jours | Un compte de partenaire sans facteur se connecte | L'enrôlement reste imposé; le compte d'administration, lui, en est dispensé | Aucune dispense pour le partenaire |
| CE-03 | L'EÉSAD ouvre toutes les fonctions; Julie n'a pas de second facteur actif | Julie ouvre son portail | Refus « Tout compte de partenaire exige un second facteur » | Refus au portail, quel que soit le type |
| CE-04 | Même situation; Julie active son second facteur | Julie ouvre son portail | Le portail s'ouvre | Le facteur actif suffit |
| CE-05 | Le type « FERME » n'a jamais été réglé | L'administration publie ses règles sans second facteur (« AUCUN ») | Refus « valeur inconnue « AUCUN » »; aucune version publiée | « Aucun » n'est pas une valeur |
| CE-06 | Le type « FERME » n'a jamais été réglé | L'administration publie ses règles sans nommer le second facteur | Refus qui demande de nommer le second facteur | Réponse obligatoire |
| CE-07 | Le type « FERME » n'a jamais été réglé | L'administration consulte les règles par type | Le type exige l'application d'authentification | Valeur par défaut |
