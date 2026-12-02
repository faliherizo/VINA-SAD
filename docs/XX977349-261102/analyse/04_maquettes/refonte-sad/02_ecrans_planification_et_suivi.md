# Refonte SAD — écrans E09 à E16 : planification, suivi, partenaires, pilotage et administration

> Révision 2026-12-01. Suite de [`00_refonte_sad.md`](00_refonte_sad.md), dont ce document applique le cadre
> (rôles, architecture d'information, système visuel, règles communes, conventions SVG) sans le répéter. Les données
> des schémas sont **fictives** (Gaspésie, noms génériques); les libellés entre guillemets sont ceux de l'interface
> actuelle (`i18n/interface_fr.properties`), repris tels quels. La refonte **réorganise** : elle ne change ni règle
> métier, ni point d'entrée de l'API, ni droit. Les points d'entrée cités sont ceux qu'appellent aujourd'hui les
> écrans de `telesoin-ui/src/app/fonctionnalites/`.

| Écran | Schéma 1280 px | Schéma 390 px |
|---|---|---|
| E09 Agenda et planification | [`svg/E09-agenda-et-planification.svg`](svg/E09-agenda-et-planification.svg) | [`svg/E09-agenda-et-planification-390.svg`](svg/E09-agenda-et-planification-390.svg) |
| E10 Horaires, charges et continuité | [`svg/E10-horaires-charges-et-continuite.svg`](svg/E10-horaires-charges-et-continuite.svg) | empilement simple |
| E11 Routes et carte | [`svg/E11-routes-et-carte.svg`](svg/E11-routes-et-carte.svg) | empilement : liste puis carte |
| E12 Services rendus et conciliation | [`svg/E12-services-rendus-et-conciliation.svg`](svg/E12-services-rendus-et-conciliation.svg) | [`svg/E12-services-rendus-et-conciliation-390.svg`](svg/E12-services-rendus-et-conciliation-390.svg) |
| E13 Partenaires — vue de l'établissement | [`svg/E13-partenaires-etablissement.svg`](svg/E13-partenaires-etablissement.svg) | empilement : liste puis fiche |
| E13 Partenaires — portail partenaire | [`svg/E13-portail-partenaire.svg`](svg/E13-portail-partenaire.svg) | [`svg/E13-portail-partenaire-390.svg`](svg/E13-portail-partenaire-390.svg) |
| E14 Indicateurs et rapports | [`svg/E14-indicateurs-et-rapports.svg`](svg/E14-indicateurs-et-rapports.svg) | empilement simple |
| E15 Administration et paramétrage | [`svg/E15-administration-et-parametrage.svg`](svg/E15-administration-et-parametrage.svg) | navigation repliée en « Section » |
| E16 Messages et notifications | [`svg/E16-messages-et-notifications.svg`](svg/E16-messages-et-notifications.svg) | un volet à la fois |

## 0. Décisions communes à ces écrans

1. **Un espace « Agenda et tournées » à onglets.** L'entrée du rail « Agenda et tournées » ouvre un espace dont les
   onglets sont **Agenda** (E09), **Routes** (E11), **Horaires et disponibilités**, **Charges** et **Continuité**
   (E10). Aujourd'hui, ces sept écrans (`/agenda`, `/routes`, `/mon-horaire`, `/disponibilites-de-l-equipe`,
   `/horaires`, `/charge-de-travail`, `/charges-de-cas`, `/continuite`) sont des entrées de menu séparées. Chaque
   onglet garde sa propre adresse (les adresses actuelles restent valides). Les onglets offerts suivent les
   permissions : l'intervenante ne voit que « Agenda » et « Horaires et disponibilités » (son horaire).
2. **Patron liste et panneau de détail** (E09, E10, E12, E13) : à 1280 px et plus, le détail de l'élément choisi
   s'ouvre dans un panneau à droite, sans quitter la liste; le focus passe au titre du panneau (`h2`), « Fermer »
   ou Échap le rend à l'élément d'origine. Sous 1024 px, le panneau devient une page à part entière (adresse propre,
   bouton « Retour à la liste ») : jamais un panneau qui recouvre la liste.
3. **La couleur ne porte jamais seule un état** : chaque état est écrit (« Non assignée », « À confirmer »,
   « Dépassée de 3 », « Cible non atteinte »), avec au besoin une icône (⚠, ✕, ✓, 🔒) et un motif (tireté pour ce
   qui reste à assigner, barré pour ce qui est annulé, trait plein, tireté ou pointillé pour les routes).
4. **Cibles** : boutons, champs, onglets, lignes sélectionnables et blocs d'agenda font au moins **44 px**. Les
   liens isolés (« Voir les règles », « Vues (3) ») reçoivent une zone d'activation de 44 px par remplissage.
   Écart signalé à l'écran de référence : dans E05, le champ de recherche et le bouton du compte de la barre
   supérieure sont dessinés à 32 px; ces schémas les portent à **44 px** (barre de 56 px inchangée) — E05 est à
   aligner.
5. **Annonces** : chaque écran a une région `aria-live="polite"` qui reprend les messages de succès existants
   (« Intervention planifiée. », « Correction soumise : elle attend son approbation. »…) et une région
   `role="alert"` pour les refus et les blocages (motif du serveur, dans la langue choisie, saisie conservée).
6. **Actions consignées** : toute écriture est suivie d'une mention « consigné par … le … » dans le détail
   (règle commune 5 du cadre), tirée de l'historique déjà rendu par l'API.

---

## E09 — Agenda et planification

**But.** Voir et organiser, dans un même agenda, les visites, appels, téléconsultations, rencontres
interprofessionnelles, interventions conjointes et activités de coordination; planifier, assigner, déplacer,
annuler; passer au service rendu. **Rôles** : intervenant (son agenda), coordination clinique (agenda d'une équipe ou
d'un intervenant).

**Exigences servies** : 5.2, 5.3, 5.5 (réassigner une occurrence), 5.8, 5.11 (annuler, reporter une occurrence),
6.5 (avis « Votre tournée a changé »), 7.1 (accès au service rendu); addenda Q15 (lieu proposé d'après le milieu de
vie), Q16 et Q17 (priorités paramétrées).

**Disposition** ([SVG 1280](svg/E09-agenda-et-planification.svg), [SVG 390](svg/E09-agenda-et-planification-390.svg)) :
① barre supérieure; ② rail, « Agenda et tournées » actif; ③ onglets de l'espace; ④ barre d'affichage; ⑤ grille du
jour; ⑥ panneau de l'occurrence choisie; ⑦ action primaire « Planifier une intervention ».

**Composants et données.**

- ④ « Affichage » : **Jour** ou **Semaine** (bascule de deux boutons, `aria-pressed`); « Agenda de » : « Moi »,
  « Un intervenant », « Une équipe » puis la liste des équipes ou intervenants; « Précédent », « Aujourd'hui »,
  « Suivant »; rappel « heures du fuseau » de l'établissement.
- ⑤ Vue **Jour d'une équipe** : une colonne **« À assigner »** (les occurrences sans intervenant, bordure tiretée et
  mot « Non assignée »), puis une colonne par intervenant (nom, profession, heures prévues). Chaque bloc :
  heure, usager (ou « Sans usager » pour une rencontre ou une coordination), mode, et au besoin un constat écrit
  (« ⚠ Hors quart » : avertissement accepté avec motif; « Annulée », texte barré). Vue **Semaine** : sept colonnes
  de jours, chacune « {jour} — {n} intervention(s) ». Vue **Jour de « Moi »** : la liste de la journée (variante
  390).
