# Cas d'essai — US-421 (lot D4) : points d'entrée des brouillons de notes et des gabarits ciblés

- **Exigences** : Devis 4.5 (saisie progressive avec brouillon, reprise ultérieure, prévention de la perte) et
  4.9 (gabarits de notes configurables selon la profession, le rôle, le service, le programme, le territoire et
  le contexte d'intervention).
- **Objet essayé** : `GET|POST /api/interventions/usagers/{usager}/brouillons`,
  `GET|PUT|DELETE /api/interventions/usagers/{usager}/brouillons/{brouillon}`,
  `POST /api/interventions/usagers/{usager}/brouillons/{brouillon}/inscription`,
  `GET /api/interventions/usagers/{usager}/gabarits`, `GET /api/interventions/gabarits`,
  `PUT /api/interventions/gabarits/{code}` (ADR-0057).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/intervention/notes-progressives.feature`.

Chaque scénario crée son établissement, une infirmière, une travailleuse sociale et un usager suivi.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | L'infirmière ouvre un brouillon | 201, statut « EN_COURS » | Ouverture |
| CE-02 | Brouillon ouvert | L'infirmière enregistre un texte | 200, texte relu | Enregistrement au serveur |
| CE-03 | Brouillon enregistré | L'infirmière liste ses brouillons | 200, un brouillon | Reprise ultérieure |
| CE-04 | Brouillon de l'infirmière | La travailleuse sociale le lit | 404 | Jamais visible des autres |
| CE-05 | Brouillon ouvert | L'infirmière enregistre 4 001 caractères | 400 | Bornes vérifiées à la frontière |
| CE-06 | Brouillon au texte seul | L'infirmière l'inscrit | 422, nommant ce qui manque | Inscription d'une note complète seulement |
| CE-07 | Brouillon complet | L'infirmière l'inscrit | 201; la note figure au dossier; plus de brouillon | Inscription explicite, en note définitive |
| CE-08 | Brouillon ouvert | L'infirmière le supprime | 204; plus de brouillon | Suppression par son auteur |
| CE-09 | — | Le pilotage ouvre un brouillon | 403 | Permission de consigner |
| CE-10 | — | Le pilotage définit un gabarit | 200, version 1 | Configuration des outils cliniques |
| CE-11 | — | L'infirmière définit un gabarit | 403 | Refus par défaut |
| CE-12 | — | Le pilotage définit un gabarit ciblé sur une profession inconnue | 422 | Codes de ciblage vérifiés |
| CE-13 | — | Le pilotage définit un gabarit sans libellé | 400 | Validation à la frontière |
| CE-14 | Gabarit « DOMICILE » ciblé sur le contexte « DOMICILE » et gabarit « LIBRE » | L'infirmière demande les gabarits, sans contexte puis en contexte « DOMICILE » | « LIBRE » seul, puis les deux | Ciblage par contexte d'intervention |
| CE-15 | Gabarit « DOMICILE » | L'infirmière ouvre un brouillon depuis lui, en contexte « DOMICILE » | 201, texte du gabarit | Le gabarit amorce le brouillon |
| CE-16 | Gabarit « DOMICILE » | Le pilotage liste les gabarits | 200, « DOMICILE » y figure | Lecture de la configuration |
