# Cas e2e — tableaux de bord graphiques (critère 11.3, ADR-0139, US-530)

- **Spécification** : `e2e/scenarios/tableaux-de-bord.spec.ts`
- **Données** : `e2e/donnees/tableaux-de-bord.json` (réponses des graphiques par type et colonne regroupée, refus de
  l'anneau sur les pseudonymes, tableau partagé par une collègue)
- **Doublure** : `e2e/librairie/tableaux-de-bord-simules.ts` (catalogue de la doublure du constructeur; nom de tableau
  unique par auteur; seul l'auteur supprime)
- **Chaque état** est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles d'au moins 24 px, aux largeurs 390, 768, 1280 et 1680; le contraste des éléments graphiques
  est **calculé** (≥ 3:1 sur la surface de la tuile) en thème clair et en thème sombre.

| Cas | Compte | Gestes | Attendu |
|---|---|---|---|
| E2E-11.3-TDB-1 | pilote | Ouvrir `/tableaux-de-bord` | Titre « Tableaux de bord analytiques »; « Aucune tuile »; le tableau partagé « Suivi régional » listé, sans bouton « Supprimer » (état **tableau vide**) |
| E2E-11.3-TDB-2 | pilote | Choisir « demandes », barres, regrouper par « etat », titre « Demandes par état » | Les boutons « Afficher l'aperçu » et « Ajouter au tableau » sont actifs (état **composé**) |
| E2E-11.3-TDB-3 | pilote | « Ajouter au tableau »; puis une courbe du délai moyen par mois, un anneau par service, un indicateur | Quatre tuiles : barres étiquetées (« (sans valeur) » pour le groupe vide), courbe aux bornes écrites, anneau avec légende et parts (« Autres »), indicateur « 26 » (état **graphique affiché**) |
| E2E-11.3-TDB-4 | pilote | Clavier : Tab jusqu'à « Tableau des données » de la première tuile, Entrée | Le tableau de données équivalent s'ouvre, en-têtes « etat » et « Nombre de lignes » |
| E2E-11.3-TDB-5 | pilote | Mesurer le contraste des barres, de la courbe et des parts de l'anneau, thème clair puis sombre | ≥ 3:1 sur la surface de la tuile dans les deux thèmes; axe-core sans violation en thème sombre |
| E2E-11.3-TDB-6 | pilote | Anneau regroupé par « usager », « Afficher l'aperçu » | « Graphique indisponible — Plus de 1000 groupes… » dans l'aperçu, en alerte (état **erreur**) |
| E2E-11.3-TDB-7 | pilote | Nommer « Tableau de suivi », partager à l'établissement, enregistrer; réenregistrer | Le tableau est listé « partagé à l'établissement », « Mettre à jour » offert; le second enregistrement est refusé (« déjà un tableau de bord nommé ») |
| E2E-11.3-TDB-8 | pilote | Ouvrir « Suivi régional », « Rafraîchir le tableau » | Deux tuiles relues; pas de « Mettre à jour » (tableau d'une collègue) |
| E2E-11.3-TDB-9 | pilote | Écran avec le constructeur non activé | « Tableaux de bord non activés » avec le paramètre nommé |
