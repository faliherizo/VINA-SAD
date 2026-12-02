# Cas d'essai — US-584 : proposer la continuité selon le seuil du type d'absence (application)

- **Exigence** : Devis 2.7 (continuité lors d'une absence, sans perte des tâches en cours), 5.5 (réassigner une
  intervention avec traçabilité), 5.11 (interventions touchées, historique), 5.12 (transfert en bloc sans perte).
  Intention : Urgences-santé 26-015-DO, addenda 7 Q7 et addenda 8 M-12 (seuil par code d'absence, période en cours
  exclue).
- **Objet essayé** : `ProposerLaContinuite`, `TransfererLaCharge` (transfert temporaire, `rendre`) — ADR-0186 —, sur
  les doubles en mémoire et les absences déclarées par `GererLesAbsences`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/planification/proposer-la-continuite-selon-le-seuil.feature`.
- **Situation de départ commune** : celle d'US-420 — aujourd'hui lundi 23 novembre 2026, 10 h à Toronto; une visite
  chez Louise mardi à 9 h assignée à inf.a, dans l'équipe SAD. Les types d'absence portent le seuil semé (5 jours).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | inf.a en maladie mardi seulement | Le pilotage lit les propositions d'inf.a | Une proposition : réaffectation à l'occurrence du mardi au mardi, seuil 5 | En deçà du seuil (5.5) |
| CE-02 | Seuil des vacances réglé à 3 jours; inf.a en vacances du mardi au vendredi | Lecture des propositions | Transfert temporaire du mardi au vendredi | Seuil propre au type, sans développement (DYN-03) |
| CE-03 | inf.a en maladie du vendredi 20 novembre au 4 décembre | Lecture des propositions | Aujourd'hui à l'occurrence; transfert du 24 novembre au 4 décembre | Période en cours exclue (M-12) |
| CE-04 | inf.a en maladie mardi | Une intervenante lit les propositions | Refus faute de droit | Refus par défaut |
| CE-05 | inf.a en maladie mardi | Lecture des propositions | La visite reste portée par inf.a | Une proposition n'agit pas |
| CE-06 | Une seconde visite mercredi, une tâche ouverte d'inf.a; transfert temporaire d'inf.a à inf.b pour mardi seulement | Exécution | La visite de mardi passe à inf.b, celle de mercredi reste à inf.a; la tâche passe; le rapport dit le dernier jour et 2 éléments | Transfert borné à l'absence, sans perte des tâches (5.12) |
| CE-07 | Une tâche transférée temporairement à inf.b pour mardi | Le pilotage rend le transfert | La tâche revient à inf.a; la visite de mardi reste à inf.b (un retiré ne revient pas sur une occurrence); le retour nomme le transfert rendu, qui se lit « rendu » | Retour sans perte (2.7) |
| CE-08 | Transfert temporaire déjà rendu | Second retour | Refus « déjà rendu » | Un retour, une fois |
| CE-09 | Transfert en bloc sans terme | Retour | Refus « temporaire » | Seul un transfert temporaire se rend |
