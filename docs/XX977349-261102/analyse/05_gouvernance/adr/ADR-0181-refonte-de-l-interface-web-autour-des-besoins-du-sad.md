# ADR-0181 — Refonte de l'interface web autour des besoins du SAD

- **Statut** : Accepté (2026-12-01); intégration à faire, story par story (US-568 à US-580).
- **Date** : 2026-12-01
- **Exigences** : Devis, sections 1 à 12 (toutes), 1.1 et 1.2 (langue), règles d'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA
- **Maquette** : [`04_maquettes/refonte-sad/`](../../04_maquettes/refonte-sad/00_refonte_sad.md) — principes, 16 écrans,
  27 schémas SVG, validation exigence → écran → essai
- **S'appuie sur** : ADR-0108 (libellés), ADR-0123 (langue), ADR-0149 (maquettes mobiles), FONC-T06 (navigation
  calculée par le serveur)

## Contexte et problème

L'interface web a grandi lot après lot : 102 routes, une entrée de menu par fonction, chaque écran conçu pour son
critère. Elle est conforme, accessible et éprouvée, mais elle se lit comme le Devis, non comme une journée de travail :
l'intervenante traverse une dizaine d'écrans pour un même usager, et la coordination assemble elle-même sa vue du jour.
Une fois les exigences fonctionnelles conformes, l'utilisateur a demandé une maquette des besoins du SAD puis
l'intégration de la refonte qui en découle.

## Options envisagées

1. **Habiller l'interface actuelle** (thème, menus regroupés). Écartée : la navigation par fonction reste, et avec elle
   le parcours en dix écrans; le gain serait cosmétique.
2. **Réécrire l'interface d'un bloc** (nouvelle application, bascule unique). Écartée : 1 900 essais Karma et 1 650
   scénarios e2e éprouvent l'interface actuelle; une bascule unique les invaliderait tous à la fois, et une régression
   d'accessibilité passerait inaperçue dans la masse.
3. **Refonte par écran, dans la même application** (retenue) : nouvelle coquille (barre, rail, espace usager à
   onglets), puis chaque écran de la maquette remplace les écrans qu'il réunit, l'un après l'autre; les anciennes
   adresses redirigent vers les nouvelles; les essais d'exigence (EF-x.y-n) sont repris contre le nouvel écran.

## Décision

1. **Architecture d'information** : barre supérieure (recherche d'usager globale, tâches, messages, langue, compte),
   rail de 7 entrées au plus selon le rôle, **espace usager** à bandeau d'identité et de consignes et à onglets, espace
   **Administration** distinct; accueil par rôle (journée, coordination, file des demandes, indicateurs, portail).
2. **Rien ne change côté serveur** sauf les quatre ajouts nommés par la maquette (Q-E01-1, Q-E01-2, Q-E02-1, Q-E05-2),
   chacun dans sa story, avec ses essais; les règles, les droits et les points d'entrée restent.
3. **Système visuel** : les jetons existants (`jetons.css`), cibles de 44 px, deux densités, aucune fenêtre superposée
   — la confirmation native de sortie d'une saisie, d'abord admise, est elle aussi remplacée (note 15).
4. **Ordre d'intégration** : coquille et navigation (US-568), espace usager (US-569 à US-572), accueil et demandes
   (US-573, US-574), planification (US-575, US-576), services rendus et partenaires (US-577, US-578), indicateurs et
   administration (US-579), messages (US-580). Chaque story : cas e2e en `.md` + données JSON d'abord, axe-core dans
   chaque état, aucune superposition aux quatre largeurs, essais d'exigence repris, Karma ≥ 96 % par fichier.
5. **Adresses** : les anciennes routes restent valides par redirection jusqu'à la fin de la refonte; l'aide et le
   guide du formateur suivent chaque écran dans la même story.

## Conséquences

- La refonte se mesure écran par écran; à tout moment l'application est livrable.
- Les essais e2e changent de sélecteurs, non d'assertions : une exigence éprouvée le reste.
- Trois questions restent à l'organisme ou au responsable du produit (Q-E16-2 : échanges entre intervenants, Q35;
  Q-E09-1 : routes visibles de l'intervenante; Q-E12-1 : place des formats de factures) — elles ne bloquent pas
  l'intégration.

## Notes d'intégration

1. **Coquille (US-568, 2026-12-01).**
   - *Rubriques* : le rail ne remplace pas le plan de navigation (`plan-de-navigation.ts`, clés `navigation.*`); un
     rangement (`noyau/rubriques.ts`) range chaque destination du plan dans une rubrique — Ma journée (libellée
     « Coordination » pour la coordination, « Accueil » pour les autres), Demandes, Usagers, Agenda et tournées,
     Services rendus, Partenaires, Indicateurs, puis Administration en bas; « Nouveautés » et « Demandes de soutien »
     vont au panneau du compte. Une rubrique n'a pas de droits propres : elle apparaît dès qu'une de ses destinations
     est offerte par `/api/navigation`. Un essai Karma exige que chaque destination du plan soit rangée une fois, et
     qu'aucun rôle ne voie plus de sept rubriques dans le rail.
   - *Destinations atteignables* : la rubrique courante déplie ses destinations dans le rail; chaque rubrique de plus
     d'une destination a une page d'atterrissage (`/rubriques/<cle>`) qui les liste avec leur phrase. Option écartée :
     des sous-menus flottants à chaque rubrique — ils recouvraient le contenu (règle § 5.2).
   - *Recherche globale* : le serveur refuse qu'on devine un critère (`CriteresDeRecherche`). La barre ne lit donc que
     ce qui ne se confond pas — date complète, NAM (4 lettres et 8 chiffres), numéro de dossier (il porte un chiffre),
     nom (sans chiffre; deux mots dans les deux ordres) — et annonce la lecture retenue (« 3 usagers trouvés, par date
     de naissance »). Aucun ajout côté serveur : elle appelle `/api/registre-usagers/recherche`.
   - *Panneaux dans le flux* : le panneau du compte, la liste des résultats et le rail replié (sous 1024 px) s'insèrent
     dans le flux et repoussent le contenu; sous 600 px, la recherche dépliée remplace le contenu. L'en-tête n'est
     collé qu'à partir de 1024 px; sa hauteur mesurée (`--ts-hauteur-entete`) place le rail collé et la marge de
     défilement au focus.
   - *Conséquence* : les sélecteurs e2e de l'ancien en-tête (menus déroulants « Suivi », « Configuration »…, bouton
     « Mode d'emploi » et thème dans l'en-tête) changent; les scénarios sont repris à la passe finale.

