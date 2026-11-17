# Conception des fonctionnalités manquantes

Conception de solution et conception logicielle des six écarts relevés dans la
[validation des exigences](validation-exigences.md), avec les décisions d'architecture associées.

Prolonge l'[architecture de solution](architecture-solution.md) (décisions AD-01 à AD-10) et alimente
la [feuille de route](roadmap-implantation.md).

---

## 1. Vue d'ensemble

| # | Fonctionnalité | Exigence | Nouveau contexte métier | Effort |
|---|---|---|---|---|
| F1 | Journal d'utilisation | §17.3, question 9 | `journal` | Faible |
| F2 | Extraction des données d'évaluation | §16, questions 7, 8, 12, 14 | `evaluation` | Moyen |
| F3 | Éditeur de protocoles et de questionnaires | §10.3 | étend `protocole` | Élevé |
| F4 | Rappels et notifications | §10.3, §10.4 | `communication` | Moyen |
| F5 | Gestion du parc d'appareils | §9, §12 | `parc` | Élevé |
| F6 | Messagerie sécurisée | §10.6 | étend `communication` | Moyen |

**Ordre retenu** : F1 et F2 d'abord, parce qu'ils conditionnent l'évaluation elle-même et qu'aucune
autre fonctionnalité n'en dépend ; F3 ensuite, parce qu'il rend l'Établissement autonome ; F4 à F6
après.

Aucune de ces fonctionnalités ne remet en cause les décisions AD-01 à AD-10. Elles s'ajoutent comme
contextes métier voisins, ce qui valide au passage le découpage initial.

---

## 2. F1 — Journal d'utilisation (§17.3)

### Besoin

L'avis demande de conserver : connexions, fréquence d'utilisation, usagers consultés, alertes
consultées ou traitées, tâches réalisées, interventions documentées, protocoles configurés, durée
d'activité. Et de **définir un « utilisateur actif »**.

La réponse à la question 9 propose déjà cette définition — un intervenant ayant réalisé au moins une
action clinique traçable sur sept jours glissants — mais la donnée qui permettrait de la calculer
n'est pas collectée.

### AD-11 — Journaliser au niveau du cas d'utilisation, pas de la requête HTTP

**Problème.** Où capter l'usage ? Trois emplacements possibles : le filtre HTTP, le contrôleur, ou le
cas d'utilisation.

**Décision.** Journaliser dans un **décorateur des cas d'utilisation**, déclaré en configuration.

**Écartées.**

- *Filtre HTTP* — il ne connaît que des adresses. « `GET /api/usagers/{id}/dossier` » ne dit pas s'il
  s'agit d'une consultation clinique ou d'un rafraîchissement automatique de l'écran. Le journal
  compterait des requêtes, pas des actes.
- *Annotation sur les contrôleurs* — mieux, mais l'usage deviendrait indissociable du transport : une
  action déclenchée par l'ordonnanceur ou par un futur client mobile échapperait au journal.

**Conséquences.** Le journal enregistre des **actes métier nommés** (`CONSULTER_DOSSIER`,
`TRAITER_ALERTE`, `SAISIR_MESURE`…), indépendants du canal. Le décorateur vit en infrastructure ; le
domaine ne sait rien de sa propre journalisation.

### AD-12 — Le journal est un fait en écriture seule, jamais agrégé à la volée

**Décision.** Une ligne par acte, insérée sans mise à jour. Les indicateurs — intervenants actifs,
fréquence, répartition — sont calculés par requête d'agrégation au moment de la lecture.

**Justification.** Un compteur incrémenté serait plus rapide à lire mais interdirait de recalculer :
si l'équipe d'évaluation change la définition d'« intervenant actif » — sept jours plutôt que trente,
ou un autre ensemble d'actes — un compteur ne saurait pas revenir en arrière. Le fait brut, si. La
réponse à la question 9 promet explicitement ce recalcul rétroactif ; il faut donc en conserver la
matière.

**Volumétrie.** 80 intervenants × 50 actes par jour × 420 jours ≈ 1,7 million de lignes. Une table
indexée sur (établissement, auteur, horodatage) absorbe cela sans difficulté.

### Conception logicielle

