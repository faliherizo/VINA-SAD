# ADR-0205 — Pagination des listes que le serveur découpe : dix lignes par page, chaque page demandée au serveur

- **Statut** : Accepté — intégré
- **Date** : 2026-12-09
- **Exigences** : WCAG 2.2 AA / SGQRI 008 3.0 (1.3.1, 2.1.1, 2.4.3, 2.5.8, 4.1.3), lisibilité sur téléphone
  (ADR-0195)
- **Modifie** : ADR-0198 (qui laissait ces listes au chargement progressif par tranches de 25)
- **S'appuie sur** : `modeles-pagination.ts` (contrat `Page` du serveur), `ts-pagination` (ADR-0198)

## Contexte et problème

ADR-0198 a paginé par dix les tableaux dont l'écran reçoit toutes les lignes. Il avait laissé de côté les listes
que le serveur découpe déjà : elles se chargeaient par tranches de 25, chaque tranche s'ajoutant sous la précédente
(`ChargeurProgressif`, au défilement ou par « Charger les suivants »).

Sur la démonstration OVH, le registre des usagers montrait ainsi 25 fiches d'un bloc, puis 50. Un tableau qui
dépasse dix lignes, la règle que l'interface s'est donnée, et que l'utilisateur a relevée.

Dix écrans étaient dans ce cas :

| Écran | Liste |
|---|---|
| `/registre-usagers` | fiches du registre |
| `/cohorte` | usagers suivis |
| `/taches` | file des tâches |
| `/tableau-bord` | file des alertes |
| `/questionnaires` | brouillons de questionnaires |
| `/protocoles` | protocoles de l'établissement |
| `/objets-connectes` | appareils connectés |
| `/parc` | inventaire du parc |
| échanges (dossier et espace de l'usager) | messagerie |
| suivi clinique du dossier | interventions réalisées |

## Options envisagées

1. **Garder le chargement progressif, en tranches de dix.** La liste continue de s'allonger : au bout de cinq
   tranches, cinquante lignes sont à l'écran et l'on ne sait plus où l'on en est. Écartée.
2. **Charger toute la liste, puis la découper dans l'écran (`PaginationLocale`).** Le volume transféré redevient
   celui de la liste entière, alors que ces points d'entrée sont paginés précisément parce qu'ils peuvent grossir
   (registre, journal des alertes). Écartée.
3. **Un second modèle, `PaginationServeur`, branché sur le même pied `ts-pagination`** (retenue) : chaque page est
   demandée au serveur par dix, et remplace la précédente.

## Décision

- **Une interface `SourceDePagination`** : ce que le pied lit (total, nombre de pages, page, première et dernière
  ligne, numéros proposés, `allerA`). `PaginationLocale` et `PaginationServeur` l'implémentent toutes deux. Le pied
  `ts-pagination` et ses règles d'accessibilité restent donc ceux d'ADR-0198, sans copie.
- **`PaginationServeur<T>`** se construit sur la dernière `Page<T>` reçue (un signal) et sur la fonction qui lit un
  rang :
  - le pied montre **la page que le serveur a rendue**, jamais celle qui est encore en route. Pendant la lecture,
    l'ancienne page reste affichée;
  - `allerA(rang)` borne le rang, et ne relance rien s'il désigne la page déjà montrée;
  - `relire()` relit **la page montrée** après un geste sur l'une de ses lignes (accuser une alerte, réassigner une
    tâche, marquer un message lu, rapatrier une fiche, ajouter un addenda). On reste là où l'on travaillait. Si le
    geste a vidé cette page (la dernière ligne de la dernière page traitée), la dernière page qui reste est montrée.
- **Ce qui repart de la première page** : un filtre, une recherche, l'ouverture d'un autre usager, une création
  (protocole, fiche) et l'envoi d'un message, que l'on veut voir en tête du fil.
- **Les compteurs** (parc, tâches) continuent d'être relus avec la page après un geste. Le libellé « N lignes
  chargées sur T » des tableaux concernés compte désormais les lignes de la page montrée.
- **`ChargeurProgressif` est retiré**, avec ses libellés. Plus aucun écran ne l'emploie.
- La relecture du suivi clinique après un addenda ne relit plus toutes les pages déjà chargées, mais la seule page
  montrée. La note complétée y est, puisque c'est sur cette page qu'on l'a complétée.

## Conséquences

- Tout nouvel écran sur un point d'entrée paginé se pagine ainsi :
  `readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang) => this.charger(rang));`, la requête
  envoyant `taille = LIGNES_PAR_PAGE`, puis `<ts-pagination [pagination]="service.pages" [objet]="…" />`.
- Le défilement ne charge plus rien. Une page se demande au pied, à la souris comme au clavier (2.1.1), et l'état
  « Lignes 11 à 20 sur 47 » dit où l'on en est (4.1.3).
- Essais :
  - `pagination-serveur.spec.ts` (bornes, page montrée relue, page vidée);
  - le spec de chaque service : la page suivante remplace la précédente et part avec `taille=10`;
  - e2e `pagination-des-tableaux`, CE-PAG-09 (registre, 23 fiches : seules les pages demandées sont lues) et
    CE-PAG-10 (file des alertes, 34 alertes, navigation au clavier).
  - Le scénario `chargement-au-defilement`, qui éprouvait le mécanisme retiré, est supprimé.
- **Seconde vague (même jour)** : les sept listes qui avaient leur propre bouton « Afficher plus » passent au même
  gabarit, demandées par dix :
  - la file des demandes;
  - les listes d'attente;
  - la recherche détaillée d'un usager;
  - les sélecteurs d'usager des plans d'intervention, des rattachements et des consentements;
  - la chronologie et l'historique du dossier.

  Leurs libellés « Afficher plus… » et la fonction `accumuler` sont retirés. La file des demandes ne porte plus le
  focus sur la première demande ajoutée, puisque rien ne s'ajoute plus : le focus reste sur la commande de page.
  Un rattachement enregistré relit la page montrée. Une sortie de liste d'attente ou un changement de priorité
  aussi. E2e : CE-PAG-11 (file des demandes, 23 demandes).
- **Seul reste à part** le journal, qui avait déjà sa pagination serveur page à page (précédente, suivante) et
  n'empile rien.
