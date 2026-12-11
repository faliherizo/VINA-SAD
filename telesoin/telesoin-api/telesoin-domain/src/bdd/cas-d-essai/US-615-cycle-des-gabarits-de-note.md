# Cas d'essai — US-615 : gabarits de note au cycle des formulaires (domaine)

- **Exigence** : Devis 4.10 — « La SOLUTION permet aux administrateurs autorisés de créer, modifier, tester,
  publier, versionner et retirer les outils cliniques sans altérer les documents déjà complétés. »
- **Objet essayé** : `GabaritDeNote` (retirer, motifsDeNonProposition avec retraits, retraitParmi, utilise),
  `VersionDeGabarit` (parmi, etatA), `RetraitDeVersion` (decider une version d'outil, vise), `GabaritUtilise`
  (ADR-0219).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/intervention/cycle-des-gabarits-de-note.feature`.

Les instants sont fixes : le domaine ne lit aucune horloge. Les codes de profession et de contexte sont des codes
d'essai, non des semences.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Gabarit « VISITE-SAD » version 1 publié, ciblé infirmière à domicile | Retrait décidé à 10:00, effectif aussitôt, motif « Remplacé par le protocole 2026 » | À 10:00, non proposé, motif « gabarit retiré »; état `RETIREE`; le retrait porte le motif, l'auteur et 10:00 | Un retrait effectif soustrait la version (4.10) |
| CE-02 | Gabarit version 1 publié | Retrait décidé à 10:00, daté du lendemain 08:00 | À 10:00, encore proposé, état `RETRAIT_PREVU`; le lendemain à 08:00, non proposé, état `RETIREE` | Un retrait daté à l'avenir n'agit qu'à sa date |
| CE-03 | Gabarit version 1 publié | Retrait décidé à 10:00, daté de 09:00 | Refus « passé » | Jamais rétroactif : ce qui a été rédigé l'a été régulièrement |
| CE-04 | Gabarit version 1 publié | Retrait décidé sans motif | Refus « motif » | Un retrait dit pourquoi |
| CE-05 | Version 1 retirée, puis version 2 publiée | Lire les deux versions à 11:00 | Version 2 proposée, état `PROPOSEE`; version 1 état `RETIREE` | Republier rend le gabarit, sans faire revivre la version retirée |
| CE-06 | Version 2 publiée | Ouvrir un brouillon depuis elle, puis retirer la version 2 | Le brouillon cite « VISITE-SAD » version 2 et garde le texte reçu | Les documents déjà commencés ne sont pas altérés |
| CE-07 | Version 1 publiée ici | Un retrait de « VISITE-SAD » version 1 consigné par un autre établissement | Toujours proposée; aucun retrait retenu | Un retrait ne vaut que pour son établissement |
| CE-08 | — | Citer la version 0, ou un code vide, d'un gabarit | Refus | La version citée est une version réelle |
