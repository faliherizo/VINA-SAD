# Cas d'essai — US-570 : NAM masqué par défaut, geste « Afficher le NAM » journalisé (application)

- **Exigence** : Devis 3.2 (fiche : identifiants de l'usager) et 3.4 (traçabilité des consultations); maquette de la
  refonte, écran E05, question Q-E05-2 tranchée au document de validation : « Masqué par défaut, geste « Afficher le
  NAM » journalisé ». ADR-0181, note 3.
- **Objet essayé** : `AfficherLeNam.afficher` (couche application), annoté `@Journalise(CONSULTER_LE_NAM_D_UN_USAGER)`;
  sur doubles en mémoire (`AfficherLeNamTest`) et sur PostgreSQL réel, journal compris
  (`AffichageDuNamSurPostgresTest`).
- **Point d'entrée** : `POST /api/registre-usagers/{identifiant}/fiche/affichage-du-nam` → `{ nam, namFormate }`.
- **Fonctionnalité** : à écrire en Gherkin à la passe des scénarios BDD, sous
  `src/bdd/resources/bdd/application/usager/affichage-du-nam.feature`, à partir de ce tableau.

Situation commune : l'usagère fictive « Tremblay, Louise », NAM `TREL48031212`, inscrite à l'établissement SQ-CN;
l'intervenante « inf.tremblay » lit sa fiche, où le NAM se lit masqué « TREL •••• 1212 ».

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rôle intervenant, inscription ou pilotage à SQ-CN | « Afficher le NAM » | `TREL48031212` et `TREL-4803-1212` rendus | Même permission que la fiche (`usager.fiches.consulter`) : le geste n'ouvre aucun droit nouveau |
| CE-02 | Rôle personnalisé portant seulement `usager.fiches.consulter` | « Afficher le NAM » | NAM rendu | La permission décide, non le rôle de départ |
| CE-03 | Rôle administration, sans la permission de la fiche | « Afficher le NAM » | Accès refusé (403) | Refus par défaut |
| CE-04 | Intervenante d'un autre établissement | « Afficher le NAM » de Louise | Introuvable (404), « Aucune fiche pour cet usager. » | Cloisonnement : l'usager d'autrui est inconnu |
| CE-05 | Geste réussi (CE-01) | Lecture du journal d'utilisation | une entrée `CONSULTER_LE_NAM_D_UN_USAGER`, auteur, usager, réussie; aucune colonne ne contient le NAM | Le geste est tracé, le NAM n'est pas recopié au journal |
| CE-06 | Geste refusé (CE-03, CE-04) | Lecture du journal d'utilisation | une entrée non réussie par tentative, sous son auteur | Les tentatives refusées sont tracées aussi |
| CE-07 | Dossier de Louise archivé (lecture seule, ADR-0092) | « Afficher le NAM » | NAM rendu | Acte de lecture (`CONSULTER_…`), admis sur un dossier archivé |
| CE-08 | NAM affiché à l'écran | « Masquer le NAM », puis passage à un autre usager | NAM masqué; aucune demande au serveur | Masquer ne demande rien; l'affichage ne survit pas au changement d'usager (essai Karma `nam-de-la-fiche.spec.ts`) |
