# Refonte SAD — écrans E01 à E08 : accueil, demandes, usager, dossier clinique, plans

> Révision 2026-12-01. Suite de [`00_refonte_sad.md`](00_refonte_sad.md), dont ce document applique sans les répéter
> les rôles (§ 2), l'architecture d'information (§ 3), le système visuel (§ 4), les règles communes (§ 5) et les
> conventions des schémas (§ 6). Chaque écran ci-dessous **réorganise** des écrans et des points d'entrée qui
> existent aujourd'hui (`telesoin-ui/src/app/fonctionnalites/`, `/api/…`) : aucune règle, aucune donnée et aucune
> adresse d'API n'est inventée. Les libellés cités entre guillemets sont ceux des fichiers de libellés actuels
> (`libelles-*.ts`, clés de `interface_fr.properties`); un libellé nouveau est signalé « (nouveau) » et devra
> recevoir sa clé (critère 1.2).
>
> Exigences : numéros du Devis (grille « Conformité fonctionnelle », état et preuves dans
> [`10_exigences_du_devis.md`](../../01_analyse/10_exigences_du_devis.md)) et questions de l'addenda no 1
> ([`reponses_addenda_1.md`](../../questions/reponses_addenda_1.md)).

## Schémas

| Écran | Portable (1280 × 800) | Téléphone (390 × 844) |
|---|---|---|
| E01 Ma journée (intervenante) | [`svg/E01-ma-journee.svg`](svg/E01-ma-journee.svg) | [`svg/E01-ma-journee-390.svg`](svg/E01-ma-journee-390.svg) |
| E01 Tableau de coordination | [`svg/E01b-tableau-de-coordination.svg`](svg/E01b-tableau-de-coordination.svg) | empilement (voir § E01) |
| E02 File des demandes | [`svg/E02-file-des-demandes.svg`](svg/E02-file-des-demandes.svg) | [`svg/E02-file-des-demandes-390.svg`](svg/E02-file-des-demandes-390.svg) |
| E03 Demande | [`svg/E03-demande.svg`](svg/E03-demande.svg) | empilement |
| E04 Recherche et inscription | [`svg/E04-recherche-et-inscription.svg`](svg/E04-recherche-et-inscription.svg) | empilement |
| E05 Espace usager — Aperçu | [`svg/E05-espace-usager.svg`](svg/E05-espace-usager.svg) (référence) | [`svg/E05-espace-usager-390.svg`](svg/E05-espace-usager-390.svg) |
| E05 Espace usager — Fiche | [`svg/E05b-fiche.svg`](svg/E05b-fiche.svg) | empilement |
| E06 Chronologie | [`svg/E06-chronologie.svg`](svg/E06-chronologie.svg) | empilement |
| E06 Documents | [`svg/E06b-documents.svg`](svg/E06b-documents.svg) | empilement |
| E07 Santé | [`svg/E07-sante.svg`](svg/E07-sante.svg) | empilement |
| E07 Formulaires et notes | [`svg/E07b-formulaires-et-notes.svg`](svg/E07b-formulaires-et-notes.svg) | empilement |
| E08 Plans | [`svg/E08-plans.svg`](svg/E08-plans.svg) | empilement |

Les schémas (sauf la référence E05, dessinée à la main) sont produits par
[`outils/generer-e01-e08.py`](outils/generer-e01-e08.py) à partir des primitives de
[`outils/schema.py`](outils/schema.py), qui imposent les cibles de 44 px et vérifient qu'aucun texte ne déborde de
son cadre; [`outils/verifier-svg.py`](outils/verifier-svg.py) contrôle ensuite le cadre et les recouvrements.

**Annotations communes** à tous les schémas portables : ① barre supérieure, ② rail de navigation; dans l'espace
usager (E05 à E08) : ③ bandeau d'identité et de consignes, ④ onglets du dossier. Les numéros suivants sont propres à
chaque écran. Les annotations des cartes de gauche sont placées dans la marge entre le rail et le contenu.

**« Empilement »** veut dire : à 390 px, les colonnes passent l'une sous l'autre dans l'ordre de lecture (colonne
de gauche, puis de droite), les rangées de boutons deviennent des boutons pleine largeur, les tableaux deviennent des
listes de cartes (une carte par ligne, chaque cellule précédée de son en-tête); aucun défilement horizontal. Une
variante n'est dessinée que lorsque la disposition change au-delà de cela (§ 6 du cadre).

**Comportement commun aux quatre largeurs** (règle § 3 du cadre) :

| Largeur | Barre et rail | Contenu |
|---|---|---|
| 1680 px | Rail fixe; contenu borné à 1 400 px, centré | Mêmes colonnes qu'à 1280, plus larges; aucune troisième colonne ajoutée (la longueur des lignes reste lisible) |
| 1280 px | Schémas de ce document | Deux colonnes (580 + 404 px ou 490 + 490 px) |
| 768 px | Rail replié derrière le bouton « Menu » (`aria-expanded`), recherche réduite à un bouton qui ouvre le champ dans la barre | Une colonne; tuiles 2 × 2; onglets de l'espace usager sur deux rangées s'ils ne tiennent pas (jamais de défilement horizontal) |
| 390 px | Barre réduite : marque, « Rechercher », « Menu » | Une colonne, marges de 16 px; onglets → liste déroulante « Section du dossier »; tableaux → cartes |

---

## E01 — Ma journée / Tableau de coordination

**But.** Ouvrir la journée de travail sur ce qui est à faire **aujourd'hui** pour le rôle connecté, au lieu du menu
commun actuel. Deux variantes d'un même écran, choisies par le serveur selon les permissions (`/api/navigation`) :

