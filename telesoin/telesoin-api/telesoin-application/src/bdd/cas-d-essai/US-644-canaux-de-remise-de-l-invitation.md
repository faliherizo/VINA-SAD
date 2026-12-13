# Cas d'essai — US-644 : canaux de remise de l'invitation au portail (application)

- **Exigence** : Devis 18.13 et 16.15 — l'invitation au portail parvient à l'usager sans qu'aucun secret voyage en
  clair avec l'autre, et le canal employé est journalisé (ADR-0244, étude `compte-de-l-usager.md` § 1.4).
- **Objets essayés** : `InviterAuPortail`, `RemettreLInvitation`, `RemiseDeLInvitation`, `CoordonneesDeRemise`, sur
  le banc `PortailDeLUsagerDEssai` (messageries de courriel et de textos en mémoire, `MessagerieDEssai`).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/usager/canaux-de-remise-de-l-invitation.feature`.
- **Principe** : un lien qui part à distance (courriel, texto) laisse son code partir par un autre canal; le code ne
  part jamais par courriel; un lien remis en main propre (lettre, écran et code QR) emporte son code; la remise à
  distance ne part qu'aux coordonnées **déjà inscrites à la fiche**; un proche reçoit la sienne en main propre; un
  canal sans fournisseur (⛔ fournisseur de textos de l'organisme) est refusé avant toute émission; un envoi en échec
  ne laisse aucune invitation active. Le journal retient les canaux, jamais le jeton ni le code.
- **Bout en bout** : adaptateurs sous un même contrat (`MessageriesDesInvitationsContratTest`), relais SMTP réel
  (`InvitationsParMailpitTest`); voie HTTP sur PostgreSQL et SQL Server (`PortailDeLUsagerSurPostgresTest`,
  `PortailDeLUsagerSurSqlServerTest`); écran par Karma (`portail-de-l-usager.spec.ts`,
  `remise-de-l-invitation.spec.ts`) et e2e (EF-3.2-10).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | La fiche de Rita porte un courriel | L'infirmière envoie le lien par courriel, code en personne | Un courriel au courriel de la fiche, ne portant que le lien complet; le code seul est montré à l'écran; le journal dit « lien COURRIEL, code EN_PERSONNE » | Deux canaux, coordonnées de la fiche, journal des canaux |
| CE-02 | La fiche porte courriel et téléphone | Lien par courriel, code par texto | Un texto du code au téléphone de la fiche, un courriel du lien; rien n'est montré à l'écran | Les deux parts à distance, par deux canaux |
| CE-03 | La fiche porte un courriel | Lien et code par courriel | Refus « ne part jamais par courriel » | Le code jamais par courriel |
| CE-04 | La fiche ne porte aucun courriel | Lien par courriel | Refus « aucun courriel »; aucune invitation | Coordonnée de la fiche seulement |
| CE-05 | La fiche porte un téléphone; aucun fournisseur de textos | Lien par texto | Refus « texto n'est pas configuré »; aucune invitation | Canal indisponible refusé avant l'émission |
| CE-06 | Le relais de courriel est en panne | Lien par courriel | Refus « n'a pas pu partir »; aucune invitation active; une seconde tentative part | Aucun lien mort qui bloquerait la suivante |
| CE-07 | Aucune coordonnée | Remise par lettre, puis à l'écran | Code et lien relatif rendus une seule fois; rien ne part | Remise en main propre |
| CE-08 | Rita désigne un nouveau proche | Invitation du proche par courriel | Refus « en main propre »; par lettre, elle part | Le proche n'a pas de coordonnées à la fiche de l'usager |
