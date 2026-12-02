# Cas d'essai — US-208 (DYN-08) : publier une version d'un cycle de vie (domaine)

- **Exigence** : Devis 12.2 — « Le modèle de données, les formulaires, les rôles et les flux peuvent évoluer pour
  soutenir de nouvelles pratiques sans compromettre l'historique. »
- **Objet essayé** : `DefinitionDeCycleDeVie.publier` (ADR-0011) sur le cycle des tâches (`CycleDeVieDesTaches`) — la
  validation qui fige un contenu en version immuable.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/cyclevie/publier-un-cycle-de-vie.feature`.
- **Origine** : inventaire « BDD manquants » de
  `telesoin-ui/e2e/exigences/fonctionnelles/parcours-a-z-sections-07-a-12.md` (aucun cas d'essai ne citait 12.2);
  l'écran est éprouvé par EF-12.2-2 et AZ-12.2-3.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Cycle des tâches par défaut | Le publier en version 2 | Version 2, état initial « À faire », publiée par son auteur | Le contenu par défaut est valide |
| CE-02 | Cycle par défaut plus un état « À valider » (en cours) sans transition qui en parte | Publier | Refusé : « « À valider » est inatteignable depuis l'état initial. » | Un état que rien n'atteint ne servirait jamais |
| CE-03 | « À valider » atteint depuis « À faire », sans sortie | Publier | Refusé : « « À valider » ne clôt pas le cycle mais n'a aucune sortie. » | Une tâche ne doit jamais rester bloquée |
| CE-04 | « À valider » atteint et sorti vers « Faite » | Publier | Version publiée; depuis « À valider », « Soumettre » est offerte | La nouvelle pratique s'ajoute par version |
| CE-05 | Une transition qui part de « Faite » | Publier | Refusé : « « Faite » clôt le cycle : aucune transition n'en part. » | Un état terminal le reste |
| CE-06 | Une transition réservée à une permission qu'aucun module ne déclare | Publier | Refusé : « La permission « inconnue.permission » n'est déclarée par aucun module. » | Une transition s'exerce sous une permission réelle |
| CE-07 | État initial de nature « En cours » | Publier | Refusé : « L'état initial est de nature « A_FAIRE ». » | Le code lit la nature initiale |
| CE-08 | Deux états au code « EN_COURS » | Publier | Refusé : « Deux états portent le code « EN_COURS ». » | Un code désigne un seul état |
| CE-09 | Version 2 publiée | Demander « Annuler » depuis « Faite » | Refusé : « « ANNULER » n'est pas possible depuis « Faite ». » | Une version publiée décide des gestes offerts |
