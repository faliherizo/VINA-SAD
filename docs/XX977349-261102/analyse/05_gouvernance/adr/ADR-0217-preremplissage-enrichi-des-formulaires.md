# ADR-0217 — Préremplissage enrichi des formulaires

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Exigence** : Devis **4.4** (préremplir les formulaires avec les données déjà disponibles au dossier, en indiquant
  leur provenance)
- **S'appuie sur** : ADR-0032 (catalogue des sources déclarées, provenance), ADR-0172 (milieux de vie, port
  `MilieuxDeVieEnVigueur`), ADR-0030 (plans d'intervention), AD-24 (notes en ajout seul, rectification), ADR-0007
  (permissions et portée d'équipe), ADR-0143 (préremplissage du paquet de tournée)
- **Story** : US-614 (revue finale du 2026-12-10, critère 4.4 ⚠️)
- **Migration** : aucune

## Contexte et problème

Le catalogue des sources (`CatalogueDesSourcesDuDossier`) ne tirait de la fiche de l'usager que trois champs : date de
naissance, nom, téléphone. Le prénom, le NAM, la langue, l'adresse ou le lieu de prestation, les personnes-ressources,
le milieu de vie, le plan en vigueur et la dernière note se ressaisissaient à chaque formulaire. Il fallait les
ajouter sans qu'un module lise les tables d'un autre, et sans que préremplir ouvre à quelqu'un un renseignement que
l'écran d'origine lui fermerait. Deux contraintes de plus : une réponse tient en 1 024 caractères
(`SaisieEnCours.LONGUEUR_MAXIMALE`), alors qu'une note en compte jusqu'à 4 000; et la saisie enregistre ses réponses
sans blanc de bord, si bien qu'une valeur lue avec un saut de ligne final perdait sa provenance au premier
enregistrement.

## Options considérées

1. **Élargir `SourcesDeLaFicheUsager`** pour qu'elle lise aussi la fiche SAD, les milieux, les plans et les notes.
2. **Une famille par module**, lisant par les ports de ce module, rangée du côté que permet le graphe des modules
   déclarés (`ModulesDeclaresArchitectureTest`), et découverte par le catalogue (liste des beans `SourcesDuDossier`).
3. **Un port de lecture unique « dossier de l'usager »** que chaque module alimenterait, lu par une seule famille.

Pour les droits : (a) aucune garde, comme les familles existantes; (b) refuser l'ouverture du formulaire si une
source n'est pas lisible; (c) **une source muette** — absente du résultat, comme une source sans donnée — si la
personne n'a pas la permission de consulter, ou si l'usager est hors de sa portée d'équipe.

Pour la longueur : (i) refuser la source; (ii) **couper avec une ellipse** à la longueur d'une réponse; (iii) agrandir
la réponse.

## Décision

Option 2, garde (c), longueur (ii).

- **Familles** : `SourcesDeLaFicheUsager` gagne `USAGER.PRENOM` et `USAGER.NAM` (présenté `ABCD-1234-5678`);
  `application.questionnaire.SourcesDeLaFicheSad` lit `DepotFichesUsager` et `DepotHistoriqueDeLaFiche`
  (`USAGER.LANGUE`, `USAGER.LIEU_DE_PRESTATION`, `USAGER.ADRESSES`, `USAGER.PERSONNES_RESSOURCES`, datés de la
  dernière révision); `application.questionnaire.SourcesDuMilieuDeVie` lit le port `MilieuxDeVieEnVigueur` au jour de la lecture dans le fuseau de
  l'établissement (`USAGER.MILIEU_DE_VIE`, `USAGER.ADRESSE_DU_MILIEU_DE_VIE`, datés du premier jour du milieu);
  `application.plan.SourcesDuPlanEnVigueur` lit `DepotPlansDIntervention` (`PLAN.PROBLEMATIQUES`, `PLAN.OBJECTIFS`);
  `application.intervention.SourcesDeLaDerniereNote` lit `DepotInterventions` (`NOTE.DERNIERE`,
  `NOTE.JOUR_DE_LA_DERNIERE`, datés de l'intervention). Les deux familles de l'usager sont rangées avec le catalogue
  (comme `SourcesDeLaFicheUsager` et `SourcesDuRsipa`) : le module des questionnaires requiert celui des usagers, non
  l'inverse; celles du plan et de la note, dans leur module, comme `SourcesDuDossierDeSante`. Chacune est un bean `SourcesDuDossier` de
  `ConfigurationFormulairesEnrichis`; le catalogue les reçoit en liste, et le concepteur les découvre sans changement.
- **Règles au domaine** : `PlanEnVigueur.parmi` (éléments **actifs** des versions **en vigueur** ce jour-là, sans
  doublon, datés de l'enregistrement le plus récent retenu); `DerniereNote.parmi` (la plus récente par l'instant de
  l'intervention, une note rectifiée cédant la place à sa rectification); `AdresseDeLUsager.postale` (l'adresse seule,
  sans nature ni accès); `OrigineDuPreremplissage.extrait` (sans blanc de bord, coupée à 1 024 caractères, ellipse
  finale).
- **Garde** : le plan exige `dossier-sante.plans.consulter`, la note `dossier-sante.dossier.consulter`, chacune exercée
  dans la portée d'équipe (`PorteeDAccesAuDossier.exiger`). Hors de l'une ou l'autre, la source ne rend rien et le champ
  reste à saisir; l'ouverture n'est pas refusée. La lecture reste journalisée par l'acte qui l'appelle
  (`SAISIR_UN_BROUILLON_DE_FORMULAIRE`, `PREREMPLIR_LES_FORMULAIRES_DE_LA_TOURNEE`), ce que
  `LecturesJournaliseesArchitectureTest` vérifie.

## Conséquences

- **Positives** : douze sources de plus, chacune avec sa provenance et sa date; aucun module ne lit la table d'un autre;
  le paquet de tournée hors ligne et la concordance au retour (ADR-0143) en profitent sans changement, puisqu'ils
  passent par le même catalogue; une note ou un plan longs se reprennent sans faire refuser l'enregistrement.
- **Négatives** : un champ laissé vide faute de droit ne dit pas pourquoi à l'écran (comme une source sans donnée); un
  extrait coupé oblige à relire la note entière au dossier si la fin importe — l'ellipse le signale. Les libellés des
  sources restent rédigés en français côté serveur, comme ceux des familles existantes (ADR-0032).
- **Options écartées** : (1) ferait dépendre une classe de quatre modules et mêlerait leurs raisons de changer (SRP);
  (3) ajouterait un port sans second client, quand les ports de chaque module existent déjà; (a) ouvrirait un plan ou
  une note à qui ne les lirait pas à leur écran; (b) bloquerait tout le formulaire pour un seul champ; (i) laisserait le
  champ vide justement quand la note est riche; (iii) changerait la borne de la saisie, du brouillon, de la fiche
  finalisée et du paquet hors ligne pour un seul usage.
