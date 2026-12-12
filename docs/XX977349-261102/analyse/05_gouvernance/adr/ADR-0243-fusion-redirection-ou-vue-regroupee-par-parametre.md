# ADR-0243 — Dossier fusionné : redirection ou vue regroupée, par paramètre de l'établissement

- **Statut** : Accepté
- **Date** : 2026-12-12
- **Story** : US-637 (ligne « 26 octies » de `03_roadmap_stories/05_stories_restantes.md`)
- **Exigences** : Devis 19.7 (identifiants des systèmes sources, doublons, rapprochement, fusion et annulation
  contrôlée), 3.1 (index patient, prévention des doublons)
- **S'appuie sur** : ADR-0024 (paramètres datés de l'établissement, DYN-05), ADR-0031 (journalisation des lectures),
  ADR-0042 (chronologie unifiée du dossier), ADR-0065 (index patient et file des doublons, fusion logique annulable),
  ADR-0198 et ADR-0205 (pagination des tableaux), ADR-0237 (paramétrage de base conforme)
- **Migrations** : aucune. La lecture porte sur les tables existantes `doublon_d_usagers` et `decision_sur_doublon`
  (Liquibase 109); le paramètre s'inscrit dans `parametre_etablissement` (ajout seul). Le numéro Liquibase 372 réservé
  à la story reste libre.

## Contexte et problème

Décision du 2026-12-12 sur 19.7 : après une **fusion logique**, l'organisme choisit **par paramètre** de rediriger vers
le dossier conservé ou d'afficher une vue regroupée, avec un défaut documenté.

Ce qui existait avant US-637 (lot J3, ADR-0065) : la file des doublons (`GererLesDoublonsDUsagers`, écran
`/doublons-d-usagers`) fusionne, écarte et annule, chaque geste motivé et inscrit en ajout seul; la fusion **désigne**
le dossier conservé et le dossier versé sans rien effacer ni déplacer. Mais rien ne lisait cette décision à
l'ouverture d'un dossier : un dossier versé s'ouvrait comme un autre (`/usagers/{id}`), sans redirection, sans avis et
sans vue regroupée. Le paramétrage de base (§ 4) le notait comme point ouvert.

Questions à trancher :

1. où vit le choix, et quel est le défaut;
2. ce que la vue regroupée réunit, et comment chaque élément garde sa source (19.7 exige de conserver les
   identifiants des systèmes sources);
3. comment les droits s'appliquent à une lecture qui traverse plusieurs dossiers.

## Options considérées

### Où vit le choix

1. **Une propriété de déploiement.** Écartée : le critère 1.2 et la décision demandent un réglage de l'établissement,
   sans exploitation ni redémarrage.
2. **Fusion physique (déplacer le contenu du versé).** Écartée : elle rend l'annulation contrôlée impossible en
   pratique (ADR-0065) et efface la provenance que 19.7 exige de garder.
3. **Un paramètre DYN-05 `presentationDesDossiersFusionnes` du module « usager », défaut `redirection` (retenue).**
   Choix `redirection` et `vue-regroupee` (`PresentationDesFusions`, domaine). Le module « usager » tient le registre
   et la file des doublons; le paramètre se règle à l'écran « Paramètres » existant, daté comme les autres.
   - **Défaut `redirection`** : c'est la lecture la plus sûre — une seule personne, un seul dossier vivant — et celle
     que décrivait le paramétrage de base; un établissement qui n'a rien fixé est mené au dossier conservé.

### Ce que la vue regroupée réunit

1. **Copier les éléments du versé au dossier conservé.** Écartée : c'est une fusion physique déguisée.
2. **Un nouvel assembleur par rubrique.** Écartée : il dupliquerait les droits de chaque rubrique.
3. **La chronologie de chaque dossier, réunie et étiquetée (retenue).** `ConsulterLaFusionDuDossier.vueRegroupee` lit,
   par `ConsulterLeDossierChronologique` (ADR-0042), la chronologie du dossier conservé et celle de chaque versé
   (au plus 200 éléments les plus récents chacun), les réunit plus récents d'abord et les pagine. Chaque élément porte
   son **dossier source** (nom, NAM, provenance `SourceUsager`) et ses **identifiants sources** (fiche, référentiel
   `systeme-source`, par exemple « I-CLSC ICLSC-778 »); un élément d'un dossier versé est marqué **en lecture seule**.

### Réseau des fusions

Un dossier versé dans un dossier lui-même versé mène au **dernier conservé**. `ReseauDesFusions` (domaine) ne retient
que les doublons dont la dernière décision est « fusionné » — une fusion annulée rend les dossiers distincts —, suit la
chaîne sans boucler, et nomme tous les versés d'un conservé. Le réseau se lit de proche en proche par le port
`DepotDoublonsDUsagers.quiNomment`, borné à 50 dossiers (au-delà : une anomalie, jamais une lecture sans fin).

