# Cas d'essai — US-417 (lot B2) : chronologie unifiée et historique du dossier (domaine)

- **Exigences** :
  - Devis 3.6 — « La SOLUTION offre une vue chronologique des notes d'évolution cliniques et administratives
    au dossier de l'usager et permet leur recherche à l'aide de filtres tels que la date, le titre de la note,
    le service, l'intervenant ou les actes réalisés. »
  - Devis 3.4 — « La SOLUTION conserve l'historique des modifications au dossier, incluant l'auteur, la date
    et l'heure. »
- **Objet essayé** : `ChronologieDuDossier`, `HistoriqueDuDossier`, `FiltreDuDossier`, `PeriodeDuDossier`,
  `ElementDeChronologie`, `ModificationDuDossier` (ADR-0042).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/chronologie/chronologie-et-historique-du-dossier.feature`.

Les instants sont fixes : le domaine ne lit aucune horloge et ne connaît pas de fuseau (la période arrive en
instants). Les éléments sont construits comme les sources les rendraient.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Une note du 3, une fiche du 5, une version de plan du 4 | Réunir et lire la première page | Fiche, plan, note — la plus récente date d'effet d'abord | Ordre par date d'effet décroissante |
| CE-02 | Une note réalisée le 3 et consignée le 9 (tardive), une fiche du 5 | Réunir | La fiche avant la note : la note se range au 3, sa consignation reste lisible | La survenue ordonne, non la saisie |
| CE-03 | Deux éléments à la même date d'effet, consignés le 6 et le 7 | Réunir | Celui consigné le 7 d'abord | Départage par consignation, puis par clé |
| CE-04 | La même note rendue deux fois | Réunir | Une seule ligne | Aucune donnée dupliquée |
| CE-05 | Notes, fiches, plans | Filtrer sur « notes » et « plans » | Les seules notes et versions de plan | Filtre par rubrique |
| CE-06 | Éléments du 2, du 3 et du 5 | Filtrer du 3 (compris) au 5 (exclu) | Le seul élément du 3 | Période : début compris, fin exclue |
| CE-07 | Période du 5 au 3 | Construire le filtre | Refus « commencer avant de finir » | Période cohérente |
| CE-08 | Éléments de « INF-001 » et « TS-002 » | Filtrer sur l'auteur «  inf-001 » | Les seuls éléments d'INF-001 | Auteur sans égard à la casse ni aux espaces |
| CE-09 | Une demande de l'équipe A, une de l'équipe B, une note sans équipe | Filtrer sur l'équipe A | La seule demande de l'équipe A | Filtre par équipe; un élément sans équipe n'est pas retenu |
| CE-10 | Une fiche « Évaluation du risque de chute », une note dont l'addenda mentionne « chute » | Chercher « evaluation », puis « CHUTE » | La fiche, puis la fiche et la note | Texte sans égard à la casse ni aux accents, compléments compris |
| CE-11 | Un texte cherché de 201 caractères | Construire le filtre | Refus | Texte borné à 200 caractères |
| CE-12 | Cinq éléments | Lire la page 2 de taille 2, puis la page 4 | Deux éléments, total 5; puis aucun, total 5 | Pagination et total des retenus |
| CE-13 | Éléments variés | Cumuler rubrique, période, auteur et texte | Seul l'élément qui satisfait tout | Filtres cumulés |
| CE-14 | Une note | La signaler tardive, la lier, la compléter d'un addenda | Signalements, lien et compléments portés, la note d'origine inchangée | L'élément est une valeur immuable |
| CE-15 | Un élément sans titre, sans date, sans rubrique | Le construire | Refus | Invariants de l'élément |
| CE-16 | Modifications de la fiche (le 2), d'un plan (le 4), d'une note (le 3) | Réunir l'historique | Plan, note, fiche — la consignation la plus récente d'abord | Historique ordonné sur l'écriture |
| CE-17 | Les mêmes modifications | Filtrer sur la rubrique « fiche de l'usager » et l'auteur | La seule version de la fiche | Filtres de l'historique |
| CE-18 | Une modification sans auteur | La construire | Refus | Une modification est imputable |
| CE-19 | Une demande « Soins infirmiers », une demande « Aide à domicile », une note sans service | Filtrer sur le service « Soins infirmiers » | La seule demande de soins infirmiers | Filtre par service; un élément sans service n'est pas retenu |
| CE-20 | Un service rendu « Soins infirmiers » avec les tâches « Bain » et « Pansement », un autre avec « Pansement » seul | Filtrer sur l'acte « Bain », puis sur le service « Soins infirmiers » et l'acte « Pansement » | Le premier service rendu; puis les deux | Filtre par acte réalisé, cumulé au service |
| CE-21 | Une modification de demande | Filtrer l'historique sur un service | Aucune modification | Une modification ne porte ni service ni acte |