- **Ma journée** — rôle `INTERVENANT` (infirmière, TS, ergothérapeute, ASSS);
- **Tableau de coordination** — rôle `PILOTAGE` (coordonnatrice clinique, chef d'équipe).

**Exigences servies.** 5.6 (suivi des tâches planifiées, réalisées, partiellement réalisées, refusées, reportées,
annulées, non assignées), 5.7 (tâche ponctuelle avec échéance et réalisation documentée), 5.9 (charge de travail
d'une équipe et de chacun, heures directes), 6.7 (interventions impossibles à planifier, non assignées ou en
chevauchement, signalées aux responsables), 2.1 (résumé de la file filtrable des demandes), 10.1 (rien de clinique
hors de la portée de l'équipe; les tuiles ne montrent que des nombres et des noms d'usagers de l'équipe), 4.8 (file
« à cosigner / à approuver »), 4.5 (brouillons à reprendre).

### Disposition — Ma journée ([`E01-ma-journee.svg`](svg/E01-ma-journee.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ③ | En-tête du jour et tuiles | `h1` « Ma journée — mardi 2 décembre 2026 » (nouveau : date longue), équipe et profession; bouton « Nouvelle tâche ». Quatre tuiles-liens : « Interventions aujourd'hui », « Tâches en retard » (pastille « En retard »), « À cosigner ou approuver » (nouveau, d'après « Documents à cosigner ou à approuver »), « Brouillons de notes » (d'après « Mes brouillons ») |
| ④ | Mes interventions du jour | Une rangée par occurrence de l'agenda de l'intervenante : heure (chiffres tabulaires), usager — service, mode et municipalité, **état en mots** (« Planifiée », « Réalisée », « Reportée »…, états du suivi des interventions), **consigne de sécurité** signalée « ⚠ Attention : … » (même composant que l'agenda, `partage/consignes-signalees.ts`). Liens « Voir mon agenda » (E09) et « Confirmer les services rendus » (E12) |
| ⑤ | Mes tâches | Tâches ouvertes de la personne, titre, usager, échéance, pastille « En retard » si l'échéance est dépassée; lien « Toutes mes tâches » |
| ⑥ | À décider | Documents dont la personne doit décider (cosignature, approbation) et ses brouillons de notes; lien « Ouvrir la file des signatures » |

### Disposition — Tableau de coordination ([`E01b-tableau-de-coordination.svg`](svg/E01b-tableau-de-coordination.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ③ | En-tête, équipe, période | `h1` « Tableau de coordination »; listes « Équipe » et « Période » (92 jours au plus, borne du serveur); tuiles « Demandes à traiter » (pastille « 2 urgentes »), « Interventions non assignées », « Anomalies de planification » (« À régler »), « Tâches en retard » |
| ④ | Charge de travail (heures) | Par intervenant : « Planifié », « Réalisé », « Écart », « Direct » (direct planifié); ligne « Non assignées » à part, comme au tableau actuel; lien « Ouvrir le tableau des charges » (E10) |
| ⑤ | Interventions de la semaine, par état | « Décompte par état » rendu en **boutons bascule** (`aria-pressed`) : « Planifiées 42 », « Réalisées 18 », « Partiellement réalisées 2 », « Non assignées 4 », « Reportées 3 », « Refusées 1 », « Annulées 2 » (zéro compris). Le filtre choisi est rappelé en texte sous les boutons |
| ⑥ | Anomalies de planification | Une rangée par anomalie : **raison en mots** (« Sans intervenant », « Impossible à placer », « Chevauchement »), usager ou intervenant, moment; bouton « Régler » (nouveau) qui ouvre l'occurrence dans l'agenda (E09) |
| ⑦ | File des demandes | Raccourcis « Urgentes 2 », « Échues 1 », « Incomplètes 3 » vers E02 déjà filtré; lien « Ouvrir la file des demandes » |

### Gestes

| Geste | Effet | Point d'entrée |
|---|---|---|
| Ouvrir l'écran | Lit l'agenda du jour, les tâches, la file de signatures, les brouillons | `GET /api/planification/agenda`, `GET /api/taches` et `/api/taches/compteurs`, `GET /api/signatures/a-traiter`, `GET /api/interventions/usagers/{id}/brouillons` (par usager — voir question ouverte Q-E01-1) |
| Rangée d'intervention | Ouvre l'espace usager (E05), onglet Aperçu | navigation `/usagers/{id}` |
| « Nouvelle tâche » | Ouvre, **dans le flux de la page** sous l'en-tête, le formulaire « Ouvrir une tâche » (« Ce qu'il faut faire », « Échéance ») | `POST /api/taches` |
| Rangée de tâche | Ouvre la tâche; l'achèvement exige « Documenter la réalisation » (constat, durée réelle, réalisée le) | `POST /api/taches/{id}/transitions/{transition}` |
| Tuile | Filtre ou ouvre l'écran correspondant | — |
| Coordination : « Équipe », « Période » | Recharge charge, décompte et anomalies | `GET /api/charges/travail`, `GET /api/services-rendus/suivi-des-interventions`, `GET /api/planification/equipes/{equipe}/anomalies`, `GET /api/demandes/compteurs` |
| Coordination : bouton d'état | Filtre la liste des interventions sur cet état (ouverte dans E09) | `GET /api/services-rendus/suivi-des-interventions?etat=` |
| Coordination : « Régler » | Ouvre l'occurrence dans l'agenda pour l'assigner ou la déplacer | `POST /api/planification/occurrences/{id}/assignation` ou `/deplacement` (dans E09) |

### États

| État | Rendu |
|---|---|
| Chargement | Squelettes des tuiles et des cartes, `aria-busy="true"` sur chaque carte; le titre est rendu tout de suite |
| Vide | « Aucune intervention prévue aujourd'hui. » (nouveau), « Aucune tâche » (libellé actuel), « Rien à cosigner ni à approuver. » (actuel); coordination : « Aucune activité sur cette période. », « Du … au … : 0 anomalie(s). » |
| Rempli | Schémas |
| Erreur | Chaque carte échoue seule : « Les interventions du jour ne peuvent pas être lues pour le moment. » avec « Réessayer »; les autres cartes restent utilisables |
| Refus | Une carte dont la permission manque n'est **pas rendue** (le serveur ne l'offre pas); une lecture refusée (403) affiche le motif du serveur dans la carte |
| Formulaire ouvert | « Ouvrir une tâche » s'insère sous l'en-tête, le focus va au premier champ; « Annuler » le referme et rend le focus au bouton |

### Accessibilité propre à l'écran

- Ordre de tabulation : barre, rail, « Nouvelle tâche », tuiles (gauche à droite), interventions, tâches, à décider.
- Chaque tuile est un lien dont le nom accessible contient le nombre : « Tâches en retard : 1 ».
- Rangées : un seul lien par rangée (« Louise Tremblay — Soins de plaie, 08:30 à 09:15, réalisée, consigne : visite
  à deux »), pas de lien imbriqué.
- L'état d'une intervention et la consigne portent toujours un **mot**; la pastille colorée n'en est que le renfort.
- Coordination : les boutons d'état sont un groupe nommé « Décompte par état » (`role="group"`), `aria-pressed`;
  le changement de filtre est annoncé par `aria-live="polite"` (« 4 interventions non assignées affichées »).
- Le tableau de charge est un vrai `<table>` avec `<caption>` « Charge de travail du … au … » et en-têtes `scope`.

### Largeurs

À 390 px ([`E01-ma-journee-390.svg`](svg/E01-ma-journee-390.svg)) : tuiles 2 × 2 aux libellés raccourcis
(« Interventions », « À décider », « Brouillons » — le nom accessible garde le libellé complet), interventions en
cartes empilées, tâches puis « À décider » ensuite. Coordination à 390 px : le tableau de charge devient une carte
par intervenant; les boutons d'état passent à la ligne. À 768 px : une colonne, tuiles 2 × 2.