```
domain/journal/
├── ActeJournalise.java      énumération des actes métier traçables
├── EntreeJournal.java       fait : qui, quoi, quand, sur quel usager, depuis quel établissement
└── DepotJournal.java        port : consigner + agréger

application/journal/
└── ConsulterUtilisation.java   indicateurs §17.3 + définition paramétrable de l'intervenant actif

infrastructure/journal/
└── DecorateurJournalisation.java   enveloppe les cas d'utilisation, consigne l'acte
```

**Point d'attention.** Le journal ne doit jamais faire échouer l'acte qu'il observe : une écriture de
journal en défaut est consignée en erreur technique, pas propagée à l'intervenant.

---

## 3. F2 — Extraction des données d'évaluation (§16)

### Besoin

Neuf jeux de données annoncés au document 7 de la réponse, en CSV, XLSX, JSON et PDF, avec
dictionnaire. C'est la matière première des quatorze mois d'évaluation.

### AD-13 — Extraction en flux, jamais en mémoire

**Problème.** Une extraction de 2 millions de mesures construite en mémoire avant envoi épuise le tas
et fait tomber le serveur — au moment précis où l'équipe d'évaluation en a besoin.

**Décision.** Écriture **en flux** dans la réponse HTTP : curseur de lecture en base, conversion ligne
à ligne, envoi au fil de l'eau. Aucune collection intermédiaire.

**Conséquences.** L'extraction ne peut pas être paginée du point de vue de l'appelant — c'est un
fichier, pas une liste — mais elle est bornée par une période obligatoire. Une extraction sans dates
est refusée : à l'échelle du projet, la demande « tout depuis le début » est rarement le besoin réel,
et toujours coûteuse.

### AD-14 — Pseudonymisation par défaut, table de correspondance hors extraction

**Décision.** Les jeux de données portent un identifiant pseudonymisé stable, dérivé de l'identifiant
d'usager par condensat salé. La table de correspondance n'est jamais incluse dans une extraction ;
elle s'obtient par une opération distincte, réservée au rôle `ROLE_TS_EXTRACTION` et journalisée.

**Justification.** L'engagement du document 6 est que la pseudonymisation soit le défaut, non une
option à cocher. Un analyste qui reçoit un fichier ne doit pas avoir à se soucier de le
dépersonnaliser : c'est déjà fait.

**Conséquence.** Le condensat doit être **stable dans le temps** — sinon deux extractions successives
ne se recoupent pas — donc le sel est un secret de déploiement, pas une valeur tirée au hasard à
chaque démarrage.

### Conception logicielle

```
domain/evaluation/
├── JeuDeDonnees.java        énumération des neuf jeux, avec leur dictionnaire
├── PeriodeExtraction.java   objet valeur : bornes obligatoires, durée maximale
├── Pseudonyme.java          objet valeur : condensat stable
└── DepotExtraction.java     port : parcours en flux

application/evaluation/
├── ExtraireJeuDeDonnees.java
└── ConsulterDictionnaire.java

infrastructure/web/
└── ExtractionController.java   CSV et JSON en flux ; XLSX et PDF au lot suivant
```

Le **dictionnaire de données** est engendré depuis l'énumération, non rédigé à part : une colonne
ajoutée sans description devient une erreur de compilation plutôt qu'un oubli de documentation.

---

## 4. F3 — Éditeur de protocoles et de questionnaires (§10.3)

### Besoin

« Créer ou modifier des protocoles sans programmation », « créer ou adapter des questionnaires »,
« créer des règles conditionnelles », « conserver l'historique des versions ». C'est l'écart le plus
structurant : il conditionne l'autonomie de l'Établissement vis-à-vis du fournisseur.

### AD-15 — Brouillon modifiable, version publiée immuable

**Problème.** Le régime versionné (AD-03) interdit de modifier une version en vigueur. Mais un pilote
clinique construit un protocole par essais successifs : lui imposer une version par frappe de clavier
produirait des centaines de versions illisibles.

**Décision.** Deux états distincts :

| État | Modifiable | Utilisable par un suivi | Conservé |
|---|---|---|---|
| **Brouillon** | oui, librement | non | remplacé à chaque enregistrement |
| **Version publiée** | non | oui | pour toujours |

La publication est un acte explicite, daté et attribué. Un suivi ne référence jamais un brouillon.

**Conséquences.** L'historique reste lisible — une version par décision clinique, non par frappe — et
l'invariante d'AD-03 tient : aucune version en vigueur n'est jamais modifiée.

### AD-16 — Simuler une version avant de la publier

