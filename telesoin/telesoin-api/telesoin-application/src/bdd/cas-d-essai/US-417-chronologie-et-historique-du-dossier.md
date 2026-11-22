# Cas d'essai — US-417 (lot B2) : chronologie unifiée et historique du dossier (application)

- **Exigences** : Devis 3.6 (vue chronologique des notes, filtres) et 3.4 (historique des modifications au
  dossier, auteur, date et heure); FONC-T01 (portée d'équipe); ADR-0031 (lecture journalisée).
- **Objet essayé** : `ConsulterLeDossierChronologique.chronologie`, `.historique`, et les sources
  `NotesAuDossier`, `FichesAuDossier`, `PlansAuDossier`, `DemandesAuDossier`, `InterventionsAuDossier`,
  `ConsentementsAuDossier`, `FicheAuDossier`, `SanteAuDossier` (ADR-0042), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/chronologie/chronologie-et-historique-du-dossier.feature`.

Instant fixe : le 20 novembre 2026, établissement au fuseau America/Toronto.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Un usager avec une note, une fiche de formulaire et une version de plan | Un intervenant lit la chronologie | Les trois, dans l'ordre des dates d'effet, rubriques offertes listées | Assemblage de sources, aucune copie |
| CE-02 | Une note consignée 26 h après l'intervention, puis rectifiée avec motif, et complétée d'un addenda | Lire la chronologie | La note signalée tardive et « rectifiée depuis », l'addenda dessous; la rectification liée à la note, son motif lisible | Liens et signalements des notes (4.6) |
| CE-03 | Une personne sans la permission des formulaires | Lire la chronologie | Les notes s'y trouvent, aucune fiche; la lecture n'est pas refusée | Permission de chaque source respectée |
| CE-04 | Le module « demandes » inactif pour l'établissement | Lire la chronologie | Aucune demande, et la rubrique n'est pas proposée en filtre | Un module inactif n'est pas lu |
| CE-05 | Une demande de l'équipe A et une de l'équipe B; la personne, à portée d'équipe, n'est membre que de A | Lire la chronologie | La seule demande de A | Portée d'équipe par source |
| CE-06 | Une intervention planifiée annulée avec motif | Un pilote lit la chronologie | L'occurrence signalée « annulée », motif sous elle | Annulation visible, non effacée |
| CE-07 | Un intervenant sans la permission de la chronologie | Lire la chronologie | Refus d'accès | Refus par défaut |
| CE-08 | Un usager d'un autre établissement | Lire la chronologie | Introuvable | Cloisonnement par établissement |
| CE-09 | Des éléments du 2 au 6 novembre | Filtrer du 3 au 5 novembre (jours de l'établissement) | Les éléments du 3, 4 et 5, minuit à l'heure de l'établissement | Période au calendrier de l'établissement (DYN-05) |
| CE-10 | Un code de rubrique inconnu | Lire la chronologie filtrée | Refus de validation | Filtre validé |
| CE-11 | Fiche usager révisée, note rectifiée, plan révisé, consentement révoqué | Lire l'historique | Chaque modification avec son auteur et son instant, la plus récente d'abord; la fiche champ par champ | Historique des modifications (3.4) |
| CE-12 | Le même historique | Le filtrer sur la rubrique « fiche de l'usager » | Les seules versions de la fiche | Filtres de l'historique |
| CE-13 | Toute lecture | Lire la chronologie, puis l'historique | Un acte journalisé chacun, l'usager nommé | Lecture journalisée (ADR-0031) |
| CE-14 | Une note consignée au titre du service « Soins infirmiers », une autre sans service | L'intervenante filtre la chronologie sur ce service | Le service est offert en filtre; seule la note de ce service est retenue, avec son service | Note rattachée à un service, filtre « service » (3.6) |
