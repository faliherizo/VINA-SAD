# Cas d'essai — US-457 : billetterie du soutien (application)

- **Exigences** : Devis 14.1 — « prise en charge dans un délai maximal de deux (2) heures ouvrables »; « un mécanisme
  permettant à l'ORGANISME PUBLIC de consigner une demande, d'obtenir un numéro de référence et d'en suivre le statut
  jusqu'à sa fermeture »; 14.2 — prise en charge, suivi et résolution des incidents, priorités et délais du Contrat;
  13.8 — « délais de prise en charge et de rétablissement » au rapport opérationnel; Contrat 10.19.01 à 10.19.05.
- **Décision** : [ADR-0105](../../../../../docs/XX977349-261102/analyse/05_gouvernance/adr/ADR-0105-billetterie-du-soutien.md).
- **Objets essayés** : `DemanderDuSoutien`, `TraiterLesDemandesDeSoutien`, `ConsulterLeRapportDuSoutien`,
  `OuvrirLesDemandesDesIncidents` (paquet `application.billetterie`), avec `RecevoirLesAlertes`, sur le double
  `BilletterieEnMemoire`, soumis au même contrat que la billetterie JPA (`ContratDeLaBilletterie`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/billetterie/billetterie-du-soutien.feature`.
- **Règles** : heures de soutien 8 h à 17 h, jours ouvrables (Devis 14.1); cibles du Contrat 10.19.03 réglées dans
  `application.yml` (`telesoin.billetterie`).
- **Autres preuves** : `BilletDeSoutienTest`, `DelaisDuSoutienTest` (domaine), `BilletterieApplicationTest`,
  `BilletterieEnMemoireContratTest`, `BilletterieJpaSurPostgresTest` et `BilletterieJpaSurSqlServerTest` (même
  contrat, en mémoire, sur PostgreSQL et sur SQL Server, ouvertures simultanées comprises; ADR-0258),
  `ReglesDuSoutienParametreesTest`, `BilletterieControllersTest`, BDD des points d'entrée (US-457), Karma et
  Playwright `billetterie-du-soutien`.

| Cas | Situation | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucune demande en 2026 | Une intervenante ouvre une demande le mardi 24 novembre à 16 h 30 | Numéro `SOU-2026-000001`, état « ouvert », prise en charge attendue le mercredi à 9 h 30 | Numéro de référence; 2 h ouvrables (Devis 14.1) |
| CE-02 | CE-01 | Une seconde demande est ouverte | Numéro `SOU-2026-000002` | Séquence par année |
| CE-03 | Une demande ouverte à 9 h | Le soutien la qualifie P1 à 9 h 05 et la prend en charge à 9 h 20 | Prise en charge « respectée » (échéance 9 h 30), délai réel 20 min; résolution attendue à 12 h 20 | Contrat 10.19.03 et 10.19.05 |
| CE-04 | CE-03 | Le soutien la résout à 13 h | Résolution « dépassée » | Délai de résolution P1 de 3 h |
| CE-05 | Une demande prise en charge | Le soutien écrit une note interne, puis un commentaire public | Le demandeur lit le commentaire, jamais la note | Notes internes du soutien |
| CE-06 | Une demande résolue | Le demandeur la rouvre avec un motif | État « pris en charge »; la résolution n'est plus en vigueur | Réouverture |
| CE-07 | Une demande résolue | Le demandeur la ferme | État « fermé »; elle ne reçoit plus de commentaire | Fermeture avec l'accord du demandeur |
| CE-08 | Aucune demande | La supervision annonce une alerte P1 déclenchée, puis la répète | Une seule demande, sans établissement, catégorie « incident », priorité P1 | Lien avec la supervision (ADR-0100) |
| CE-09 | CE-08 | La supervision annonce la résolution de l'alerte | Le rétablissement est noté sur la demande, qui reste au soutien | Résolution reflétée |
| CE-10 | Aucune demande | La supervision annonce une alerte P3 | Aucune demande | Seules P1 et P2 ouvrent une demande |
| CE-11 | Les demandes de CE-03 et une demande non qualifiée | Le rapport de novembre est lu | 2 demandes; prise en charge : 1 respectée, 1 en cours; P3 et P4 sans cible si non fixées | Rapport 13.8 |
| CE-12 | Une demande d'une intervenante | Un pilote d'un autre service la cherche; un compte d'administration lit la file du soutien | Introuvable; refus | Cloisonnement des demandes; file réservée au soutien |