**Décision.** L'éditeur offre une **simulation** : appliquer les règles du brouillon à l'historique
réel des usagers déjà suivis, et rapporter combien d'alertes auraient été produites, de quel niveau,
sur quels usagers.

**Justification.** C'est l'usage principal de la pureté du moteur de règles (AD-07), décidée dès la
conception initiale sans que rien ne l'exploite encore. Sans simulation, un pilote qui abaisse un
seuil découvre le lendemain qu'il a produit quarante alertes et perdu la confiance de son équipe. La
fatigue d'alerte est le premier facteur d'échec des projets de télésurveillance ; l'outil qui la
prévient vaut plus que l'éditeur lui-même.

**Conséquence.** La simulation est en lecture seule et ne produit aucune alerte réelle : elle
n'écrit rien.

### Conception logicielle

```
domain/protocole/
├── BrouillonProtocole.java      agrégat modifiable, validé à chaque enregistrement
├── PublicationProtocole.java    passage brouillon -> version, avec invariantes
└── SimulationRegles.java        fonction pure : règles × historique -> déclenchements

application/protocole/
├── RedigerProtocole.java        créer, modifier, valider un brouillon
├── PublierProtocole.java        publier une version
├── SimulerProtocole.java        rejouer sur l'historique
└── ConsulterProtocoles.java     liste paginée, versions, différences

fonctionnalites/pilotage-protocoles/   (interface)
```

**Validation à la saisie.** Un brouillon invalide — seuil aux bornes inversées, règle sans paramètre,
questionnaire à choix unique sans choix — est refusé à l'enregistrement, avec un message en français
désignant le champ. Le domaine porte déjà ces invariantes ; l'éditeur les expose.

---

## 5. F4 — Rappels et notifications (§10.3, §10.4)

### AD-17 — Le rappel dérive de l'occurrence attendue, il ne se planifie pas séparément

**Décision.** Un rappel n'est pas un objet planifié indépendamment : il est **calculé** à partir des
occurrences de mesure attendues (AD-04), qui existent déjà.

**Justification.** Deux calendriers parallèles divergent toujours. Si le protocole change, les
occurrences suivent ; des rappels planifiés séparément continueraient de rappeler des mesures qui ne
sont plus attendues — le pire cas pour l'adhésion d'un usager âgé.

**Conséquence.** Aucune table de rappels : une vue sur les occurrences, plus une trace des envois.

### AD-18 — Aucun contenu clinique hors de la plateforme

**Décision.** SMS et courriels ne portent que des notifications neutres invitant à ouvrir la
plateforme. Jamais de valeur, de seuil ni de motif d'alerte.

**Justification.** Engagement déjà pris au document 6 de la réponse. Un SMS transite par des
infrastructures tierces et reste lisible sur un écran verrouillé.

### Conception logicielle

```
domain/communication/
├── Rappel.java              dérivé d'une occurrence attendue
├── CanalCommunication.java  APPLICATION | SMS | COURRIEL | VOIX
├── EnvoiNotification.java   fait : canal, destinataire, horodatage, statut de remise
└── DepotNotifications.java

application/communication/
├── PlanifierLesRappels.java   ordonnanceur : occurrences imminentes -> rappels
└── ConsulterNotifications.java
```

---

## 6. F5 — Gestion du parc d'appareils (§9, §12)

### AD-19 — Le parc est un contexte séparé, relié par l'appariement

**Décision.** `parc` ne connaît ni mesure ni alerte. Le lien avec le clinique passe par un unique
objet : l'**appariement** appareil ↔ usager, daté.

**Justification.** La logistique et la clinique évoluent à des rythmes différents et sont opérées par
des personnes différentes — possiblement un partenaire, comme l'annonce le document 3 de la réponse.
Les mêler produirait un couplage que le partenariat rendrait ingérable.

### Conception logicielle

```
domain/parc/
├── Appareil.java            numéro de série, famille, état
├── EtatAppareil.java        11 états : en stock, attribué, actif, en défaut, en réparation,
│                            perdu, en récupération, en désinfection, remis en circulation, retiré
├── Appariement.java         appareil ↔ usager, période de validité
├── CycleLogistique.java     transitions et leurs invariantes
└── DepotParc.java

application/parc/
├── AttribuerUnAppareil.java
├── SignalerUnDefaut.java
├── RecupererUnAppareil.java
└── ConsulterLeParc.java     + compteurs §12 (actifs, réserve, réattribués)
```