3. **Onglets Fiche, Chronologie et Documents (US-570, 2026-12-01).**
   - *NAM masqué, geste journalisé (Q-E05-2)* : la Fiche montre le NAM masqué au centre (« TREL •••• 1216 », nom
     accessible « … masqué, se terminant par 1216 »). « Afficher le NAM » appelle
     `POST /api/registre-usagers/{identifiant}/fiche/affichage-du-nam` — seul ajout d'API de la story —, cas
     d'utilisation `AfficherLeNam` sous la permission de la fiche (`usager.fiches.consulter`), annoté
     `@Journalise(CONSULTER_LE_NAM_D_UN_USAGER)` : l'acte, l'auteur, l'usager et la réussite entrent au journal
     d'utilisation, jamais le NAM (aucune précision n'est rendue); refus et usager d'un autre établissement y entrent
     comme tentatives. Un POST et non un GET : ni préchargement ni cache ne produisent la trace à la place de la
     personne. L'écran montre le NAM que rend le geste, non celui que la fiche a déjà reçu; « Masquer le NAM » ne
     demande rien, et changer d'usager le masque de nouveau. Option écartée : retirer le NAM de la vue de la fiche
     (`GET …/fiche`) — contrat d'API modifié, hors du seul ajout permis; le masquage tient donc à l'écran, la trace
     au serveur.
   - *Fiche* : plus de `h1`, de fil d'Ariane ni de liens vers la chronologie, l'historique et la santé (le bandeau et
     les onglets les portent); l'export passe à l'onglet Documents; la carte « Allergies et problèmes de santé » est
     retirée (le bandeau montre l'allergie grave, l'onglet Santé le détail — une seule source à l'écran).
   - *Chronologie et Historique* : titre en `h2`, éléments en `article` titrés `h3`; filtres en
     `<form role="search">` nommé (« Filtres de la chronologie » / « de l'historique »), placés au-dessus de la liste
     qu'ils poussent vers le bas, ouverts d'emblée à partir de 1024 px et repliés derrière « Filtres (n actifs) »
     en deçà; rubriques, auteur et équipe sous « Plus de filtres »; « n élément(s) affiché(s) sur N. » annoncé;
     sans résultat filtré, « Aucun élément ne répond aux filtres. » et « Effacer les filtres ». Option écartée pour
     l'instant : le volet latéral de la maquette à 1280 px — la colonne de gauche réduisait la liste sous 1680 px
     avec le rail déplié. Les gestes « Ajouter un addenda », « Rectifier » et « Signature » restent à l'onglet
     Formulaires (suivi clinique), où ils vivent déjà; la chronologie les lit (signalements et compléments écrits).
   - *Documents* : les pièces jointes, puis la carte « Export du dossier » qui dit le contenu de l'archive avant le
     geste, sous `usager.dossier.exporter`. La section des pièces reste aussi sous l'onglet Santé jusqu'à US-571.
   - *Adresses* : inchangées (`/usagers/{id}/fiche`, `/chronologie`, `/historique`, `/documents`, depuis US-569) :
     aucun renvoi à ajouter.
   - *Conséquence* : les scénarios e2e qui cherchaient le `h1` de la fiche, la carte des allergies, les liens de
     l'en-tête de la fiche, les titres `h2` des éléments de la chronologie ou l'export depuis la fiche sont repris à
     la passe finale.

4. **Onglets Santé et Notes et formulaires (US-571, 2026-12-01).**
   - *Santé* : l'onglet (`espace-du-dossier/onglet-sante.ts`, qui remplace `dossier-sante/page-dossier-sante.ts`)
     s'ouvre sur son `h2` et la navigation « Volets du dossier de santé » : liens d'ancrage vers Problèmes,
     Allergies, Profil médicamenteux, Consultations, Chronologie et mesures, Médication en SAD et Aide à
     l'interprétation. Les cinq volets du dossier (`ts-dossier-sante`) ne sont plus des onglets imbriqués
     (`tablist`) mais des sections l'une sous l'autre, chacune titrée d'un `h2` focalisable par programme; le lien
     y mène par le défilement d'ancre du routeur et y place le focus. Chaque volet dit son nombre de lignes
     (« n actif(s) » pour les problèmes et la médication). La chronologie de santé se lit avec le dossier, plus à
     l'ouverture de son onglet. Fil d'Ariane et `h1` retirés (portés par l'espace). Options écartées : garder les
     onglets imbriqués — deux niveaux d'onglets, ce que la maquette refuse —; ne rendre que les volets de
     `/api/sante/volets-permis` — ce point d'entrée décide de l'**écriture** selon le champ d'exercice (Devis 4.1),
     la lecture du dossier reste entière : les volets restent tous lus, seuls les gestes « Consigner … » suivent
     les volets permis.
   - *Pièces jointes — tranché* : elles quittent l'onglet Santé et ne vivent plus qu'à l'onglet Documents (une
     seule source à l'écran, maquette § « Une seule source par donnée »). Option écartée : les garder aux deux
     endroits — deux listes à tenir pour le même geste de dépôt.
   - *Notes et formulaires (Q-E07-1)* : l'onglet « Formulaires » devient « Notes et formulaires », à l'adresse
     `/usagers/{id}/notes-et-formulaires`; l'ancienne `/usagers/{id}/formulaires` y renvoie (redirection du
     routeur, fragment compris), et « Nouvelle note » du bandeau y mène. Sans télésurveillance (ADR-0166),
     l'onglet s'ouvre sur son `h2`, puis la note d'intervention (`ts-suivi-clinique` : rédaction, « Mes
     brouillons », addenda, rectification, signature) et les formulaires cliniques — les deux façons d'écrire au
     dossier —; la prise en charge et les échanges suivent, en attendant leur onglet (US-577). Les gestes
     « Ajouter un addenda », « Rectifier » et « Signature » y restent donc, à côté de la note qu'ils complètent.
     Avec la télésurveillance (hors périmètre de l'appel d'offres), le dossier de télésuivi garde sa disposition,
     son titre passé en `h2`. Options écartées : réécrire l'éditeur en deux colonnes « Nouvelle note » / « Mes
     brouillons » comme le schéma à 1280 px — les composants actuels sont raccordés, non réécrits, et
     l'enregistrement automatique (ADR-0057) n'est pas touché; déplacer dès maintenant la prise en charge et les
     échanges vers l'Aperçu — sans maquette pour ces cartes.
   - *Aucun ajout d'API* : `GET /api/usagers/{id}/sante`, `…/sante/chronologie`, `…/sante/volets-permis`,
     `…/sante/suivi-de-la-medication` et les adresses des notes et formulaires, tels quels.
   - *Conséquence* : les scénarios e2e qui cliquaient les onglets du dossier de santé (« Allergies »,
     « Médication »…), cherchaient son `h1` ou son fil d'Ariane, les pièces jointes sous Santé, ou l'adresse
     `/formulaires` (atteinte par redirection, mais l'URL attendue change) sont repris à la passe finale.

5. **Onglet Plans (US-572, 2026-12-01).**
   - *Raccordement* : l'onglet (`espace-du-dossier/onglet-plans.ts`) s'ouvre sur son `h2` « Plans » et la navigation
     « Sections de l'onglet Plans », puis héberge l'écran des plans (`ts-plans-d-intervention`), qui reçoit l'usager
     de l'espace et ne montre alors ni recherche d'usager, ni `h1`, ni configuration des types et des gabarits. Les
     liens d'ancrage — Plans de l'usager, Plan affiché, Circuit de signatures, Remise à l'usager, Chronologie des
     versions, Partenaires au plan — ne désignent que les sections affichées (l'écran les expose,
     `sectionsAffichees`), et placent le focus sur leur titre, comme l'onglet Santé. Le plan lu est marqué
     `aria-current="true"` dans la liste. Options écartées : réécrire l'écran en trois colonnes comme le schéma à
     1280 px (liste, plan, circuit) — l'écran actuel, ses formulaires de révision et de comparaison et ses essais
     sont raccordés, non réécrits; la liste déroulante « Plan affiché » à 768 et 390 px — la liste de plans passe
     déjà en une colonne sans débordement, et un second mode de choix doublerait le geste.
   - *Étape du circuit dans la liste (E08 ⑤, Q25)* : chaque plan dit où en est la signature de sa dernière version,
     en mots — « Étape 2 sur 3 : cosignature, attendue de « Pilotage clinique » (0 sur 1) », « Signé, circuit complet
     (3 étapes sur 3) », « Circuit interrompu… » ou l'état de signature sans circuit —, la signature de l'auteur
     comptant pour l'étape 1. Le composant `ts-avancement-de-la-signature` lit pour cela le point d'entrée du panneau
     « Signature » (`GET /api/signatures/usagers/{id}/documents/version-de-plan/{plan}-v{n}`), une lecture par plan.
     Le détail du circuit, les gestes « Approuver », « Refuser » et la preuve d'identité restent au panneau sous la
     version affichée. Options écartées : un état agrégé dans `GET /api/plans-d-intervention/usagers/{id}` — contrat
     d'API modifié, hors du « rien ne change côté serveur »; une pastille colorée — l'état porté par la seule couleur
     (WCAG 1.4.1). Limite connue : la phrase de la liste n'est relue qu'au rechargement de la liste (ouverture,
     révision), non à chaque geste du panneau.
   - *PSI partagé et remise* : la carte « Partenaires externes du plan » (ADR-0178, lecture seule du partenaire) et
     « Remettre le plan à l'usager » (ADR-0179, PDF/A) sont celles d'avant, désignées par leur ancre.
   - *Adresses* : `/usagers/{id}/plans?plan={plan}` ouvre le plan nommé; l'ancienne
     `/plans-d-intervention?usager={id}&plan={plan}` y renvoie (garde `renvoiVersLOngletPlans`), et le lien « Plans
     d'intervention issus de la demande » y mène directement. Sans usager nommé, `/plans-d-intervention` reste
     l'écran transversal : la recherche et la configuration des types et des gabarits (pilotage) y vivent jusqu'à
     l'espace Administration (US-579). Option écartée : retirer l'écran transversal dès maintenant — le ciblage et
     les gabarits n'auraient plus de place. La carte « Plans en vigueur » de l'Aperçu mène à l'onglet (depuis
     US-569).
   - *Aucun ajout d'API.* Titres de pages : les clés « Santé de l'usager » et « Notes et formulaires », oubliées par
     US-571, sont ajoutées (essai des titres).
   - *Conséquence* : les scénarios e2e qui suivent le lien d'une demande vers son plan (EF-4.2-5), ou qui comptent
     les textes de la liste des plans (la phrase « Signature de la version n : … » s'y ajoute), sont repris à la passe
     finale.

6. **Accueil par rôle : Ma journée et Tableau de coordination (US-573, 2026-12-01).**
   - *Raccordement* : la rubrique « Ma journée » / « Coordination » du rail (US-568) mène déjà à `/accueil`;
     l'accueil (`fonctionnalites/accueil/accueil.ts`) y rend `ts-ma-journee` pour qui porte le rôle intervenant,
     `ts-tableau-de-coordination` pour la coordination (pilotage), selon la règle même du libellé de la rubrique
     (`NavigationOfferte`, intervenante d'abord); les autres publics gardent la liste de leurs espaces et l'usager
     son renvoi direct. Aucune entrée de rail, aucune route, aucun titre de page ajoutés. Option écartée : deux
     adresses (`/ma-journee`, `/coordination`) — la rubrique aurait eu deux pages d'atterrissage pour un même rôle
     double, et les anciens liens vers `/accueil` un renvoi de plus.
   - *Ma journée (E01)* : `h1` « Ma journée — <date longue> »; tuiles-liens « Interventions aujourd'hui », « Tâches
     en retard » (pastille « En retard » doublée du mot), « À cosigner ou approuver », « Brouillons à terminer », le
     nombre faisant partie du nom accessible (« Tâches en retard : 1 »); cartes « Mes interventions du jour » (une
     rangée = un seul lien vers l'espace de l'usager, état en mots, consigne de sécurité par
     `ts-consignes-signalees`), « Mes tâches » (à faire et en cours, lues **au serveur** par état et par
     `assigneA`, non filtrées sur une page), « À cosigner ou approuver » (étape en mots) et « À terminer ».
     « Nouvelle tâche » insère « Ouvrir une tâche » sous l'en-tête, focus au premier champ, « Annuler » le rend au
     bouton; la règle de saisie est celle de l'écran des tâches (`erreurDOuverture`), le refus du serveur est dit
     dans le formulaire. Option écartée : réutiliser `ServiceTaches` — service à état de l'écran des tâches, dont
     chaque geste relit la file entière et annonce ses refus par bandeau.
   - *Tableau de coordination (E01b)* : listes « Équipe » (rendue par la charge ou le suivi, l'équipe par défaut
     étant celle que le serveur retient) et « Période » (« Cette semaine », « Ce mois-ci » — sous la borne de 92
     jours); tuiles « Demandes à traiter » (« n urgente(s) » écrit), « Interventions non assignées », « Anomalies de
     planification » (« À régler »), « Tâches en retard »; tableau de charge en vrai `<table>` (légende, `scope`,
     ligne « Non assignées »), qui devient sous 600 px une carte par intervenant, chaque cellule précédée de son
     en-tête; « Décompte par état » en boutons bascule (`role="group"`, `aria-pressed`), la liste filtrée relue au
     serveur (`?etat=`) et annoncée (`aria-live="polite"`); anomalies à raison en mots (« Sans intervenant »,
     « Impossible à placer », « Chevauchement »); raccourcis « Urgentes », « Échues », « Incomplètes ». Changer
     d'équipe ou de période relit charge, décompte et anomalies, et efface le filtre par état.
   - *Cartes* : chaque carte est lue à une adresse existante, sans annonce (`SANS_ANNONCE`), sous la permission que
     le serveur exige pour elle — une carte refusée d'avance n'est pas rendue, ni sa tuile; une lecture en échec
     le dit dans sa carte (phrase propre, motif du serveur, « Réessayer ») sans toucher aux autres; pendant la
     lecture, squelette et `aria-busy`, la tuile ne montre pas de nombre.
   - *Mes brouillons (Q-E01-1) — seul ajout d'API* : `GET /api/interventions/brouillons/miens`, cas d'utilisation
     `LireMesBrouillons` sur le port de lecture `LectureDesBrouillonsATerminer` (DTO `BrouillonATerminer` : nature,
     usager, nom, gabarit ou titre du formulaire, dernier enregistrement — jamais le contenu), adaptateur
     `BrouillonsATerminerJdbc`. Brouillons de **notes** (permission de consigner) et saisies de **formulaires**
     (permission de remplir), chaque nature sous sa permission, refus si aucune; bornée à l'établissement et à
     l'auteur; la portée d'équipe de chaque permission est une clause de la requête (épisode ouvert confié à une
     équipe de la personne), et la jointure au registre écarte l'usager retiré : un brouillon d'un usager qu'on ne
     voit plus n'apparaît pas. 50 au plus, les plus récents d'abord; lecture journalisée
     (`CONSULTER_MES_BROUILLONS`, non clinique : on y retrouve son travail, on n'y lit aucun dossier). Chaque ligne
     rouvre l'onglet « Notes et formulaires » de son usager, où le brouillon se reprend sous les droits d'avant.
     Options écartées : agréger côté navigateur sur les usagers du jour (`GET …/usagers/{id}/brouillons` par
     usager) — le brouillon commencé chez un usager absent de l'agenda du jour, celui qu'on oublie, n'aurait
     jamais paru; filtrer en mémoire après lecture — la borne de 50 aurait compté des brouillons invisibles;
     rendre le texte des brouillons — une carte d'accueil n'a pas à exposer une note non signée.
   - *Écarts assumés* : « Régler » ouvre `/agenda` sans l'occurrence (Q-E01-2, à US-575); les raccourcis de la file
     des demandes ouvrent `/demandes` non filtrée (E02, à US-574); « équipe et profession » sous le titre se
     réduisent au nom affiché — la session ne porte pas la profession; la file d'alertes de télésurveillance reste
     à `/tableau-bord`, rangée dans la même rubrique (hors périmètre de l'appel d'offres).
   - *Aide* : écran « /accueil » ajouté au mode d'emploi (fr, en), guide du formateur régénéré.
   - *Conséquence* : les scénarios e2e qui attendaient « Bonjour » et la liste « Vos espaces » d'une intervenante
     ou d'une coordonnatrice à `/accueil` — dont les renvois « écran non offert » (continuité, suivi des
     interventions, charge de travail, portail partenaire) et l'accueil en anglais — sont repris à la passe finale;
     les liens des tuiles (« Tâches en retard », « À cosigner ou approuver »…) peuvent aussi répondre aux
     recherches de liens par début de nom des essais de navigation.
7. **Demandes (US-574, 2026-12-01).**
   - *Filtre par territoire (Q-E02-1)* : seul ajout d'API de la story, le paramètre de lecture facultatif `territoire`
     de `GET /api/demandes` (point d'entrée existant de la file; operationId inchangé). Le cas d'utilisation
     (`ConsulterLesDemandes.file`) reçoit désormais un `FiltreDeLaFile` (catégorie, service, territoire) — quatre
     paramètres au plus — et le critère du domaine (`DepotDemandes.Critere`) porte le code normalisé (sans blancs,
     en majuscules, comme à la réception). Le code est validé à la frontière contre les territoires de
     l'établissement : un code inconnu est refusé (422, `refus.application.demande.territoire-de-la-file-inconnu`)
     plutôt que de rendre une file vide qui dirait « aucune demande »; un territoire désactivé reste un filtre permis
     (des demandes y ont été reçues avant). Filtre en base, requête paramétrée (`and d.code_territoire =
     :territoire`), dans la portée de la personne et l'établissement du contexte — le territoire d'autrui est inconnu.
     Aucun index ajouté : la file se lit déjà par établissement. Options écartées : une lecture dédiée
     (`/api/demandes/par-territoire`) — le contrat n'imposait rien de tel; filtrer aussi les compteurs —
     ils restent ceux de la portée, comme pour le filtre par service, et un second paramètre aurait élargi l'ajout
     permis.
   - *Page et vues (E02)* : `/demandes` devient la page « Demandes de services » : en-tête, réception, puis trois vues
     à leur adresse — « File de travail » (`/demandes`), « Listes d'attente » (`/demandes/listes-d-attente`),
     « Orientations à traiter (n) » (`/demandes/orientations`). Comme les onglets de l'espace usager, les vues sont des
     liens de navigation (`aria-current="page"`), non un `tablist` : chacune est une page; une vue dont la permission
     manque n'est pas offerte (`demandes.listes-d-attente.consulter`, `demandes.orientations.gerer`). La file passe en
     tableau légendé (« Demandes — Urgentes ») aux sept colonnes de la maquette, le nom de l'usager seul lien de la
     rangée; « Urgente », « échue », « Incomplète : … » écrits; phrase « n demande(s) affichée(s) sur N. » annoncée;
     « Afficher plus » porte le focus à la première demande ajoutée; panne dite avec « Réessayer », filtres conservés.
     Sous 1024 px, le tableau devient des cartes (chaque cellule précédée de son en-tête). Options écartées : les
     listes déroulantes « Vue » et « Catégorie » à 390 px — trois liens et sept boutons passent à la ligne sans
     défilement horizontal, un second mode de choix doublerait le geste; le `tablist` à flèches — même motif que
     US-569.
   - *Réception (E02, 3.1, E04)* : le formulaire (`reception-de-demande.ts`) s'insère sous l'en-tête, focus sur « Nom
     de l'usager »; « Annuler » ou la réception rendent le focus à « Recevoir une demande ». Le registre d'abord : sans
     résultat, le lien « Rechercher ou inscrire un usager au registre » mène à la recherche détaillée et à la
     nouvelle fiche (`/registre-usagers`, E04). Le territoire se choisit dans la liste des territoires actifs de
     l'établissement (`GET /api/organisation/territoires`), vide : celui de l'usager. Option écartée pour cette
     story : réorganiser l'écran E04 lui-même (`registre.ts`, 860 lignes sans essai Karma) — il offre déjà les sept
     critères, le NAM masqué, l'index patient et les doublons; le reprendre en entier aurait exigé d'en écrire tous
     les essais (règle des 96 % par fichier touché). Il reste à faire, avec sa rubrique « Usagers ».
   - *Demande (E03)* : fil « Demandes de services › Nom — Service », `h1`, pastilles en mots (« Urgente · priorité … »,
     état, assignation, « échue »); barre `role="toolbar"` « Traiter la demande » : « Prendre en charge » (si le cycle
     de vie l'offre) en principal, « Assigner », « Changer la priorité », « Orienter », « Inscrire en liste
     d'attente », « Autres gestes ». Le geste s'ouvre dans le flux — colonne de droite à partir de 1024 px, juste
     sous la barre en deçà (ordre du DOM = ordre de lecture étroit, grille nommée au large) —, focus sur son `h2`;
     « Annuler » rend le focus au bouton d'origine, une confirmation le rend au même bouton ou au `h1`. Quitter un
     geste saisi se confirme par la fenêtre native (seule admise, décision 3). Le motif dit « (obligatoire) » ou
     « (facultatif) » dans son étiquette. Jalons en tableau à en-têtes; historique réduit aux trois dernières lignes,
     « Voir tout l'historique (n lignes) » (`aria-expanded`); plans issus sous l'historique. Orienter vers un
     partenaire se confirme par « le partenaire en est avisé par son portail » (8.6). Option écartée : « Autres
     gestes » en `role="menu"` — un menu exige la navigation aux flèches et se superpose d'ordinaire; un bouton
     `aria-expanded` qui déplie la liste sous la barre pousse le contenu.
   - *Adresses* : `/listes-d-attente` renvoie à `/demandes/listes-d-attente` (redirection du routeur) et reste l'entrée
     du plan de navigation et du serveur jusqu'à la fin de la refonte; `entreeDuPlan` rattache la nouvelle adresse à
     l'ancienne entrée (`ADRESSES_DEPLACEES`), pour que la garde, l'aide et le rail décident comme avant, sous
     `demandes.listes-d-attente.consulter` et non sous la permission de la file. Titres de page : « Orientations à
     traiter » ajouté.
   - *En passant* : `/echanges` (US-581) n'était rangé dans aucune rubrique (essai `rubriques.spec` en échec) : rangé
     sous « Ma journée », à côté de la messagerie, en attendant les messages réunis (US-580); le guide du formateur
     régénéré inclut l'écran.
   - *Conséquence* : les scénarios e2e qui cherchaient la liste « Demandes » (`getByRole('list', { name: 'Demandes' })`),
     « (échue) », « Urgente · », le texte « « Prendre en charge » : le motif est facultatif. », les boutons de
     transition hors de « Autres gestes » (« Suspendre »…), les étiquettes « Motif » des transitions, les `.proprietes`
     des jalons, la section « Orientations à traiter » au-dessus de la file, ou le `h1` de `/listes-d-attente`, sont
     repris à la passe finale (`demandes-de-services.spec.ts`, `exigences/fonctionnelles/sections-01-a-04.spec.ts`,
     `partenaires.spec.ts`, `langue-de-l-interface.spec.ts`, `rapports-et-vues.spec.ts`, et
     `librairie/ecrans-de-la-navigation.ts` : la file n'a plus de `.ligne`, et `/listes-d-attente` est redirigée).

8. **Agenda et planification (US-575, 2026-12-01).**
   - *Raccordement* : l'écran reste à `/agenda` (titre de page « Agenda », rubrique « Agenda et tournées » existante);
     aucune route, aucune entrée de rail, aucune rubrique ajoutées. Les onglets de l'espace « Agenda et tournées »
     (Agenda, Routes, Horaires et disponibilités, Charges, Continuité) viennent avec les écrans qu'ils réunissent
     (US-576) : la page d'atterrissage `/rubriques/agenda` les liste d'ici là.
   - *Barre d'affichage (E09 ④)* : « Jour » et « Semaine » en boutons bascule (`aria-pressed`, groupe nommé
     « Affichage »), « Agenda de » (Moi, un intervenant, une équipe — pilotage seulement), « Précédent »,
     « Aujourd'hui », « Suivant »; sous la barre, « n intervention(s) · n à assigner · Du … au … · heures du fuseau ».
     Chaque lecture porte un numéro : seule la dernière demandée s'affiche (un changement rapide d'affichage ne
     laisse plus une réponse périmée écraser la bonne).
   - *Grille (E09 ⑤)* : `ts-grille-de-l-agenda`. Vue Jour d'une équipe : colonne « À assigner » (bordure tiretée)
     puis une colonne par membre de l'équipe et par participant venu d'ailleurs (intervention conjointe); sinon une
     colonne par jour. Chaque colonne est une région nommée par son `h3` (« inf.tremblay 1 intervention(s), 0 h 45
     prévue(s) ») qui tient une liste ordonnée (« Interventions, <colonne> ») de boutons au nom complet — heures,
     usager ou « Sans usager », service, mode, priorité, et l'état écrit : « Non assignée », « Annulée : motif »,
     « Déplacée », « ⚠ Avertissement accepté », « ⚠ Consigne de sécurité ». Le tiret entre les heures est
     décoratif (`aria-hidden`), « à » est dit au lecteur d'écran. Le bloc choisi porte `aria-current="true"` et un
     contour de 3 px. Les colonnes passent à la ligne (`auto-fill`, 12,5 rem au plus étroit) : jamais de
     défilement horizontal de page, à aucune des quatre largeurs. Option écartée : la pagination des colonnes à
     768 px (« Intervenants 1 à 5 sur 8 », boutons « Précédents » et « Suivants ») — deux boutons et un état de
     plus pour un résultat que l'enroulement donne sans geste, et que le clavier parcourt dans le même ordre.
   - *Panneau de l'occurrence choisie (E09 ⑥)* : `ts-occurrence-choisie`, dans le flux — à côté de la grille à
     partir de 1280 px, dessous en deçà; jamais par-dessus. Propriétés en liste de définitions (usager, date et
     heures, mode et priorité, lieu, équipe, participants, compétences, série, état), consignes de sécurité,
     avertissements acceptés et leur motif; gestes « Assigner », « Déplacer », « Annuler » (permission de planifier,
     occurrence non annulée), « Service rendu », « Ouvrir le dossier de l'usager ». Les formulaires des gestes
     s'ouvrent dans le panneau, focus au premier champ; les conflits restent écrits (`role="alert"`), motif à donner
     ou blocage; « Choisissez au moins un intervenant. » avant tout appel. À l'ouverture, le focus va au `h2` du
     panneau; « Fermer » (nom « Fermer l'occurrence et revenir à l'agenda ») le rend au bloc d'origine, ou au
     titre de l'agenda s'il n'y est plus. Après un geste réussi : annonce, agenda, occurrence et anomalies relus,
     focus au titre du panneau. Les champs absents de la vue de l'agenda (« Fenêtre : de … à … », rattachement à
     une demande ou un plan, « Planifiée par … le … ») ne sont pas inventés : ils attendent que la vue les porte.
     Option écartée : le panneau en page à part sous 1024 px (adresse propre, « Retour à la liste ») — l'adresse
     nomme déjà l'occurrence à toutes les largeurs, et le panneau sous la grille ne recouvre rien.
   - *Planifier une intervention (E09 ⑦)* : bouton dans l'en-tête de la page (`aria-expanded`); le formulaire
     `ts-planification-d-une-intervention` s'insère sous l'en-tête, en trois `fieldset` — « Quoi » (équipe
     responsable, mode, service, priorité, compétences requises), « Pour qui et où » (usager facultatif, lieu proposé
     d'après le milieu de vie, Q15), « Quand » (premier jour, fenêtre, durée, récurrence, jours de la semaine dans
     leur propre groupe); focus au premier champ; « Fermer » ou la planification réussie rendent le focus au bouton.
     Option écartée : le dialogue modal décrit à l'état « Formulaire ouvert » de la maquette — la décision 3 de cet
     ADR exclut toute fenêtre superposée; le formulaire dans le flux n'a ni focus à piéger ni fond à masquer.
   - *Anomalies et leur règlement* : sous l'agenda d'une équipe, `ts-anomalies-a-regler` relit
     `GET /api/planification/equipes/{equipe}/anomalies` à chaque changement d'équipe et après chaque geste; chaque
     anomalie dit sa raison en mots, son moment, l'intervenant et la raison donnée, et « Régler » ouvre son
     occurrence. Lecture en échec : phrase propre et « Réessayer », sans toucher à l'agenda. Les compétences
     reconnues restent sous l'agenda d'un intervenant (`ts-competences-de-l-intervenant`) jusqu'à la fiche de
     l'intervenant (E10, US-576), pour ne rien retirer de ce qui est offert.
   - *Occurrence dans l'adresse (Q-E01-2) — seul ajout d'API* : `/agenda?occurrence=<identifiant>`. Choisir un bloc
     l'inscrit dans l'adresse (`replaceUrl`), « Fermer » l'en retire; une adresse qui la porte — « Régler » du
     tableau de coordination (`fonctionnalites/accueil/`, maintenant raccordé), d'une anomalie de l'agenda, un lien
     gardé — lit l'occurrence au serveur, ouvre sa journée (l'équipe de l'occurrence pour la coordination, sa propre
     journée pour les autres), le panneau et le focus. Introuvable : `role="alert"` « L'occurrence demandée est
     introuvable, ou hors de votre portée. », paramètre retiré, sa semaine affichée. Côté serveur :
     `GET /api/planification/occurrences/{occurrence}` (`OccurrenceDeLAgendaController`, operationId
     `occurrenceDeLAgenda`), cas d'utilisation `LireUneOccurrence` sur le port existant `SourcesDeLaPlanification`,
     rendant la `VueOccurrence` de l'agenda (même mise en forme, `LectureDeLAgenda`). Mêmes droits que l'agenda qui
     la montrerait : la participante par sa permission d'agenda; les autres par la vue d'équipe, dans sa portée
     (l'équipe de l'occurrence, ou un participant membre d'une de ses équipes); 404 hors de ces droits, d'un autre
     établissement ou malformée (clé `refus.application.planification.occurrence-introuvable`, existante), 403 sans
     permission d'agenda; journalisée `CONSULTER_L_AGENDA`. Aucune migration. Options écartées : porter le jour et
     l'équipe dans l'adresse (`?occurrence=&jour=&equipe=`) sans lecture serveur — un lien gardé ou venu d'un avis
     n'a que l'identifiant, et une occurrence déplacée depuis aurait ouvert le mauvais jour; chercher l'occurrence
     dans les agendas de la semaine côté navigateur — autant de lectures que d'équipes, et rien hors de la semaine.
   - *Accessibilité* : `role="status"` (`aria-live="polite"`) reprend « Intervention planifiée. », « Intervenants
     assignés : … », « Occurrence déplacée. », « Occurrence annulée. », « Des avertissements attendent un motif. »,
     « Occurrence ouverte : … »; cibles de 44 px (blocs, bascule, liens du panneau); l'état d'une occurrence n'est
     jamais porté par la seule couleur, ni par le seul tireté ou trait barré.
   - *Aide* : écran « /agenda » du mode d'emploi mis à jour (fr, en : affichage, panneau, planification en trois
     groupes, « Anomalies de planification à régler »), guide du formateur régénéré.
   - *Conséquence* : les scénarios e2e qui choisissaient l'affichage dans une liste (« Affichage »), trouvaient les
     gestes et le lien « Service rendu » sous chaque intervention de la liste du jour, ou lisaient « participants :
     … » dans la liste (`planification-et-agenda.spec.ts`, `services-rendus.spec.ts`, `suivi-des-interventions.spec.ts`,
     `langue-de-l-interface.spec.ts`, essais d'exigence 5.x et 6.x) sont repris à la passe finale; le lien
     « Régler » de l'accueil (`accueil-par-role.spec.ts`) porte maintenant `?occurrence=`.
9. **Horaires, charges, continuité, routes et carte (US-576, 2026-12-01).**
   - *Page et onglets (E10)* : aucune adresse ne change. Les sept écrans réunis — `/disponibilites-de-l-equipe`,
     `/horaires`, `/mon-horaire`, `/charge-de-travail`, `/charges-de-cas`, `/continuite`, `/changements-de-situation` —
     gardent leur route, leur titre, leur garde et leur entrée du plan; chacune rend désormais la page « Horaires,
     charges et continuité » (`fonctionnalites/horaires-charges-continuite/`), qui reçoit la vue par les données de la
     route (`data: { vue }`) et rend l'écran existant tel quel. Trois onglets — « Horaires et disponibilités »,
     « Charges », « Continuité » — puis, sous l'onglet courant, ses vues, tous en liens de navigation (`aria-current`
     « page » pour la vue, « true » pour l'onglet qui la contient sans y mener), comme les vues des demandes (note 7).
     L'offre suit `NavigationOfferte.estOffert` : un onglet sans vue offerte disparaît, la barre des vues aussi quand
     l'onglet n'en a qu'une, et toute la navigation quand une seule vue est offerte — l'intervenante n'a que « Mon
     horaire », sans onglets. `/changements-de-situation` passe de la rubrique « Usagers » à « Agenda et tournées »,
     où la page le range. Options écartées : de nouvelles adresses (`/equipe/horaires`…) avec redirection des
     anciennes — sept renvois de plus, sept rattachements `ADRESSES_DEPLACEES`, et les liens de l'aide, des avis et des
     essais à reprendre, pour un gain nul puisque chaque vue est déjà une page; un `h1` propre à la page — chaque écran
     réuni porte le sien, et le retirer exigeait de toucher six écrans sans essai Karma (règle des 96 % par fichier
     touché); un `tablist` — même motif que US-569.
   - *Panneau « Absences et continuité » (E10 ⑦)* : `ts-absences-et-continuite`, à côté des horaires et des charges
     (non des vues de continuité, où il ne ferait que se répéter). Il lit la semaine de la première équipe visible
     (`GET /api/horaires/equipes`, `…/semaine`; liste « Équipe » s'il y en a plusieurs), regroupe les absences par
     intervenant, jour par jour, chacune avec « Remplacer … »; puis « Transférer une charge », « Suspendre des
     services » et « Changements de situation à décider : n » (`GET /api/interfaces/changements-de-situation?aDecider=
     true`). Chaque partie suit l'offre de son écran; une lecture en échec le dit dans le panneau (`role="alert"`,
     « Réessayer »), le nombre illisible laisse le lien sans nombre; pendant la lecture, « Chargement… » et
     `aria-busy`. Il suit le contenu dans le DOM (ordre de la maquette : filtres, tableaux, panneau) et ne se range à
     droite qu'à partir de 100 rem (1680 px) — en deçà, pleine largeur sous le contenu, plutôt qu'au-dessus à 768 px
     comme le schéma : l'ordre de lecture reste le même à toutes les largeurs. Option écartée : préremplir le
     formulaire de remplacement depuis « Remplacer … » — `continuite.ts` (723 lignes) n'a aucun essai Karma; les liens
     mènent à l'écran, non prérempli (reste à faire, avec ses essais).
   - *Routes (E11)* : `routes.ts` reprend l'ordre de la maquette — équipe et jour, version, bascule « Plan » / « Route
     exécutée » (`role="group"`, `aria-pressed`), application aux assignations, **liste ordonnée des visites**,
     interventions non affectées, anomalies, **puis la carte**. Chaque route est une section dont le titre est un
     bouton `aria-expanded` (« Route de … — n visite(s), km, trajet … min »); la séquence se clôt par « Retour au
     point de départ » (total de la route moins ses étapes, jamais négatif); une visite verrouillée le dit en mots
     (« Verrouillée chez … »); les intitulés des fiches à 390 px passent par les libellés (ils étaient écrits en
     dur). La carte n'est jamais nécessaire : tout ce qu'elle montre et tout ce qu'on y fait est dans la liste (WCAG
     1.1.1, 2.5.7). Le schéma (sans fond de carte) porte `role="img"` et le nom « Carte de n route(s) de l'équipe …,
     le …; la liste qui précède en donne le détail. »; ses routes se distinguent par le trait (`MOTIFS_DES_ROUTES`,
     les mêmes que la carte MapLibre), dit en mots dans sa légende (« trait plein », « trait tireté »…). « Masquer la
     carte » / « Afficher la carte » (`aria-expanded`) à toute largeur; sous 40 rem, la carte attend d'être demandée.
     Options écartées : le bouton « ⋯ » qui ouvrirait les gestes d'une visite — les gestes restent dans la rangée,
     déjà nommés (« Monter la visite 2 de … »), sans couche qui pourrait recouvrir la fiche voisine; la reprise des
     tracés sous « Plus d'actions » — elle reste sa section, sous sa permission propre; la carte MapLibre
     (`carte-des-routes.ts`) inchangée — elle a déjà sa légende écrite et ses motifs de trait.
   - *Aide* : une étape « Horaires, charges et continuité » ajoutée aux sept écrans réunis, « Lire la liste, puis la
     carte » et « Plan ou route exécutée » à `/routes` (fr, en); guide du formateur régénéré.
   - *Conséquence* : les scénarios e2e qui cherchaient l'image « Schéma des routes », le titre de route exact « Route
     de inf.tremblay » ou sa précision « … km, … min de trajet », « Comparer au réalisé » sans passer par « Route
     exécutée », ou la carte avant les tableaux, sont repris à la passe finale (`routes.spec.ts`,
     `carte-des-routes.spec.ts`, `reprise-des-traces.spec.ts`, `exigences/fonctionnelles/sections-05-a-06.spec.ts` et
     ses données); les écrans réunis gagnent deux barres de navigation au-dessus de leur `h1`, et à côté des horaires
     et des charges un panneau qui lit la semaine et les changements de situation — les doublures qui comptent les
     requêtes de ces écrans (`horaires-et-disponibilites.spec.ts`, `charges.spec.ts`, `continuite.spec.ts`,
     `interfaces.spec.ts`) sont à revoir. Nouveau cas : `horaires-charges-et-routes.cas.md` (spec écrite, non lancée).

10. **Services rendus et conciliation (US-577, 2026-12-02).**
   - *Raccordement* : aucun ajout d'API; la page reste à `/services-rendus` (rubrique « Services rendus » existante, aucune
     rubrique ni entrée de rail ajoutée) et réunit les écrans existants plutôt que de les réécrire : la file des
     écarts (`GET /api/services-rendus/ecarts`), le service rendu d'une occurrence (`ts-occurrence-a-rendre`, avec
     ses appels et consultations), les corrections (`GET /api/services-rendus/corrections`, décision), le suivi des
     interventions (`ts-suivi-des-interventions`) et les factures des prestataires (`ts-factures-des-prestataires`).
   - *Vues (E12 ③)* : quatre liens de navigation à leur adresse, `aria-current="page"` — « File des écarts »
     (`/services-rendus`), « Corrections à approuver (n) » (`/services-rendus/corrections`), « Suivi des
     interventions » (`/services-rendus/suivi-des-interventions`), « Factures des prestataires »
     (`/services-rendus/factures-des-prestataires`) —, chacune offerte sous la permission de son geste au serveur
     (`services-rendus.corrections.approuver`, `services-rendus.interventions.suivre`,
     `facturation.factures.rapprocher`); la file reste offerte à qui ouvre la page. Le suivi et les factures,
     intégrés (`integree`), laissent le titre de page à la page. Option écartée : le `tablist` à flèches, comme aux
     notes 2 et 7. Les corrections ne sont lues que par qui peut les trancher.
   - *File des écarts (E12 ④ ⑤)* : `ts-file-des-ecarts`. Filtres « Du », « Au », « Équipe », « Afficher »; la phrase
     « Du … au … : n occurrence(s) en écart sur m rapprochée(s)… » dans un `role="status"` (« Lecture de la file des
     écarts… » pendant la lecture). Tableau légendé « Occurrences en écart du … au … », six en-têtes `scope="col"` —
     Quand, Usager et service, Planifié (« équipe : intervenants » ou « à assigner »), Rendu (statut en vigueur ou
     « Non confirmé »), Facturé (chaque ligne de facture et ses écarts, ou « Non facturé »), Écart (chaque nature dite
     par le serveur, en liste). Chaque rangée tient le bouton « Voir l'occurrence du {jour heure} »; la rangée choisie
     porte `aria-current="true"` et un contour de 3 px. Le facturé sans occurrence planifiée suit, en second tableau
     nommé par son `h3`. Le tableau devient des cartes quand *sa colonne* est étroite (requête de conteneur,
     47,9375 rem) : sous 1024 px comme à côté du panneau à 1280 px, rien ne défile à l'horizontale. Option écartée :
     la requête de média seule (US-574) — à 1280 px, panneau ouvert, la colonne du tableau tombe sous 800 px et six
     colonnes y auraient débordé.
   - *Occurrence choisie (E12 ⑥)* : panneau dans le flux, à côté de la file à partir de 80 rem (3 fr / 2 fr),
     dessous en deçà; jamais par-dessus. Son `h2` « Occurrence choisie » reçoit le focus à l'ouverture; « Ouvrir
     l'occurrence dans l'agenda » (`/agenda?occurrence=`, note 8) et « Fermer » (nom « Fermer l'occurrence et revenir
     à la file des écarts »), qui rend le focus au bouton de la rangée d'origine, ou au `h1` si elle n'est plus dans
     la file. Le contenu est l'écran « Service rendu » existant, intégré (`integree` : ni en-tête de page ni « Retour
     à l'agenda »), qui signale chaque geste réussi (`modifiee`) : la file et les corrections se relisent. L'adresse
     porte l'occurrence (`/services-rendus?occurrence=<id>`, `replaceUrl`) : un lien gardé et « Voir l'occurrence » d'une
     correction rouvrent le panneau. L'écran seul `/agenda/occurrences/:occurrence/service-rendu` demeure — il est
     ouvert à l'intervenante et au partenaire (critères 7.6, 8.5), à qui la page Services rendus ne l'est pas.
     Options écartées : rediriger l'écran seul vers la page — l'intervenante et le partenaire n'y ont pas accès; le
     panneau en page à part sous 1024 px — l'adresse nomme déjà l'occurrence, et le panneau sous la file ne recouvre
     rien. Les sections « Autorisé » (demande ou plan en vigueur, heures CES/AAD) et la tolérance de l'établissement,
     que la maquette place dans le panneau, ne sont pas inventées : la vue de l'occurrence ne les porte pas, et la
     story n'ajoute pas d'API. Elles attendent que la vue les rende.
   - *Corrections à approuver* : `ts-corrections-a-approuver`, la liste existante dans le flux; « Refuser » sans motif
     ne part plus au serveur : alerte « Écrivez le motif du refus : il est exigé pour refuser une correction. »,
     champ `aria-invalid` relié à l'alerte, focus porté sur lui. Une décision est annoncée par la page
     (`role="status"`), et le nombre de la vue se relit.
   - *Formats de factures (Q-E12-1)* : non tranchée. « Formats des factures » reste à `/formats-de-factures`, entrée du
     rail et de la rubrique, hors de la page; l'aide de la vue « Factures des prestataires » le dit. La maquette en
     fait un sous-écran de l'onglet des factures : à décider, avec E15.
   - *Onglet « Services » de l'espace usager* : inchangé; il renvoie toujours à la page. Option écartée : la file
     filtrée sur l'usager — le point d'entrée des écarts ne filtre pas par usager et ne rend que son nom; filtrer par
     nom au navigateur confondrait les homonymes et ne verrait que 31 jours. Il faudrait un paramètre `usager` à
     `GET /api/services-rendus/ecarts`, hors du périmètre de la story.
   - *Adresses* : `/suivi-des-interventions` et `/factures-des-prestataires` renvoient aux vues (redirection du
     routeur) et restent les entrées du plan de navigation et de l'aide jusqu'à la fin de la refonte;
     `ADRESSES_DEPLACEES` les y rattache, pour que la garde, l'aide et le rail décident sous leur permission propre,
     non sous celle de la file. Titre de page « Corrections à approuver » ajouté; les vues sont déclarées traduites
     (`ECRANS_TRADUITS`).
   - *Aide* : écran « /services-rendus » (fr, en) — quatre vues, tableau, « L'occurrence choisie », motif exigé —, le
     parcours « Ouvrir une occurrence », et une phrase aux écrans du suivi et des factures; guide du formateur
     régénéré.
   - *Conséquence* : les scénarios e2e qui lisaient la file et les corrections en listes (« Occurrences en écart »,
     « Facturé pour l'occurrence du … », « Corrections à approuver » au-dessus de la file, « Ouvrir l'occurrence du
     … », `.totaux`) ou le `h1` de `/suivi-des-interventions` et `/factures-des-prestataires` sont repris à la passe
     finale : `services-rendus.spec.ts`, `suivi-des-interventions.spec.ts`, `factures-des-prestataires.spec.ts`,
     `librairie/ecrans-de-la-navigation.ts` (prêt `.totaux`, `/suivi-des-interventions` redirigée), essais
     d'exigence 7.x et 9.1 (`exigences/donnees/fonctionnelles-sections-07-a-12.json`, `exigences-du-devis.json`).
