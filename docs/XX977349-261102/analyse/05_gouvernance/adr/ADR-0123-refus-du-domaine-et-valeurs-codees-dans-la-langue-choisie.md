# ADR-0123 — Refus du domaine et valeurs codées dans la langue choisie

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigence** : Devis **1.2** (interface servie en français et en anglais)
- **S'appuie sur** : ADR-0108 (interface servie en anglais), ADR-0120 (langue au profil), ADR-0121 (refus du serveur)
- **Migration** : aucune — Liquibase 165, réservé, n'a pas servi
- **Stories** : US-490 (refus du domaine par clé), US-491 (valeurs codées exposées), US-492 (enrôlement du second
  facteur et relecture au changement de langue)

## Contexte et problème

ADR-0121 traduit les titres et les refus que le gestionnaire des erreurs rédige lui-même; les refus **du domaine**
(`RegleMetierViolee`, `AccesRefuse`, `RessourceIntrouvable`, quelque 2 100 constructions) restaient en français,
annoncés `lang="fr"`. Le domaine ne doit dépendre d'aucun cadre (règle de dépendance), et des centaines d'essais
lisent le texte français mot pour mot. Les libellés de valeurs codées que le serveur expose (protocoles, formats,
types de question…) restaient eux aussi en français. Enfin, pendant l'enrôlement obligatoire du second facteur, la
session limitée n'atteignait ni la langue du profil ni les libellés : l'écran suivait la langue du navigateur.

## Décision

### 1. Les refus du domaine portent un motif traduisible (US-490)

- Objets valeur du domaine, sans cadre : `MotifDeRefus` (clé `refus.<couche>.<module>.<sujet>`, **gabarit
  français** aux paramètres `{{nom}}`, données citées) et `ParametreDeRefus` (scellé : `Texte`, `Nombre`, `Jour`).
  Les trois refus de base gagnent un constructeur `(clé, gabarit, paramètres…)` et l'interface `RefusMotive`; leur
  **message reste le texte français**, composé comme le faisait la concaténation (entier brut, jour ISO) — aucun
  essai qui lit le français ne change.
- `GestionnaireErreurs` traduit à la frontière : langue de la requête autre que le français **et** clé traduite dans
  `i18n/refus_<langue>.properties` → gabarit traduit, nombres et jours à la forme de la région (`en-CA`),
  `langue` = `en`; sinon le français du domaine, `langue` = `fr`. `CatalogueDesLibelles.traduction` distingue une
  traduction déclarée du repli sur le français, pour que la propriété `langue` ne mente pas.
