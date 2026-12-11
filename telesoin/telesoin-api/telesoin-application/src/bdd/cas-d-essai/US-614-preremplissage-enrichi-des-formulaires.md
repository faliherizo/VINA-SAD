# Cas d'essai — US-614 : préremplissage enrichi des formulaires (application)

- **Exigence** : Devis 4.4 — « La SOLUTION préremplit les formulaires avec les données déjà disponibles au dossier
  afin d'éviter leur ressaisie, tout en indiquant leur provenance. » La revue finale du 2026-12-10 (critère 4.4, ⚠️)
  relevait que la fiche n'offrait que trois champs (naissance, nom, téléphone) : prénom, NAM, langue, adresse ou lieu
  de prestation, personnes-ressources, milieu de vie, plan en vigueur et dernière note se ressaisissaient. ADR-0217
  (après ADR-0032).
- **Objets essayés** : `SaisirUnFormulaire.ouvrir` (`POST /api/formulaires/{code}/usagers/{usager}/saisies`) sur le
  catalogue `CatalogueDesSourcesDuDossier` composé des familles : `SourcesDeLaFicheUsager` (prénom, NAM),
  `SourcesDeLaFicheSad` (langue, lieu de prestation, adresses, personnes-ressources), `SourcesDuMilieuDeVie` (milieu et
  adresse en vigueur, par le port `MilieuxDeVieEnVigueur`), `SourcesDuPlanEnVigueur` (problématiques et objectifs
  actifs, `PlanEnVigueur`), `SourcesDeLaDerniereNote` (résumé et jour, `DerniereNote`). Chaque famille lit par les ports
  de son module; aucune ne lit la table d'un autre.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/questionnaire/preremplissage-enrichi.feature`.
- **Doubles** : `DepotsEnMemoire.Usagers`, `FicheUsagerEnMemoire` (fiches, historique, milieux de vie),
  `PlansDInterventionEnMemoire`, `DepotsEnMemoire.Interventions`, `PorteeHorsEquipeDEssai`, `ReferentielsDEssai`;
  l'adaptateur réel est rejoué sur PostgreSQL par `PreremplissageEnrichiSurPostgresTest`.
- **Autres preuves** : `PlanEnVigueurTest`, `DerniereNoteTest`, `ExtraitDuDossierTest`, `FicheUsagerTest` (domaine);
  `SourcesDeLaFicheSadTest`, `SourcesDuMilieuDeVieTest`, `SourcesDuPlanEnVigueurTest`, `SourcesDeLaDerniereNoteTest`,
  `SourcesEtSituationTest` (application).

Situation commune : Rita Tremblay (NAM TREL 4853 1216), inscrite à l'établissement; l'intervenante inf.roy ouvre le
formulaire « Évaluation SAD » dont chaque champ nomme une source du catalogue. Le jour de l'essai est le
11 décembre 2026 au calendrier de l'établissement.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | La fiche SAD de Rita, révisée le 1er décembre : langue « Français », domicile « 12, rue des Érables, Gaspé » lieu de prestation, adresse postale « C.P. 45 », personne-ressource Paul Tremblay (enfant, proche aidant, 418-555-0199) | inf.roy ouvre l'évaluation | Prénom « Rita », NAM « TREL-4853-1216 », langue « Français », lieu de prestation « 12, rue des Érables, Gaspé (QC), G4X 1A1 », la personne-ressource en une ligne; chaque champ porte sa provenance, la fiche SAD datée du 1er décembre | 4.4 : la fiche ne se ressaisit plus, et la provenance dit d'où et de quand |
| CE-02 | Rita vit en RPA « Résidence des Pins » depuis le 1er novembre; un déménagement en CHSLD est déclaré pour le 12 décembre | inf.roy ouvre l'évaluation | Milieu « RPA — Résidence des Pins » et son adresse, datés du 1er novembre; le CHSLD du lendemain n'est pas repris | 4.4, addenda 1 Q15 : le milieu en vigueur le jour de la saisie, par le port de lecture du module |
| CE-03 | Le PII de Rita, en vigueur depuis le 1er décembre : « Risque de chute » actif, « Plaie au talon » atteinte; une révision à venir le 20 décembre | inf.roy ouvre l'évaluation | Problématiques « Risque de chute », objectifs « Se déplacer sans chute »; ni l'élément atteint ni la révision à venir | 4.4 : le plan en vigueur, ses seuls éléments actifs |
| CE-04 | Deux notes : celle du 8 décembre, et celle du 10 décembre rectifiée le même jour | inf.roy ouvre l'évaluation | Dernière note : le résumé rectifié; jour de la dernière note : 2026-12-10 | 4.4, AD-24 : la dernière intervention, dans sa version tenue pour vraie |
| CE-05 | CE-03 et CE-04; une intervenante sans la permission de consulter les plans ni le dossier | Elle ouvre l'évaluation | Prénom prérempli; problématiques, objectifs et dernière note laissés vides, sans refus | Refus par défaut : préremplir n'ouvre pas ce que l'écran des plans ou du dossier fermerait |
| CE-06 | CE-03 et CE-04; Rita est suivie par une autre équipe que celle de inf.roy, dont le rôle limite les lectures à ses équipes | inf.roy ouvre l'évaluation | Problématiques et dernière note laissés vides | FONC-T01 : la portée d'équipe vaut aussi pour le préremplissage |
| CE-07 | Une note de 3 900 caractères | inf.roy ouvre l'évaluation puis l'enregistre sans y toucher | Le champ reprend la note coupée à 1 024 caractères, terminée par « … »; la provenance tient après l'enregistrement | Une réponse tient en 1 024 caractères : l'extrait le respecte et le dit |
| CE-08 | — | Le pilotage consulte les sources offertes au concepteur | Le catalogue offre les douze nouvelles sources, chacune avec son libellé et son type conseillé | OCP : une famille ajoutée se découvre sans changer le concepteur |