- ⑥ Panneau : service, usager, date et heures, « Fenêtre : de … à … », mode et priorité, lieu, compétences requises,
  participants, série (« Se répète » : chaque jour, chaque semaine…), rattachement à une demande ou à un plan,
  consignes de sécurité de l'usager (lues du dossier, E05), « Planifiée par … le … ». Gestes : « Assigner »,
  « Déplacer », « Annuler », « Service rendu ». Lien vers les « Avis d'affectation » à lire.
- ⑦ « Planifier une intervention » ouvre le formulaire actuel, réorganisé en trois groupes (`fieldset`) :
  **Quoi** (équipe responsable, mode, service, priorité, compétences requises), **Pour qui et où** (usager
  facultatif, lieu « Proposé d'après le milieu de vie de l'usager (…); modifiable au besoin »), **Quand** (premier
  jour, fenêtre, durée, « Récurrence » : « Non : intervention unique », « Chaque jour », « Chaque semaine », nombre
  d'occurrences ou « Ou jusqu'au »).

**Gestes.**

| Geste | Effet | Point d'entrée |
|---|---|---|
| Changer d'affichage, de période ou d'agenda | Recharge la grille | `GET /api/planification/agenda`, `GET /api/planification/equipes/{equipe}/agenda`, `GET /api/planification/equipes` |
| Planifier une intervention | Crée l'intervention et ses occurrences | `POST /api/planification/interventions`; lieu proposé : `GET /api/planification/usagers/{usager}/lieu-par-defaut` |
| Assigner (une occurrence ou « Cette occurrence et les suivantes de la série ») | Contrôle d'assignation : 409 = avertissements à accepter avec un « Motif d'acceptation », 422 = « Assignation bloquée par la règle de l'établissement » | `POST /api/planification/occurrences/{id}/assignation` |
| Déplacer (« Nouveau début ») | Recontrôle les participants | `POST /api/planification/occurrences/{id}/deplacement` |
| Annuler (« Motif de l'annulation ») | Occurrence annulée, série intacte | `POST /api/planification/occurrences/{id}/annulation` |
| Service rendu | Ouvre le détail de l'occurrence à rendre (E12) | `/agenda/occurrences/:occurrence/service-rendu` |
| Lire un avis d'affectation, « J'en prends connaissance » | Avis marqué lu | `GET /api/planification/mes-avis-d-affectation`, `POST …/{id}/prise-de-connaissance` |
| Reconnaître ou retirer une compétence (coordination) | Déplacé dans la fiche de l'intervenant (onglet Horaires, E10) | `GET/POST /api/planification/intervenants/{intervenant}/competences` |

**États.**

| État | Ce qui s'affiche |
|---|---|
| Chargement | Grille en squelette, « Chargement de l'agenda… » annoncé une fois |
| Rien choisi | « Choisissez qui afficher. » |
| Vide | « Aucune intervention ce jour-là. » dans la colonne ou la journée |
| Rempli | Schéma |
| Formulaire ouvert | Formulaire de planification en dialogue modal (`role="dialog"`, focus piégé dans le dialogue seulement, rendu à « Planifier une intervention » à la fermeture); au téléphone, page plein écran |
| Avertissements | « Avertissements : acceptez-les en donnant un motif. » — liste des conflits en clair, champ « Motif d'acceptation », bouton « Accepter et assigner » |
| Blocage | `role="alert"` : « Assignation bloquée par la règle de l'établissement : » suivi des conflits |
| Erreur | Message du serveur, saisie conservée, bouton « Réessayer » |
| Refus | Agenda d'une équipe hors de sa portée : motif du serveur, l'agenda de « Moi » reste offert |

**Accessibilité.** Ordre de tabulation : actions de la page, onglets, barre d'affichage, puis la grille colonne par
colonne (de haut en bas), puis le panneau. La grille n'est pas un tableau de cellules vides : chaque colonne est
une région nommée (« J. Tremblay, infirmière, 5 h 15 prévues ») contenant une **liste ordonnée** de boutons, chacun
au nom complet (« 08:30 à 09:15, Louise Tremblay, soins de plaie, visite à domicile, priorité haute »). Les heures
de la marge sont décoratives (`aria-hidden`). Le bloc choisi porte `aria-current="true"` et un contour de 3 px.
Annonces : « Intervention planifiée. », « Intervenants assignés : … », « Occurrence déplacée. », « Occurrence
annulée. », « Des avertissements attendent un motif. ». Aucun glisser-déposer n'est nécessaire (WCAG 2.5.7) :
« Déplacer » ouvre un champ « Nouveau début ».

**Largeurs.** 1680 : vue Semaine de l'équipe et panneau côte à côte, colonnes plus larges. 1280 : schéma. 768 : rail
en « Menu »; la grille garde au plus cinq colonnes visibles avec « Intervenants 1 à 5 sur 8 » et ses boutons
« Précédents » et « Suivants » — jamais de défilement horizontal de page; le panneau devient une page. 390 : liste
de la journée en fiches (schéma 390), « Section » en liste déroulante, « Autres actions » regroupe Assigner,
Déplacer, Annuler.

**Écrans actuels réunis** : `/agenda` (agenda, planification, assignation, compétences reconnues, avis
d'affectation).

---

## E10 — Horaires, charges et continuité

**But.** Tenir les horaires et absences, mesurer la charge de travail et la charge de cas d'une équipe, et assurer
la continuité : remplacer un intervenant absent, transférer une charge, suspendre et reprendre les services,
décider des changements de situation. **Rôles** : coordination clinique; l'intervenant y voit « Mon horaire » et
déclare ses absences.

**Exigences servies** : 5.1, 5.4, 5.5, 5.9, 5.10, 5.11, 5.12, 2.7; addenda Q20 (continuité lors d'une absence ou
d'un remplacement), Q32 (horaires gérés dans la solution, sans import RH).

**Disposition** ([SVG](svg/E10-horaires-charges-et-continuite.svg), onglet Charges) : ① barre; ② rail; ③ onglets
(Charges actif); ④ filtres; ⑤ charge de travail par intervenant; ⑥ charges de cas comparées à la cible;
⑦ panneau « Absences et continuité ».

**Composants et données.**

- **Onglet Horaires et disponibilités** : en tête, la semaine de l'équipe (« {jour} — {n} disponible(s) sur
  {m} », « Heures disponibles », « Absence ({type}) : début – fin »); un clic sur un intervenant ouvre son horaire
  dans le panneau : « Horaire type » et ses « Versions de l'horaire », « Exceptions et absences »; gestes
  « Nouvelle version de l'horaire », « Prévoir une exception », « Déclarer une absence ». Pour l'intervenant :
  « Mon horaire » seul.
- **Onglet Charges** (schéma) : ④ « Équipe », « Du », « Au », « Territoire de l'usager », « Type d'activité »,
  « Afficher ». ⑤ « Heures planifiées et réalisées par intervenant » : Intervenant, Planifié, Réalisé, Écart, Taux,
  Direct planifié, Direct réalisé, et la ligne des activités sans intervenant; « Par type d'activité » en second
  tableau, replié. ⑥ « Usagers attribués à chaque intervenant et cible » : Intervenant, Port d'attache, Usagers,
  Cible, **État écrit** (« Dépassée de 3 », « Dans la cible », « Sans cible »); « Par territoire et par programme »
  replié; lien vers les usagers rattachés sans intervenant (« Attribuer un usager »).
- ⑦ **Absences et continuité** : les absences de la période avec le nombre d'interventions à couvrir et
  « Remplacer {intervenant} »; « Transférer une charge »; « Suspendre des services »; « Changements de situation »
  à décider (hospitalisation, hébergement, décès, retour à domicile).
- **Onglet Continuité** : les trois formulaires actuels (« Remplacer un intervenant », « Suspendre les services d'un
  usager », « Transférer une charge ») en trois sections, avec « Transferts récents ». Le panneau ⑦ y mène
  directement, prérempli.

**Gestes.**

| Geste | Point d'entrée |
|---|---|
| Lire la semaine de l'équipe, l'horaire d'un intervenant | `GET /api/horaires/equipes`, `GET /api/horaires/equipes/{equipe}/semaine`, `GET /api/horaires/intervenants`, `GET /api/horaires/intervenants/{intervenant}`, `GET /api/horaires/mon-horaire` |
| Nouvelle version, exception, absence (et leur annulation motivée) | `POST /api/horaires/intervenants/{i}/versions`, `…/exceptions`, `…/absences`, `POST /api/horaires/mon-horaire/absences`, `POST /api/horaires/exceptions/{e}/annulation`, `POST /api/horaires/absences/{a}/annulation` |
| Afficher la charge de travail | `GET /api/charges/travail` |
| Afficher la charge de cas, attribuer, terminer une attribution | `GET /api/charges/cas`, `GET /api/charges/cas/usagers/{usager}`, `POST /api/charges/cas/attributions`, `POST /api/charges/cas/attributions/{a}/fin`, `GET /api/registre-usagers/charge-des-territoires` |
| Remplacer (occurrences à venir, remplaçants et leurs conflits) | `GET /api/planification/intervenants/{i}/occurrences-a-remplacer`, `GET /api/planification/occurrences/{o}/remplacants`, `POST /api/planification/occurrences/{o}/remplacement` |
| Suspendre, reprendre | `GET/POST /api/planification/usagers/{usager}/suspensions`, `POST /api/planification/suspensions/{s}/reprise` |
| Transférer une charge (aperçu puis transfert) | `POST /api/planification/transferts/apercu`, `POST /api/planification/transferts`, `GET /api/planification/transferts` |
| Décider d'un changement de situation | `GET /api/interfaces/changements-de-situation`, `POST …/{changement}/suspension`, `…/ecart`, `…/prise-en-acte` |

**États.** Chargement (« Chargement… » dans chaque carte); vide (« Aucune activité sur cette période. », « Aucun
intervenant ne répond à ce filtre. », « Aucune charge à transférer. », « Aucune suspension pour cet usager. »);
rempli; formulaire ouvert (dialogue de remplacement : « Remplaçants possibles » avec « proposable » ou « bloqué »
écrits, « Motif », « Précision (facultative) »); aperçu de transfert (« Aperçu du transfert affiché; rien n'est encore
transféré. », éléments qui passent et ceux qui restent avec leur raison); erreur et refus (motif du serveur).

**Accessibilité.** Tableaux de données avec `caption` (« Heures planifiées et réalisées par intervenant ») et `th`
de colonne et de ligne; écarts négatifs écrits avec le signe moins et lus « moins 1 heure 45 » (texte masqué
visuellement); l'état de la cible est un mot, la pastille n'ajoute que la couleur. Ordre : filtres, tableaux,
panneau. Annonces : « Charge de travail du … au … affichée. », « Intervenant remplacé. », « Services suspendus. »,
« Charge transférée. ».

**Largeurs.** 1680 : les deux tableaux côte à côte, panneau à droite. 1280 : schéma. 768 : panneau ⑦ sous les
filtres (les absences d'abord : c'est l'urgence du jour), tableaux pleine largeur. 390 : chaque ligne de tableau
devient une fiche (« J. Tremblay — planifié 31 h 30, réalisé 29 h 45, taux 94 % »), filtres derrière un bouton
« Filtres ».

**Écrans actuels réunis** : `/mon-horaire`, `/disponibilites-de-l-equipe`, `/horaires`, `/charge-de-travail`,
`/charges-de-cas`, `/continuite`, `/changements-de-situation`.

---

## E11 — Routes et carte

**But.** Produire et ajuster les routes d'une équipe pour un jour, les appliquer aux assignations, comparer la route
exécutée au plan, et traiter les interventions impossibles à placer. **Rôle** : coordination (répartiteur). La
tournée de l'intervenante reste mobile (6.4, 6.8, 6.9).

**Exigences servies** : 6.1, 6.2, 6.3, 6.5, 6.6, 6.7 (et la vue de suivi de 6.4).

**Disposition** ([SVG](svg/E11-routes-et-carte.svg)) : ① barre; ② rail; ③ onglets (Routes actif); ④ équipe, jour,
bascule « Plan » / « Route exécutée », « Relancer l'optimisation »; ⑤ carte; ⑥ liste ordonnée des visites;
⑦ interventions non affectées et anomalies; ⑧ « Appliquer le plan aux assignations ».

**Composants et données.**

- Ligne de version : « Version {n} — {origine}, par {par} le {le}. {routes} route(s), … » (chaque version est
  conservée : optimisation, relance après verrou, modification à la main, réaffectation).
- ⑤ **Carte** (MapLibre sur le fond de carte auto-hébergé; schéma SVG si aucun fond n'est configuré, comme
  aujourd'hui) : point de départ (carré, nommé), visites numérotées dans l'ordre, une route par intervenant
  distinguée par **le style du trait** (plein, tireté, pointillé) et par sa légende écrite (« J. Tremblay — trait
  plein, 4 visites, 42 km »), jamais par la seule couleur.
- ⑥ **Liste ordonnée des visites — alternative textuelle complète de la carte** : une section repliable par route
  (« Route de J. Tremblay — 4 visites, 42 km, trajet 1 h 05 »), et pour chaque visite : Rang, Lieu et
  intervention (usager, service, fenêtre), Arrivée, Départ, Trajet, Distance, l'état « 🔒 Verrouillée », et un
  bouton « ⋯ » (« Modifier la visite 2 de J. Tremblay ») qui ouvre : « Monter », « Descendre », « Déplacer
  vers… », « Verrouiller la visite chez … » ou « Aucun verrou »; la ligne « Retour » au point de service clôt la
  route.
- Bascule **Route exécutée** : mêmes rangées avec « Arrivée prévue », « Arrivée réelle », « Écart » (« +12 min »),
  « Constat » (« À motiver », « Aucun écart », « hors séquence ») et « Motiver l'écart » (motif au référentiel).
- ⑦ « Interventions non affectées » avec leur raison (« aucun intervenant compétent », hors des quarts, plus de
  place, « Lieu inconnu ») et « Déplacer vers… »; « Anomalies de planification » (sans intervenant, impossible à
  placer, chevauchement) en lien vers leur liste.
- ⑧ « Appliquer le plan aux assignations » ouvre un dialogue : « Motif de la réaffectation » (obligatoire),
  « Précision (facultative) », « Motif d'acceptation des avertissements » (« Requis seulement si les contrôles
  d'assignation lèvent des avertissements. »).
- Action rare, sous « Plus d'actions » et selon la permission : « Reprendre les tracés manquants ».

**Gestes.**

| Geste | Point d'entrée |
|---|---|
| Lire le plan | `GET /api/planification/equipes/{equipe}/routes` |
| Optimiser, relancer | `POST …/routes/optimisation` |
| Verrouiller, retirer un verrou | `POST …/routes/verrous` |
| Monter, descendre, déplacer vers | `POST …/routes/modification` (refus si une fenêtre, le quart ou une compétence ne tient plus) |
| Appliquer aux assignations | `POST …/routes/application` (avis « Votre tournée a changé » à chaque intervenant touché) |
| Comparer au réalisé, motiver un écart | `GET …/routes/execution`, `POST …/routes/execution/justifications` |
| Relever les anomalies | `GET /api/planification/equipes/{equipe}/anomalies` |

**États.** Chargement (carte et liste en squelette); vide (« Aucun plan pour cette équipe ce jour-là : lancez
l'optimisation. », bouton « Optimiser les routes »); rempli; tout placé (« Toutes les interventions du jour ont une
route. »); formulaire ouvert (dialogue d'application); modification refusée (`role="alert"`, raison du serveur);
service cartographique indisponible (carte remplacée par le schéma, liste intacte); erreur et refus.

**Accessibilité.** La carte est `role="img"` avec un nom (« Carte de 3 routes de l'équipe SAD Gaspé-Nord, le
1er décembre; la liste qui suit en donne le détail ») et n'est **jamais** nécessaire : tout ce qu'elle montre et
tout ce qu'on peut y faire est dans la liste ⑥ (WCAG 1.1.1, 2.5.7). Ordre de tabulation : ④, ⑧, liste ⑥ (avant
la carte dans le DOM), ⑦, puis la carte (zoom au clavier, facultatif). Section de route : bouton à
`aria-expanded`. Contraste des traits ≥ 3:1 sur le fond de carte (1.4.11). Annonces : « Verrouillée chez … :
relancez l'optimisation. », « Plan appliqué », « {n} intervention(s) réaffectée(s), {m} avis envoyé(s). », « Le
motif de l'écart est consigné. ».

**Largeurs.** 1680 : carte et liste à parts égales. 1280 : schéma. 768 : liste pleine largeur, puis carte
dessous (hauteur fixe), puis non affectées. 390 : liste en fiches (« 1 · L. Tremblay — Gaspé, arrivée 08:22,
trajet 22 min, 14 km »), carte derrière un bouton « Afficher la carte » (`aria-expanded`).

**Écrans actuels réunis** : `/routes` (plan, carte, route exécutée, anomalies de planification, reprise des tracés).

---

## E12 — Services rendus et conciliation

**But.** Confirmer les services, repérer et régler les écarts entre autorisé, planifié, rendu et facturé, approuver
les corrections, suivre l'état des interventions et rapprocher les factures des prestataires. **Rôles** :
intervenant (confirmer son service, proposer une correction), coordination (file des écarts, approbation, suivi),
gestion (factures).

**Exigences servies** : 5.6, 7.1, 7.2, 7.3, 7.4, 7.5, 7.6, 9.1; addenda Q27 (heures autorisées CES/AAD comme
« autorisé » du rapprochement; aucune heure effectuée importée).

**Disposition** ([SVG 1280](svg/E12-services-rendus-et-conciliation.svg),
[SVG 390](svg/E12-services-rendus-et-conciliation-390.svg)) : ① barre; ② rail, « Services rendus » actif;
③ onglets « File des écarts », « Corrections à approuver (n) », « Suivi des interventions », « Factures des
prestataires »; ④ filtres; ⑤ « Occurrences en écart »; ⑥ panneau de l'occurrence choisie.

**Composants et données.**

- ④ « Du », « Au » (31 jours au plus), « Équipe » (« Toutes mes équipes »), « Afficher »; totaux « Du … au … : {n}
  occurrence(s) en écart sur {m} rapprochée(s) ».
- ⑤ Tableau : Quand, Usager et service, Planifié, Rendu, Facturé, **Écart écrit** — les sept natures de l'API :
  sans autorisation, hors autorisation, non confirmé, non entièrement réalisé, service différent du planifié, durée
  différente du planifié (avec la valeur : « Durée : +25 min »), facturé en écart. Puis « Facturé sans occurrence
  planifiée ».
- ⑥ Panneau (reprend l'écran actuel « Service rendu ») : « Ce qui était prévu » (début, fin, durée prévue, usager,
  équipe, service planifié, lieu, intervenants), « Autorisé » (demande ou plan en vigueur; pour le CES/AAD, les
  heures autorisées au dossier), « Service rendu et ses versions » (statut de réalisation, tâches réalisées, motif,
  provenance, « Approuvée par … » ou « Refusée par … »), « Écarts » avec la tolérance de l'établissement. Gestes :
  « Confirmer le service » (si rien n'est confirmé), « Proposer une correction », « Ouvrir l'occurrence ».
- Formulaire « Confirmer le service » : « Mécanisme de confirmation » (seuls ceux offerts au profil : par
  l'intervenant assigné, saisie administrative avec « Provenance (feuille de route, appel…) », et ceux que
  l'établissement active), « Statut de réalisation », « Durée effective », « Tâches réalisées », « Motif (exigé) »
  quand le service n'est pas entièrement réalisé, « Précision du motif ».
- Onglet **Corrections à approuver** : « Proposée : version n », « Par … — motif : … », « Approuver », « Refuser »
  (« Motif (obligatoire pour refuser) »); sa propre correction est en lecture (« Votre propre correction : une autre
  personne en décide. »).
- Onglet **Suivi des interventions** : « Décompte par état » (planifiée, réalisée, partiellement réalisée,
  refusée, reportée, annulée, non assignée), puis la liste filtrée par « État » et « Intervenant ».
- Onglet **Factures des prestataires** : choix du prestataire, « Tarifs des ententes », « Importer une facture »,
  « Factures reçues » (« Approuvée. », « Contestée. », « À décider. »), rapport ligne par ligne (Ligne, NAM masqué,
  Jour, Service, Quantité, Facturé, Au tarif, Écarts), « Décision » motivée; le format d'import du prestataire
  (essai à blanc, mise en vigueur) est un sous-écran de cet onglet.

**Gestes.**

| Geste | Point d'entrée |
|---|---|
| Afficher la file des écarts | `GET /api/services-rendus/ecarts` |
| Ouvrir l'occurrence, confirmer le service | `GET/POST /api/services-rendus/occurrences/{occurrence}` (et `…/appels`, `…/consultations` pour les preuves) |
| Proposer une correction | `POST /api/services-rendus/{service}/corrections` |
| Approuver ou refuser | `GET /api/services-rendus/corrections`, `POST /api/services-rendus/{service}/corrections/{numero}/decision` |
| Suivi des interventions | `GET /api/services-rendus/suivi-des-interventions` |
| Tarifs, grilles, format, import et décision de facture | `/api/facturation/partenaires/{p}/tarifs`, `…/grilles`, `…/grilles/essai`, `…/format`, `/api/facturation/formats/{v}/essais`, `…/activation`, `/api/facturation/factures/{f}`, `…/decision` |

**États.** Chargement (« Chargement de l'occurrence… »); vide (« Aucun écart sur cette période. », « Aucune
correction n'attend d'approbation. », « Aucune facture reçue. »); rempli; formulaire ouvert (confirmation ou
correction, dans le panneau); occurrence annulée (« Occurrence annulée à la planification : il n'y a pas de service à
confirmer. »); aucun mécanisme (« Aucun mécanisme de confirmation ne vous est offert pour cette occurrence. »);
correction en attente (« La version n attend son approbation par une autre personne. »); erreur (motif exigé
manquant : le champ est nommé, focus porté sur lui); refus (motif du serveur).

**Accessibilité.** Le tableau ⑤ est un tableau de données dont chaque ligne contient un bouton « Voir l'occurrence du
{jour} » (la ligne entière n'est pas un piège à clic); la ligne choisie porte `aria-current`. La nature de l'écart est
écrite; la pastille n'est qu'un renfort. Ordre : onglets, filtres, totaux, tableau, panneau. Annonces : « Service
confirmé. », « Correction soumise : elle attend son approbation. », « Correction approuvée. », « Correction
refusée. », « Facture rapprochée ». Champs obligatoires marqués par le mot « (exigé) », pas par une couleur.

**Largeurs.** 1680 : tableau et panneau côte à côte, colonnes « Autorisé » visible. 1280 : schéma. 768 : panneau en
page. 390 : fiches empilées (schéma 390), filtres derrière « Filtres : … », onglets en « Section ».

**Écrans actuels réunis** : `/services-rendus`, `/agenda/occurrences/:occurrence/service-rendu`,
`/suivi-des-interventions`, `/factures-des-prestataires`, `/formats-de-factures`.

---

## E13 — Partenaires et portail

### E13 a — Vue de l'établissement

**But.** Tenir le répertoire des partenaires (EÉSAD, RPA, RI, RTF, autres fournisseurs autorisés), leurs ententes,
comptes et disponibilités; suivre les mandats confiés, les échanges, signalements, pièces et services déclarés hors
plan. **Rôles** : coordination, gestion des partenaires.

**Exigences servies** : 8.1, 8.3 (règles par type, lues ici, administrées en E15), 8.4, 8.5, 8.6; addenda Q15
(personnel du milieu de vie comme partenaire), Q27 et Q37 (CES/AAD et EÉSAD), Q35 (communications avec les
partenaires).

**Disposition** ([SVG](svg/E13-partenaires-etablissement.svg)) : ① barre; ② rail, « Partenaires » actif;
③ onglets « Répertoire », « Mandats en cours (n) », « Services déclarés hors plan (n) »; ④ recherche et filtres;
⑤ liste des partenaires; ⑥ fiche; ⑦ ententes et comptes du portail; ⑧ « Inscrire un partenaire ».

**Composants et données.** ⑤ chaque partenaire : nom, type et territoires, **statut écrit** (« Actif »,
« Suspendu »), mandats en cours et capacité (« 12 mandats sur 15 », « Capacité atteinte »). ⑥ « Fiche de … » :
version et statut, coordonnées, responsable principal, territoires desservis, services offerts, capacité,
disponibilités déclarées par le partenaire, « Modifier ou suspendre » (« Motif de la suspension »). ⑦ « Ententes »
(référence, services couverts, période; « Aucune entente : le partenaire ne peut recevoir d'orientation. »),
« Comptes du portail » (« Rattacher un compte », « Retirer » motivé), « Versions de la fiche » (repliées), règles du
type et lien vers E15. Onglet **Mandats en cours** : par mandat, « Messages », « Signalements » (« Prendre en
charge », « Suite donnée »), pièces ouvertes au partenaire et pièces déposées (quarantaine), « Écrire au
partenaire », « Mettre fin au mandat ». Onglet **Services déclarés hors plan** : « Reconnaître » ou « Contester »
(« Motif de la contestation »).

**Gestes.** Répertoire : `GET/POST /api/partenaires`, `GET /api/partenaires/{id}`, `/api/partenaires/{p}/versions`,
ententes, `GET /api/partenaires/{p}/disponibilites`. Mandats : `GET /api/mandats-partenaires`,
`POST /api/mandats-partenaires/{m}/messages`, `POST …/{m}/fin`,
`POST /api/mandats-partenaires/signalements/{s}/prise-en-charge`, `…/{m}/pieces`, `…/{m}/pieces-deposees`,
`…/{m}/services-declares`.

**États.** Chargement; vide (« Aucun partenaire au répertoire. », « Aucun mandat confié à un partenaire sur les
demandes de vos équipes. », « Aucun service déclaré hors plan. »); rempli; formulaire ouvert (fiche, entente,
rattachement : dans le panneau ⑥); échanges retenus (« Échanges retenus : l'usager n'admet pas le partage. »);
erreur et refus.

**Accessibilité.** Liste ⑤ : boutons « Ouvrir la fiche de {nom} », `aria-current` sur le choisi. Fiche : liste de
définitions (`dl`) pour les coordonnées. Annonces : « Partenaire inscrit au répertoire. », « Nouvelle version de la
fiche enregistrée. », « Entente inscrite. », « Compte rattaché au partenaire. », « Message envoyé à … »,
« Signalement pris en charge. ».

**Largeurs.** 1680 : liste, fiche et mandats du partenaire en trois colonnes. 1280 : schéma. 768 : liste puis fiche en
page. 390 : liste en fiches, fiche en page, ententes en fiches.

### E13 b — Portail partenaire

**But.** Donner au partenaire autorisé, et à lui seul, ce que son mandat exige : demandes orientées, mandats,
échanges, signalements, visites à confirmer, services hors plan, pièces, disponibilités, plans partagés en lecture
seule. **Rôle** : `PARTENAIRE` (compte rattaché à un seul partenaire).

**Exigences servies** : 8.2, 8.3 (minimum nécessaire selon les règles du type), 8.4, 8.5, 8.6, 7.6 (confirmation par
le partenaire); addenda Q18 (PSI en lecture seule), Q27 (l'EÉSAD confirme et signale les écarts).

**Disposition** ([SVG 1280](svg/E13-portail-partenaire.svg), [SVG 390](svg/E13-portail-partenaire-390.svg)) :
① barre du portail (sans recherche d'usager, sans tâches); ② rail propre au portail : « Accueil du portail »,
« Demandes orientées », « Mes mandats », « Visites à confirmer », « Plans partagés », « Mes disponibilités » — seules
les entrées que les règles du type ouvrent sont offertes; ③ « Avis — les actions requises d'abord »; ④ demande
orientée; ⑤ mandats; ⑥ visites; ⑦ plans partagés.

**Composants et données.** Phrase de portée sous le titre : ce que les règles du type ouvrent. ③ avis relus des
faits (nouvelles demandes, demandes retirées, mandats terminés, messages de l'établissement, signalements pris en
charge, échéances, fins d'entente), chacun avec **son bouton** (« Voir la demande », « Confirmer la visite », « Lire
le message ») et le mot « Action requise » ou « Information ». ④ « Demandes orientées vers vous » : usager (si les
règles le montrent), service, objet, motif, « Orientée le … · échéance … », « Accepter », « Refuser » (« Motif du
refus »), « Commenter ». ⑤ « Mes mandats » : « Suivi par {équipe} · confié le … », état écrit, échanges et
signalements, « Écrire à l'établissement », « Signaler un écart » (« Nature », « Description »). ⑥ « Visites de vos
mandats » (31 derniers jours) : état écrit (« À confirmer », « Confirmée »), « Confirmer la visite du … ».
⑦ « Plans partagés avec vous » : « Votre rôle : … Accès jusqu'au … », « Lire le plan » (« Lecture seule : ce plan ne
se modifie que par l'établissement. »). Pages des entrées du rail : mêmes composants en liste complète, plus
« Déclarer le service » (hors plan) et « Mes disponibilités » (« Places disponibles », « Déclarer »).

**Gestes.** `GET /api/portail-partenaire`; `POST /api/portail-partenaire/orientations/{o}/reponse` (accepter,
refuser), `…/commentaires`; `POST /api/portail-partenaire/mandats/{m}/messages`, `…/signalements`,
`…/pieces-deposees`, `…/services-declares`; `GET /api/portail-partenaire/pieces/{id}/contenu`;
`GET /api/portail-partenaire/plans`, `…/plans/{acces}`; `/api/portail-partenaire/disponibilites`;
`GET /api/services-rendus/partenaire/occurrences` et la confirmation `PAR_LE_PARTENAIRE` sur
`POST /api/services-rendus/occurrences/{occurrence}`.

**États.** Chargement; vide (« Aucun avis. », « Aucune demande ne vous est orientée. », « Aucun mandat ne vous est
confié. », « Aucune visite de vos mandats ces 31 derniers jours. », « Aucun plan partagé avec vous. »); rempli;
formulaire ouvert (refus, commentaire, message, signalement : sous la demande ou le mandat, jamais en surimpression);
portail fermé (partenaire suspendu, type sans portail, compte non rattaché, hors des plages horaires d'accès) : page
qui dit pourquoi et qui joindre; second facteur exigé par le type; erreur et refus.

**Accessibilité.** Noms accessibles complets, déjà livrés : « Accepter la demande de {usager} », « Refuser la demande
de {usager} », « Confirmer la visite du {heure} », « Écrire à l'établissement au sujet de {usager} ». Ordre : avis,
demandes, mandats, visites, plans. Annonces : « Demande acceptée : un mandat vous est confié. », « Demande
refusée. », « Message envoyé. », « Signalement envoyé. », « Service déclaré ». Cibles de 44 px : le portail sert du
personnel de milieu de vie et de petites entreprises, souvent sur téléphone.

**Largeurs.** 1680 et 1280 : schéma (avis pleine largeur, puis deux colonnes). 768 : une colonne, rail en « Menu ».
390 : schéma 390 — avis d'abord, boutons pleine largeur, « Accepter » et « Refuser » côte à côte (159 px chacun).

**Écrans actuels réunis** (E13 a et b) : `/partenaires` (répertoire, ententes, comptes, disponibilités),
`/mandats-partenaires` (messages, signalements, pièces partagées et déposées, services déclarés),
`/portail-partenaire` (avis, demandes, mandats, visites, services déclarés, pièces, disponibilités, plans partagés).

---

## E14 — Indicateurs et rapports

**But.** Suivre les cibles de Santé Québec applicables au SAD, produire et filtrer des rapports, enregistrer des vues,
remonter au détail, composer des rapports et tableaux de bord, consulter le dictionnaire de données et extraire.
**Rôles** : pilotage (direction, qualité), extraction (profils d'évaluation).

**Exigences servies** : 11.1, 11.2, 11.3; addenda Q33 (cibles : délais d'attente et nombre d'usagers en attente d'un
premier service; aucun entrepôt distinct), Q22 et Q23 (périmètre SAD des données transmises, lu ici sans
changement).

**Disposition** ([SVG](svg/E14-indicateurs-et-rapports.svg)) : ① barre; ② rail, « Indicateurs » actif; ③ onglets
« Cibles de Santé Québec », « Rapports », « Constructeur », « Tableaux de bord », « Dictionnaire », « Extraction »
(titres complets dans chaque page : « Constructeur de rapports », « Dictionnaire de données », « Extraction des
données d'évaluation »); ④ « Date du suivi », « Afficher le suivi », « Exporter en CSV »; ⑤ trois cartes
d'indicateur; ⑥ ventilation par programme-service; ⑦ tranches de l'attente, cibles fixées, vues enregistrées.

**Composants et données.** ⑤ « Usagers en attente d'un premier service » (usagers distincts, demandes, inscrites en
liste), « Durée de l'attente en cours » (médiane à la date du suivi), « Attente écoulée jusqu'au premier service »
(90 derniers jours) : mesure, « Cible », écart, **statut écrit** (« ✓ Cible atteinte », « ✕ Cible non atteinte »,
« Sans mesure sur la période », « À fixer par l'établissement »). Rappel de définition : « L'attente commence à la
réception de la demande et prend fin à sa première prestation. » ⑥ ventilation par programme-service, service et
priorité; chaque ligne ouvre le détail par usager selon les droits. ⑦ tranches en barres **étiquetées de leur
valeur** (« 15 usagers »), « Cibles fixées par l'établissement » (versions, « Déclarer une cible » : portée,
valeur, « Valide du », « Valide au », source), vues enregistrées. Onglet **Rapports** : « Rapports offerts »,
« Filtrer le rapport » (Colonne, Comparaison, Valeur), tri par en-tête, « Enregistrer cette vue » (« Partager
avec »), « Détail — … », « Exporter en CSV ».

**Gestes.** Cibles : `GET/POST /api/rapports/cibles`, rapports d'attente `/api/rapports/{code}` et `…/detail`.
Rapports : `GET /api/rapports`, `GET /api/rapports/{code}`, `…/detail`, `…/csv`, `GET/POST/DELETE /api/rapports/vues`.
Constructeur : `/api/rapports/analytique/catalogue`, `…/apercu`, `…/csv`, `…/enregistres`. Tableaux de bord :
`POST /api/rapports/analytique/graphique`. Dictionnaire : `GET /api/rapports/dictionnaire-de-donnees[/csv]`.
Extraction : `GET /api/extraction/{jeu}.{csv,json,xlsx,pdf}`, `GET /api/extraction/dictionnaire`.

**États.** Chargement; aucune cible (« Aucune cible n'est fixée : chaque indicateur est « à fixer par
l'établissement ». »); aucune donnée (« Aucune donnée sur cette période. Ce n'est pas un résultat nul… »); filtres
sans résultat (« Aucune ligne ne correspond aux filtres. Retirez un filtre pour élargir. »); rempli; formulaire
ouvert (déclarer une cible, enregistrer une vue); suivi impossible (« Le suivi n'a pas pu être produit pour cette
date. »); fonction non ouverte (« Le constructeur de rapports ne vous est pas ouvert. »); refus d'extraction (« L'extraction
est réservée aux profils d'évaluation. »).

**Accessibilité.** Carte d'indicateur : `h2` puis valeur, cible, écart et statut en texte; aucune valeur portée par
la seule couleur ou la seule longueur de barre. Graphique : `role="img"` nommé, et bouton « Voir en tableau » qui
donne les mêmes chiffres. Tableau : `aria-sort` sur la colonne triée, annonce « Rapport trié par {colonne}, ordre
croissant. ». Annonces : « Cible déclarée. », « Vue « … » enregistrée. », « Filtre ajouté : … ».

**Largeurs.** 1680 : quatre cartes en rangée (ajout de « Demandes en attente »). 1280 : schéma. 768 : cartes sur deux
colonnes, ⑦ sous ⑥. 390 : une carte par rangée, tableau ⑥ en fiches, onglets en « Section ».

**Écrans actuels réunis** : `/rapports` (rapports, vues, cibles de Santé Québec), `/constructeur-de-rapports`,
`/tableaux-de-bord`, `/dictionnaire-de-donnees`, `/extraction`. Le « Tableau de bord populationnel » (`/tableau-bord`,
alertes de télésurveillance) n'y est pas repris : la télésurveillance est hors périmètre (addenda Q14).

---

## E15 — Administration et paramétrage

**But.** Un espace distinct, hors de la journée clinique, pour tout ce qui se configure sans développement :
organisation et paramètres locaux, référentiels et libellés, outils cliniques, accès et partenaires, données et
conformité, exploitation. **Rôles** : `ADMINISTRATION` (pilote fonctionnel), `EXPLOITATION` (exploitant).

**Exigences servies** : 1.2, 1.3, 4.10, 8.3 (règles par type de prestataire), 11.4, 12.1, 12.2; addenda Q13 (format
RSIPA paramétrable), Q17 (niveaux de priorité et délais cibles), Q25 (matrice de signatures), Q34 (administration
autonome), Q39 (paramétrage propre à chaque établissement), Q6 et Q7 (interfaces I-CLSC, dans « Exploitation »).

**Disposition** ([SVG](svg/E15-administration-et-parametrage.svg)) : ① barre; ② rail, « Administration » actif;
③ navigation de l'administration : « Rechercher un réglage » puis groupes repliables; ④ type de référentiel et
actions; ⑤ valeurs.

**Navigation de l'administration** (groupes, écrans actuels) :

| Groupe | Écrans |
|---|---|
| Établissement | Organisation (`/organisation`), Paramètres locaux (`/parametres-locaux`), Paramètres (`/parametres`), Rattachements (`/rattachements`) |
| Listes et libellés | Référentiels (`/referentiels`), Libellés de l'interface (`/libelles-de-l-interface`), Dictionnaire des interventions (`/dictionnaire-des-interventions`) |
| Outils cliniques | Formulaires et gabarits (`/questionnaires`), Protocoles (`/protocoles`), Règles de signature (`/signatures/regles`), Cycles de vie (`/cycles-de-vie`) |
| Accès et partenaires | Comptes (`/administration`), Rôles (`/roles`), Règles par type de prestataire (`/regles-des-types-de-partenaires`), Clients externes (`/clients-externes`) |
| Données et conformité | Journal (`/journal`), Règles de consignation, Conservation, Destructions, Consentements, Import de démarrage, Évaluations du RSIPA (`/imports-rsipa`), Gouvernance de l'IA |
| Exploitation | Modules, modèles de paramétrage, interfaces (`/interfaces`, `/faits-iclsc`), intégration, incidents, sécurité, lecture analytique, billetterie, notes de version (`/exploitation/…`) |

Seuls les groupes et écrans permis sont offerts (navigation du serveur, `/api/navigation`); un groupe sans écran
permis ne s'affiche pas.

**Composants et données (schéma : Référentiels).** « Les listes de valeurs proposées dans les écrans de votre
établissement. »; « Type de référentiel » avec « {n} actives sur {m} »; « Ajouter une valeur », « Importer un fichier
CSV… », « Exporter (CSV) »; tableau « Valeurs de {type}, dans l'ordre proposé » : Code, Libellé, Code externe
(I-CLSC, SNOMED…), attributs du type (ici « Précision » exigée, critère 7.3), **État écrit** (« Active »,
« Désactivée »), « Actions » (« Monter », « Descendre », « Modifier », « Désactiver » ou « Réactiver »). Les autres
écrans gardent leur contenu actuel dans ce cadre (titre `h1`, fil d'Ariane « Administration › groupe › écran »).

**Gestes.** Référentiels : `/api/administration/referentiels/{type}` et `…/valeurs` (ajout, modification, ordre,
désactivation, import avec aperçu puis application). Paramètres : `PUT /api/administration/parametres/{module}/{cle}`
(« À partir du », historique). Paramètres locaux : `GET /api/organisation/parametres-locaux`,
`PUT …/{module}/{cle}`, `PUT /api/organisation/territoires/{code}`, `PUT /api/organisation/points-de-service/{code}`.
Libellés : `/api/interface/libelles`. Formulaires : `POST /api/questionnaires`, `…/{code}/essai`, `…/publication`,
`…/versions/{n}/retrait`. Règles par type : `/api/administration/regles-des-types-de-partenaires/{type}/versions`.
Modules : `PUT /api/exploitation/etablissements/{code}/modules/{cle}/configuration`.

**États.** Chargement (« Chargement… »); vide (« Aucun référentiel pour vos modules. »); rempli; formulaire ouvert
(« Modifier une valeur » : « Libellé français (obligatoire) », « Libellé anglais (facultatif) », code figé après
création, « Relève de », « Code externe »); aperçu d'import (« Rapport d'import, ligne par ligne » : Créée, Modifiée,
Inchangée, Refusée avec sa raison; « Rien n'a été enregistré : corrigez les lignes refusées dans le fichier. »);
recherche sans résultat; erreur et refus.

**Accessibilité.** Navigation : `nav` nommée « Administration », groupes en boutons à `aria-expanded`, écran courant
`aria-current="page"`; la recherche filtre la liste et annonce « {n} réglage(s) correspondent. ». Menu « Actions » :
bouton nommé « Actions sur « Usager absent » », menu au clavier (flèches, Échap). Annonces : « Référentiel mis à
jour », « Valeur désactivée », « Import appliqué. », « Paramètre fixé ».

**Largeurs.** 1680 : navigation, contenu et aide contextuelle en trois colonnes. 1280 : schéma. 768 : navigation
repliée en bouton « Écrans de l'administration ». 390 : « Section » en liste déroulante groupée (`optgroup`), tableau
en fiches.

**Écrans actuels réunis** : ceux du tableau ci-dessus (une trentaine d'entrées de menu aujourd'hui dispersées).

---

## E16 — Messages et notifications

**But.** Réunir, depuis la barre supérieure, les échanges sécurisés (personnes suivies, partenaires sur leurs
mandats) et les avis qui demandent un geste (affectation changée, changement de situation, correction à approuver,
tâche en retard). **Rôles** : tous (selon droits).

**Exigences servies** : 10.1, 8.6, 6.5 (avis de réaffectation), 6.7 (anomalies signalées aux responsables); addenda
Q35 (communications sécurisées entre intervenants et avec les partenaires; messagerie avec l'usager non exigée),
Q10 (courriel institutionnel).

**Disposition** ([SVG](svg/E16-messages-et-notifications.svg)) : ① barre, « Messages » actif; ② rail sans entrée
active; ③ conversations; ④ fil; ⑤ avis.

**Composants et données.** Rappel sous le titre : courriel et SMS n'envoient qu'une invitation neutre, sans
renseignement clinique. ③ « Afficher » (toutes, personnes suivies, partenaires), puis les conversations (nom,
contexte, date, « 1 non lu » écrit). ④ fil : auteur, date et heure, texte; zone « Message » et « Envoyer »; pour un
mandat, mention « Échanges consignés au mandat, vus par l'équipe responsable ». ⑤ avis, chacun avec sa nature écrite,
son objet, sa date et **son geste** : « J'en prends connaissance », « Décider », « Trancher », « Ouvrir la tâche ».
Les notifications éphémères (succès, avertissement, erreur) restent en bas d'écran, trois au plus, sans jamais
recouvrir une commande (règle de `noyau/notifications.ts`).

**Gestes.** Conversations : `GET /api/communication/mes-conversations`,
`/api/communication/usagers/{usager}/messages`, `POST /api/communication/messages/{id}/lecture`. Mandats :
`POST /api/mandats-partenaires/{m}/messages`. Avis : `GET /api/planification/mes-avis-d-affectation` et
`…/{id}/prise-de-connaissance`, `GET /api/notifications`, `GET /api/interfaces/changements-de-situation`,
`GET /api/services-rendus/corrections`, `GET /api/taches/compteurs`.

**États.** Chargement; vide (« Aucune conversation pour l'instant. Un fil apparaît ici dès qu'un message… »,
« Choisissez une conversation »; aucun avis : « Rien à traiter. »); rempli; rédaction ouverte; envoi refusé (motif du
serveur, texte conservé); destinataire non autorisé (le fil n'est pas offert : portée de l'équipe responsable et
tiers consentis).

**Accessibilité.** Liste des conversations : boutons avec le nombre de non-lus dans le nom (« EÉSAD de la Côte,
mandat de G. Lévesque, 1 message non lu »), `aria-current` sur la conversation ouverte; fil `role="log"` (nouveaux
messages annoncés poliment); avis : chacun est un `article` titré; « J'en prends connaissance : {nature}, {début} »
comme nom accessible. Ordre : conversations, fil, rédaction, avis. Le compteur de la barre est lu « Messages, 1 non
lu ».

**Largeurs.** 1680 et 1280 : trois volets. 768 : conversations et fil (le fil remplace la liste, « Retour aux
conversations »), avis dans un onglet « Avis (n) ». 390 : un volet à la fois, même logique.

**Écrans actuels réunis** : `/messagerie`, les avis d'affectation de `/agenda`, les compteurs de `/taches`, la file
des notifications de la coquille.

---

## Traçabilité des exigences servies par E09 à E16

| Exigence | Écran(s) |
|---|---|
| 1.2, 1.3, 4.10, 11.4, 12.1, 12.2 | E15 |
| 2.7, 5.1, 5.4, 5.9, 5.10, 5.12 | E10 |
| 5.2, 5.3, 5.8 | E09 |
| 5.5, 5.11 | E09 (une occurrence), E10 (en bloc, par usager) |
| 5.6 | E12 (Suivi des interventions) |
| 6.1, 6.2, 6.3, 6.6 | E11 |
| 6.4, 6.8, 6.9 | application mobile; vue de suivi en E09 et E11 |
| 6.5 | E11, E09 et E16 (avis) |
| 6.7 | E11, E16 |
| 7.1 à 7.5, 9.1 | E12 |
| 7.6 | E12, E13 b |
| 8.1 | E13 a |
| 8.2 | E13 b |
| 8.3 | E13 a et b, E15 |
| 8.4, 8.5 | E13 a et b |
| 8.6 | E13 b, E16 |
| 10.1 | E16 |
| 11.1, 11.2, 11.3 | E14 |
| Q13, Q17, Q25, Q34, Q39, Q6, Q7 | E15 |
| Q15 | E09 (lieu proposé), E13 |
| Q18 | E13 b |
| Q20, Q32 | E10 |
| Q27, Q37 | E12, E13 |
| Q33, Q22, Q23 | E14 |
| Q35, Q10 | E13, E16 |

## Questions ouvertes

1. **Avis réunis (E16)** : aucune adresse ne rend tous les avis d'un compte; la colonne ⑤ les compose à partir de
   cinq lectures existantes. Garder cette composition côté interface (aucun changement d'API, conforme au cadre) ou
   ouvrir plus tard une adresse de lecture unique (décision d'API, hors de la refonte).
2. **Échanges entre intervenants (Q35)** : ~~écart à confirmer~~ — **tranché le 2026-12-01** : Q35 exige ces échanges; ils sont réalisés par US-581 (ADR-0182) et prennent place dans E16 : groupes d'équipe et transverses, fils à deux, pièces, réactions, appels de groupe, sur le modèle du module de VINA Urgences-Santé.
   partenaires; un fil entre intervenants d'une équipe n'existe pas. E16 ne l'invente pas : à confirmer comme écart
   fonctionnel s'il est exigé au-delà des notes et tâches partagées.
3. **Onglets de l'espace « Agenda et tournées »** pour l'intervenante : seulement « Agenda » et « Horaires et
   disponibilités » (son horaire), ou aussi la vue en lecture de « Routes » de son équipe.
4. **E05 à aligner** : champ de recherche et bouton du compte de la barre supérieure à 44 px (voir § 0.4).
5. **Formats de factures** : sous-écran de l'onglet « Factures des prestataires » (E12, choix retenu) ou réglage
   d'administration (E15).

## Contrôles des schémas

- `xmllint --noout svg/*.svg` : aucune erreur.
- `python3 -I outils/verifier-svg.py svg/E09*.svg svg/E1[0-6]*.svg` : 12 fichiers, 0 défaut (aucun texte hors du
  cadre, aucun texte qui en recouvre un autre; aucune police sous 12 px).
- Cibles : tout bouton, champ, onglet, bloc d'agenda et ligne sélectionnable dessiné fait au moins 44 px de haut;
  les pastilles d'état (24 px) ne sont pas des cibles.
