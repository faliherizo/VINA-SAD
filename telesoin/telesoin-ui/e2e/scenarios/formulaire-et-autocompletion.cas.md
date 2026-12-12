# Cas e2e — « Ouvrir une tâche » sans champ collé au cadre, et personnes proposées dès trois caractères

- **Exigence** : signalements du 2026-12-12 (US-635 a et c) : à `/accueil` → « Nouvelle tâche », les champs et le
  bouton d'« Ouvrir une tâche » touchaient le bord de la `section` et de `div.formulaire__champs`; partout où l'on
  rattache un usager ou un membre du personnel, la saisie doit proposer des suggestions dès trois caractères.
  ADR-0239; WCAG 2.2 AA / SGQRI 008 3.0.
- **Écrans** :
  - `/accueil`, formulaire « Ouvrir une tâche » (sélecteur d'usager); compte « intervenant »;
  - `/regles-de-consignation`, champ « Identifiant du compte » (personnel proposé); compte « administration ».
- **Données** : `e2e/donnees/formulaire-et-autocompletion.json`. Les suggestions viennent de la doublure
  (`GET /api/tableau-bord/cohorte/suggestions`, `GET /api/organisation/intervenants-connus`), qui tient le même seuil
  de trois caractères et la même borne de dix que le serveur. Côté serveur, le seuil, la borne, la portée d'équipe, le
  cloisonnement par établissement et les refus sont éprouvés par `ConsulterCohorteTest`, `IntervenantsConnusTest`,
  `FicheUsagerApplicationTest` et `ParcoursHttpCompletTest`.
- **Contrôles à chaque état**, dans le thème clair puis le thème sombre : axe-core sans violation; aux largeurs 360,
  390, 768, 1280 et 1680 px, aucun débordement, aucun recouvrement; cibles d'au moins 44 px à l'accueil, 24 px à
  l'administration.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CF-1 | accueil, formulaire ouvert | mesurer les boîtes | chaque champ, le bouton et `div.formulaire__champs` gardent au moins 12 px de marge intérieure jusqu'au cadre de la section, à chaque largeur et dans les deux thèmes |
| CA-1 | idem | taper « Tr » dans « Usager » | aucune requête; l'état dit qu'il faut au moins 3 caractères |
| CA-2 | idem | taper « Tre » | la combobox s'ouvre (`aria-expanded="true"`), l'option « Tremblay, Louise » est proposée et le nombre annoncé |
| CA-3 | liste ouverte | flèche bas, puis Entrée | `aria-activedescendant` désigne l'option; Entrée la retient : la ligne choisie s'affiche, le champ disparaît |
| CA-4 | usager retenu | « Changer », taper « zzzz » | l'état dit qu'aucune suggestion ne correspond |
| CA-5 | recherche refusée (500) | taper « Echec » | l'état dit que la recherche n'a pas abouti; Échap referme une liste ouverte |
| CA-6 | règles de consignation | taper « trem » dans « Identifiant du compte », choisir « Julie Tremblay » | le champ porte `inf.tremblay` |
