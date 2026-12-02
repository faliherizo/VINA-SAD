# Cas d'essai — US-573 : mes brouillons à terminer, tous usagers confondus (application)

- **Exigence** : Devis 4.5 (saisie progressive, brouillon repris plus tard, prévention de la perte de données) et
  5.6/5.7 (accueil de la journée); maquette de la refonte, écran E01, question Q-E01-1 : « Ajouter une lecture
  « mes brouillons » côté API ». ADR-0181, note 6.
- **Objet essayé** : `LireMesBrouillons.lire` (couche application), annoté `@Journalise(CONSULTER_MES_BROUILLONS)`,
  sur le port de lecture `LectureDesBrouillonsATerminer` (DTO `BrouillonATerminer`, jamais l'entité d'un autre
  module); sur double (`LireMesBrouillonsTest`) et sur PostgreSQL réel, journal et portée d'équipe compris
  (`MesBrouillonsSurPostgresTest`, adaptateur `BrouillonsATerminerJdbc`).
- **Point d'entrée** : `GET /api/interventions/brouillons/miens` → `[{ identifiant, nature, usager, nomDeLUsager,
  libelle?, modifieA }]`, les plus récents d'abord, 50 au plus.
- **Fonctionnalité** : à écrire en Gherkin à la passe des scénarios BDD, sous
  `src/bdd/resources/bdd/application/intervention/mes-brouillons.feature`, à partir de ce tableau.

Situation commune : l'intervenante fictive « inf.tremblay » de l'établissement SQ-CN a laissé un brouillon de note
chez l'usagère fictive « Tremblay, Louise » et une saisie du formulaire « Évaluation des chutes » chez « Roy, Marc ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rôle intervenant à SQ-CN | Lire mes brouillons | la saisie de Marc (la plus récente), puis la note de Louise, chacune avec le nom de l'usager | Notes et formulaires mêlés, du plus récemment enregistré au plus ancien |
| CE-02 | Une collègue a un brouillon chez Louise | Lire mes brouillons | le brouillon de la collègue n'y est pas | Un brouillon n'est lu que par son auteur |
| CE-03 | Un brouillon supprimé, une saisie abandonnée | Lire mes brouillons | ni l'un ni l'autre | Seuls les brouillons en cours sont à terminer |
| CE-04 | La même personne, en session dans un autre établissement | Lire mes brouillons | liste vide | Cloisonnement par établissement |
| CE-05 | Rôle personnalisé portant seulement `dossier-sante.dossier.consigner` | Lire mes brouillons | les notes seulement | Chaque nature suit sa permission |
| CE-06 | Rôle personnalisé portant seulement `questionnaires.formulaires.remplir` | Lire mes brouillons | les formulaires seulement | Idem |
| CE-07 | Rôle administration, sans aucune des deux permissions | Lire mes brouillons | Accès refusé (403) | Refus par défaut |
| CE-08 | Consignation limitée à l'équipe; Louise confiée à une équipe de la personne, Marc à une autre, un troisième usager sans épisode ouvert | Lire mes brouillons | le brouillon de Louise seulement | Un brouillon d'un usager qu'on ne voit plus n'apparaît pas (portée d'équipe en clause de requête) |
| CE-09 | Plus de 50 brouillons en cours | Lire mes brouillons | les 50 plus récents | Une carte d'accueil, non une archive |
| CE-10 | Lecture réussie (CE-01) puis refusée (CE-07) | Lecture du journal d'utilisation | une entrée `CONSULTER_MES_BROUILLONS` réussie sous « inf.tremblay », une non réussie sous l'administration | La lecture est journalisée, tentatives comprises |
