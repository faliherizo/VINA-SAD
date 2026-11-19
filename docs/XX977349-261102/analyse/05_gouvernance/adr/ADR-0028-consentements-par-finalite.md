# ADR-0028 — Consentements par finalité : référentiel de finalités, historique de preuve en ajout seul, vérification par chaque traitement concerné

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **16.18** (lot TI 10); voisins : 3.2, 8.2, 8.3, 10.1, 21.7
- **Questions liées** : Q-16.18 (liste fermée ou indicative des finalités; portail et recherche dans le périmètre?)

## Contexte et problème

Le critère 16.18 demande que la SOLUTION « gère les consentements de l'usager, leurs finalités, leur
révocation et leur preuve pour les communications, le portail, la recherche, les objets connectés et
les partenaires ». L'existant offrait deux consentements, chacun pour un usage précis :

- le consentement **nominatif à un tiers** (`domain/consentement/Consentement`) : un proche aidant ou
  le personnel d'un milieu de vie accède au dossier, avec une portée (consultation, saisie,
  notifications), une date, la personne qui l'a recueilli et une révocation motivée;
- le consentement **à l'aide automatisée** (`ConsentementALAideAutomatisee`), propre à l'IA.

Aucune notion de **finalité** : rien ne permettait de dire qu'un usager refuse les rappels par
courriel, ou retire son accord à la collecte par un objet connecté, ni d'en garder la preuve, ni de
faire respecter ce choix par les traitements concernés.

## Facteurs de décision

- Liste des finalités administrable par l'établissement (référentiel, ADR-0004/0006), sans liste
  métier en dur (`ListesMetierArchitectureTest`).
- Preuve complète : qui a recueilli, quand, par quel moyen, sur quelle version du texte présenté.
- Révocation datée, en ajout seul, sans suppression; historique lisible des années plus tard.
- Effet réel : chaque traitement concerné consulte le consentement **au moment d'agir**.
- Aucune donnée inventée : aucun consentement reconstitué, et la mise à jour ne coupe pas les
  traitements en cours faute d'accords que personne n'a encore pu recueillir.
- Ne pas toucher aux classes de l'IA (lot 074 en vol) ni dupliquer le consentement nominatif.

## Options envisagées

### A. Modèle

1. **Nouvel historique de déclarations par usager et par finalité, à côté du consentement nominatif**
   (retenue).
2. Étendre `Consentement` (bénéficiaire facultatif, finalité en plus de la portée).
3. Une table d'état courant par usager et finalité, mise à jour en place, avec un journal à part.

### B. Règle par défaut

1. **Attribut `consentementExige` par finalité** : vrai, refus par défaut tant qu'aucun accord n'est
   consigné; faux, le traitement agit tant que l'usager ne s'y est pas opposé (retenue).
2. Refus par défaut partout.
3. Opposition partout.

### C. Rattachement des traitements

1. **Attribut `traitementConcerne` sur la finalité, valeur d'une liste codée des traitements que le
   code sait vérifier** (`TraitementSoumisAuConsentement`) (retenue).
2. Les traitements lisent la finalité par son code (« OBJETS_CONNECTES »).

## Décision

**A1.** Une finalité est une valeur du référentiel `finalite-de-consentement` (module `usager`). Une
**déclaration** (`DeclarationDeConsentement`) est un accord, un refus ou une révocation, avec sa
**preuve** : instant (horloge injectée), personne qui recueille (session), moyen de recueil (référentiel
`moyen-de-recueil-du-consentement`), version du texte présenté (exigée pour un accord ou un refus) et
motif facultatif — retirer son consentement ne se justifie pas. L'**historique**
(`HistoriqueDuConsentement`) n'admet que les enchaînements qui ont un sens : un accord en vigueur se
révoque (il ne se « refuse » pas), un refus ne se répète pas, un accord ne se redonne pas sur la même
version du texte; une révocation reste possible même si la finalité a été retirée de la liste.
L'état (`NON_DECLARE`, `ACCORDE`, `REFUSE`, `REVOQUE`) se calcule sur la dernière déclaration.

