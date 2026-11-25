# Cas d'essai — US-457 : points d'entrée de la billetterie du soutien

- **Exigences** : Devis 14.1, 14.2 (consigner une demande, obtenir un numéro de référence, en suivre le statut
  jusqu'à la fermeture; prise en charge, suivi et résolution), 13.8 (délais de prise en charge et de rétablissement).
- **Décision** : ADR-0105. **Application démarrée, PostgreSQL réel** (profil `test-postgres`, MockMvc à travers les
  chaînes de sécurité; identité par les en-têtes du profil).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/billetterie/points-d-entree-de-la-billetterie.feature`.

| Cas | Point d'entrée | Situation | Résultat attendu |
|---|---|---|---|
| CE-01 | `POST /api/soutien/demandes`, `GET /api/soutien/demandes` | Une intervenante ouvre une demande | 201; numéro `SOU-AAAA-NNNNNN`, état `OUVERT`, échéance de prise en charge; la demande est dans sa liste |
| CE-02 | `POST /api/soutien/demandes` | Objet vide | 400 |
| CE-03 | `POST /api/soutien/demandes` | Un usager | 403 |
| CE-04 | `GET /api/soutien/demandes/{demande}` | Une intervenante d'un autre établissement | 404 |
| CE-05 | `GET /api/exploitation/billetterie`, `…/{demande}`, `…/qualification`, `…/prise-en-charge`, `…/commentaires`, `…/resolution`; `POST /api/soutien/demandes/{demande}/commentaires`, `…/reouverture`, `…/fermeture` | Le soutien traite la demande, la demandeuse commente, rouvre puis ferme | 200 à chaque geste; la demandeuse ne lit pas la note interne; état final `FERME`; la base compte l'historique |
| CE-06 | `POST /api/exploitation/billetterie/{demande}/fermeture` | Le soutien ferme une demande non résolue | 422 |
| CE-07 | `GET /api/exploitation/billetterie` | Un compte d'administration d'établissement | 403 |
| CE-08 | `POST /api/supervision/alertmanager`, puis `GET /api/exploitation/billetterie` | Alertmanager notifie une alerte P1, puis sa résolution | Une demande de la supervision pour l'alerte, priorité P1, sans établissement; le rétablissement y est noté |
| CE-09 | `GET /api/exploitation/billetterie/rapport` | Mois valide; mois malformé | 200 avec les cibles du Contrat en clair; 400 |
