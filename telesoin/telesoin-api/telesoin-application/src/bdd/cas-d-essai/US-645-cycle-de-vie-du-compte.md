# Cas d'essai — US-645 : cycle de vie du compte de l'usager (application)

- **Exigence** : Devis 18.3 et 18.13 — le compte de l'usager se réémet, se reprend après un mot de passe oublié, voit
  son second facteur réinitialisé après vérification d'identité, est suspendu à la fin du suivi et au décès, et
  réactivé à la réinscription; chaque acte est journalisé (ADR-0244, avenant US-645; étude `compte-de-l-usager.md`).
- **Objets essayés** : `InviterAuPortail.reemettreALUsager`, `ActiverLeCompteDuPortail` et
  `ReprendreLeCompteParLInvitation`, `ReinitialiserLeSecondFacteurDeLUsager`, `SuspendreLeCompteDeLUsager`,
  `TraiterLaFinDesSuivis`, `AccorderLAccesDeLaDemande` (réémission par la demande d'accès), sur le banc
  `PortailDeLUsagerDEssai` et `DemandesDAccesDEssai`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/cycle-de-vie-du-compte.feature`.
- **Principe** : réémettre révoque l'invitation active de l'usager une fois la nouvelle remise; l'activation d'une
  invitation réémise **reprend** le compte existant (même identifiant, nouveau mot de passe, déverrouillé, second
  facteur conservé). Le « mot de passe oublié » passe par la demande d'accès d'US-650 — même accusé, même délai, que
  le compte existe ou non (US-648) — et la réémission n'y part d'office que si l'établissement l'a ouverte en
  libre-service (DYN-05, désactivée par défaut). Le second facteur se réinitialise après vérification en personne ou
  par les questions de récupération. Le compte est suspendu au bout du délai qui suit la clôture du dernier épisode
  (DYN-05, 30 jours), réactivé à la réinscription; le décès le suspend sur-le-champ et révoque les invitations actives.
- **Bout en bout** : voie HTTP sur PostgreSQL et SQL Server (`CycleDeVieDuCompteSurPostgresTest`,
  `CycleDeVieDuCompteSurSqlServerTest`); écrans par Karma (`compte-du-portail.spec.ts`, `connexion.spec.ts`,
  `demande-d-acces.spec.ts`) et e2e (`cycle-de-vie-du-compte.spec.ts`).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rita a une invitation active | L'infirmière réémet l'invitation | La précédente est révoquée par l'infirmière, la nouvelle est active | La réémission révoque la précédente |
| CE-02 | Rita a un compte; l'infirmière réémet son invitation | Rita active la nouvelle invitation avec un nouveau mot de passe | Le même identifiant de connexion; le nouveau mot de passe est retenu | Reprise du compte, pas de second compte |
| CE-03 | Rita a un compte; libre-service désactivé (défaut) | Rita demande l'accès (« mot de passe oublié »); l'examen passe | Aucun envoi d'office; la demande attend; acceptée par l'infirmière, un lien part au courriel de la fiche | Le libre-service est un choix de l'établissement |
| CE-04 | Rita a un second facteur | L'infirmière réinitialise après vérification en personne, pièce attestée | Le second facteur est retiré | Vérification en personne |
| CE-05 | Rita a un second facteur et ses questions | L'infirmière réinitialise avec une réponse fausse | Refus « identité non vérifiée »; le second facteur reste | Vérification par questions |
| CE-06 | Le dernier épisode de Rita est clos depuis 30 jours | Le traitement de la fin des suivis passe; puis Rita est réinscrite et il repasse | Compte suspendu (FIN_DU_SUIVI); puis réactivé | Délai DYN-05, réactivation à la réinscription |
| CE-07 | Rita a un compte et une invitation active | Le décès de Rita est signalé | Compte suspendu (DECES), invitation révoquée; une réémission est refusée | Suspension immédiate au décès |