Persistance : table `consentement_finalite` (Liquibase **075**), une ligne par déclaration, rang unique
par usager et finalité (une déclaration concurrente est refusée), établissement et usager sur chaque
ligne. Déclencheur PostgreSQL `consentements_par_finalite_en_ajout_seul` : ni modification ni
suppression ni troncature, sauf la suppression par une destruction sur instruction en cours (fin de
contrat de l'établissement, ou usager visé), comme 062 et 067. Export complet et destructions
l'emportent sans classement particulier.

Le consentement nominatif à un tiers reste tel quel : la finalité dit si l'usager accepte un *type* de
traitement; le consentement nominatif dit *qui* accède, et pour faire quoi.

**B1.** Les cinq finalités du Devis sont semées à la première lecture. Les valeurs semées reconduisent
le fonctionnement en place — elles ne sont ni une règle clinique ni un avis juridique, et
l'établissement les ajuste avec son responsable de la protection des renseignements personnels :

| Finalité | Traitement concerné | `consentementExige` semé | Motif |
|---|---|---|---|
| Communications (rappels par courriel ou SMS) | `COMMUNICATIONS` | faux | Rappels d'un suivi en cours; les couper à la mise à jour priverait tous les usagers de rappels |
| Portail de l'usager | `PORTAIL` | faux | Aucun traitement ne le consulte encore (voir plus bas) |
| Recherche | `RECHERCHE` | **vrai** | Ne sert pas le suivi de l'usager; aucun traitement n'en relève encore |
| Objets connectés | `OBJETS_CONNECTES` | faux | Appareils déjà appairés : exiger un accord couperait les mesures en cours |
| Partage avec les partenaires du réseau | `PARTENAIRES` | faux | Les accès de milieux de vie déjà accordés le sont par consentement nominatif |

Une finalité créée par l'établissement prend par défaut `consentementExige = vrai` et
`traitementConcerne = AUCUN` : elle se consigne et se prouve sans rien bloquer, et ne prête pas à
l'usager un accord qu'il n'a pas donné.

**C1.** Le port `ConsentementsParFinalite` (domaine) répond, pour un établissement, un usager et un
traitement, par un verdict : admis, ou refusé avec une phrase qui nomme la finalité et la raison
(`ConsentementManquant`, HTTP 422). Son adaptateur `VerifierLesConsentementsParFinalite` lit les
finalités et les déclarations **à chaque appel**; un traitement qu'aucune finalité active ne gouverne
est admis sans lire les déclarations. Un traitement gouverné par plusieurs finalités doit les satisfaire
toutes.

### Traitements branchés

| Traitement | Point d'appel | Effet d'un refus |
|---|---|---|
| Rappels de mesure manquée (courriel) | `NotifierLesMesuresManquees.executer` | L'usager est retiré de la série, sans envoi ni trace d'envoi |
| Appairage d'un objet connecté | `ConnecterUnAppareil.appairer` | Refus 422, motif en clair; aucun appairage |
| Réception d'une trame d'appareil | `RecevoirUneTrame.executer` | Refus; la trame n'est ni décodée, ni archivée, ni enregistrée (la révocation prend effet à la trame suivante) |
| Ouverture du dossier au personnel d'un milieu de vie | `GererConsentements.accorder` (type au titre `MILIEU_DE_VIE`) | Refus 422; un proche aidant n'est pas concerné |

### Restent à brancher

- **Portail** : aucun traitement n'ouvre ni ne ferme un accès en ligne de l'usager (pas d'invitation ni
  d'ouverture de compte usager); l'usager qui utilise son espace agit lui-même. À brancher à
  l'ouverture du compte usager ou à l'invitation au portail, quand elles existeront.
- **Recherche** : aucun traitement de recherche n'existe. L'extraction des jeux d'évaluation
  (`ExtraireJeuDeDonnees`, pseudonymisée) n'est **pas** branchée : savoir si l'évaluation du projet
  relève de la « recherche » au sens du Devis est une décision de l'organisme (Q-16.18). Si oui, le
  filtrage se fera dans `DepotExtraction` (lignes des seuls usagers admis).
- **Partenaires** : le portail partenaire (8.2) et les mandats (8.3) n'existent pas. Seul l'octroi d'un
  accès de milieu de vie est branché; une révocation de la finalité ne retire pas les consentements
  nominatifs déjà accordés (ils se révoquent un à un, et `AccesAuDossier` n'est pas modifié).
- **Communications** : seule la passerelle des rappels émet aujourd'hui. Les messages et appels de la
  plateforme ne sont pas des communications externes au sens du critère et ne sont pas branchés.
- **Aide automatisée (IA)** : le consentement à l'aide automatisée reste propre au lot 074
  (`ConsentementALAideAutomatisee` n'est pas modifié); s'il devait devenir une finalité, le
  rattachement se fera par un traitement codé de plus, sans toucher à ce lot.

### Écran et adresses

- `GET /api/registre-usagers/{usager}/consentements-par-finalite` — finalités, état, effet, historique
  (permission `usager.consentements.consulter`).
- `POST /api/registre-usagers/{usager}/consentements-par-finalite` — consigner une déclaration
  (permission `usager.consentements.gerer`; acte journalisé `DECLARER_CONSENTEMENT_A_UNE_FINALITE`).
- Écran web `/consentements` (navigation par `usager.consentements.consulter`), formulaires dans le flux.

Aucune permission nouvelle : les personnes qui recueillent le consentement nominatif (équipe et
inscription) recueillent celui-ci; le pilotage lit.

## Conséquences

- Positives : une preuve opposable par déclaration; révocation à effet immédiat pour les traitements
  branchés; liste administrable; aucun traitement existant coupé à la mise à jour.
- Négatives : les semences « par opposition » laissent agir communications, objets connectés et
  partenaires sans accord explicite tant que l'établissement ne change pas l'attribut — c'est un choix
  à valider. Chaque rappel et chaque trame lisent le référentiel et, si une finalité les gouverne, les
  déclarations de l'usager (deux requêtes indexées).
- L'usager ne consigne pas lui-même ses déclarations à cette étape : seule l'équipe le fait pour lui.
  L'espace usager pourra offrir la révocation (moyen « geste de l'usager sur la plateforme ») sans
  changer le modèle.
- Sous H2 (profil de développement), l'ajout seul n'est tenu que par le dépôt, qui n'offre ni
  modification ni suppression.

## Options écartées

- **A2** : étendre `Consentement` mêlerait deux objets aux invariants différents (un bénéficiaire
  obligatoire et une portée non vide d'un côté; une finalité sans bénéficiaire de l'autre) et
  toucherait `AccesAuDossier`, consulté à chaque requête d'un tiers.
- **A3** : un état courant mis à jour en place perd la preuve de ce qui a été retiré, ou la déporte
  dans un journal qu'il faudrait réconcilier.
- **B2** : refus par défaut partout couperait, dès la mise à jour, rappels, appareils et accès des
  milieux de vie de tous les usagers suivis.
- **B3** : opposition partout n'est pas défendable pour la recherche.
- **C2** : lire le code de la valeur viole ADR-0004 et empêche l'établissement de renommer ou de
  dédoubler une finalité.