- **Passage par lots mécaniques** : un script réécrit les seules constructions dont le message est un littéral
  (ou une concaténation de littéraux), ajoute la clé et la traduction anglaise; un refus composé de données reste
  pour un lot ultérieur (paramètres typés à poser à la main). Cinq lots livrés ici (identité, usager, consentement,
  profil, partage; santé, demandes, plans, tâches, suivis, alertes, mesures; questionnaires, partenaires; services
  rendus, facturation; planification, horaires, organisation, notes d'intervention) : **774 constructions**
  passées aux clés.
- **Cliquet** : `RefusDuDomaineArchitectureTest` compte, au texte des sources, les refus construits sans clé —
  plafond **1 315** à la livraison du lot (**1 314** après l'intégration des lots parallèles) = nombre restant réel, qu'un lot oblige à abaisser — et vérifie que chaque clé est déclarée en
  français **mot pour mot** avec le gabarit du code, traduite en anglais, et qu'aucune clé n'est orpheline.

### 2. Les valeurs codées exposées suivent la langue de la requête (US-491)

- `LibellesDesValeurs` (frontière web) : clé `valeur.<énumération>.<constante>` dans
  `i18n/valeurs_<langue>.properties`, le libellé du domaine à défaut. Appliqué aux **protocoles, formats, familles
  d'appareils, paramètres mesurés, modes de collecte, statuts commerciaux** (contrat d'intégration, catalogue et banc
  d'essai des objets connectés) et aux **types de question**. `LibellesDesValeursTest` confronte le fichier
  français au domaine, mot pour mot, et exige une traduction pour chaque constante.
- **Restent en français** (composés par la couche application dans des vues en texte, à traiter par un port de
  traduction injecté dans ces cas d'utilisation) : statuts du dossier de santé (problème, allergie, consultation,
  volet allergique), natures de la chronologie, actes du journal, origines de tâche, sources de fiche d'usager,
  portées d'échange externe, motifs de rupture et d'écart du journal, unités de charge. Les **états de cycle de vie**
  (tâches, demandes) sont des données administrées : leur libellé est celui que l'établissement a saisi.

### 3. L'enrôlement du second facteur dans la langue du profil (US-492)

- `FiltreProtectionDesActions` admet, pendant l'enrôlement, `GET/PUT /api/mon-compte/langue` et
  `GET /api/interface/libelles` : rien que la session ne sache déjà (sa propre préférence, les libellés de son
  établissement). L'interface, qui lit déjà la langue du profil à la connexion, l'applique donc dès l'écran
  d'enrôlement.

### 4. Une liste déjà lue se relit au changement de langue (US-492)

- `SelectionReferentiel`, seul moyen d'afficher une liste de référentiel dans un formulaire, relit ses valeurs
  quand la langue choisie change; la valeur retenue (un identifiant) survit à la relecture.
- **Non traité** : les services d'écran qui lisent un référentiel ou une valeur rédigée par le serveur une fois
  pour toutes (une quinzaine, ex. `service-consignes`, `service-sante`) gardent la langue de leur lecture jusqu'à la
  prochaine ouverture de l'écran — les rendre réactifs demande, écran par écran, de relier leur lecture au signal de
  langue; un refus déjà affiché garde sa langue, qu'il déclare.

## Extension (2026-12-01) — valeurs codées des vues de la couche application

Cinq familles que la section 2 laissait en français passent au même mécanisme, sans en créer un second :
**statuts du dossier de santé** (problème, allergie, consultation, volet allergique), **natures de la chronologie**,
**actes du journal**, **origines de tâche**, **sources de fiche d'usager**.

- **Où traduire.** Plutôt qu'un port injecté dans chaque cas d'utilisation (une quinzaine de constructeurs, leurs
  essais et leur câblage à reprendre), la traduction se fait à l'**écriture du JSON** : un module Jackson,
  `ValeursCodeesDesVues`, tient un registre « vue → propriété du code, propriété du libellé, énumération », et
  remplace le libellé français par `LibellesDesValeurs.libelle(constante, français)` — même clé
  `valeur.<énumération>.<constante>`, mêmes fichiers `valeurs_<langue>.properties`, même repli sur le français.
  La vue est traduite où qu'elle soit imbriquée (liste, page, chronologie unifiée). Les cas d'utilisation et leurs
  essais restent inchangés et lisent toujours le français. Ajouter une vue, c'est ajouter une ligne au registre.
- **Contrat d'API.** Chaque vue expose déjà le code stable à côté du libellé, sauf l'identité de la fiche d'usager,
  qui gagne `source` (le libellé `libelleSource` demeure, pour ne rien casser). Les écrans affichent le libellé
  reçu : ils ne changent pas, et suivent la langue par l'en-tête `Accept-Language` que pose l'intercepteur.
- **Volume.** 12 vues inscrites; 366 valeurs ajoutées aux deux fichiers (dont 335 actes du journal). Les
  énumérations imbriquées gardent la clé de leur nom simple (`valeur.etat.*` pour le volet allergique,
  `valeur.nature.*` pour la chronologie), comme `statut-commercial` avant elles.
- **Gardes.** `LibellesDesValeursTest` confronte le français mot pour mot au domaine pour les nouvelles énumérations
  et exige leur traduction; `ValeursCodeesDesVuesTest` vérifie que chaque ligne du registre nomme des composantes
  réelles de la vue (une vue renommée ne passe pas inaperçue), que chaque constante a sa clé en français et en
  anglais, le français inchangé, l'anglais rendu, et le repli sur le français pour un code inconnu ou absent.
- **Restent en français** : les phrases que la couche application compose avec ces valeurs (résumé du dossier de
  santé, titres « Résolution — … » de la chronologie), les motifs de rupture et d'écart du journal, les portées
  d'échange externe et les unités de charge (à inscrire au registre de la même façon), et l'export CSV du journal,
  format contractuel tenu en français.
- **Conséquence.** Un JSON produit par le `ObjectMapper` de l'application pendant une requête anglaise porte les
  libellés anglais de ces vues, qu'il s'agisse d'une réponse ou d'un document rédigé en JSON; le code, lui, ne
  change jamais de langue.
- **Refus du domaine, fin du passage aux clés (2026-12-01).** Les 13 dernières constructions sans clé, dont le
  message se passait en variable, deviennent 38 refus à clé littérale (les méthodes d'aide reçoivent un
  `Supplier` du refus construit à leur appel; le refus d'une fiche de formulaire cite en `{{anomalies}}` les
  messages de champ, restés en français) : `RefusDuDomaineArchitectureTest` tient désormais le plafond à **0**.

## Options écartées

- **Traduire par le texte français** (table « phrase française → phrase anglaise ») : aucune modification du
  domaine, mais une phrase composée de données ne se retrouve pas, et une retouche du français casse la traduction
  sans que rien ne le signale.
- **`MessageSource` de Spring dans le domaine** : contraire à la règle de dépendance.
- **Clé seule, texte français dans le seul fichier** : le domaine ne saurait plus rédiger son propre message — les
  journaux, les essais et les appels hors requête n'auraient plus de texte.
- **Tout réécrire d'un coup** (≈ 2 100 constructions, dont ≈ 800 composées de données) : revue impossible, risque de
  régression sur les essais qui lisent le français; le cliquet permet d'avancer par lots sûrs.

## Conséquences

- Une page anglaise montre en anglais les refus passés aux clés; les autres restent annoncés `lang="fr"`.
- Chaque nouveau refus du domaine doit porter sa clé, sous peine de dépasser le plafond.
- Les fichiers `refus_*.properties` grossissent d'une ligne par refus distinct; leur cohérence (mêmes clés, mêmes
  paramètres) est vérifiée au démarrage comme celle des libellés.
- Les traductions n'ont pas été relues par une personne de langue anglaise.
