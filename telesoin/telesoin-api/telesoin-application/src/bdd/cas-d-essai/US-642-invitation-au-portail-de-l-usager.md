# Cas d'essai — US-642 : invitation au portail de l'usager et liaison des proches (application)

- **Exigence** : Devis 18.13 et 16.18 — le personnel invite l'usager à ouvrir son compte au portail, et lie ou invite
  ses proches aidants; le compte de l'usager ne s'ouvre jamais à l'écran d'administration (ADR-0244).
- **Objets essayés** : `InviterAuPortail`, `RevoquerLInvitationAuPortail`, `ConsulterLePortailDeLUsager`,
  `LierUnProche`, `ConsentementAuPortailParFinalite`, sur le banc `PortailDeLUsagerDEssai` (doubles en mémoire,
  horloge réglable).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/invitation-au-portail-de-l-usager.feature`.
- **Principe** : refus par défaut; l'invitation ne garde que l'empreinte du jeton et du code; une seule invitation
  active par fiche; l'échéance suit le paramètre `dureeDeLInvitationAuPortailEnHeures` (72 h par défaut, DYN-05);
  aucun compte n'est ouvert ici (US-643).
- **Bout en bout** : dépôt sur PostgreSQL et SQL Server (`InvitationsAuPortailDeLUsagerSurPostgresTest`,
  `InvitationsAuPortailDeLUsagerSurSqlServerTest`); voie HTTP et refus par rôle et par établissement
  (`PortailDeLUsagerSurPostgresTest`, `PortailDeLUsagerSurSqlServerTest`); écran par Karma
  (`portail-de-l-usager.spec.ts`) et e2e (EF-3.2-8, EF-3.2-9).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Rita n'a rien déclaré à la finalité « portail » | L'infirmière l'invite | Refus « consignez son accord » | Consentement explicite au portail |
| CE-02 | Rita a accordé la finalité « portail » | L'infirmière l'invite | Invitation active, code de 8 signes, échéance à 72 h; ni le code ni le jeton ne sont gardés | Secrets rendus une fois, empreintes seules |
| CE-03 | Une invitation de Rita est active | L'infirmière l'invite de nouveau | Refus « révoquez-la »; après révocation, une nouvelle part | Une seule invitation active |
| CE-04 | L'établissement retient 24 h; une invitation de Rita est active | 25 heures passent | L'invitation est échue et une nouvelle peut partir | Échéance au paramètre DYN-05 |
| CE-05 | Rita a accordé le portail | Le pilotage, l'usager ou un autre établissement l'invite | Refus d'accès, ou fiche introuvable ailleurs | Refus par défaut, cloisonnement |
| CE-06 | Marc et Julie Boucher ont un compte de proche | L'infirmière lie les deux, puis délie Marc | Seule Julie reste liée au dossier | Proches illimités, liaison révocable par consentement |
| CE-07 | Aucun compte « inconnu.642 » | L'infirmière lie « inconnu.642 » | Refus « Aucun compte de proche aidant actif » | Liaison à un compte existant seulement |
| CE-08 | Rita n'a rien déclaré au portail | L'infirmière invite deux nouveaux proches | Deux invitations de proches actives | Le proche s'invite sans limite de nombre |
