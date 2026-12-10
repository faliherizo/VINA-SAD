# Cas e2e — À qui confier une tâche : suggestions dès trois caractères, jamais l'usager ni son proche

- **Exigence** : Devis 2.7, 5.3 et 5.5; ADR-0203; demande du 2026-12-09 : « ne devrait pas assigner une tâche à un
  patient/usager ou un proche aidant », « autocomplétion après 3 caractères ».
- **Écran** : `/taches`, dialogue « Réassigner la tâche », champ « Confier à » (combobox); compte « intervenant ».
- **Données** : la file des tâches simulée (`FILE_TACHES` de `scenarios/ecrans-du-lot-g.spec.ts`); la réponse de
  `GET /api/taches/porteurs?saisie=lav` : `[{ "identifiant": "inf.lavoie", "nom": "Marie Lavoie" }]`. Cas
  d'exigence : `e2e/exigences/donnees/fonctionnelles-sections-05-a-06.json`, EF-5.5-2. Sur OVH, le refus côté serveur
  est éprouvé par `ParcoursHttpCompletTest` et `MotifsDesCorrectionsSurPostgresTest`.
- **Contrôles à chaque état** : axe-core sans violation, liste ouverte comprise; la liste s'insère dans le flux du
  dialogue et ne recouvre rien.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CP-1 | dialogue ouvert | taper « la » dans « Confier à » | aucune requête; l'état dit « Saisissez au moins 3 caractères pour obtenir des suggestions. » |
| CP-2 | idem | taper « lav » | une requête `saisie=lav`; l'option « Marie Lavoie » (identifiant `inf.lavoie`) est proposée, et annoncée « 1 suggestion(s) » |
| CP-3 | suggestions ouvertes | Flèche bas, puis Entrée | le champ porte `inf.lavoie`; la liste se referme; Entrée n'a pas envoyé le formulaire |
| CP-4 | motif exigé, encore vide | — | « Réassigner » reste inactif; avec le motif, la demande part `{ assigneA: "inf.lavoie", motif }` |
| CP-5 | serveur réel | réassigner à `louise.tremblay` (usager) ou à un proche | 422 « … ne peut pas recevoir de tâche : seule une personne de l'établissement qui gère les tâches le peut, jamais l'usager ni son proche. »; la tâche garde son porteur |
