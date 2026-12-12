# ADR-0233 — Mode de réalisation des interventions : référentiel administrable, porté au service rendu et à I-CLSC

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-623 (addenda 3, Q19; critères 2.6 et 11.x)
- **S'appuie sur** : ADR-0004 (attributs sémantiques plutôt que codes), ADR-0013 (inaltérabilité), ADR-0064 et
  ADR-0170 (transmission à I-CLSC, gabarit DFT^P03 d'hypothèse), ADR-0169 (cadre normatif I-CLSC), ADR-0213 et
  ADR-0229 (multi-SGBD, accès ordinaires par Spring Data JPA)
- **Migrations** : Liquibase 340 (`340-mode-de-realisation.sql`, PostgreSQL et SQL Server)
- **Attente externe** : codes officiels du cadre normatif I-CLSC pour le mode de réalisation, à saisir au code externe
  des valeurs à l'implantation (aucun n'est donné dans le dossier d'appel d'offres)

## Contexte et problème

L'addenda 3 (Q19) précise que le mode de réalisation d'une intervention — en présence au domicile, en présence hors
du domicile, par téléphone, en visioconférence — doit être consigné au service rendu, selon les valeurs du cadre
normatif I-CLSC, transmis à I-CLSC et disponible aux extractions et tableaux de bord. Télésoin consignait la période,
le lieu, le service et les tâches réalisées (US-620), pas le mode.

Le dossier ne fournit pas les codes officiels du cadre normatif. Les services rendus existants n'ont pas de mode. Les
versions des services rendus sont en ajout seul (déclencheurs).

## Options considérées

1. **Énumération dans le code** (`PRESENCE`, `TELEPHONE`, `VISIO`). Simple, mais contraire à l'ADR-0004 et au mandat
   « tout dynamique » : un établissement ne pourrait ni ajouter un mode, ni corriger un libellé, ni saisir le code
   I-CLSC sans livraison.
2. **Réutiliser le référentiel des modes d'intervention de la planification**. Il décrit comment une intervention est
   *prévue*, pas comment elle a été *réalisée*; confondre les deux interdirait de constater un écart (prévue à
   domicile, réalisée par téléphone) et lierait la liste I-CLSC aux choix de planification.
3. **Nouveau référentiel administrable `mode-de-realisation`** (module « services rendus »), code I-CLSC porté par le
   `code_externe` existant des valeurs, choisi à la confirmation (web et mobile, hors ligne compris), facultatif.
   **Retenue.**

Pour les lignes existantes :

- **a. Rétro-remplir un mode** (« en présence, au domicile »). Fabrique une donnée clinique que personne n'a
  constatée, et réécrirait des versions en ajout seul.
- **b. « Non précisé »** : colonne nullable, aucune réécriture; l'absence se lit « Non précisé » à l'écran et part
  `NON_PRECISE` à I-CLSC. **Retenue.**

Pour le caractère obligatoire :

- **Obligatoire** à la confirmation : bloquerait les applications mobiles et les files hors ligne antérieures, et
  les confirmations par partenaire ou par appel qui ne le connaissent pas.
- **Facultatif**, contrôlé contre les valeurs actives quand il est dit. **Retenu**; un établissement qui l'exige le
  rendra visible par le tableau de bord des « non précisé ».

## Décision

- Type de référentiel `mode-de-realisation` (`ReferentielsDesServicesRendus.MODE_DE_REALISATION`), semé à la première
  lecture pour chaque établissement (aucune migration de données) : `PRESENCE_A_DOMICILE`, `PRESENCE_HORS_DOMICILE`,
  `TELEPHONE`, `VISIOCONFERENCE`, libellés fr-CA et en-CA, **code externe vide**. Les codes I-CLSC sont saisis à
  l'administration des référentiels à l'implantation, jamais inventés.
- Domaine : `Realisation.mode` (`Optional<IdentifiantValeur>`); `FaitICLSC.Prestation.modeDeRealisation`, défaut
  `NON_PRECISE`.
- Application : `CommandeConstat.modeDeRealisation` et `SaisieDeConfirmation.modeDeRealisation` (rejouée par la
  synchronisation et la réconciliation), validé contre les valeurs actives; refusé par le serveur pour un service non
  rendu, que l'écran web et l'application mobile n'envoient alors pas. Les choix offerts et chaque version exposent le mode; le paquet mobile emporte la liste.
- Persistance : colonne `service_rendu_version.mode_realisation_valeur_id` (clé étrangère vers
  `valeur_referentiel`, nullable), mappée par `VersionDuServiceRenduJpa` (Spring Data JPA, ADR-0229). La source des
  faits I-CLSC (`SourcesICLSCJdbc`, classe JDBC non encore portée) reçoit un changement minimal : jointure et
  `coalesce(code_externe, code)`.
- I-CLSC : champ 5 du segment local `ZIC` du DFT^P03 (gabarit d'hypothèse de l'ADR-0170), échappé HL7.
- Analytique : colonne `mode_de_realisation` (libellé fr-CA) ajoutée en dernier à la vue
  `analytique.services_rendus`, donc aux extractions, au générateur de rapports, aux tableaux de bord et à OData,
  sans nouveau type de rapport.

## Conséquences

- Positives : critère 2.6 et 11.x couverts sans code I-CLSC inventé; un établissement ajoute un mode ou saisit un
  code sans livraison; les versions existantes ne sont pas réécrites; les applications mobiles antérieures restent
  compatibles (champ absent = non précisé).
- Négatives : tant que les codes officiels ne sont pas saisis, I-CLSC reçoit le code interne de la valeur (repli
  `coalesce`), ce qu'un gabarit définitif devra confirmer; la position « ZIC champ 5 » dépend du gabarit d'hypothèse.
- Suivi : saisie des codes externes et validation du gabarit avec le CISSS à l'implantation; portage de
  `SourcesICLSCJdbc` au lot h de l'ADR-0229.