**Écrans actuels réunis.** `/accueil` (liste d'espaces), `/taches`, `/signatures`, les brouillons de
`partage/redaction-de-note.ts`; pour la coordination, le résumé de `/suivi-des-interventions`,
`/charge-de-travail` et la section « Anomalies de planification » de `/routes`, qui restent les écrans détaillés.

---

## E02 — File des demandes

**But.** Recevoir, trier et répartir les demandes adressées au SAD. Écran d'accueil du rôle `INSCRIPTION`
(agente d'accueil et d'orientation); offert aussi à la coordination.

**Exigences servies.** 2.1 (file filtrable : nouvelles, urgentes, incomplètes, assignées, en attente, échues), 2.2
(accès aux gestes depuis la demande), 2.3 (délais, via E03), 2.5 (listes d'attente par service), 3.1 (rapprochement
de l'usager à la réception : recherche au registre avant toute création), 2.4 et 8.4 (orientations à traiter).

### Disposition ([`E02-file-des-demandes.svg`](svg/E02-file-des-demandes.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| — | En-tête | `h1` « Demandes de services », précision actuelle; bouton principal « Recevoir une demande » |
| ③ | Vues de la page (onglets) | « File de travail » · « Listes d'attente » · « Orientations à traiter (2) » — les listes d'attente et les orientations, aujourd'hui sur des écrans ou sections séparés, deviennent des vues de la même page, chacune à son adresse (`/demandes`, `/demandes/listes-d-attente`, `/demandes/orientations`) |
| ④ | Catégories et filtres | « Catégories de la file » en boutons bascule avec leur nombre : « Toutes », « Nouvelles », « Urgentes », « Incomplètes », « Assignées », « En attente », « Échues »; listes « Service » (« Tous les services ») et « Territoire » (nouveau à l'écran; la file est déjà à portée d'équipe); phrase de résultat |
| ⑤ | Tableau des demandes | Colonnes « Priorité », « Usager », « Service demandé », « Reçue le », « Échéance », « État », « Assignation »; rangées dans l'ordre du serveur (rang de priorité, échéance, réception); « Urgente · 1 » en pastille avec le mot; échéance dépassée suivie du mot « échue »; « Incomplète : … » dit l'élément manquant; bouton « Afficher plus de demandes » et « 5 demandes affichées sur 24. » |

Vue **Listes d'attente** (non dessinée, même gabarit) : « Liste du service » (« — Choisissez un service — »),
« {{total}} demande(s) en attente. », rangées avec « {{joursDAttente}} jour(s) d'attente », gestes « Changer la
priorité », « Sortir de la liste » et « Historique » (motif exigé). Vue **Orientations à traiter** : « De … vers …,
le … : motif », gestes « Accepter », « Refuser », « Commenter » (E03).

### Gestes

| Geste | Effet | Point d'entrée |
|---|---|---|
| Catégorie, service, territoire | Filtre la file (en base) et met à jour les compteurs | `GET /api/demandes?categorie=&service=`, `GET /api/demandes/compteurs` |
| « Recevoir une demande » | Ouvre le formulaire dans le flux : « Chercher l'usager » (le registre d'abord, 3.1), « Service demandé », « Programme (facultatif) », « Provenance », « Priorité », « Équipe qui la prend », « Territoire », « Reçue le (vide : maintenant) », « Échéance de traitement (facultative) », « Objet de la demande », « Éléments manquants (facultatif) »; « Enregistrer la demande » | `GET /api/registre-usagers` (recherche rapide), `POST /api/demandes` |
| Rangée | Ouvre la demande (E03) | `/demandes/{id}` |
| « Afficher plus de demandes » | Page suivante, focus sur la première rangée ajoutée | `GET /api/demandes?…&page=` |
| Listes d'attente | Changer la priorité, sortir de la liste, historique | `POST /api/demandes/listes-d-attente/{id}/priorite`, `/sortie`, `GET …/historique` |

### États

Chargement : squelette du tableau (cinq rangées), compteurs « … ». Vide : « Aucune demande dans cette catégorie. »
(actuel). Erreur : bandeau d'erreur au-dessus du tableau, filtres conservés, « Réessayer ». Refus : sans
`demandes.consulter`, l'entrée « Demandes » n'est pas offerte; un 403 affiche le motif du serveur. Formulaire ouvert
« Recevoir une demande » : inséré entre l'en-tête et les vues, focus sur « Nom de l'usager »; une erreur de
validation s'affiche sous le champ et la saisie est conservée; succès annoncé « Demande de {{nom}} reçue. ».

### Accessibilité

- Ordre : « Recevoir une demande », vues, catégories, filtres, tableau, « Afficher plus ».
- Vues : `role="tablist"` avec flèches gauche/droite; chaque vue est une page à son adresse (le lien direct marche).
- Catégories : groupe « Catégories de la file », `aria-pressed`; le nombre fait partie du nom (« Urgentes, 2 »).
- Tableau : `<caption>` « Demandes — Urgentes » mise à jour, rangées cliquables par un **lien sur le nom de
  l'usager** (seul élément focalisable de la rangée).
- « Urgente », « échue », « Incomplète » sont écrits; la couleur double le mot.
- Résultat du filtre annoncé (`aria-live="polite"`) : « 2 demandes urgentes ».

### Largeurs

À 390 px ([`E02-file-des-demandes-390.svg`](svg/E02-file-des-demandes-390.svg)) : bouton pleine largeur; vues et
catégories deviennent deux listes déroulantes nommées « Vue » et « Catégorie » (les boutons ne tiennent pas sans
défilement horizontal); chaque demande est une carte (priorité, état, usager, service, dates, assignation). À
768 px : catégories sur deux rangées, tableau réduit à « Priorité », « Usager », « Échéance », « État » (le reste
dans la carte détaillée de E03). À 1680 px : tableau plus large, mêmes colonnes.

**Écrans actuels réunis.** `/demandes` (file et orientations à traiter), `/listes-d-attente`.

---

## E03 — Demande : détail, orientation, priorité

**But.** Traiter une demande de bout en bout : la compléter, la prioriser, l'assigner, l'orienter vers une équipe
ou un partenaire, l'inscrire en liste d'attente, la suspendre, la refuser, la fermer ou la rouvrir, avec motif et
trace.

**Exigences servies.** 2.2 (prioriser, assigner, réassigner, suspendre, refuser, fermer, rouvrir avec motif et
traçabilité), 2.3 (jalons et délais), 2.4 (orientation, acceptation, refus, commentaires, statut), 2.6 (les
ouvertures, statuts, assignations et fermetures saisis ici sont ceux que l'interface I-CLSC transmet — rien à
saisir deux fois; aucun contrôle propre à l'écran), 8.4 (échanges avec le partenaire sur l'orientation), 8.6 (le
partenaire est avisé de l'orientation par son portail — l'écran le dit après l'envoi).

### Disposition ([`E03-demande.svg`](svg/E03-demande.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| — | Fil et titre | « Demandes de services › Gérard Arsenault — Soins infirmiers »; `h1` « Demande — {{nomUsager}} »; pastilles « Urgente · priorité 1 », état (« Reçue »), « Non assignée » |
| ③ | Traiter la demande | Barre de boutons : « Prendre en charge » (principal), « Assigner », « Changer la priorité », « Orienter », « Inscrire en liste d'attente », « Autres gestes ▾ » (nouveau : menu des transitions restantes — suspendre, reprendre, refuser, fermer, rouvrir, annuler — **telles que le cycle de vie configuré les offre** à la personne) |
| ④ | La demande | « Service », « Priorité », « Provenance », « Programme », « Territoire », « Équipe », « Intervenant », « Échéance », « Éléments manquants » (« Aucun : la demande est complète ») |
| ⑤ | Jalons et délais | « Réception », « Première assignation », « Première intervention », « Prise en charge », avec la date et le délai écoulé |
| ⑥ | Panneau du geste en cours | Le geste choisi s'ouvre **dans le flux** (colonne de droite), jamais en fenêtre superposée : ici « Assigner » — « Intervenant de l'équipe », motif « le motif est facultatif. » ou « le motif est exigé. » selon la transition; « Confirmer », « Annuler » |
| ⑦ | Orientations | « {{libelleStatut}} — vers {{versQui}} », « Par …, le … : motif », « Réponse de …»; liens « Commenter », « Retirer » (émettrice), « Accepter », « Refuser » (destinataire interne) |
| ⑧ | Historique de la demande | Date, geste, avant, après, par (trois dernières lignes; « Voir tout l'historique » déplie le tableau complet); « Plans d'intervention issus de la demande » sous l'historique |

### Gestes

| Geste | Point d'entrée |
|---|---|
| Transition (prendre en charge, suspendre, reprendre, refuser, fermer, rouvrir, annuler) | `POST /api/demandes/{id}/transitions` |
| « Assigner », « Rendre à l'équipe » | `POST /api/demandes/{id}/assignation` |
| « Changer la priorité » | `POST /api/demandes/{id}/priorite` |
| Échéance, éléments manquants | `POST /api/demandes/{id}/echeance`, `POST /api/demandes/{id}/completude` |
| « Orienter » (équipe ou « Partenaires du réseau ») | `POST /api/demandes/{id}/orientations` |
| Répondre, commenter une orientation | `POST /api/demandes/orientations/{id}/reponse`, `/commentaires` |
| « Inscrire en liste d'attente » | `POST /api/demandes/{id}/liste-d-attente` |
| Première intervention (déclaration à la main) | `POST /api/demandes/{id}/premiere-intervention` |

Après chaque geste : message de confirmation actuel (« Assignation enregistrée. », « Priorité changée. »,
« Demande orientée. »…) puis rechargement de la demande et de l'historique — règle § 5.5 : l'historique dit
« par … le … ».

### États

Chargement : squelettes des quatre cartes. Introuvable ou hors portée (404/403) : « Cette demande n'est pas
accessible. » (d'après le libellé actuel) avec lien vers la file. Erreur d'un geste : message sous le panneau,
saisie conservée, focus sur le message. Refus d'une transition (règle du cycle de vie, permission) : motif du
serveur dans le panneau. Formulaire ouvert : un seul panneau à la fois; en ouvrir un autre referme le premier
(sa saisie non confirmée est perdue après confirmation « Quitter ce geste ? »).

### Accessibilité

- Ordre : fil, titre, barre « Traiter la demande » (`role="toolbar"`, nommée), carte de la demande, jalons, panneau,
  orientations, historique.
- Ouvrir un geste place le focus sur le titre du panneau (`h2` « Assigner »); « Annuler » rend le focus au bouton
  d'origine. Confirmation annoncée `aria-live="polite"`.
- « Autres gestes ▾ » : bouton de menu `aria-haspopup="menu"`, `aria-expanded`; le menu se déplie **sous** le bouton
  en poussant le contenu (pas de couche superposée qui masquerait la carte).
- La carte « La demande » est une liste de définitions (`<dl>`); les jalons, un tableau avec en-têtes.
- « Motif : obligatoire » ou « facultatif » écrit dans l'étiquette, jamais signalé par un astérisque seul.

### Largeurs

À 768 et 390 px : une colonne — titre, pastilles, barre de gestes (boutons pleine largeur à 390 px, « Autres
gestes » regroupant tout sauf le geste principal), panneau ouvert **juste sous la barre** (avant la carte de la
demande, pour rester près du bouton qui l'a ouvert), puis demande, jalons, orientations, historique.

**Écrans actuels réunis.** `/demandes/:identifiant` (inchangé dans son contenu, réorganisé en deux colonnes avec
panneau de geste).

---

## E04 — Recherche et inscription d'usager

**But.** Trouver un usager avant toute création; à défaut, l'inscrire depuis l'index patient maître ou par une
nouvelle fiche, sans doublon.

**Exigences servies.** 3.1 (création ou rapprochement depuis l'index patient maître et les identifiants I-CLSC,
prévention des doublons), 3.3 (recherche par nom, prénom, date de naissance, NAM, numéro de dossier, adresse,
identifiant source), 3.4 (toute fiche créée ou rapatriée entre à l'historique, avec auteur, date et heure).

### Disposition ([`E04-recherche-et-inscription.svg`](svg/E04-recherche-et-inscription.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| — | En-tête | `h1` « Usagers »; boutons « Chercher à l'index patient » et « Nouvelle fiche » |
| ③ | Recherche détaillée | Sept critères cumulables : « Nom », « Prénom », « Date de naissance », « Numéro d'assurance maladie », « Numéro de dossier », « Adresse », « Identifiant source » (« Numéro I-CLSC, index patient maître… »); « Rechercher », « Effacer les critères » (abrégé « Effacer » à l'écran, nom accessible complet) |
| ④ | Usagers trouvés | « {{total}} usager(s) trouvé(s). »; nom, NAM masqué au centre (`TREL •••• 1216`), naissance, numéro de dossier, municipalité; bouton « Ouvrir » (nom accessible « Ouvrir le dossier de Louise Tremblay »); « Afficher plus d'usagers » |
| ⑤ | Index patient maître | Résultat de « Chercher au dossier clinique » : identité, « Personne encore inconnue du registre », « Aucun écart avec le dossier clinique » ou « Écarts à arbitrer avant le rapatriement »; tableau « Champ / Dossier clinique / Fiche locale »; « Rapatrier au registre » ou « Rapatrier et écraser les écarts », « Renoncer » |
| ⑥ | Doublons d'usagers | Nombre de doublons à décider; « Examiner » ouvre la décision (« Fusionner », « Écarter : deux personnes », « Annuler la fusion », « Motif de la décision ») |

**Nouvelle fiche** (formulaire dans le flux, sous l'en-tête) : « Numéro d'assurance maladie », « Nom de famille »,
« Prénom », « Date de naissance », « Téléphone », « Courriel » (« Facultatif. »); « Créer la fiche ». Avant la
création, la recherche détaillée est relancée sur le NAM et le nom + naissance : un résultat proche s'affiche
au-dessus du bouton (« Une fiche ressemble à celle-ci : … — Ouvrir »), la création reste possible (le serveur
signale le doublon, 3.1).

### Gestes

| Geste | Point d'entrée |
|---|---|
| « Rechercher » | `GET /api/registre-usagers/recherche` (sept critères en paramètres) |
| Recherche rapide de la barre (Ctrl+K) | `GET /api/registre-usagers` (terme : nom, prénom, NAM) |
| « Chercher à l'index patient » | `GET /api/registre-usagers/index-patient/recherche`, `GET /api/registre-usagers/dossier-clinique` |
| « Comparer » | `GET /api/registre-usagers/dossier-clinique/{nam}/comparaison` |
| « Rapatrier au registre » | `POST /api/registre-usagers/dossier-clinique/rapatriement` (ou `…/index-patient/retenue`) |
| « Créer la fiche » | `POST /api/registre-usagers` |
| Doublons : décider | `POST /api/registre-usagers/doublons/{id}/fusion`, `/ecart`, `/annulation` |

L'import en lot (`/api/registre-usagers/import`) et l'import du RSIPA (`/imports-rsipa`) vont dans
« Administration » (E15) : ce sont des gestes rares de démarrage ou d'exploitation.

### États

Chargement : bouton « Rechercher » occupé (`aria-busy`), résultats en squelette. Vide avant recherche : texte
d'aide « Précisez au moins un critère. »; après : « Aucune fiche ne correspond à cette recherche. » suivi du lien
« Chercher à l'index patient ». Index injoignable : « L'index patient ne répond pas; la recherche au registre reste
possible. » (nouveau). Refus : sans droit d'inscription, « Nouvelle fiche » et « Rapatrier » ne sont pas offerts.
Formulaire ouvert : « Nouvelle fiche » ou comparaison; « Fermer le formulaire » rend le focus.

### Accessibilité

- Ordre : en-tête, critères (ligne à ligne), « Rechercher », résultats, index patient, doublons.
- Entrée dans un champ déclenche « Rechercher ». Formats indiqués dans l'étiquette ou l'aide (`aria-describedby`) :
  « AAAA-MM-JJ », NAM « blancs et tirets ignorés ».
- Nombre de résultats annoncé (`aria-live="polite"`); le focus reste dans le formulaire.
- Le NAM masqué a un nom accessible qui dit qu'il est masqué (« NAM se terminant par 1216 »).
- Le tableau de comparaison a ses en-têtes de colonnes; les écarts sont marqués par le mot « écart » dans la cellule,
  pas seulement par la couleur.

### Largeurs

768 px : critères sur deux colonnes; index patient et doublons passent sous les résultats. 390 px : critères en une
colonne, « Nom » et « Date de naissance » d'abord, les cinq autres derrière « Plus de critères » (bouton
`aria-expanded`); résultats en cartes. 1680 px : quatre critères par rangée, comme à 1280.

**Écrans actuels réunis.** `/registre-usagers` (recherche rapide, recherche détaillée, nouvelle fiche, dossier
clinique), `/doublons-d-usagers`, l'index patient (`registre/index-patient.ts`).

---

## E05 — Espace usager : Aperçu et Fiche

**But.** Le cœur de la refonte : un seul espace par usager, avec le **bandeau d'identité et de consignes toujours
visible** et des onglets. L'Aperçu ([`E05-espace-usager.svg`](svg/E05-espace-usager.svg), référence) dit ce qui
s'en vient; la Fiche ([`E05b-fiche.svg`](svg/E05b-fiche.svg)) tient l'identité, les coordonnées et ce qui encadre la
prestation.

**Exigences servies.** 3.2 (fiche : identifiants, coordonnées, personnes-ressources, préférences, langue,
allergies, diagnostics), 3.4 (historique de la fiche), 3.5 (consignes de sécurité en évidence), 1.3 (les paramètres
locaux par territoire ou unité — p. ex. cible de charge, délais — s'appliquent sans changer l'écran), Q15 (milieu
de vie), Q27 (heures autorisées CES/AAD, aucune heure effectuée), Q13 (évaluations du RSIPA lues avec leur
provenance, sans ressaisie).

### Disposition commune (③ et ④)

| Repère | Composant | Données et libellés |
|---|---|---|
| ③ | Bandeau | `h1` nom de l'usager; âge, NAM masqué, programme, milieu de vie et adresse du lieu de prestation; **consignes de sécurité en vigueur** encadrées « ⚠ Consigne : … » (catégorie et texte); allergie active la plus grave « Allergie : … (grave) » — lue sous le droit du dossier de santé, sinon absente; actions primaires « Nouvelle note » (ouvre E07, Formulaires) et « Planifier » (E09, usager présélectionné) |
| ④ | Onglets | « Aperçu » · « Fiche » · « Chronologie » · « Santé » · « Plans » · « Formulaires » · « Services » · « Documents » · « Partenaires » · « Historique »; chacun à son adresse `/usagers/{id}/{onglet}`; un onglet dont le module ou la permission manque n'est pas rendu |

Plusieurs consignes : la première est affichée, suivie de « et 2 autres consignes » (lien vers la carte de la
Fiche). Aucune consigne : rien n'est affiché (pas d'encadré vide).

### Aperçu — rappel ([`E05-espace-usager.svg`](svg/E05-espace-usager.svg), ⑤)

Quatre cartes : « Prochaines interventions » (agenda de l'usager), « Plans en vigueur » (avec l'étape du circuit de
signature en mots), « Tâches ouvertes », « Dernières notes » (avec la provenance d'une évaluation RSIPA). Chaque
carte se termine par son lien vers l'onglet ou l'écran détaillé.

### Fiche ([`E05b-fiche.svg`](svg/E05b-fiche.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ⑤ | Identité et coordonnées | « Numéro d'assurance maladie », « Date de naissance », « Téléphone », « Courriel » (« Non indiqué »), « Numéro de dossier » (« Non attribué »), « Langue de communication », « Préférences », « Origine de la fiche »; bouton « Modifier la fiche » |
| ⑥ | Personnes-ressources, adresses, identifiants | « Personnes-ressources » (nom, lien, rôle, téléphone ou courriel); « Lieu de prestation des services » et « Accès : … »; « Identifiants sources » (I-CLSC, IPM); lien « Historique de la fiche » |
| ⑦ | Consignes de sécurité | Catégorie et texte, « Du … · consignée par … »; « Ajouter une consigne »; « Retirer » (motif exigé, jamais supprimée; les retirées restent lisibles « Retirée par … le … : motif ») |
| ⑧ | Milieu de vie | Type, ressource du répertoire, adresse, « Depuis le … », « En vigueur »; « Déclarer un milieu de vie »; « Historique du milieu de vie » |
| ⑨ | Heures autorisées en allocation directe (CES/AAD) | « {{heures}} h par semaine » (ou par mois), service visé, période, « Décision du … », état « En vigueur » / « À venir » / « Échue »; « Remplacer », « Historique des heures autorisées »; aucune heure effectuée n'est montrée ni saisie (Q27) |
| ⑩ | Évaluations du RSIPA | Dernière OEMC : jour, profil ISO-SMAF, score SMAF; « Provenance : RSIPA, fichier du …, ligne … »; lecture seule (le versement se fait dans Administration) |

Les allergies et problèmes de santé actifs, aujourd'hui répétés dans la fiche, sont **retirés de la Fiche** : le
bandeau montre l'allergie grave, l'onglet Santé (E07) tient le détail — une seule source à l'écran.

### Gestes

| Geste | Point d'entrée |
|---|---|
| Ouvrir l'espace | `GET /api/registre-usagers/{id}`, `GET /api/registre-usagers/{id}/consignes-de-securite`, `GET /api/usagers/{id}/sante` (allergies, sous son droit) |
| Fiche : lire, « Modifier la fiche » → « Enregistrer la fiche » | `GET` / `PUT /api/registre-usagers/{id}/fiche` |
| « Historique de la fiche » | `GET /api/registre-usagers/{id}/fiche/historique` (vue « Version n — date, par … », champs avant et après) |
| Consigne : ajouter, retirer | `POST /api/registre-usagers/{id}/consignes-de-securite`, `POST …/{consigne}/retrait` |
| Milieu de vie : déclarer, historique | `GET` / `POST /api/registre-usagers/{id}/milieux-de-vie` |
| Heures autorisées : inscrire, remplacer | `GET` / `POST /api/registre-usagers/{id}/heures-autorisees` |
| Évaluations du RSIPA | `GET /api/registre-usagers/{id}/evaluations-rsipa` |

### États

Chargement : le bandeau s'affiche dès l'identité lue (nom d'abord), consignes et allergie ensuite; cartes en
squelette. Introuvable ou hors portée : « Fiche indisponible » avec « Revenir aux usagers ». Une carte illisible
dit pourquoi (« Le milieu de vie ne peut pas être lu pour le moment. », « Les heures autorisées ne peuvent pas être
lues pour le moment. »). Vides : « Aucune personne-ressource à la fiche. », « Aucune consigne de sécurité au
dossier. », « Aucun milieu de vie n'est déclaré… », « Aucune heure autorisée n'est inscrite… ». Formulaire ouvert :
« Modifier la fiche » remplace la carte ⑤ par le formulaire (mêmes champs, adresses, personnes-ressources et
identifiants en groupes répétables « Ajouter une adresse »…); « Ajouter une consigne », « Déclarer un milieu de
vie », « Inscrire des heures autorisées » s'ouvrent **dans leur carte**, qui s'allonge et pousse les suivantes.
Succès : « Fiche enregistrée. », « Consigne de sécurité enregistrée. », « Milieu de vie déclaré : … ».

### Accessibilité

- Le bandeau est une région `aria-label="Identité et consignes"`, rendue avant les onglets; les consignes sont une
  liste, chacune commence par le mot « Consigne » (l'icône ⚠ est décorative, `aria-hidden`).
- Onglets : ce sont des **liens de navigation** (chaque onglet est une page), `aria-current="page"` sur l'actif,
  rangés dans un `<nav aria-label="Sections du dossier">` — pas un `tablist`, pour que l'adresse, le retour
  arrière et le lecteur d'écran se comportent comme pour toute page.
- À l'arrivée sur un onglet, le focus va au `h2` de l'onglet; le titre du document devient « Fiche — Louise
  Tremblay — VINA Télésoin ».
- Ordre : bandeau (actions), onglets, cartes de gauche puis de droite.
- Paires étiquette-valeur en `<dl>`; « En vigueur », « À venir », « Échue » écrits.

### Largeurs

À 390 px ([`E05-espace-usager-390.svg`](svg/E05-espace-usager-390.svg)) : bandeau empilé (nom; âge et NAM;
programme et milieu; consigne sur deux lignes; allergie; deux boutons côte à côte); **le bandeau complet n'est pas
fixé** à cette largeur (il occuperait un tiers de l'écran) : en défilant, il se réduit à une ligne fixée « Louise
Tremblay · ⚠ 1 consigne » qui ramène au bandeau. Les onglets deviennent la liste « Section du dossier ». À 768 px :
bandeau sur toute la largeur, actions sous le nom; onglets sur deux rangées; cartes en une colonne.

**Écrans actuels réunis.** `/usagers/:identifiant/fiche` (et ses cartes milieu de vie, heures autorisées,
évaluations RSIPA, export), `/usagers/:identifiant/fiche/historique`, le bandeau `partage/bandeau-consignes.ts`,
l'en-tête de `/usagers/:identifiant` (dossier de télésuivi).

---

## E06 — Espace usager : Chronologie et Documents

**But.** Lire tout ce qui s'est passé au dossier, filtré, et gérer ses pièces jointes et son export.

**Exigences servies.** 3.6 (chronologie des notes cliniques et administratives, filtres date, titre, service,
intervenant, actes), 3.7 (documents, photos, médias selon les droits et règles de conservation), 3.8 (export
complet selon les droits), 4.6 (notes tardives, addendas, corrections sans masquer l'original), 4.7 (correction
avec auteur, date, heure et motif).

### Chronologie ([`E06-chronologie.svg`](svg/E06-chronologie.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ⑤ | Filtres | « Filtres ({{actifs}} actifs) »; « Texte cherché », « Du (jour compris) », « Au (jour compris) », « Service » (« Tous les services »), « Acte réalisé » (« Tous les actes »); repliés sous « Plus de filtres » : rubrique, « Auteur (identifiant du compte) », « Équipe » (« Toutes les équipes »); « Appliquer les filtres », « Effacer les filtres » |
| ⑥ | Éléments de la chronologie | Du plus récent au plus ancien : date et heure, rubrique et titre, « par {{auteur}} »; extrait; pastilles « Note tardive », « Rectifiée » (avec « Motif : … »); « Addenda du … · auteur »; sur une note : « Ajouter un addenda », « Rectifier » (« Motif de la rectification (obligatoire) » ou « (facultatif) » selon la règle), « Signature »; fiche de formulaire avec « Prérempli depuis : … »; version de plan avec son bilan; « Afficher plus » et « 5 éléments affichés sur 18. » |

L'onglet **Historique** (non dessiné) garde la vue « Modifications du dossier » : qui a modifié quoi, date et
heure, triés par consignation (3.4), même gabarit sans filtres de service.

### Documents ([`E06b-documents.svg`](svg/E06b-documents.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ⑤ | Pièces jointes au dossier | Titre, type, fichier, taille, « déposée par … le … »; « Non analysée » (antivirus absent) ou « Retirée » écrits; « Télécharger », « Retirer » (« Motif du retrait », « Retirer la pièce »); la pièce retirée reste listée, sans téléchargement |
| ⑥ | Joindre une pièce au dossier | « Type de pièce » (formats et taille de la catégorie affichés), « Titre de la pièce », « Fichier à joindre », « Joindre au dossier », « Annuler » |
| ⑦ | Export du dossier | Contenu de l'archive dit en clair; « Exporter le dossier » (« Export en cours… »); offert seulement avec la permission `usager.dossier.exporter` |

### Gestes

| Geste | Point d'entrée |
|---|---|
| Chronologie, filtres | `GET /api/registre-usagers/{id}/dossier/chronologie` (filtres en paramètres, dont `?service=` et `?acte=`) |
| Historique | `GET /api/registre-usagers/{id}/dossier/historique` |
| Addenda, rectification d'une note | `POST /api/interventions/{note}/addenda`, `POST /api/interventions/{note}/rectification` |
| Signature d'une note ou d'un addenda | `POST /api/signatures/usagers/{id}/documents/{type}/{document}/signature` |
| Pièces jointes : lister, joindre, télécharger, retirer | `GET` / `POST /api/dossier-sante/usagers/{id}/pieces-jointes`, `GET …/{piece}/contenu`, `POST …/{piece}/retrait` |
| Exporter le dossier | `GET /api/registre-usagers/{id}/dossier/export` |

### États

Chargement : « Chargement des pièces jointes… », squelette de la chronologie. Vides : « Aucune pièce jointe à ce
dossier. »; chronologie sans résultat : « Aucun élément ne répond aux filtres. — Effacer les filtres » (nouveau).
Une rubrique illisible faute de droit est dite : « {{titre}} indisponible ». Erreur de dépôt : la raison du serveur
(format refusé, taille, antivirus) sous « Fichier à joindre », saisie conservée. Export refusé : motif du serveur;
pendant l'export, le bouton est désactivé et dit « Export en cours… ». Formulaire ouvert : rectification et addenda
s'ouvrent **sous la note** concernée, la note originale restant visible au-dessus.

### Accessibilité

- Volet de filtres : `<form role="search" aria-label="Filtres de la chronologie">`; « Appliquer » ne déplace pas le
  focus, le nombre de résultats est annoncé.
- Chaque élément est un `<article>` avec `h3` (date et titre); la note rectifiée et sa rectification sont reliées par
  un lien « Voir la note originale » — rien n'est barré ni masqué.
- « Note tardive » et « Rectifiée » sont des mots; leur délai et motif suivent en texte.
- Téléversement : bouton natif `<input type="file">` étiqueté; la réussite est annoncée « « … » est jointe au
  dossier. ».

### Largeurs

768 px et 390 px : le volet de filtres se replie derrière un bouton « Filtres (2 actifs) » (`aria-expanded`)
placé au-dessus de la liste; ouvert, il pousse la liste vers le bas. Documents : pièces en cartes, boutons
« Télécharger » et « Retirer » pleine largeur; le formulaire de dépôt passe au-dessus de la liste.

**Écrans actuels réunis.** `/usagers/:identifiant/chronologie`, `/usagers/:identifiant/historique`, la section
« Pièces jointes » du dossier de santé, le bouton « Exporter le dossier » de la fiche.

---

## E07 — Espace usager : Santé, Formulaires et notes

**But.** Documenter : le dossier de santé (problèmes, allergies, médication, consultations, mesures), la
médication en SAD, les notes d'intervention et les formulaires cliniques, chacun sous les règles du champ
d'exercice.

**Exigences servies.** 4.1 (chaque catégorie documente selon son champ d'exercice : l'écran ne propose que les
types de note et formulaires permis), 4.3 (formulaires configurables), 4.4 (préremplissage avec provenance), 4.5
(saisie progressive, brouillon, reprise), 4.9 (formulaires et gabarits selon profession, rôle, service, programme,
territoire, contexte : seuls les applicables sont proposés), 4.10 (lecture : une fiche se relit avec **sa** version
du formulaire), Q40 (administration des médicaments et suivi infirmier; circuit pharmaceutique exclu).

### Santé ([`E07-sante.svg`](svg/E07-sante.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ⑤ | Volets du dossier de santé | Liens d'ancrage vers les volets de la page : « Problèmes », « Allergies », « Profil médicamenteux », « Consultations », « Mesures », « Médication en SAD »; seuls les volets permis (`/api/sante/volets-permis`) sont rendus |
| ⑥ | Problèmes de santé | Problème, statut, « constaté le », « consigné par »; « Consigner un problème »; « Résoudre », « Signaler une erreur » |
| ⑦ | Allergies et intolérances | Substance, catégorie, « Criticité » en mots, « Réaction observée », déclarant; « Consigner une allergie », « Déclarer « aucune allergie connue » » (si aucune), « Infirmer », « Requalifier » |
| ⑧ | Médication en SAD | « Administrations » : prise prévue (« À faire » → « Documenter »), « Donnée » (dose, voie, heure, auteur), « Non donnée » (« Motif : … »); « Suivi infirmier de la médication » : adhésion observée, « Écart » ou « Sans écart », effets secondaires, réaction (« Réaction versée au volet allergique. »), intervention, « Tâche de suivi ouverte. »; « Consigner une administration », « Consigner un suivi »; correction « par addendum » |

Profil médicamenteux, consultations, mesures et chronologie de santé gardent leurs composants actuels
(`dossier-sante.ts`), rendus sous les cartes dessinées, dans l'ordre des liens d'ancrage.

### Formulaires et notes ([`E07b-formulaires-et-notes.svg`](svg/E07b-formulaires-et-notes.svg))

L'onglet « Formulaires » réunit la **rédaction des notes** et les **formulaires cliniques** : ce sont les deux façons
d'écrire au dossier; on les lit ensuite dans la Chronologie (E06). « Nouvelle note » du bandeau mène ici, éditeur
ouvert.

| Repère | Composant | Données et libellés |
|---|---|---|
| ⑤ | Nouvelle note (ouverte) | « Contexte d'intervention », « Gabarit » (« Aucun : note libre », « Partir du gabarit »), « Nature » (types permis seulement), « Service », « Durée (min) », « Ce qui a été fait »; état « Brouillon enregistré à 10:42. » / « Modifications non enregistrées… »; « Inscrire la note », « Enregistrer le brouillon », « Supprimer le brouillon » |
| ⑥ | Mes brouillons | « {{apercu}} — enregistré le … », « Reprendre » (visibles de leur seul auteur) |
| ⑦ | Formulaires cliniques | « Saisies en cours » (« {{formulaire}} (version n) », « Reprendre »); « Formulaire à remplir » (applicables seulement), « Ouvrir la saisie » (abrégé « Ouvrir », nom accessible complet); « Fiches remplies » : « version n · date · auteur », « (prérempli depuis : …) », « Corriger cette fiche » (motif selon la règle), « Signature » |

La saisie d'un formulaire s'ouvre **à la place** de la carte ⑦, sur toute la largeur du contenu : sections, groupes
répétables, valeurs calculées, conditions et validations croisées évaluées au navigateur et revérifiées au
serveur; provenance sous chaque champ prérempli; « Finaliser la fiche », « Enregistrer le brouillon », « Abandonner
la saisie ».

### Gestes

| Geste | Point d'entrée |
|---|---|
| Volets de santé | `GET /api/usagers/{id}/sante`, `POST …/sante/problemes`, `…/allergies`, `…/allergies/aucune-connue`, `…/medication`, `…/consultations`, et leurs transitions (`…/resolution`, `…/erreur`, `…/revision`, `…/arret`, `…/cloture`) |
| Médication en SAD | `GET /api/usagers/{id}/sante/suivi-de-la-medication`, `POST …/administrations`, `POST …/observations` |
| Types de note permis, gabarits | `GET /api/interventions/types-permis`, `GET /api/interventions/usagers/{id}/gabarits` |
| Brouillon de note (automatique 1,5 s après la frappe, à la sortie d'un champ, sur demande) | `GET` / `POST /api/interventions/usagers/{id}/brouillons` |
| « Inscrire la note » | `POST /api/interventions/usagers/{id}` |
| Formulaires applicables, ouvrir, reprendre, finaliser, abandonner | `GET /api/formulaires/usagers/{id}/applicables`, `POST /api/formulaires/{code}/usagers/{id}/saisies`, `…/saisies/{saisie}`, `…/finalisation` |
| Fiches remplies, provenances, correction | `GET /api/formulaires/usagers/{id}/fiches`, `…/provenances`, `POST …/fiches/{fiche}/correction` |
| Signature d'une fiche | `POST /api/signatures/usagers/{id}/documents/fiche-de-formulaire/{fiche}/signature` |

### États

Chargement : « Chargement du dossier de santé… ». Vides : « Aucun problème de santé consigné dans ce dossier. »,
« Aucune allergie consignée. », « Profil médicamenteux non documenté. », « Aucune administration n'est
consignée… ». Refus du champ d'exercice (403) : le motif du serveur sous le bouton d'envoi, saisie conservée; le
type non permis n'est de toute façon pas proposé. Quitter avec une note non enregistrée : dialogue natif
« Quitter sans perdre votre note ? » (« Enregistrer le brouillon et quitter », « Quitter sans enregistrer »,
« Rester sur la page ») — **seule fenêtre modale** de ces écrans, piégeant le focus le temps du choix comme l'exige
`<dialog>`, puis le rendant. Erreur de validation d'un formulaire : message sous le champ désigné
(`aria-describedby`), résumé en tête de la saisie avec liens vers chaque champ.

### Accessibilité

- L'enregistrement automatique est annoncé **sans déplacer le focus** (`aria-live="polite"`, une fois par
  enregistrement, pas à chaque frappe).
- Les liens d'ancrage des volets mènent au `h2` du volet; les volets sont des sections, pas des onglets imbriqués
  (un seul niveau d'onglets dans l'espace usager).
- Criticité, « Écart », « Donnée », « Non donnée », « À faire » sont écrits.
- « Inscrire la note » est le bouton principal; « Supprimer le brouillon » est un lien éloigné des deux boutons pour
  éviter l'activation par erreur, et demande confirmation dans le flux.

### Largeurs

768 et 390 px : une colonne; éditeur de note en premier (champs empilés, « Ce qui a été fait » sur toute la
largeur), puis brouillons, puis formulaires; les liens d'ancrage des volets passent à la ligne (jamais de défilement
horizontal). La saisie d'un formulaire occupe toute la largeur; ses boutons restent en bas de la saisie (pas de
barre fixée qui recouvrirait un champ).

**Écrans actuels réunis.** `/usagers/:identifiant/sante` (volets, médication en SAD, pièces jointes → E06),
la section « Formulaires cliniques » et les notes (`partage/redaction-de-note.ts`, `partage/suivi-clinique`) du
dossier `/usagers/:identifiant`.

---

## E08 — Espace usager : Plans

**But.** Produire, suivre, signer et remettre les plans de l'usager (PTI, plan de soins, PI, PII, PSI et plans
propres aux professions), et lire leur évolution.

**Exigences servies.** 4.2 (plans requis au SAD : problématiques, moyens, échéanciers, résultats, mises à jour avec
historique), 4.8 (signature, cosignature, approbation selon le rôle et les règles), 4.11 (évolution des plans dans
le temps), Q18 (approbation configurable par type de plan; partenaires externes au PSI en lecture seule), Q19 (plan
remis en format électronique ou imprimable), Q25 (circuit de signature par étapes ordonnées, chacune confiée à un
rôle ou une équipe).

### Disposition ([`E08-plans.svg`](svg/E08-plans.svg))

| Repère | Composant | Données et libellés |
|---|---|---|
| ⑤ | Plans de l'usager | Type — titre, « Version n en vigueur » ou « Aucune version en vigueur », étape du circuit en mots (« Étape 2 sur 3 : approbation », « Signé et approuvé »); « Ouvrir un plan » (« Type de plan » parmi les types applicables, « Titre du plan », « Contexte d'intervention », « Demande de services d'origine (facultatif) ») |
| ⑥ | Chronologie | Versions du plan choisi : « Version n — {{situationEnClair}} » (en vigueur, à venir, remplacée), date, bilan « n ajoutés, n modifiés, n atteints, n cessés »; « Lire cette version » |
| ⑦ | Plan choisi | `h2` type — titre · version; « profession responsable : … », intersectoriel; gestes « Réviser le plan », « Comparer deux versions », « Remettre le plan à l'usager » |
| ⑧ | Éléments du plan | Par élément : problématique (« Problème du dossier » lié), « Objectif », « Moyens et interventions », « Responsables » (intervenant, équipe, partenaire), « Échéance », « Résultat attendu », « Résultat atteint », état (« Actif », « Atteint », « Cessé » avec « Motif de cessation ») |
| ⑨ | Circuit de signature | Étapes ordonnées de la matrice de l'établissement : rang, nature (signature, cosignature, approbation), rôle ou équipe, personne et date si faite; « Faite », « Attendue », « À venir » écrits; « Approuver », « Refuser » (motif) offerts à la seule personne du rôle attendu |
| ⑩ | Partenaires au plan (lecture seule) | Partenaire du répertoire, rôle au plan, date de fin d'accès; rappel « voit les éléments qui le concernent; chaque lecture est consignée » |

**Réviser le plan** remplace le panneau ⑦ par le formulaire de version (dans le flux) : « Motif de la révision »,
« Date d'entrée en vigueur », éléments existants (aucun ne se retire; il s'atteint ou cesse), « Ajouter un
élément », « Ajouter : sorte de responsable », registres du gabarit le cas échéant; « Enregistrer ». **Comparer
deux versions** affiche, sous le plan, « De la version n à la version m » élément par élément : « ajouté »,
« modifié », « atteint », « cessé » en toutes lettres, avant et après. **Remettre le plan à l'usager** ouvre
« Langue du document » et « Produire le PDF à remettre » (PDF/A-2b; « Plan produit : … Ouvrez-le pour l'imprimer ou
le transmettre à l'usager. »).

### Gestes

| Geste | Point d'entrée |
|---|---|
| Lister et ouvrir les plans | `GET /api/plans-d-intervention/usagers/{id}`, `POST /api/plans-d-intervention/usagers/{id}`; types et applicabilité `GET /api/plans-d-intervention/types`; demandes possibles `GET …/usagers/{id}/demandes-possibles` |
| Réviser (nouvelle version) | `POST /api/plans-d-intervention/usagers/{id}/{plan}/versions` |
| Lire une version, comparer | `GET …/{plan}/versions/{numero}`, `GET …/{plan}/comparaison?de=&a=` |
| Responsables proposés | `GET /api/plans-d-intervention/responsables` |
| Remettre le plan (PDF/A) | `POST /api/plans-d-intervention/usagers/{id}/{plan}/remise` |
| Signer, cosigner, approuver, refuser | `POST /api/signatures/usagers/{id}/documents/version-de-plan/{version}/signature`, `/cosignature`, `/approbation`, `/refus` (preuve d'identité par acte avant la signature) |

### États

Chargement : liste et plan en squelette. Vide : « Aucun plan pour cet usager. » avec « Ouvrir un plan ». Plan sans
version : « Aucune : la première version est à venir ». Types non proposés : « Types non proposés pour cet usager »
(dépliable, avec la règle). Refus de signature (rôle non attendu, document déjà signé — 409) : motif du serveur
sous le circuit. Remise en échec : « Le plan n'a pas été produit : {{raison}} ». Formulaire ouvert : révision,
comparaison ou remise, un seul à la fois, dans le panneau ⑦.

### Accessibilité

- La liste des plans est une liste de liens (`aria-current="true"` sur le plan choisi); choisir un plan met le focus
  sur son `h2` et l'annonce (« Plan « PSI — maintien à domicile » affiché. »).
- Le circuit est une liste ordonnée (`<ol>`); chaque étape dit son rang, sa nature, son état en mots.
- La comparaison est un tableau (élément, écart, avant, après) avec en-têtes; les écarts sont des mots.
- Formulaire de révision : chaque élément est un `fieldset` « Élément n »; « Retirer {{responsable}} de l'élément
  n » nomme ce qu'il retire.

### Largeurs

768 et 390 px : la liste des plans devient la liste déroulante « Plan affiché » au-dessus du plan; le plan passe
en une colonne (gestes en boutons pleine largeur à 390 px, éléments en cartes, circuit puis partenaires); la
chronologie des versions suit le plan. 1680 px : identique à 1280, liste plus large.

**Écrans actuels réunis.** `/plans-d-intervention` (recherche d'usager puis plans — la recherche disparaît : on
arrive par l'espace usager), panneau « Signature » sous la version, remise du plan, registres du plan; la file
`/signatures` reste l'écran transversal « à décider » (E01).

---

## Ce qui change par rapport à l'interface actuelle

1. **Accueil par rôle** (E01) au lieu de la liste d'espaces : la journée de l'intervenante (agenda, tâches,
   signatures, brouillons) et le tableau de la coordination (charge, états, anomalies, demandes) réunissent ce qui
   vit aujourd'hui dans `/taches`, `/signatures`, `/suivi-des-interventions`, `/charge-de-travail` et `/routes`.
2. **Demandes en une page à trois vues** (E02) : file, listes d'attente et orientations à traiter partagent
   l'en-tête et les filtres.
3. **Gestes d'une demande dans le flux** (E03) : une barre de gestes et un panneau à droite, au lieu de formulaires
   empilés; les transitions rares passent dans « Autres gestes ».
4. **Recherche avant inscription** (E04) : la recherche détaillée, l'index patient et les doublons sur une page;
   imports en lot vers Administration.
5. **Espace usager unique** (E05 à E08) : fiche, chronologie, historique, dossier de santé, médication, pièces
   jointes, notes, formulaires et plans deviennent des onglets d'un même espace sous un bandeau fixe; les plans ne
   demandent plus de rechercher l'usager une seconde fois.
6. **Une seule source par donnée à l'écran** : allergies et problèmes quittent la Fiche pour Santé (le bandeau garde
   l'allergie grave); pièces jointes quittent Santé pour Documents; export quitte la Fiche pour Documents.
7. **Panneaux dans le flux, jamais superposés** : formulaires ouverts dans leur carte ou dans une colonne; la seule
   modale est la confirmation native de sortie avec une note non enregistrée.

## Questions ouvertes

- **Q-E01-1 — Brouillons et documents de la journée.** Les brouillons de notes se lisent aujourd'hui par usager
  (`GET /api/interventions/usagers/{id}/brouillons`); la tuile « Brouillons de notes » de E01 demande une lecture
  « mes brouillons, tous usagers ». À trancher dans le plan de refonte : agrégation côté navigateur sur les usagers
  du jour, ou nouvelle lecture côté API (ce qui sort du cadre « sans toucher à l'API »).
- **Q-E01-2 — Lien « Régler » d'une anomalie** : ouvrir l'occurrence dans E09 suppose que l'agenda accepte une
  occurrence en paramètre d'adresse; à vérifier avec E09.
- **Q-E02-1 — Filtre « Territoire » de la file** : la file est filtrée par catégorie et service; le filtre par
  territoire existe pour les rapports (lot K1), pas pour `GET /api/demandes`. Le garder (évolution de l'API) ou
  l'ôter du schéma.
- **Q-E05-1 — Barre supérieure de la référence E05** : le schéma de référence dessine la recherche et le compte en
  boîtes de 32 px de haut; les schémas E01 à E08 les portent à **44 px** (règle des cibles, § 4 du cadre). Aligner
  `E05-espace-usager.svg` sur 44 px.
- **Q-E05-2 — NAM complet dans la Fiche** : le bandeau masque le NAM; la Fiche l'affiche en entier comme
  aujourd'hui. Faut-il plutôt un geste « Afficher le NAM » journalisé ? (Aucune règle actuelle ne l'exige.)
- **Q-E07-1 — Nom de l'onglet** : « Formulaires » (référence E05) tient aussi la rédaction des notes. Le renommer
  « Notes et formulaires » allongerait la barre d'onglets; à décider avec la validation (document 03).