Ce contexte complète les trois compteurs manquants de la volumétrie.

---

## 7. F6 — Messagerie sécurisée (§10.6)

### AD-20 — Messagerie interne uniquement, jamais de passerelle sortante

**Décision.** Les messages restent dans la plateforme. Les canaux externes servent seulement à
prévenir qu'un message attend.

**Justification.** Conséquence directe d'AD-18 et de la position tenue au document 6. C'est aussi ce
qui rend la journalisation des communications exigée au §10.6 réellement exhaustive : un message parti
par courriel échapperait au journal.

```
domain/communication/
├── Fil.java                 conversation rattachée à un épisode de suivi
├── Message.java             fait en écriture seule, jamais modifié ni supprimé
└── DepotMessagerie.java
```

Le consentement gouverne l'accès d'un proche à un fil, par le même mécanisme que le reste
(`AccesAuDossier`).

---

## 8. Découpage en récits et tâches

Format : **RÉCIT** — ce que l'utilisateur obtient · **T** — tâches techniques.

### Lot A — Journal d'utilisation (F1)

> **A1** — *En tant que responsable d'évaluation, je veux savoir combien d'intervenants utilisent
> réellement la plateforme, afin de répondre à la question 9 de l'avis.*

| Tâche | Portée |
|---|---|
| A1.1 Contexte `journal` : acte, entrée, port | Domaine |
| A1.2 Décorateur de journalisation des cas d'utilisation | Infrastructure |
| A1.3 Persistance et index (établissement, auteur, horodatage) | Infrastructure |
| A1.4 `ConsulterUtilisation` : intervenants actifs, actes par type, période paramétrable | Application |
| A1.5 Point d'entrée et écran d'usage | Interface |
| A1.6 Tests : définition paramétrable, cloisonnement, non-régression de l'acte observé | Tests |

### Lot B — Extraction des données (F2)

> **B1** — *En tant qu'équipe d'évaluation, je veux extraire les jeux de données de la section 17 en
> CSV et JSON, afin de conduire l'analyse du projet.*

| Tâche | Portée |
|---|---|
| B1.1 `JeuDeDonnees` avec dictionnaire engendré | Domaine |
| B1.2 `PeriodeExtraction` : bornes obligatoires, durée maximale | Domaine |
| B1.3 Pseudonymisation stable par condensat salé | Domaine |
| B1.4 Parcours en flux, sans collection intermédiaire | Infrastructure |
| B1.5 Points d'entrée CSV et JSON | Infrastructure |
| B1.6 Écran d'extraction et dictionnaire consultable | Interface |
| B1.7 Tests : flux, pseudonymes stables, refus sans période | Tests |

### Lot C — Éditeur de protocoles (F3)

> **C1** — *En tant que pilote clinique, je veux créer et modifier un protocole sans programmation,
> afin d'adapter le suivi sans passer par le fournisseur.*
>
> **C2** — *… je veux simuler une modification de seuil sur l'historique réel avant de la publier,
> afin de ne pas noyer mon équipe d'alertes.*

| Tâche | Portée |
|---|---|
| C1.1 `BrouillonProtocole` et invariantes de validation | Domaine |
| C1.2 Publication : brouillon → version immuable | Domaine |
| C1.3 Cas d'utilisation rédiger / publier / consulter | Application |
| C1.4 Persistance des brouillons | Infrastructure |
| C1.5 Écran d'édition : paramètres, fréquences, seuils, règles | Interface |
| C2.1 `SimulationRegles` : rejeu sur l'historique | Domaine |
| C2.2 Écran de simulation : alertes évitées, alertes ajoutées, par niveau | Interface |
| C2.3 Tests : validation, immuabilité des versions, exactitude de la simulation | Tests |

### Lot D — Rappels et notifications (F4)

> **D1** — *En tant qu'usager, je veux être rappelé quand une mesure est attendue, afin de ne pas
> l'oublier.*

| Tâche | Portée |
|---|---|
| D1.1 `Rappel` dérivé de l'occurrence attendue | Domaine |
| D1.2 Ordonnanceur de planification | Application |
| D1.3 Canal applicatif, puis SMS sans contenu clinique | Infrastructure |
| D1.4 Affichage des rappels dans l'espace usager | Interface |

### Lot E — Parc d'appareils (F5)

> **E1** — *En tant que responsable logistique, je veux suivre l'état de chaque appareil, afin de
> savoir ce qui est chez qui et ce qui doit être récupéré.*

