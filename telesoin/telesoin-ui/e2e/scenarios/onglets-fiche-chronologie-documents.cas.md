# Cas e2e — US-570 : onglets Fiche, Chronologie et Documents de l'espace de l'usager

- **Exigence** : Devis 3.1 à 3.8, 4.6 et 4.7; maquette E05 (Fiche) et E06 (Chronologie, Documents), question
  Q-E05-2 (NAM masqué par défaut, geste « Afficher le NAM » journalisé); ADR-0181, note 3.
- **Écrans** : `/usagers/{usager}/fiche`, `/usagers/{usager}/chronologie`, `/usagers/{usager}/documents`; comptes
  « intervenant » (fiche, chronologie, pièces jointes) et « pilote » (export).
- **Données** : `e2e/donnees/onglets-fiche-chronologie-documents.json` — l'usagère fictive « Boucher, Sophie » des
  doublures de la fiche (`librairie/fiche-usager-simulee.ts`), de la chronologie et des pièces jointes; le geste
  `POST /api/registre-usagers/{usager}/fiche/affichage-du-nam` est compté par le scénario.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px pour les gestes de l'onglet (24 px pour les écrans hérités qu'il héberge), aux
  largeurs 390, 768, 1280 et 1680.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-570-01 | Fiche ouverte | — | le NAM se lit « BOUS •••• 2012 », nom accessible « Numéro d’assurance maladie masqué, se terminant par 2012 »; le NAM entier n'est nulle part dans la page; aucune demande d'affichage n'est partie; plus de carte « Allergies et problèmes de santé »; lien « Historique de la fiche »; le nom est le seul `h1` (bandeau) |
| CE-570-02 | Fiche ouverte | « Afficher le NAM » | une seule demande `POST …/fiche/affichage-du-nam`; « BOUS-7306-2012 » affiché; le bouton devient « Masquer le NAM »; l'aide dit que le geste est consigné au journal des accès |
| CE-570-03 | NAM affiché | « Masquer le NAM » | « BOUS •••• 2012 » de nouveau, sans nouvelle demande |
| CE-570-04 | Fiche ouverte, le serveur refuse le geste (403) | « Afficher le NAM » | alerte « Le NAM ne peut pas être affiché pour le moment. Réessayez plus tard. »; le NAM reste masqué |
| CE-570-05 | Chronologie, téléphone (390 px) | — | les filtres sont repliés derrière « Filtres »; la liste est visible |
| CE-570-06 | Chronologie, portable (1280 px) | — | la recherche « Filtres de la chronologie » est ouverte d'emblée au-dessus de la liste; « Plus de filtres » déplie rubriques, auteur, équipe; chaque élément est un `article` titré en `h3`; « n élément(s) affiché(s) sur N. » annoncé |
| CE-570-07 | Chronologie | texte cherché sans résultat, « Appliquer les filtres » | « Aucun élément ne répond aux filtres. » avec « Effacer les filtres », qui relit la liste entière |
| CE-570-08 | Documents, compte « intervenant » | — | `h2` « Documents », carte « Pièces jointes »; pas de carte « Export du dossier » (permission absente) |
| CE-570-09 | Documents, compte « pilote » | — | carte « Export du dossier » après les pièces : les quatre éléments du contenu de l'archive, puis « Exporter le dossier » |
