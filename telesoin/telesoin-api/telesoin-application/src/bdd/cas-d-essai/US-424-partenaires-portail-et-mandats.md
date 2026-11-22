# Cas d'essai — US-424 : répertoire, portail du partenaire et suivi des mandats (application)

- **Exigences** : Devis 2.4 — « orienter une demande vers une équipe ou un partenaire autorisé et suivre son
  acceptation, son refus, ses commentaires et son statut »; 8.1 — répertoire; 8.2 — « accès partenaire sécurisé
  (portail) limité aux partenaires autorisés »; 8.3 — « séparation stricte des données accessibles à chaque
  partenaire […] minimum nécessaire »; 8.4 — échanges bidirectionnels; 8.5 — confirmer, signaler; 8.6 — notifier.
- **Objets essayés** : `GererLeRepertoireDesPartenaires`, `PortailDuPartenaire`, `SuivreLesMandatsDesPartenaires`
  (ADR-0047), sur doubles en mémoire; consentement par finalité « partenaires » (ADR-0028).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/partenaire/portail-et-mandats.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | Le pilotage inscrit l'EÉSAD de la Côte | Le répertoire la liste, active | 8.1 |
| CE-02 | — | L'intervenante inscrit un partenaire | Refus d'accès | Refus par défaut : tenir le répertoire est réservé |
| CE-03 | Un compte sans le rôle partenaire | L'administration le rattache | Refus « ne porte pas le rôle partenaire » | 8.2 : seul un compte partenaire agit au portail |
| CE-04 | L'EÉSAD a une entente sur l'aide à domicile; Julie y est rattachée; une demande de Louise lui est orientée | Julie accepte | Un mandat en cours; la demande reste à l'équipe Nord | 2.4 : l'acceptation confie un mandat |
| CE-05 | L'EÉSAD n'a aucune entente; une demande lui est orientée | Julie accepte | Refus « Aucune entente en vigueur » | 8.3 : portée par entente |
| CE-06 | Une demande orientée vers un autre partenaire | Julie l'accepte | Introuvable | 8.3 : séparation stricte entre partenaires |
| CE-07 | Marc n'admet pas le partage avec les partenaires; sa demande est orientée vers l'EÉSAD | Julie ouvre son portail | Le nom est retenu | ADR-0028 : consentement par finalité respecté |
| CE-08 | Un mandat en cours | Julie signale un écart; l'équipe Nord le prend en charge | Le portail de Julie l'en avise | 8.5, 8.6 |
| CE-09 | Un mandat suivi par l'équipe Nord | L'infirmière Côté, de l'équipe Sud, lit les mandats | Aucun | Portée d'équipe |
| CE-10 | Un mandat terminé par l'équipe | Julie y écrit | Refus « a pris fin » | Plus d'échange sur un mandat terminé |
| CE-11 | Julie rattachée à l'EÉSAD; une demande de Louise orientée vers l'EÉSAD | Le traitement des invitations passe deux fois | Une seule invitation, au courriel de la fiche, au texte neutre | 8.6 : notifier hors de la plateforme, sans contenu clinique, sans doublon (ADR-0059) |
| CE-12 | Aucun compte rattaché à l'EÉSAD; une demande orientée vers lui | Le traitement des invitations passe | Aucune invitation | Inviter seulement qui peut ouvrir le portail |
