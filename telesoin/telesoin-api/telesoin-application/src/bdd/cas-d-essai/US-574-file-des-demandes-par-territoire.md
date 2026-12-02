# Cas d'essai — US-574 : file des demandes filtrée par territoire (application)

- **Exigence** : Devis 2.1 (file de travail filtrable); maquette de la refonte, écran E02, question Q-E02-1 tranchée
  au document de validation : « Filtre « Territoire » absent de `GET /api/demandes` — ajouter le paramètre
  `territoire` ». ADR-0181, note 7.
- **Objet essayé** : `ConsulterLesDemandes.file(contexte, FiltreDeLaFile, Pagination)` (couche application), annoté
  `@Journalise(CONSULTER_LA_FILE_DES_DEMANDES)`; critère du domaine `DepotDemandes.Critere` (territoire normalisé);
  sur doubles en mémoire (`DemandesDeServicesApplicationTest.File.territoire`, `HistoriqueEtOrientationTest`) et sur
  PostgreSQL réel (`DemandesDeServicesSurPostgresTest.fileParTerritoire`).
- **Point d'entrée** : `GET /api/demandes?categorie=&service=&territoire=&page=&taille=` — seul ajout d'API de la
  story : le paramètre de lecture `territoire`, facultatif, sur le point d'entrée existant de la file.
- **Fonctionnalité** : à écrire en Gherkin à la passe des scénarios BDD, sous
  `src/bdd/resources/bdd/application/demande/file-par-territoire.feature`, à partir de ce tableau.

Situation commune : l'établissement fictif SQ-CN déclare les territoires `GASPE` (« RLS de La Côte-de-Gaspé »,
actif) et `ROCHER` (« RLS du Rocher-Percé », désactivé); deux demandes de « Tremblay, Louise » sont ouvertes, l'une
rattachée à `GASPE`, l'autre sans territoire. La coordination (pilotage) lit la file.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Situation commune | File, territoire « GASPE » | La seule demande de `GASPE` | Filtre en base, dans la portée de la personne (la pagination ne ment pas) |
| CE-02 | Situation commune | File, territoire «  gaspe  » | Même résultat que CE-01 | Le code est lu sans blancs, en majuscules, comme à la réception |
| CE-03 | Situation commune | File, territoire « ROCHER » | Aucune demande, sans refus | Un territoire désactivé reste un filtre permis (demandes reçues avant sa désactivation) |
| CE-04 | Situation commune | File, territoire vide ou blanc | Les deux demandes | Sans territoire choisi, tous les territoires |
| CE-05 | Situation commune | File, territoire « LUNE » | Refus 422, clé `refus.application.demande.territoire-de-la-file-inconnu`, « Territoire inconnu de l'établissement : « LUNE »… » | Un code inconnu est refusé plutôt que de rendre une file vide qui dirait « aucune demande » |
| CE-06 | Intervenante d'un autre établissement | File, territoire « GASPE » | Refus 422 | Cloisonnement : le territoire d'autrui est inconnu |
| CE-07 | Situation commune | File, territoire « x' or '1'='1 » | Refus 422, aucune ligne lue | Requête paramétrée; le code n'entre jamais dans le texte SQL |
| CE-08 | Équipe Sud (portée d'équipe) | File, territoire « GASPE » | Seules les demandes de son équipe et de `GASPE` | Le filtre s'ajoute à la portée, il ne l'élargit pas |
| CE-09 | Situation commune | Compteurs de la file | Comptent toutes les demandes de la portée, territoire ignoré | Les compteurs restent ceux de la portée, comme pour le filtre par service (ADR-0181, note 7) |
