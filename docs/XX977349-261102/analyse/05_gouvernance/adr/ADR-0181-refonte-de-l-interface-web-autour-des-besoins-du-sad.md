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
   hors la confirmation native de sortie d'une saisie.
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
