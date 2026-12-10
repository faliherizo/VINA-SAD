# ADR-0198 — Pagination des tableaux : dix lignes par page, composant partagé, découpage côté interface

- **Statut** : Accepté — intégré
- **Date** : 2026-12-08
- **Exigences** : WCAG 2.2 AA / SGQRI 008 3.0 (1.3.1, 2.1.1, 2.4.3, 2.5.8, 4.1.3), lisibilité sur téléphone
  (ADR-0195)
- **S'appuie sur** : `modeles-pagination.ts` (contrat `Page` du serveur), `ChargeurProgressif` (chargement
  progressif des listes que le serveur découpe), ADR-0195 (interface web sur téléphone)

## Contexte et problème

Une trentaine de tableaux et de listes d'enregistrements de l'interface web affichaient toutes leurs lignes d'un
bloc : établissements, comptes, factures, incidents, valeurs des référentiels, résultats de rapports… Sur un
téléphone de 360 px, un tableau de cinquante lignes se lit mal et se parcourt mal au clavier. Il fallait paginer
tout tableau qui peut dépasser dix lignes.

## Options envisagées

1. **Paginer côté serveur partout** : il faudrait ajouter des paramètres `page` à une trentaine de points d'entrée
   dont les réponses sont petites, déjà calculées en entier (agrégats, rapports, référentiels), ou triées et
   filtrées dans l'écran. Le coût est élevé et le gain nul.
2. **Un composant partagé qui découpe ce que l'écran a déjà reçu** (retenue) : un modèle `PaginationLocale` à base
   de signaux, et un pied `ts-pagination`.
3. **Un défilement infini partout** : il retire la fonction à qui navigue au clavier, et ne dit pas où l'on en est.
   C'est la raison pour laquelle `ChargeurProgressif` garde un bouton.

## Décision

- **Dix lignes par page** (`LIGNES_PAR_PAGE`). Le pied ne s'affiche que s'il y a plus d'une page.
- **`PaginationLocale<T>`** prend une source (signal), et expose la page, les éléments montrés, le total et les numéros
  à proposer. Les numéros sont la première page, la dernière, la courante et ses voisines, avec des ellipses
  au-delà de sept pages.
  - La page demandée est **conservée** quand la source change, et ramenée dans ses bornes si la source a
    raccourci. Retirer ou modifier une ligne de la troisième page laisse donc sur la troisième page.
  - Les valeurs d'un référentiel que l'on monte ou descend d'une page à l'autre sont **suivies**. « Monter » et
    « Descendre » ne sont désactivés qu'aux bornes de la liste entière, non de la page.
- **`ts-pagination`** :
  - une navigation nommée d'après le tableau (`Pages : <objet>`), si bien que deux tableaux d'un même écran ne
    partagent pas le même repère ;
  - un état « Lignes 11 à 20 sur 47 » annoncé (`role="status"`) ;
  - des boutons de 44 px au moins, avec la page courante marquée par `aria-current`, par un fond plein et par
    la graisse ;
  - « Précédente » et « Suivante » marquées inactives par `aria-disabled`, jamais par `disabled`, pour ne pas
    perdre le focus en bout de course ;
  - un passage à la ligne plutôt qu'un débordement à 360 px.
- **Ne passent pas par ce composant**, et c'est délibéré :
  - les listes **que le serveur découpe déjà** : le journal, le journal d'exploitation et les tentatives sur compte
    inconnu ont leurs pages serveur. La cohorte, les tâches, le parc, le registre, les protocoles, les objets
    connectés, la file de travail et les alertes utilisent le chargement progressif par tranches de 25
    (`ChargeurProgressif`) ;
  - les **grilles de saisie** dont les lignes forment un seul formulaire non enregistré (paramètres et règles d'un
    protocole, états et transitions d'un cycle de vie). Une erreur de saisie sur une page cachée serait invisible
    (WCAG 3.3.1) ;
  - les **routes d'une journée** (planification, route exécutée) : l'ordre des arrêts est le contenu même, et le
    couper masquerait l'enchaînement ;
  - les **tableaux de données des graphiques**, qui sont l'équivalent textuel d'une figure et doivent la restituer
    en entier, le dictionnaire des jeux d'extraction (la description d'un schéma se lit d'un tenant, à côté de la
    commande qui l'extrait), ainsi que les listes bornées par construction (contacts d'un établissement, catalogues de
    contrat).

## Conséquences

- Tout nouveau tableau d'enregistrements se pagine en deux lignes : `new PaginationLocale(() => source())`, et
  `<ts-pagination [pagination]="…" [objet]="…" />` après le tableau.
- Le tri et le filtre d'un écran restent ce qu'ils étaient. La pagination s'applique à leur résultat.
- Une liste qui deviendrait volumineuse côté serveur (plusieurs centaines de lignes) devra passer au contrat
  `Page` du serveur. Le composant ne réduit pas le volume transféré.

## Note du 2026-12-08 — audit des tableaux restants

Audit de chaque fichier qui contient un `<table>` sans `ts-pagination` ni découpage serveur. Deux oublis ont été
corrigés :

- la **charge par intervenant** du tableau de coordination (une ligne par membre de l'équipe). La ligne
  « Non assignées » reste au pied de chaque page;
- l'**historique de la fiche** (une carte par version de la fiche, sans borne).

Restent hors pagination, et c'est délibéré : les tableaux d'explication de l'écran « Intégration » (contenu fixe de
quelques lignes) et les lectures d'une trame décodée dans la console des objets connectés (une lecture par paramètre
de la trame). Essais : CE-PAG-07 et CE-PAG-08 (`pagination-des-tableaux`).

## Note du 2026-12-09 — listes découpées par le serveur

Les listes que le serveur découpe, laissées ici au chargement progressif par tranches de 25, se paginent elles aussi
par dix depuis [ADR-0205](ADR-0205-pagination-des-listes-decoupees-par-le-serveur.md), avec le même pied. `ChargeurProgressif`
est retiré.