| Tâche | Portée |
|---|---|
| E1.1 Contexte `parc` : appareil, états, appariement | Domaine |
| E1.2 Cycle logistique et invariantes | Domaine |
| E1.3 Cas d'utilisation attribuer / signaler / récupérer | Application |
| E1.4 Écran de gestion du parc, paginé | Interface |
| E1.5 Compteurs §12 complétés | Application |

### Lot F — Messagerie (F6)

> **F1** — *En tant qu'intervenant, je veux échanger avec un usager depuis la plateforme, afin que
> l'échange soit tracé et reste dans le dossier.*

| Tâche | Portée |
|---|---|
| F1.1 `Fil` et `Message` en écriture seule | Domaine |
| F1.2 Accès régi par le consentement | Domaine |
| F1.3 Écran de messagerie, intervenant et usager | Interface |

---

## 9. Ce qui est implémenté dans cette itération

| Lot | État | Vérification |
|---|---|---|
| **A** — Journal d'utilisation | ✅ implémenté | `JournalUtilisationTest` · `/api/utilisation` |
| **B** — Extraction des données | ✅ implémenté | `ExtractionTest` · `/api/extraction` |
| **C** — Éditeur de protocoles | ✅ implémenté | `EditeurProtocolesTest` (13) · `/api/protocoles` · écran `/protocoles` |
| **D** — Rappels | ✅ implémenté | `ParcEtCommunicationTest$Rappels` (5) · `/api/communication/usagers/{id}/rappels` |
| **E** — Parc d'appareils | ✅ implémenté | `ParcEtCommunicationTest$CycleLogistique` (6) · `/api/parc` · écran `/parc` |
| **F** — Messagerie | ✅ implémenté | `ParcEtCommunicationTest$Messagerie` (5) · `/api/communication/usagers/{id}/messages` |
| **G** — Section 8 complétée | ✅ implémenté | `ParcoursHttpCompletTest` (43) · `/api/organisation`, `/api/questionnaires`, `/api/education`, `/api/interventions`, `/api/taches`, `/api/rapports` |

Les lots A et B ont été retenus en premier parce qu'ils conditionnent l'évaluation du projet, que rien
d'autre n'en dépend, et que leur absence rendrait inexploitables quatorze mois de collecte — le risque
le plus coûteux et le moins rattrapable de la liste. Les lots C à F ont suivi selon la même
progression : domaine, application, persistance, exposition HTTP, tests, puis vérification sur la
pile réelle.

### 9.0 Lot G — ce que la section 8 réclamait encore

Une relecture point par point de la section 8 de l'avis a révélé six capacités encore absentes après
les lots A à F. Elles n'étaient pas visibles en parcourant l'application : il fallait confronter la
liste de l'avis au code. Six décisions les portent.

**AD-21 — le découpage organisationnel filtre, il ne cloisonne pas.** Territoires, points de service
et équipes structurent les listes et les rapports. L'établissement demeure la seule barrière
(AD-05). Une seconde barrière au territoire ferait disparaître des usagers de la vue d'un
intervenant qui a pourtant le droit de les voir — remplaçant, garde de fin de semaine, transfert
entre CLSC — et la parade serait aussitôt de donner tous les territoires à tout le monde, ce qui
viderait le mécanisme de son sens.

**AD-22 — les questionnaires suivent le régime des protocoles.** Brouillon librement modifiable,
puis version publiée immuable. Un second modèle de versionnage, propre aux questionnaires, aurait
divergé du premier au premier correctif, et l'équipe d'évaluation aurait eu deux histoires à
reconstituer. Trois traits sont repris du **filtre d'orientation du socle existant** — texte d'aide
distinct du libellé, options en couple code/libellé, présentation une question à la fois — dont le
détail figure au §10.3 de la [validation des exigences](validation-exigences.md).

**AD-23 — le contenu éducatif est versionné, et la remise porte la version.** Il doit rester
possible de dire, quatorze mois plus tard, quel texte exact un usager a eu sous les yeux le jour où
il a modifié son comportement. Une bibliothèque modifiable sur place rendrait cette question sans
réponse. Le contenu est passif : ni script, ni ressource distante — une fiche est lue par des
usagers âgés sur des appareils modestes, parfois hors ligne.

