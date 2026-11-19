# Cas d'essai — Lot TI 12 : accès de soutien encadré (application)

- **Exigence** : Devis 16.7 — « Toute prise en charge à distance d'une session ou tout accès de
  soutien aux données est autorisé, signalé à l'utilisateur lorsque pertinent, limité dans le temps et
  journalisé. »
- **Objet essayé** : `DemanderUnAccesDeSoutien`, `DeciderDesAccesDeSoutien`, `AgirSousAccesDeSoutien`
  (ADR-0037), sur doubles en mémoire et horloge réglable.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/soutien/acces-de-soutien.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Établissement « SQ-CN » inscrit, plafond par défaut | Le soutien demande 4 h pour la configuration | Accès « en attente » enregistré pour « SQ-CN » | La demande vient du soutien de la plateforme |
| CE-02 | — | Une personne de l'administration de l'établissement demande un accès | Refus (accès) | Seul le rôle d'exploitation demande |
| CE-03 | — | Le soutien demande pour un code inconnu | Introuvable | On ne demande que pour un établissement inscrit |
| CE-04 | L'établissement a fixé son plafond à 2 h | Le soutien demande 4 h | Refus (règle) | Le plafond est celui de l'établissement visé |
| CE-05 | Accès en attente | L'administration de l'établissement l'approuve | « En cours », échéance au fuseau de l'établissement | L'établissement autorise |
| CE-06 | Accès en attente d'un autre établissement | L'administration l'approuve | Introuvable | Une administration ne décide que pour son établissement |
| CE-07 | Accès en attente | Une intervenante l'approuve | Refus (accès) | La décision exige la permission `plateforme.soutien.decider` |
| CE-08 | Accès en cours, portée configuration | Le soutien lit la configuration | Paramètres en vigueur rendus; un acte rattaché à l'accès | L'acte du soutien est consigné et rattaché |
| CE-09 | Accès en attente | Le soutien lit la configuration | Refus (accès); aucun acte | Refus par défaut tant que rien n'est approuvé |
| CE-10 | Accès en cours, portée journal | Le soutien lit le journal | Entrées rendues sans l'usager concerné; un acte | Minimisation : le soutien voit les actes, non les usagers |
| CE-11 | Accès approuvé pour 1 h | L'horloge avance de 2 h, le soutien lit | Refus (accès) | L'autorisation se vérifie à chaque requête |
| CE-12 | Accès en cours | L'établissement le révoque, puis le soutien lit | Refus (accès) | La révocation prend effet à la requête suivante |
| CE-13 | Accès en cours pour « SQ-CN » | Le soutien l'invoque sous le code d'un autre établissement | Introuvable | L'accès vaut pour son seul établissement |
| CE-14 | Deux actes faits sous l'accès | L'administration consulte les actes | Les deux actes, avec leur portée | L'établissement voit ce qui a été fait |
| CE-15 | Un accès en cours et un en attente | L'administration consulte les accès en cours | Seul l'accès en cours, avec son échéance | Signalement à l'établissement |
| CE-16 | Accès dans deux établissements | Le soutien liste ses accès | Les deux, avec leur situation | Le soutien suit ses demandes |