11. **Partenaires et portail partenaire (US-578, 2026-12-02).**
   - *Page « Partenaires » (E13 a)* : aucune adresse ne change. `/partenaires` et `/mandats-partenaires` gardent leur
     route, leur titre, leur garde et leur entrée du plan; chacune rend désormais la page « Partenaires »
     (`fonctionnalites/partenaires/partenaires-de-l-etablissement.ts`), qui reçoit la vue par les données de la route
     (`data: { vue }`) et rend l'écran existant tel quel, comme la page des horaires (note 9). Deux vues, « Répertoire »
     (fiches, ententes, comptes du portail, disponibilités) et « Mandats en cours » (messages, signalements, pièces
     ouvertes au partenaire, pièces déposées en quarantaine — état écrit « en quarantaine », « acceptée et versée au
     dossier », « refusée » —, services déclarés hors plan), en liens de navigation (`aria-current="page"`, nav « Vues
     de la page Partenaires »); l'offre suit `NavigationOfferte.estOffert`, la navigation disparaît quand une seule vue
     est offerte. Les gestes restent ceux des écrans réunis, déjà ouverts dans leur flux, sous le bouton qui les ouvre.
     Le PSI partagé côté établissement reste dans l'onglet Plans de l'espace usager (note 5). Options écartées : un
     troisième onglet « Services déclarés hors plan (n) » et les compteurs « Mandats en cours (n) » — aucune lecture
     transversale des services déclarés ni des pièces déposées n'existe (`…/{m}/services-declares` et
     `…/{m}/pieces-deposees` sont par mandat), et la story n'ajoute aucun point d'entrée; un compteur lu par la page
     doublerait la lecture des mandats que fait l'écran réuni; réécrire `repertoire-des-partenaires.ts` (582 lignes) et
     `mandats-des-partenaires.ts` (253 lignes) en liste et panneau de détail — aucun des deux n'a d'essai Karma, et les
     toucher exigeait de les éprouver d'abord (règle des 96 % par fichier touché); un `h1` propre à la page — même
     motif que la note 9; la vue des mandats filtrée sur l'usager depuis l'onglet « Partenaires » de l'espace usager —
     la vue d'un mandat ne porte que le nom de l'usager, non son identifiant : l'onglet garde ses liens de renvoi.
   - *Portail partenaire (E13 b)* : `portail-partenaire.ts` suit l'ordre de la maquette — titre, phrase de portée
     (« Votre accès ouvre : … », les fonctions que les règles du type ouvrent, nommées par libellé), navigation
     « Sections du portail » (liens d'ancrage « Avis », « Demandes orientées », « Mes mandats », « Visites à
     confirmer », « Plans partagés », « Mes disponibilités », « Documents partagés », chacun offert selon la fonction
     qui l'ouvre, puis « Échanges » vers `/echanges`, US-581), puis les sections dans cet ordre; les panneaux plans,
     disponibilités et documents, jusque-là en tête, passent après les visites. Un lien d'ancrage place le focus sur le
     titre de sa section (`tabindex="-1"`, hors de l'ordre de tabulation), comme l'onglet Plans. « Avis — les actions
     requises d'abord » : l'ordre vient du serveur (`FilDesAvis`), chaque avis dit en mots « Action requise » ou
     « Information », et porte son bouton selon sa nature — « Voir la demande » (nouvelle demande, demande retirée),
     « Lire le message » (message reçu), « Voir le mandat » (échéance, signalement pris en charge, mandat terminé) —,
     au nom accessible complet (« Voir la demande de {usager} ») qui commence par le texte visible (WCAG 2.5.3); le
     bouton mène, dans la page, à la demande ou au mandat désigné (défilement et focus). Un avis dont la cible n'est
     pas dans la page (fin d'entente, section fermée par les règles du type) n'a pas de bouton. Le rangement est une
     fonction pure (`sections-du-portail.ts`). Le cloisonnement ne change pas : le portail lit ce que
     `GET /api/portail-partenaire` lui rend, rien d'autre. Options écartées : un rail propre au portail (E13 b ②) —
     les liens d'ancrage dans la page en tiennent lieu sans route nouvelle, ni entrée de plan, ni garde à ajouter;
     des pages par entrée du rail (« Demandes orientées », « Mes mandats »… en liste complète) — mêmes motifs, et la
     page unique est déjà complète; le tri des avis dans l'interface — il dupliquerait celui du serveur.
   - *Aide* : une étape « Partenaires : répertoire et mandats en cours » à `/partenaires` et `/mandats-partenaires`,
     « Lire le portail dans l'ordre » à `/portail-partenaire` (fr, en); guide du formateur régénéré.
   - *Conséquence* : le titre de la section des avis devient « Avis — les actions requises d'abord », et l'état d'un
     avis passe de « {date} — action requise » à « Action requise · {date} » : la donnée
     `exigences/donnees/fonctionnelles-sections-07-a-12.json` (EF-8.6-1, texte « action requise ») et son cas
     `cas-sections-07-a-12.md` sont à reprendre à la passe finale; `partenaires.spec.ts`,
     `regles-des-types-de-partenaires.spec.ts` (CE-E6), `plans-partages.spec.ts` et `langue-de-l-interface.spec.ts`
     (portail en anglais) voient au portail une navigation de plus et les panneaux après les visites, et à
     `/partenaires` et `/mandats-partenaires` une barre de vues au-dessus du `h1` — à relancer. Nouveau cas :
     `partenaires-et-portail.cas.md` (spec écrite, non lancée).

12. **Indicateurs et administration (US-579, 2026-12-02).**
   - *Raccordement* : aucun ajout d'API, aucune rubrique ajoutée — « Indicateurs » et « Administration » (note 1) sont
     reprises. Les sept écrans d'indicateurs — `/rapports`, `/constructeur-de-rapports`, `/tableaux-de-bord`,
     `/dictionnaire-de-donnees`, `/extraction`, `/utilisation` et la nouvelle adresse `/rapports/cibles` — gardent leur
     adresse, leur titre et leur garde; chacune rend la page « Indicateurs et rapports »
     (`fonctionnalites/indicateurs-et-rapports/`, `data: { vue }`), qui rend l'écran existant tel quel sous une barre
     de vues en liens (`aria-current="page"`), comme à la note 9. Une vue n'est montrée que si son entrée est offerte
     (`NavigationOfferte.estOffert`); les cibles suivent l'offre des rapports, sous le préfixe desquels elles se
     rangent (`entreeDuPlan('/rapports/cibles')` = `/rapports`); la barre disparaît quand une seule vue est offerte.
     « Utilisation » ferme la barre, bien que la maquette ne la nomme pas : elle est de la rubrique, et l'omettre
     l'aurait laissée sans chemin depuis la page. Options écartées : le `tablist` à flèches (notes 2 et 7); la liste
     « Section » à 390 px — les liens passent à la ligne sans débordement.
   - *Cibles en tête (E14 ⑤, Q33)* : la rubrique « Indicateurs » s'ouvre sur `/rapports/cibles` quand les rapports sont
     offerts (champ `ouverture` du rangement, `noyau/rubriques.ts`), sur sa page d'atterrissage sinon. L'onglet porte
     le `h1` « Cibles de Santé Québec », la définition de l'attente, puis une **carte par indicateur** (`article`, `h3`,
     liste de définitions) : Mesure, Cible (« À fixer par l'établissement » sans valeur), **Écart dit en mots** — « 3
     usager(s) au-dessus de la cible », « 2,5 jour(s) sous la cible » (nombre à la langue servie), « Exactement à la
     cible », ou ce qui l'empêche : « Aucun écart : la cible est à fixer par l'établissement », « … rien à mesurer sur la
     période » — et Statut écrit avec son symbole (« ✗ Cible non atteinte »). Le bord gauche de la carte redouble le
     statut par la couleur, jamais seul (WCAG 1.4.1). Les versions des cibles restent en tableau à en-têtes `scope`, la
     déclaration en formulaire dans le flux; « Ouvrir les rapports » mène à la ventilation. Une à quatre cartes par
     rangée selon la largeur (`auto-fill`, 18 rem), sans superposition. Option écartée : retirer la carte des cibles
     du pied de `rapports.ts` — l'écran (767 lignes) n'a aucun essai Karma (règle des 96 % par fichier touché). Le
     composant des cibles ne s'affiche donc que dans son onglet (`[onglet]="true"`); à son ancienne place, il ne lit ni
     n'affiche rien. Reste à faire, avec les essais de `rapports.ts` : retirer la balise inerte et la phrase de sa
     documentation. Option écartée aussi : un jeton d'injection fourni par la page — même effet, plus obscur.
   - *Graphiques* : les tableaux de bord (`graphique-analytique.ts`) portaient déjà `role="img"` nommé et leur tableau de
     données en divulgation; inchangés.
   - *Espace « Administration » (E15)* : `/rubriques/administration`, déclarée avant `/rubriques/:cle`, rend
     `PageDeLAdministration` (`fonctionnalites/administration-et-parametrage/`) au lieu de la page générique : les mêmes
     destinations, servies par `/api/navigation`, rangées en six familles de la maquette — Établissement, Listes et
     libellés, Outils cliniques, Accès et partenaires, Données et conformité, Exploitation (`FAMILLES_DE_L_ADMINISTRATION`;
     un essai Karma exige que chaque chemin de la rubrique y soit rangé une fois). Une famille sans écran offert ne
     paraît pas. Chaque famille est un `h2` dont le bouton porte `aria-expanded` et `aria-controls` (divulgation), toutes
     dépliées à l'ouverture; « Rechercher un réglage » filtre sur le nom et la phrase de l'écran, sans casse ni accents,
     déplie ce qui répond et annonce « n réglage(s) correspondent. » ou « Aucun réglage ne correspond à « … ». Retirez
     un mot pour élargir. » (`role="status"`). Options écartées : une navigation latérale répétée sur chaque écran
     d'administration et le fil d'Ariane « Administration › famille › écran » — il aurait fallu envelopper une
     quarantaine d'écrans, la plupart sans essai Karma; le rail déplie déjà les destinations de la rubrique courante
     (note 1). Le déplacement des consentements et des évaluations RSIPA vers « Données et conformité », que la maquette
     suggère, est écarté : ces écrans servent aussi la journée clinique (rubrique « Usagers »).
   - *Types et gabarits de plan* : sortis de l'écran transversal des plans (note 5) vers `/parametrage/types-de-plan`
     (« Outils cliniques »), page `TypesDePlan` qui rend `ts-ciblage-des-types-de-plan` et `ts-gabarits-de-plan` tels
     quels sous son `h1`. L'adresse est rattachée à `/plans-d-intervention` (`ADRESSES_DEPLACEES`) pour la garde et
     l'aide, et à la rubrique « Administration » par le préfixe `/parametrage/`; la page exige en outre
     `dossier-sante.plans.configurer` (sinon elle le dit et ramène à l'administration), et l'espace « Administration »
     ne l'offre qu'à qui la porte. L'écran des plans garde, pour le pilotage, la phrase « Le ciblage des types de plan et
     leurs gabarits se configurent dans l'administration. » et le lien « Configurer les types et les gabarits de
     plan ». Options écartées : `/administration/types-de-plan` — rattachée par préfixe à « Comptes », elle aurait
     décidé sous la permission des comptes; une entrée du plan de navigation — il aurait fallu l'ajouter à la
     navigation du serveur.
   - *Aide* : une étape « Indicateurs et rapports » aux six écrans réunis, l'étape « Cibles de Santé Québec » réécrite
     (cartes, écart en mots), « Cibler les types de plan » et « Importer et activer un gabarit » pointent vers
     l'administration (fr, en); guide du formateur régénéré. Titres « Cibles de Santé Québec » et « Types et gabarits de
     plan » ajoutés; `/rapports/cibles`, `/parametrage/types-de-plan` et `/rubriques/administration` déclarées traduites.
   - *Conséquence* : les scénarios e2e qui cherchaient la région « Cibles de Santé Québec » et son tableau de suivi au
     pied de `/rapports` (`exigences/fonctionnelles/sections-01-a-04.spec.ts`, critère Q33), ou le ciblage et les
     gabarits sur `/plans-d-intervention` (`plans-d-intervention.spec.ts`, `gabarits-de-plan.spec.ts`,
     `sections-01-a-04.spec.ts` 4.9 et 4.2, `onglet-plans.cas.md`) sont repris à la passe finale; les écrans
     d'indicateurs gagnent une barre de navigation au-dessus de leur `h1`, et la rubrique « Indicateurs » s'ouvre sur
     les cibles (`librairie/ecrans-de-la-navigation.ts` à revoir). Nouveau cas : `indicateurs-et-administration.cas.md`
13. **Messages et notifications réunis (US-580, 2026-12-02).**
   - *Page « Messages » (E16)* : aucun ajout d'API. Une seule destination, ouverte par l'entrée « Messages » de la barre
     supérieure, réunit trois vues, chacune à son adresse, en liens de navigation (`aria-current="page"`, nav « Vues de
     la page Messages ») — « Échanges entre intervenants » (`/echanges`, `/echanges/:fil`, US-581), « Messagerie avec les
     usagers » (`/messagerie`) et « Avis » (`/messages`, nouvelle adresse) —, dans l'ordre de la maquette (conversations,
     puis avis). La page (`fonctionnalites/messages/messages-reunis.ts`) reçoit la vue par les données de la route
     (`data: { vue }`) et rend l'écran existant tel quel, comme les notes 9 et 11; `/echanges` et `/messagerie` gardent
     leur titre, leur garde et leur entrée du plan, et le lien « Échanges » du portail partenaire (note 11) y mène
     toujours. Chaque lien écrit son nombre (pastille `aria-hidden`) et le dit en toutes lettres dans son nom accessible
     (« …, 3 non lu(s) », « …, 2 à traiter »). L'offre (`offre-des-messages.ts`) lit `NavigationOfferte` : les échanges
     si `/echanges` ou le portail partenaire est offert, la messagerie si `/messagerie` l'est avec le module
     `communication` (et, pour l'usager et le proche, « messagerie avec l'usager », US-567), les avis dès qu'une de leurs
     sources l'est. La navigation disparaît quand une seule vue est offerte (l'usager ne voit que sa messagerie);
     `/messages` sans avis offert renvoie (`replaceUrl`) à la première vue qui l'est. `/messages` est hors du plan de
     navigation, comme l'accueil (note 6) : chaque avis y est lu selon l'écran qui l'offre; l'essai de couverture de
     l'aide le nomme (`HORS_DU_PLAN`).
   - *Avis réunis (E16 ⑤, Q-E16-1 tranchée : composition côté interface)* : `service-des-avis.ts` fait en parallèle les
     lectures existantes, chacune seulement si sa source est offerte et sans annonce d'erreur (`SANS_ANNONCE`) — avis
     d'affectation (`GET /api/planification/mes-avis-d-affectation`, si l'agenda est offert), changements de situation
     à décider (`GET /api/interfaces/changements-de-situation`), corrections à approuver
     (`GET /api/services-rendus/corrections`, pour qui détient `services-rendus.corrections.approuver`), compteurs des
     tâches (`GET /api/taches/compteurs`), avis du portail partenaire (`GET /api/portail-partenaire`, 8.6) —, et y joint
     la file des notifications poussées que la coquille reçoit déjà (`NotificationsPoussees`, 6.5, 6.7). La composition
     est une fonction pure (`composer-les-avis.ts`) : ce qui demande un geste d'abord, puis l'information, le plus
     récent d'abord. Chaque avis est un `article` titré par sa nature (« Changement de situation à trancher »,
     « Correction de service rendu à approuver », « Affectation changée », « Tâches en retard », « Avis du portail
     partenaire », « Notification »), dit « Action requise » ou « Information » en mots, sa date et son objet, et porte
     son geste au nom accessible complet qui commence par le texte visible (« J’en prends connaissance : Affectation
     changée, Intervention confiée, le 2026-12-03 à 09 h 30 »; « Trancher », « Décider », « Ouvrir les tâches »,
     « Ouvrir dans le portail », « Ouvrir »). Une prise de connaissance (`POST …/{id}/prise-de-connaissance`) retire
     l'avis, la région polie le dit et le focus va au titre de la liste. États : « Lecture des avis… », « Rien à
     traiter. », « n avis, dont m demandant un geste. » (`role="status"`), sources en panne nommées avec « Relire les
     avis ». Rappel 10.1 sous le titre : courriel et texto n'envoient qu'une invitation neutre.
   - *Barre supérieure* : « Messages » compte les non-lus réunis — messagerie avec l'usager (relevé existant) et
     échanges (`releve-des-echanges.ts` : `GET /api/echanges` en fond, chaque minute; l'écran des échanges y verse ce
     qu'il lit, pour qu'un fil lu ne laisse pas un compte périmé). Nom accessible « Messages : n non lus. » (il commence
     désormais par le texte visible, WCAG 2.5.3; l'ancien « Messagerie : … » ne le faisait pas), même phrase dans la
     région annoncée. L'entrée mène à la première vue qui a du non-lu, sinon à la première offerte; elle se marque
     active sur chacune des trois vues, fil ouvert compris. Rien n'apparaît sans vue offerte (magasinier sans tâches,
     extraction, administration des comptes).
   - *Rubriques* : `/echanges` et `/messagerie` quittent « Ma journée » (rangement provisoire de la note 7) pour une
     rubrique `messages` de place nouvelle `barre`, hors du rail, avec `/messages` pour page : la maquette veut le rail
     « sans entrée active » sur E16, et le fil d'Ariane lit « Messages › Échanges entre intervenants ». Aucun rôle ne
     voit plus de sept rubriques; chaque destination reste rangée une fois (essais `rubriques.spec`).
   - *Options écartées* : une rubrique « Messages » dans le rail — la coordination en voit déjà sept, une huitième
     enfreignait la règle de la coquille, et la barre offrait déjà le chemin; `/messages` comme entrée du plan de
     navigation — il aurait fallu l'ajouter au plan du serveur (`/api/navigation`) et lui donner des rôles, alors que
     ses avis relèvent chacun d'un autre écran; rediriger `/messagerie` et `/echanges` vers `/messages` — l'usager, le
     proche et le partenaire y arrivent par ces adresses, que le plan, l'aide et le serveur nomment; les trois volets
     côte à côte de la maquette à 1280 et 1680 px (conversations, fil, avis) et la colonne unique « Afficher : toutes,
     personnes suivies, partenaires » — il fallait fondre deux écrans aux modèles distincts (fil par usager, fil par
     groupe) et réécrire `messagerie.ts`, qui n'a aucun essai Karma (règle des 96 % par fichier touché); les messages des
     mandats restent dans la vue « Mandats en cours » (note 11), faute d'une lecture transversale; les avis dans le
     compte de la barre — il aurait fallu relire cinq sources chaque minute depuis la barre; la vue « Avis » écrit leur
     nombre; une adresse unique de lecture des avis — décision d'API, hors de la refonte (Q-E16-1); le `tablist`, comme
     aux notes 2, 7, 10 et 11.
   - *Aide* : écran « /messages » (fr, en), et une étape « Dans la page Messages » à `/echanges` et `/messagerie`;
     guide du formateur régénéré.
   - *Conséquence* : le nom de l'indicateur de la barre passe de « Messagerie : 2 messages non lus » à « Messages : 2 non
     lus. », il mène à `/echanges` ou `/messagerie` selon le non-lu, et le rail ne liste plus « Messagerie » ni
     « Échanges entre intervenants » sous « Ma journée »; `/echanges` et `/messagerie` portent une barre de vues au-dessus
     du `h1` pour qui en a plus d'une. À reprendre à la passe finale : `scenarios/messagerie.spec.ts` (nom de
     l'indicateur), `scenarios/habilitations-des-ecrans.spec.ts` (« Messagerie » cliqué dans l'en-tête),
     `librairie/ecrans-de-la-navigation.ts` (`/messagerie` : barre de vues au-dessus de la liste),
     `demonstration/07-communication.spec.ts` (récit de la messagerie). Nouveau cas : `messages-et-notifications.cas.md`
     (spec écrite, non lancée).

