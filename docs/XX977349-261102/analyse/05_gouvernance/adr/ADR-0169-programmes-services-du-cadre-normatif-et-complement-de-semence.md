# ADR-0169 — Programmes-services du cadre normatif, prestataires de l'aide, complément de la semence

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 1.2, 8.3 et 12.1, précisés par l'addenda 1 (Q12, Q37); story US-564
- **S'appuie sur** : ADR-0006 (référentiels déclarés par le code), ADR-0024 (socle organisationnel), ADR-0047
  (partenaires), ADR-0141 (règles par type de partenaire)

## Contexte et problème

L'addenda 1 (Q12) nomme les clientèles et programmes-services du **cadre normatif I-CLSC du SAD** : SAPA, DP, DI-TSA,
santé physique, soins palliatifs, santé mentale, services généraux; et les services d'aide dispensés à l'interne
(**ASSS**) ou par des prestataires externes (**AAD**, anciennement CES; EÉSAD; RPA; autres fournisseurs autorisés). Q37
confirme le CES et les EÉSAD parmi les services des partenaires.

Le référentiel `programme` semait trois valeurs (SAPA, « DP-DI-TSA » réunis, santé physique); `type-de-partenaire` ne
nommait ni l'aide interne ni l'allocation directe.

Ajouter des valeurs de départ ne suffisait pas : un référentiel n'était semé qu'**une fois**, à sa première lecture,
quand il était vide. Les établissements déjà en service — dont la démonstration en ligne — n'auraient jamais vu les
nouveaux programmes.

## Options envisagées

1. **Migration Liquibase** insérant les valeurs dans chaque établissement. Écartée : elle recopie en SQL ce que le code
   déclare (deux sources pour la même liste, ADR-0006), et doit être réécrite à chaque ajout.
2. **Remplacer « DP-DI-TSA » par « DP » et « DI-TSA »** chez les établissements existants. Écartée : des usagers y sont
   rattachés, et seul l'établissement sait lesquels relèvent de la DP ou de la DI-TSA; un reclassement automatique
   inventerait une donnée clinique.
3. **Complément de la semence à la lecture** (retenue) : toute valeur de départ que le type déclare et qui manque à
   l'établissement y est ajoutée, à la suite des siennes, à la lecture suivante.

## Décision

1. Les valeurs de départ de `programme` sont les **sept programmes-services du cadre normatif**, DP et DI-TSA séparés;
   celles de `type-de-partenaire` gagnent **ASSS** (aide dispensée à l'interne) et **AAD** (allocation directe,
   anciennement chèque emploi-service). Les deux déclarations passent au **domaine**
   (`ReferentielsDeLOrganisation.programme()`, `ReferentielsDesPartenaires.typeDePartenaire()`), pour que les
   scénarios BDD essaient les valeurs mêmes que l'application sème.
2. `Referentiel.completerLaSemence` ajoute les valeurs de départ absentes; `ChargementDesReferentiels` l'applique à
   la lecture quand `manqueDeSemence()` est vrai, et n'écrit rien sinon. Une valeur ne se supprimant jamais (FONC-T04),
   un code absent n'a jamais figuré chez l'établissement : une valeur **désactivée** est présente et n'est **pas
   recréée**. Une valeur dont le parent manque attend que l'établissement le crée.
3. « DP-DI-TSA » **reste**, active, chez les établissements qui l'ont; l'établissement reclasse ses usagers, puis la
   désactive à l'écran des référentiels. Un nouvel établissement ne la reçoit pas.

## Conséquences

- Toute valeur de départ ajoutée à un type, par une version future, rejoint les établissements existants sans
  migration — y compris pour les autres types.
- Un établissement existant voit, jusqu'à son reclassement, « DP-DI-TSA » à côté de « DP » et « DI-TSA ».
- Deux lectures simultanées du même référentiel incomplet peuvent tenter le même ajout; la contrainte d'unicité
  `(etablissement, type_cle, code)` refuse la seconde, comme pour la première semence.

## Preuves

- `ReferentielTest` (complément, désactivation respectée, parent manquant), `ReferentielsApplicationTest`
  (`complementDeLaSemence` : une seule écriture).
- BDD du domaine `programmes-services-du-cadre-normatif.feature` (CE-01 à CE-05).
- `CadreNormatifDuSadSurPostgresTest` : nouvel établissement, établissement semé avant (DP-DI-TSA gardée, cinq
  programmes ajoutés une seule fois, libellé anglais), prestataires.
