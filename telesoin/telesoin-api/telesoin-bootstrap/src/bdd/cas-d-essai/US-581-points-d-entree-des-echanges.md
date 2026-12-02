# Cas d'essai — US-581 : points d'entrée des échanges entre intervenants et avec les partenaires (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 10.1 (communications protégées, limitées aux destinataires autorisés), 8.4 et 8.6, précisés par
  l'addenda 1 — **Q35** : les communications sécurisées entre intervenants, et entre intervenants et partenaires,
  doivent être soutenues; Teams n'est pas imposé. Sécurité : refus par défaut, fil hors de portée introuvable,
  partenaire limité au groupe où l'établissement l'invite, cloisonnement des établissements, journal sans le texte.
- **Objet essayé** : `GET /api/echanges`, `GET /api/echanges/annuaire`, `POST /api/echanges/groupes`,
  `POST /api/echanges/a-deux`, `GET /api/echanges/fils/{fil}`, `POST …/messages`, `POST …/messages/avec-pieces`,
  `PUT …/messages/{message}`, `POST …/messages/{message}/suppression`, `POST …/messages/{message}/reactions`,
  `GET …/pieces/{piece}/contenu`, `POST …/participants`, `POST …/appels`, `POST …/appels/{appel}/entree`,
  `GET /api/echanges/appels/entrants` (`EchangesController`), ADR-0182, dans l'application démarrée sur PostgreSQL.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/communication/points-d-entree-des-echanges.feature`.
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : un établissement neuf, tous modules actifs; l'équipe « SAD Est » (Mme Gagnon,
  M. Roy); Mme Tiers, intervenante d'aucune équipe; le pilotage; l'« EÉSAD de la Côte » (Julie rattachée) et l'« Autre
  EÉSAD » (Paul rattaché) au répertoire. Ni antivirus ni service de clés ne sont branchés dans ce profil : le dépôt
  d'une pièce admise, son chiffrement, sa lecture et le refus d'une pièce infectée sont éprouvés par
  `EchangesApplicationTest` (antivirus simulé, chiffrement réel en mémoire); l'antivirus réel l'est par
  `PiecesJointesAvecClamAvSurPostgresTest`, sur le même contrôle.

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `GET /api/echanges` par Mme Gagnon; par le parc | 200, « SAD Est »; 403 | Groupe d'équipe sans double saisie; refus par défaut |
| CE-02 | — | `POST /api/echanges/groupes` par le pilotage; par Mme Gagnon; corps mal formé | 201; 403; 400 | Un responsable crée un groupe transverse |
| CE-03 | Le groupe « Comité des plaies » (pilotage, Mme Gagnon) | `GET …/fils/{groupe}` par Mme Tiers; `GET …/fils/{inconnu}`; par l'intervenante d'un autre établissement | 404, 404, 404 | Un fil où l'on ne participe pas est introuvable |
| CE-04 | Idem | Mme Gagnon écrit, puis le pilotage relit le fil | 201; 200, le texte | Écrire au fil |
| CE-05 | Mme Tiers invitée au groupe | Le pilotage répond en privé à Mme Gagnon; Mme Tiers relit, puis Mme Gagnon | 201; 200 sans le texte privé | Réponse privée : l'adresse voyage avec le message |
| CE-06 | Julie invitée au groupe | Julie : `GET /api/echanges`, `GET …/fils/{groupe}`, `GET …/fils/{equipe}`, `POST /api/echanges/a-deux`; Paul : `GET …/fils/{groupe}` | 200 « Comité des plaies »; 200; 404; 403; 404 | Partenaire limité à son groupe |
| CE-07 | — | `POST …/messages/avec-pieces` : un fichier exécutable par Mme Gagnon; un PDF par Mme Tiers, hors du groupe | 422 « Format de fichier non reconnu »; 404, aucune pièce inscrite | Pièce reconnue au contenu, refusée avant toute écriture |
| CE-08 | Mme Gagnon a écrit | Le pilotage modifie (`PUT`); Mme Gagnon réagit « merci »; le pilotage, modérateur, supprime | 422; 200 « merci »; 200, `supprime` vrai | Seul l'auteur modifie; réactions fermées; suppression qui garde la place |
| CE-09 | — | M. Roy ouvre un fil à deux avec Mme Gagnon, deux fois | 201, puis 200 sur le même fil | Fil à deux unique |
| CE-10 | — | Mme Gagnon appelle depuis le groupe d'équipe; M. Roy relève ses appels entrants et entre | 201 « echange- »; 200 l'appel; 200 « EN_COURS » | Appel de fil sous un jeton court |
| CE-11 | Mme Gagnon a écrit « Texte confidentiel » | Lecture du journal | `ENVOYER_UN_ECHANGE` par Mme Gagnon, précisé par le fil, sans le texte | Journal de chaque geste, jamais le texte |
