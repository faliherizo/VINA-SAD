# Cas e2e — US-599 : historique des échanges avec les partenaires, par demande

- **Exigence** : Devis 8.2, 8.4; addenda 2, Q21 — une chronologie unique, qui (personne et organisation), quand,
  quoi, consultable depuis la demande et bornée au partenaire dans son portail; ADR-0196.
- **Écrans** : `/demandes/{demande}` (compte « pilote ») et `/portail-partenaire` (compte « partenaire »).
- **Points d'entrée** : `GET /api/mandats-partenaires/demandes/{demande}/historique`,
  `GET /api/portail-partenaire/orientations/{orientation}/historique`.
- **Données** : `e2e/donnees/historique-des-echanges.json`, sur les doublures `demandes-simulees.ts` et
  `partenaires-simules.ts` (demande suivie de « Tremblay, Louise », son mandat confié à « EÉSAD de la Côte », un
  message et un signalement; la demande de « Gagnon, Paul » orientée vers l'EÉSAD). Données fictives.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 360 (S21), 390, 768, 1280 et 1680. Le côté de chaque échange est écrit
  en mots (« Établissement », « Partenaire »), jamais par la seule couleur.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-599-01 | Demande suivie, sans orientation vers un partenaire | — | aucune carte « Échanges avec les partenaires » |
| CE-599-02 | La même demande, orientée vers « EÉSAD de la Côte » | recharger | carte `h2` « Échanges avec les partenaires »; liste « Chronologie des échanges avec les partenaires » : « Orientation proposée », « Orientation acceptée, mandat confié », « Message », « Signalement », dans l'ordre; qui : « Gagnon, Isabelle · Soutien à domicile Nord », « eesad.julie · EÉSAD de la Côte »; côtés écrits; contenus « Première visite faite. », « Usager absent au domicile » |
| CE-599-03 | Portail, demande orientée de « Gagnon, Paul » | « Historique des échanges » | le bouton passe à `aria-expanded="true"`; titre `h3` « Échanges avec les partenaires »; « Orientation proposée » |
| CE-599-04 | Portail, historique déplié | commenter « Nous pouvons commencer mardi. », replier puis déplier | « Commentaire », côté « Partenaire », texte du commentaire |
| CE-599-05 | Portail, historique déplié | « Historique des échanges » de nouveau | replié : `aria-expanded="false"`, la chronologie disparaît |
