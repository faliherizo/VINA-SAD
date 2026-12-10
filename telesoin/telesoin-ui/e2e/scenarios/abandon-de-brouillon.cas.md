# Cas e2e — Abandonner le brouillon d'un questionnaire jamais publié

- **Exigence** : constat de la campagne OVH (2026-12, `e2e/ovh/campagne-ovh.md` § 4) — « aucun geste ne supprime un
  brouillon »; US-608; Devis 4.10 (versions et retrait daté).
- **Écran** : `/questionnaires`, éditeur du questionnaire; compte « pilote ».
- **Données** : `e2e/donnees/abandon-de-brouillon.json` — le brouillon « ESSAI-1 » jamais publié, et « DYSPNEE »
  publié en version 1. Côté serveur, le refus d'abandonner un questionnaire publié et le cloisonnement sont éprouvés
  par `RedigerQuestionnaireTest`, le scénario BDD `abandon-d-un-brouillon.feature` et `ParcoursHttpCompletTest`.
- **Contrôles à chaque état** : axe-core sans violation, dialogue ouvert compris; aux largeurs de référence, aucun
  débordement ni recouvrement, cibles d'au moins 24 px (écran du pilotage clinique).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CA-1 | « ESSAI-1 » ouvert, aucune version | — | « Abandonner le brouillon… » est offert |
| CA-2 | idem | l'activer | un dialogue « Abandonner ce brouillon ? » nomme le brouillon et dit que le geste ne se reprend pas; « Garder le brouillon » le referme sans rien envoyer |
| CA-3 | dialogue ouvert | « Abandonner définitivement » | `DELETE /api/questionnaires/ESSAI-1` part; « Brouillon abandonné. » est annoncé; l'éditeur se ferme |
| CA-4 | « DYSPNEE » ouvert, version 1 publiée | — | aucun « Abandonner le brouillon… » : la version se retire à date |
