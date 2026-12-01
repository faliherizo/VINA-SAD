# ADR-0174 — Heures autorisées CES/AAD au dossier, sans import ni versement des heures effectuées

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 7.4 et 8.3, précisés par l'addenda 1 (Q27, Q37); story US-559
- **Migration** : Liquibase 214
- **S'appuie sur** : ADR-0026 (fiche usager et ses droits), ADR-0043 et ADR-0071 (rapprochement autorisé, planifié,
  rendu, facturé), ADR-0047 et ADR-0141 (partenaires et règles par type), ADR-0090 (cloisonnement), ADR-0123 (refus à
  clés), ADR-0169 (type de prestataire AAD), ADR-0170 (statistiques à I-CLSC), ADR-0172 (milieu de vie, même forme)

## Contexte et problème

L'addenda 1 répond :

- **Q27** — « CES/AAD : les **heures autorisées** sont représentées dans la solution; les heures réellement effectuées
  restent au Centre de traitement du CES/AAD, **ni importées ni versées à I-CLSC**. EÉSAD et autres prestataires :
  accès partenaire sécurisé pour confirmer les services dispensés et signaler les écarts. Aucun import d'heures
  obligatoire. »
- **Q37** — les services offerts par les partenaires incluent le **CES** et les **EÉSAD**.

L'existant : l'allocation directe (AAD, anciennement chèque emploi-service) est un type de prestataire du référentiel
`type-de-partenaire` depuis US-564 (ADR-0169), et l'EÉSAD confirme ses services au portail (ADR-0047, lot I). Mais le
dossier ne dit pas combien d'heures l'allocation autorise à un usager, pour quoi ni jusqu'à quand : la partie
« autorisé » du rapprochement (7.4) manque pour l'allocation directe, dont la personne employée par l'usager n'a ni
compte ni occurrence dans Télésoin.

## Facteurs de décision

- Représenter l'**autorisé** et seulement lui : rien, dans le modèle, l'API ni la base, ne doit porter d'heures
  effectuées; rien ne doit les transmettre à I-CLSC — et cela doit se vérifier par des essais, non par une promesse.