### Droits

1. **Accorder la vue regroupée à qui lit le dossier conservé, sans regarder les versés.** Écartée : elle contournerait
   la portée d'équipe d'un dossier versé.
2. **Les droits de chaque dossier, refus par défaut (retenue).** La fusion se lit sous la permission du registre
   (`usager.usagers.consulter`, inscription, intervention, pilotage), et seulement si la personne peut lire le dossier
   conservé : sinon `RessourceIntrouvable` (« versé dans un dossier que vous ne pouvez pas consulter »). Un versé
   illisible n'est pas nommé. La vue regroupée passe par la chronologie de chaque dossier, sous sa permission
   (`usager.chronologie.consulter`) et sa portée d'équipe : un dossier illisible refuse toute la vue plutôt que de la
   montrer amputée sans le dire. Demandée alors que l'établissement a retenu la redirection, elle est refusée
   (`VueRegroupeeNonRetenue`, 422, clé `refus.domaine.usager.vue-regroupee-non-retenue`).
   Journalisation : `fusion` est journalisée comme une consultation du registre, `vueRegroupee` comme une consultation
   de la chronologie, et chaque chronologie lue l'est à son tour (`LecturesJournaliseesArchitectureTest`).

## Conception

- **Domaine** (`domain.usager`) : `PresentationDesFusions` (énumération inscrite à `ListesMetierArchitectureTest`),
  `ReseauDesFusions`, refus typés `PresentationDesFusionsInconnue` et `VueRegroupeeNonRetenue`; port
  `DepotDoublonsDUsagers.quiNomment`.
- **Application** (`application.usager`) : port `PresentationsDesFusions`, réalisé par
  `PresentationDesFusionsParParametre` (lecture au calendrier de l'établissement); cas d'utilisation
  `ConsulterLaFusionDuDossier` (`fusion`, `vueRegroupee`).
- **Infrastructure** : `DepotDoublonsDUsagersJdbc.quiNomment` (PostgreSQL et SQL Server); `FusionDuDossierController` :
  `GET /api/registre-usagers/{identifiant}/fusion` et `GET …/fusion/vue-regroupee?page=&taille=` (OpenAPI, plan
  d'inventaire JMeter et inventaire des fonctions offertes mis à jour).
- **Interface** (`ts-fusion-du-dossier`, dans l'espace de l'usager) :
  - *redirection* : un dossier versé mène au dossier conservé, à la même section, sans rester dans l'historique; l'avis
    « Le dossier de … (NAM …) a été fusionné dans ce dossier » paraît dans une région `status` présente avant lui, pour
    qu'un lecteur d'écran l'annonce sans déplacer le focus;
  - *vue regroupée* : carte « Dossiers fusionnés », avis, lien vers le dossier conservé (au dossier versé), tableau
    paginé (`ts-pagination`) dans un `details` ouvert d'emblée au dossier versé; « Lecture seule — dossier versé » et
    « Dossier conservé » en toutes lettres, jamais par la seule couleur; région défilante atteignable au clavier.
  - Un dossier jamais fusionné n'affiche rien et n'ajoute aucun écart.

## Conséquences

- L'établissement choisit seul, à une date d'effet, entre la redirection (défaut) et la vue regroupée; l'historique
  des paramètres dit qui a choisi quoi.
- La fusion reste logique et annulable : rien n'est copié ni déplacé; annuler une fusion rend aussitôt les deux
  dossiers distincts, dans les deux présentations.
- Les droits ne changent pas : refus par défaut, portée d'équipe de chaque dossier, lectures journalisées.
- La vue regroupée ne montre que la chronologie (au plus 200 éléments récents par dossier); le détail d'un élément d'un
  dossier versé s'ouvre dans ce dossier, en lecture.
- Le paramétrage de base (`01_analyse/parametrage-de-base.md`) documente la valeur de base, et
  `ParametrageDeBaseTest` › presentationDesDossiersFusionnes l'épingle.
- Essais : domaine (`FusionsDesDossiersTest`), application (`ConsulterLaFusionDuDossierTest`), BDD
  (`fusion-redirection-ou-vue-regroupee.feature`, cas d'essai `US-637-fusion-redirection-ou-vue-regroupee.md`),
  contrat sur PostgreSQL et SQL Server réels (`FusionDuDossierSurPostgresTest`, `FusionDuDossierSurSqlServerTest`),
  contrôleur (`FusionDuDossierControllerTest`), Karma (`fusion-du-dossier.spec.ts`) et e2e (EF-3.1-7, EF-3.1-8 :
  axe-core et recouvrement à chaque état, vue regroupée à 360, 390, 768, 1280 et 1680 px).