14. **Droits de l'espace de l'usager confirmés (US-569, 2026-12-02).**
   - *Constat* : à la passe finale, un rôle personnalisé ne portant que `dossier-sante.dossier.consulter` n'ouvrait
     plus l'onglet « Santé » : l'espace de l'usager (US-569) exige d'abord `usager.usagers.consulter`, comme la lecture
     d'un usager du registre (`GererLesUsagers.consulter`).
   - *Décision* (confirmée par le responsable du produit) : les deux permissions sont exigées. Celle du dossier de santé
     ouvre des fonctions; elle n'autorise pas, à elle seule, à voir l'usager. L'espace est donc gardé par
     `usager.usagers.consulter`, puis chaque onglet par la permission de l'écran qu'il héberge.
   - *Option écartée* : laisser la permission du dossier de santé ouvrir seule l'onglet « Santé » — il aurait fallu
     une garde d'espace différente selon l'onglet, et l'on aurait vu le bandeau d'identité sans le droit de lire
     l'usager.
   - *Conséquence* : `exigences/permissions.spec.ts` accorde les deux permissions au rôle personnalisé; l'essai du
     refus garde les deux sauf celle de l'onglet, et prouve ainsi que le refus vient bien de l'onglet.

15. **Fenêtres natives du navigateur remplacées par la saisie dans le flux (2026-12-02).**
   - *Constat* : dix-huit appels à `window.prompt` / `window.confirm` restaient dans sept écrans (dossier de santé,
     gestion du suivi, organisation du réseau, demande, tâches, aide à l'interprétation, objets connectés). Ils
     recouvraient la page, affichaient « OK / Annuler » dans la langue du navigateur, ne validaient rien (un motif vide
     valait annulation; le niveau d'urgence et le motif de clôture se tapaient par numéro ou par code) et perdaient le
     focus. Aucun contrôle ne les voyait : ils n'existent pas dans le DOM qu'analyse axe-core, et Playwright les
     referme d'office.
   - *Décision* : un composant partagé, `partage/saisie-dans-le-flux.ts`, ouvre la saisie juste sous le geste qui la
     demande (sous la ligne d'un tableau, par une ligne pleine largeur) : titre, champs texte, zone, date ou liste,
     mention « (obligatoire) » ou « (facultatif) », message d'erreur qui dit quoi corriger, focus porté dans la saisie
     (sur la question pour une confirmation sans champ, pour qu'un `Entrée` réflexe ne confirme rien) puis rendu au
     bouton d'origine, ou à un repli désigné si ce bouton a disparu avec le geste. L'écran referme la saisie sur un
     succès; un refus du serveur la laisse ouverte avec ce qui a été saisi. La confirmation de sortie d'un geste de la
     demande (note 7) passe par le même composant, au-dessus de la saisie qui serait perdue.
   - *Accessibilité* : sur `/organisation`, « Ajouter un membre » et « Désactiver » portent le nom de leur équipe
     (« Ajouter un membre à « … » », « Désactiver « … » ») : le texte visible reste contenu dans le nom accessible
     (WCAG 2.5.3) et chaque nom est unique (2.4.6).
   - *Options écartées* : le dialogue modal `ts-dialogue` (une couche superposée, que la décision 3 exclut); garder la
     seule confirmation native de sortie (elle aurait été la seule commande de l'écran dans la langue du navigateur).
   - *Conséquence* : `npm run verifier-fenetres` (`outils/verifier-fenetres-natives.mjs`, lancé par
     `verifier-ui.sh`) échoue dès qu'un `prompt`, `confirm` ou `alert` réapparaît dans `src/app`.
     `librairie/ecrans-de-la-navigation.ts` éprouve la saisie ouverte sur le dossier de santé, l'organisation du
     réseau et la file des tâches.