- Historisé : une décision nouvelle (révision du plan d'allocation, hausse, baisse, fin) ne réécrit pas la précédente;
  on doit pouvoir dire ce qui était autorisé à une date.
- Tout dynamique : le service visé vient de la liste de l'établissement; aucune liste inventée.
- Droits existants de la fiche; lectures journalisées; cloisonnement par établissement; refus typés à clés fr/en.

## Options envisagées

### A. Où porter les heures autorisées

1. **Objet propre `AutorisationDHeures` au domaine `usager` (dossier), en ajout seul (table `heures_autorisees`)**
   (retenue).
2. Une intervention planifiée (ADR-0040) par semaine, au nom d'un intervenant fictif « allocation directe ».
3. Un formulaire dynamique (ADR-0010) au dossier.
4. Une entente de partenaire (ADR-0047) pour un partenaire « AAD » par usager.

### B. Ce qui est autorisé

1. **Un nombre d'heures par semaine ou par mois (au centième, plafonné par la période), pour un service du référentiel
   `service-offert`, pendant une période de validité (début obligatoire, fin facultative), avec les besoins en clair et
   la décision (jour, référence facultative)** (retenue).
2. Un nombre d'heures par jour de la semaine (grille horaire).
3. Plusieurs services par autorisation (liste de services dans une même ligne).

### C. Historisation

1. **Ajout seul; une décision nouvelle nomme l'autorisation qu'elle remplace (`remplace_id`, unique : une autorisation
   ne se remplace qu'une fois); l'ancienne reste lisible, marquée remplacée** (retenue).
2. Une période « depuis un jour, jusqu'à la veille de la suivante » (forme du milieu de vie, ADR-0172).
3. Mise à jour en place avec historique de la fiche (ADR-0026).

### D. Heures effectuées et I-CLSC

1. **Aucun champ, aucune colonne, aucun point d'entrée pour les heures effectuées; aucune classe de l'interfaçage ne lit
   les heures autorisées — règle d'architecture et essais qui le prouvent** (retenue).
2. Une colonne « heures effectuées » facultative, laissée vide.
3. Importer les heures effectuées du Centre de traitement pour compléter le rapprochement.

## Décision

**A1.** `AutorisationDHeures` (domaine `usager`) : `Termes` — `HeuresParPeriode` (nombre, `Periodicite`),
`Validite` (du, au facultatif), `Visee` (service, besoins facultatifs) —, `Decision` (rendue le, référence facultative,
inscrite par, instant) et l'autorisation remplacée, facultative. Refus à clés (`refus_fr`/`refus_en`). Le domaine
`usager` porte déjà le dossier et le milieu de vie : les heures autorisées sont une donnée du dossier de l'usager, non
du répertoire des partenaires — le module des partenaires reste facultatif. Option A2 écartée : des occurrences
fictives fausseraient la charge, l'agenda, les écarts du rapprochement et les statistiques I-CLSC (ADR-0170 compte les
interventions). Option A3 écartée : un formulaire n'a ni période ni remplacement, et ses champs ne se contrôlent pas.
Option A4 écartée : l'AAD n'est pas un partenaire qui confirme des services au portail; l'usager est l'employeur.

**B1.** `Periodicite` : `SEMAINE` (plafond 168 h) ou `MOIS` (plafond 744 h) — une unité de mesure, non une liste de
l'établissement (classée comme telle à `ListesMetierArchitectureTest`). Le service visé est une valeur **active** du
référentiel `service-offert` (aucune valeur ajoutée : le modèle de paramétrage reste à 197 valeurs); les besoins visés
en clair (500 caractères) disent ce que le service ne dit pas (aide au bain, repas). Plusieurs autorisations valent
ensemble, une par service. Option B2 écartée : la décision d'allocation se donne en heures par période, la répartition
dans la semaine relève de l'usager-employeur. Option B3 écartée : une ligne par service garde chaque quantité propre et
son remplacement indépendant.

**C1.** `HistoriqueDesAutorisationsDHeures.de(autorisations)` : la plus récente d'abord (début, puis instant
d'inscription); `etatLe(jour)` → `A_VENIR`, `EN_VIGUEUR`, `ECHUE` ou `REMPLACEE`; `enVigueurLe(jour)`;
`exigerRemplacable(id)` refuse une autorisation inconnue du dossier ou déjà remplacée. Table `heures_autorisees`
(Liquibase **214**) : en ajout seul par déclencheur (`historique_de_la_fiche_en_ajout_seul()`, sauf destruction sur
instruction), cloisonnée (`telesoin_cloisonner`), commentée colonne par colonne, contraintes de vérification (heures
positives, périodicité, fin après début), **index unique sur `remplace_id`** (deux décisions concurrentes ne peuvent
remplacer la même autorisation : l'adaptateur rend alors le même refus que le domaine), sans clé étrangère réflexive
pour que la destruction efface les lignes d'un usager sans ordre. Export complet et destruction ciblée sans classement
particulier (colonnes `etablissement`, `usager_id`). Option C2 écartée : deux services autorisés en même temps ne se
suivent pas, ils coexistent. Option C3 écartée : une mise à jour réécrit ce qui était autorisé hier.

**D1.** Q27 rendu vérifiable : aucun composant de `AutorisationDHeures` ne porte d'heures effectuées (essai du domaine et
BDD CE-07); la table n'a aucune colonne de ce nom; l'API ignore et ne rend pas des « heures effectuées » glissées dans
une requête (BDD points d'entrée CE-09); `HeuresAutoriseesHorsICLSCArchitectureTest` interdit à toute classe de
`..interfacage..` de dépendre des heures autorisées et nomme, chacune avec sa raison, les seules classes qui les
touchent; `HeuresAutoriseesSurPostgresTest` éprouve qu'une autorisation inscrite pour un usager porteur d'un
identifiant I-CLSC ne produit **aucune statistique** (`SourcesICLSC.enAttente`) ni aucun message d'interface.
Option D2 écartée : une colonne vide invite à la remplir. Option D3 écartée : Q27 l'exclut (« aucun import d'heures
obligatoire »).

**Accès et journal.** Droits existants de la fiche (ADR-0026) : lire `usager.fiches.consulter` (intervention,
inscription, pilotage), inscrire `usager.fiches.modifier` (intervention, inscription). Actes
`CONSULTER_LES_HEURES_AUTORISEES` et `AUTORISER_DES_HEURES`, l'usager nommé. Adresses :
`GET|POST /api/registre-usagers/{usager}/heures-autorisees`. Écran : carte « Heures autorisées en allocation directe
(CES/AAD) » de la fiche (`/usagers/:id/fiche`) — historique avec états, « Inscrire des heures autorisées »,
« Remplacer » qui reprend l'autorisation; formulaire dans le flux, aucun recouvrement.

## Conséquences

- Positives : Q27 et Q37 démontrables — le dossier dit ce que l'allocation directe autorise, pour quel service et
  quand, avec l'historique des décisions; l'exclusion des heures effectuées et de leur versement à I-CLSC est une règle
  vérifiée, non une absence fortuite. 7.4 (l'**autorisé** pour l'allocation directe) et 8.3 (l'AAD parmi les types de
  prestataires, avec sa règle propre : ni portail ni confirmation, des heures autorisées au dossier) s'en trouvent
  précisés.
- Négatives : la file des écarts (ADR-0043) ne rapproche pas l'AAD — sans heures effectuées dans Télésoin, il n'y a
  rien à comparer, comme Q27 le veut; le rapprochement de l'AAD reste au Centre de traitement. Le service visé est une
  valeur générale du référentiel `service-offert` (l'établissement peut y ajouter des valeurs propres à l'allocation
  directe sans livraison). Une fin d'autorisation se dit par une décision qui la remplace avec une date de fin.

## Preuves

- Domaine (100 % lignes et branches) : `AutorisationDHeuresTest`; BDD `usager/heures-autorisees-ces-aad-au-dossier.feature`
  (CE-01 à CE-07).
- Application (100 %) : `HeuresAutoriseesApplicationTest`; contrat `ContratDuDepotDesHeuresAutorisees` (mémoire et JDBC).
- PostgreSQL : `HeuresAutoriseesSurPostgresTest` (contrat, inscription et remplacement, ajout seul, remplacement unique,
  RLS, commentaires, cloisonnement, refus, **aucune statistique I-CLSC**); `DestructionSurPostgresTest`,
  `DonneesDeLEtablissementSurPostgresTest`. Points d'entrée : BDD
  `points-d-entree/usager/points-d-entree-des-heures-autorisees.feature` (CE-01 à CE-09).
- Architecture : `HeuresAutoriseesHorsICLSCArchitectureTest`, `ListesMetierArchitectureTest`,
  `RefusDuDomaineArchitectureTest`.
- Interface : Karma `heures-autorisees.spec.ts`, `service-heures-autorisees.spec.ts` (100 % des lignes); e2e EF-7.4-4 et
  EF-8.3-7 (axe-core, débordement et recouvrement dans chaque état, 1280 et 390 px).
