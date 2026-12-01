# Cas d'essai — US-563 : la version du plan remise à l'usager (domaine)

- **Exigence** : Devis 4.2, précisé par l'addenda 1 — Q19 : « Plan remis à l'usager en **format électronique ou
  imprimable**. Un espace usager n'est pas exigé. »
- **Objet essayé** : `PlanDIntervention.versionARemettre` et `PlanDIntervention.situation` (ADR-0179) : quelle version
  d'un plan on remet, et ce que le document en dit.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/plan/version-du-plan-remise-a-l-usager.feature`.
- **Situation de départ commune** : un PTI de trois versions — la version 1 en vigueur le 1er mars 2027, la version 2
  le 11 mars, la version 3 le 31 mars.

| Cas | Situation de départ | Action | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | le 16 mars 2027 | remettre le plan, sans désigner de version | la version 2, « en vigueur » | Par défaut, la version en vigueur ce jour-là |
| CE-02 | le 16 mars 2027 | remettre la version 1 | la version 1, « remplacée » | Une version désignée se remet, sa situation dite |
| CE-03 | le 16 mars 2027 | remettre la version 3 | la version 3, « à venir » | Une version future se remet comme telle |
| CE-04 | le 28 février 2027 | remettre le plan, sans désigner de version | la version 3, « à venir » | Aucune version en vigueur : la plus récente |
| CE-05 | le 16 mars 2027 | remettre la version 9 | refus : « Le plan n'a pas de version 9. » | Une version absente ne se remet pas |
