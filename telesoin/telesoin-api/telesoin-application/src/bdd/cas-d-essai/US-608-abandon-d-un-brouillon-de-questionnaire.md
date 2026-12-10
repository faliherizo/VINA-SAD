# Cas d'essai — US-608 : abandonner le brouillon d'un questionnaire jamais publié

- **Exigence** : constat de la campagne OVH (2026-12) — « aucun geste ne supprime un brouillon » : un essai ou un faux
  départ encombrait la liste des questionnaires pour toujours. Devis 4.10 (versions et retrait daté).
- **Objet essayé** : `RedigerQuestionnaire.abandonner` (cas d'utilisation), port `DepotRedactionQuestionnaires`.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/questionnaire/abandon-d-un-brouillon.feature`.
- **Autres preuves** : `RedigerQuestionnaireTest`, `AucuneSuppressionPhysiqueArchitectureTest` (suppression motivée),
  `ParcoursHttpCompletTest` (`DELETE /api/questionnaires/{code}`), Karma `service-questionnaires-cycle.spec.ts`,
  e2e `questionnaires.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Le brouillon « ESSAI-1 », jamais publié | Le pilotage l'abandonne | Il n'est plus dans la liste; son code se réemploie | Un brouillon jamais publié s'abandonne |
| CE-02 | Le questionnaire « MPOC-J », publié en version 1 | Le pilotage abandonne son brouillon | Refus : il a déjà une version publiée; le brouillon reste | Publié, on retire la version, on n'efface pas |
| CE-03 | Le brouillon « ESSAI-1 » | Une intervenante l'abandonne | Refus : accès refusé; le brouillon reste | Seul qui configure les questionnaires abandonne |
