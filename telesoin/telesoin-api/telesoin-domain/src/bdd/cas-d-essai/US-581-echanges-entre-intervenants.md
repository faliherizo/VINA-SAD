# Cas d'essai — US-581 : échanges sécurisés entre intervenants et avec les partenaires (domaine)

- **Exigence** : Devis 10.1 (« les communications contenant des renseignements personnels sont protégées et limitées
  aux destinataires autorisés »), 8.4 et 8.6, précisés par l'addenda 1 — **Q35** : les communications sécurisées entre
  intervenants, et entre intervenants et partenaires, doivent être soutenues; Teams n'est pas imposé.
- **Objet essayé** : `Fil`, `Participation`, `Adresse`, `MessageDEchange`, `Reaction`, `LectureDesEchanges`,
  `AppelDeFil` (ADR-0182; transposés du module de communication de VINA Urgences-Santé, ADR 0072).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/communication/echanges-entre-intervenants.feature`.
- **Situation de départ commune** : le comité « Plaies complexes », créé à 9 h par Mme Gagnon (modératrice); M. Roy y
  entre à 9 h 10. Les instants sont donnés en minutes après 9 h, le 10 mars 2027.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Mme Gagnon écrit à 9 h 05 et à 9 h 20 | M. Roy lit le fil | Il lit le message de 9 h 20 seulement | On ne lit que ce qui a été écrit pendant qu'on participait |
| CE-02 | M. Roy et Mme Tiers membres | Mme Gagnon répond en privé à M. Roy | M. Roy le lit, Mme Tiers non | Réponse privée : l'adresse voyage avec le message |
| CE-03 | — | M. Roy répond en privé à une personne hors du fil | Refus : « Une réponse privée s'adresse à une personne qui participe au fil. » | Adresse jugée avant l'envoi |
| CE-04 | M. Roy a écrit « Visite à 10 h » | Il le corrige en « Visite à 11 h » | Le texte en vigueur est le second, les deux versions restent | Modification par l'auteur, versions gardées |
| CE-05 | Idem | Mme Gagnon tente de le modifier | Refus : « Seul l'auteur modifie son message. » | Seul l'auteur modifie |
| CE-06 | Idem | Mme Gagnon, modératrice, le supprime | Le message garde sa place, « supprimé par » Mme Gagnon; il ne compte plus parmi les non-lus | Suppression qui garde la place |
| CE-07 | Mme Gagnon a écrit; M. Roy et Mme Tiers membres | M. Roy a reçu, Mme Tiers a lu | Acheminement : 2 destinataires, 2 reçus, 1 lu | Accusés reçu et lu |
| CE-08 | — | Réagir « coeur » | Refus : « Réaction inconnue : choisissez parmi pouce, fait, merci, regarde. » | Réactions fermées |
| CE-09 | M. Roy membre | M. Roy invite Mme Tiers | Refus : « Seul un modérateur du groupe en tient la liste. » | Gestion réservée aux modérateurs |
| CE-10 | — | Mme Gagnon invite un partenaire comme modérateur | Refus : « Un partenaire participe à un groupe, il ne le modère pas. » | Partenaire admis comme membre seulement |
| CE-11 | Mme Gagnon seule modératrice | Elle quitte le groupe | Refus : « Le dernier modérateur ne quitte pas le groupe : nommez-en un autre d'abord. » | Un groupe garde un modérateur |
| CE-12 | Un fil à deux Roy–Gagnon, actif | On cherche le fil à deux entre eux; puis il est archivé | Le même fil; puis aucun (un nouveau naîtra) | Fil à deux unique; archivé, il ne se rouvre pas |
| CE-13 | Mme Gagnon lance un appel à 9 h 20 | M. Roy le rejoint à 9 h 21, puis tous deux partent à 9 h 31 | Terminé, 10 minutes parlées | Le dernier qui part termine |
| CE-14 | Mme Gagnon lance un appel à 9 h 20 | Personne ne répond; on constate à 9 h 22 | Manqué | Sonnerie expirée, instant passé en paramètre |
| CE-15 | Le groupe d'équipe « SAD Est » | L'équipe compte M. Roy et Mme Gagnon | Tous deux participent, sans double saisie | Membres lus de l'organisation |
