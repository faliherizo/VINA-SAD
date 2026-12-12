# Cas d'essai — US-643 : activation du compte du portail par l'usager ou son proche (application)

- **Exigence** : Devis 18.13 et 16.18 — l'usager, ou le proche invité, ouvre lui-même son compte au portail par le
  lien reçu, le code de remise et sa date de naissance; aucun compte d'usager ne s'ouvre à l'écran d'administration
  (ADR-0244).
- **Objets essayés** : `ActiverLeCompteDuPortail`, `OuvrirLeCompteInvite`, `SecondFacteurImposeALActivation`, sur le
  banc `PortailDeLUsagerDEssai` (doubles en mémoire, horloge réglable, unité de travail directe).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/activation-du-compte-du-portail.feature`.
- **Principe** : un seul refus, indifférencié, pour tout écart (jeton inconnu, code faux, date fausse, invitation
  échue, révoquée ou consommée); cinq essais faux révoquent l'invitation; le compte s'ouvre dans l'établissement de
  l'invitation sous un identifiant attribué, non nominatif; le second facteur est proposé, ou imposé par le paramètre
  `secondFacteurDeLUsager` (DYN-05) et toujours sur demande de l'usager (US-650), et la connexion le relit.
- **Bout en bout** : voie HTTP publique sur PostgreSQL et SQL Server (`ActivationSurPostgresTest`,
  `ActivationSurSqlServerTest`); dépôt (`InvitationsAuPortailDeLUsagerSur*Test`, essai `activation`); frein par
  adresse et par jeton (`ReglesDAuthentificationSurPostgresTest`); écran par Karma (`activation.spec.ts`) et e2e
  (EF-3.2-10).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rita est invitée au portail | Elle active avec le bon code et sa date de naissance | Compte d'usager ouvert sous un identifiant attribué, rôle usager, invitation consommée, second facteur proposé | Ouverture par l'usager seul |
| CE-02 | Rita est invitée | Elle saisit un code faux, puis une date fausse, puis un jeton inconnu | Le même refus chaque fois, qui ne dit pas quel élément est faux | Refus indifférencié |
| CE-03 | Rita est invitée | Cinq essais faux | L'invitation est révoquée; le bon code ne l'ouvre plus | Révocation après cinq essais |
| CE-04 | L'invitation de Rita est échue, ou consommée | Elle active avec le bon code | Le même refus | Invitation close refusée |
| CE-05 | L'établissement impose le second facteur à l'usager | Rita active son compte | Second facteur imposé, et exigé à la connexion | Paramètre DYN-05 `secondFacteurDeLUsager` |
| CE-06 | Hélène Côté est invitée comme proche de Rita | Elle active avec la date de naissance de Rita | Compte de proche ouvert, lié au dossier par consentement | Liaison du proche à l'activation |
| CE-07 | Rita est invitée | Elle choisit un mot de passe trop court | Refus de la politique; l'invitation reste active et l'essai n'est pas compté | Politique des mots de passe |
