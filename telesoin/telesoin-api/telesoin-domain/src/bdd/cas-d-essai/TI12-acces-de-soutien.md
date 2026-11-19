# Cas d'essai — Lot TI 12 : accès de soutien encadré (domaine)

- **Exigence** : Devis 16.7 — « Toute prise en charge à distance d'une session ou tout accès de
  soutien aux données est autorisé, signalé à l'utilisateur lorsque pertinent, limité dans le temps et
  journalisé. »
- **Objet essayé** : `AccesDeSoutien.demander`, `approuver`, `refuser`, `revoquer`, `situationLe`,
  `utiliser`, `echeanceAuCalendrier` (ADR-0037).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/soutien/acces-de-soutien.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Plafond de l'établissement à 8 h | « soutien.a » demande 4 h, portée configuration, motif et billet | Accès « en attente » | Une demande n'ouvre rien : refus par défaut |
| CE-02 | Plafond à 8 h | Demander 12 h | Refus (règle) | La durée demandée ne dépasse pas le plafond fixé par l'établissement |
| CE-03 | — | Demander sans motif, sans billet ou sans portée | Refus (règle) | Une demande se motive, cite son billet et nomme sa portée |
| CE-04 | Accès demandé par « soutien.a » | « soutien.a » l'approuve | Refus (accès) | Le demandeur n'approuve jamais sa propre demande |
| CE-05 | Accès demandé (4 h) | « admin.b » l'approuve à 10 h | « En cours » jusqu'à 14 h | L'accès court de l'approbation, pour la durée accordée |
| CE-06 | Accès demandé (4 h) | « admin.b » l'approuve pour 2 h | Fin à 12 h | L'établissement peut accorder moins que demandé |
| CE-07 | Accès demandé (4 h) | Approuver pour 6 h | Refus (règle) | On n'accorde pas plus que demandé |
| CE-08 | Accès approuvé à 10 h pour 4 h | Lire la situation à 14 h | « Expiré » | Expiration automatique, sans geste de personne |
| CE-09 | Accès en cours | « admin.b » le révoque avec motif | « Révoqué »; fin à l'instant de la révocation | L'établissement retire l'accès à tout moment |
| CE-10 | Accès en attente | « admin.b » le refuse avec motif | « Refusé »; inutilisable | Le refus clôt la demande |
| CE-11 | Accès refusé | « admin.c » l'approuve | Refus (règle) | Une demande ne se décide qu'une fois |
| CE-12 | Accès en cours, portée configuration | « soutien.a » lit la configuration | Acte du soutien rattaché à l'accès | L'accès est vérifié à chaque usage |
| CE-13 | Accès en cours, portée configuration | « soutien.a » lit le journal | Refus (accès) | L'accès se limite à sa portée |
| CE-14 | Accès en cours | « soutien.z » (autre membre du soutien) l'utilise | Refus (accès) | L'accès est personnel au demandeur |
| CE-15 | Accès expiré | « soutien.a » l'utilise | Refus (accès) | Après l'échéance, plus rien n'est permis |
| CE-16 | Accès approuvé à 15 h 00 UTC pour 2 h | Lire l'échéance au fuseau « America/Toronto » | 12 h 00, heure de l'établissement | L'échéance se lit au calendrier de l'établissement |
| CE-17 | Accès en attente | Le révoquer | Refus (règle) | On ne révoque qu'un accès en cours |
| CE-18 | Accès en attente | Le refuser sans motif | Refus (règle) | Un refus se motive |