**AD-24 — une note d'intervention ne se modifie ni ne s'efface.** Une correction s'ajoute et désigne
la note qu'elle rectifie, comme au dossier papier : effacer une note clinique détruit la trace de ce
qui était su au moment de la décision, ce qu'une revue d'incident cherche précisément à reconstituer.
La durée est plafonnée à huit heures, faute de quoi une saisie erronée fausserait toute moyenne
d'activité sans que personne ne le voie.

**AD-25 — une tâche a toujours un porteur, et ne disparaît jamais sans motif.** À défaut
d'intervenant nommé, l'équipe responsable de l'épisode. Une tâche assignée à personne encombre la
liste de tous en n'étant le problème d'aucun. Les tâches dérivées d'un fait sont dédoublonnées sur ce
fait : réévaluer la même alerte n'empile pas les doublons, seule façon certaine de rendre une file
illisible.

**AD-26 — un rapport relit les mêmes faits que l'extraction.** Aucun magasin d'agrégats n'est tenu à
jour en parallèle : un rapport qui contredirait l'extraction serait pire que pas de rapport, puisqu'il
ferait douter des deux. Conséquence assumée : tout rapport est recalculé, jamais servi depuis un
cache — sur 400 usagers c'est instantané, et cela dispense d'une mécanique d'invalidation dont chaque
défaut produirait un chiffre faux affiché avec assurance.

### 9.1 Vérification sur la pile Docker

Les six lots ont été éprouvés sur la pile complète (PostgreSQL 16, API, nginx), et non seulement en
test : c'est là que les écarts entre H2 et PostgreSQL, entre MockMvc et le vrai enchaînement de
filtres, se révèlent.

| Chemin vérifié | Résultat |
|---|---|
| `POST /api/protocoles` → `PUT` → `GET /simulation` → `POST /publication` → `GET /versions` | 201 · 204 · 200 · 201 · 200, version 1 publiée |
| `POST /api/protocoles/{code}/publication` sans paramètre suivi | 422, « un protocole publiable doit suivre au moins un paramètre » |
| `GET /api/protocoles` avec `ROLE_TS_USAGER` | 403 |
| `GET /api/protocoles/{code}` depuis SQ-AT alors que le brouillon est à SQ-CN | 404 — cloisonnement AD-05 |
| `POST /api/parc` → `POST /{numero}/attribution` → `GET /api/parc` | 201 · 204 · 200 |
| `GET /api/tableau-bord/volumetrie` | `compteursDeParcDisponibles: true`, compteurs d'appareils alimentés |
| `GET /api/communication/usagers/{id}/rappels` | 200, rappel dérivé d'une occurrence en retard, message sans contenu clinique |
| `POST` puis `GET /api/communication/usagers/{id}/messages` | 201 · 200, rôle d'auteur déduit du contexte |
| Territoire → point de service → équipe → `GET /mes-equipes` | 201 × 3 · 200 |
| Point de service rattaché à un territoire inexistant | 422 « n'apparaîtrait dans aucun rapport » |
| Équipe sans membre | 400 — ses épisodes ne seraient consultés par personne |
| `GET /api/questionnaires/series` | 200, cinq séries avec leur intention |
| Insertion d'une série, puis réinsertion de la même | 3 questions ajoutées, puis « aucune question ajoutée » |
| Brouillon relu après insertion | texte d'aide et codes d'option conservés (`UN_PEU_PLUS`, `HABITUEL`) |
| Fiche éducative publiée, remise, republiée | la remise antérieure continue de désigner la version 1 |
| Fiche embarquant `<script>` | 422 — aucun contenu actif |
| Note d'intervention, puis rectification | 201 · 201, l'originale demeure lisible |
| `DELETE` ou `PUT` sur une note | refusé — la table est en ajout seul |
| Tâche : ouverture → démarrage → achèvement → réouverture | 201 · 204 · 204 · 422 |
| Annulation sans motif, puis avec motif | 400 · 204 |
| Deux tâches pour le même fait déclencheur | même identifiant renvoyé |
| Les cinq rapports du catalogue, puis export CSV | 200 × 5 · en-tête `code_protocole,attendues,satisfaites` |
| `GET /api/rapports` avec `ROLE_TS_USAGER` | 403 |

Le seul défaut relevé pendant cette vérification portait sur la charge de test elle-même — un niveau
d'alerte inexistant envoyé à l'éditeur — et l'API a répondu ce qu'elle devait : 400, sans créer de
brouillon partiel.
