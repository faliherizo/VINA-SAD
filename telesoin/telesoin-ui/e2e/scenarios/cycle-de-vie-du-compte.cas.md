# Cas e2e — Cycle de vie du compte de l'usager (US-645)

- **Exigence** : critères 18.3 et 18.13 du devis; ADR-0244 (avenant US-645) — réémission de l'invitation (la
  précédente est révoquée), « mot de passe oublié » par réémission, second facteur réinitialisé seulement après une
  vérification de l'identité en personne ou par les questions de récupération, suspension à la fin du suivi et au
  décès, actes journalisés.
- **Écrans** : la carte « Accès au portail » de la fiche (`/usagers/{id}/fiche`, intervenante), et `/mot-de-passe-oublie`
  (public, sans session), atteint depuis `/connexion`.
- **Données** : `e2e/donnees/cycle-de-vie-du-compte.json` — un compte actif avec second facteur et questions, son
  invitation consommée, une suspension au décès, les énoncés et les réponses, le refus « identité non vérifiée ».
  Côté serveur, la révocation de l'invitation précédente, le mot de passe remplacé à l'activation, la suspension après
  le délai paramétré, la réactivation à la réinscription, la suspension au décès et le journal sont éprouvés par les
  essais unitaires, les scénarios BDD `US-645-*` et les contrats PostgreSQL et SQL Server. La réponse du formulaire
  public est celle de la demande d'accès (US-650) : identique, qu'un compte existe ou non.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence (320 à 1680 px, dont 360, 390, 768,
  1280 et 1680), aucun débordement ni recouvrement; cibles d'au moins 24 px pour le personnel, 44 px à l'écran public.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CV-1 | Compte actif, invitation consommée | Ouvrir la fiche | Section « Compte de l'usager » : identifiant `u7kq-3mpx-9w`, « Actif », second facteur « Configuré »; « Inviter au portail » n'est pas offert; « Réémettre l'invitation » et « Réinitialiser le second facteur » le sont |
| CV-2 | Même compte | « Réémettre l'invitation », remise à l'écran, « Réémettre » | `POST …/portail/invitations/reemission` avec la remise choisie; le code `K7MQ 3PXW` montré une fois; annonce « Invitation émise… » |
| CV-3 | Même compte | « Réinitialiser le second facteur », « En personne », « Réinitialiser » sans attestation, puis avec | D'abord « Attestez la vérification de la pièce d'identité. » en alerte, rien n'est envoyé; puis `POST …/compte/second-facteur/reinitialisation` `{EN_PERSONNE, pieceVerifiee: true, reponses: null}`; annonce « Second facteur réinitialisé… » |
| CV-4 | Même compte | « Par les questions de récupération », réponses fausses, puis justes | Les deux énoncés lus (`GET …/compte/questions`) et un champ chacun; le refus « Identité non vérifiée » est dit; avec les bonnes réponses, `{QUESTIONS_VERIFIEES, reponses}` part et la réinitialisation s'annonce |
| CV-5 | Compte suspendu au décès | Ouvrir la fiche | « Suspendu », « Suspendu depuis le … : décès signalé » et l'explication; aucun geste offert |
| CV-6 | Écran de connexion | « Mot de passe oublié? » | `/mot-de-passe-oublie`, titre « Mot de passe oublié », l'avis sur le second facteur; envoi par `POST /api/demandes-d-acces`; « Demande reçue » et la réponse neutre; en anglais, « Forgot your password » |
