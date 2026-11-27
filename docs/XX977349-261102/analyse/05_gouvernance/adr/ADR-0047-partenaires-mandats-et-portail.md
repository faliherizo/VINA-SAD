# ADR-0047 — Partenaires : répertoire en versions, ententes de base, mandat comme titre d'accès, portail, échanges et confirmation

- **Statut** : Proposé
- **Date** : 2026-11-20
- **Exigences** : Devis **8.1** (répertoire), **8.2** (accès partenaire sécurisé), **8.3** (types de prestataires,
  séparation stricte, minimum nécessaire), **8.4** (échanges bidirectionnels), **8.5** (confirmation et signalements),
  **8.6** (notifications); achève **2.4** (orientation vers un partenaire autorisé)
- **Story** : US-424 (lot I)
- **Prolonge** : ADR-0029 (orientation, `Destinataire` scellé), ADR-0043 (registre des mécanismes de confirmation),
  ADR-0028 (consentement par finalité « partenaires »), ADR-0025 (identité, comptes), ADR-0031 (journalisation)
- **Questions liées** : 8.2/8.3 (provisionnement et licences des comptes partenaires), 7.6 (mécanismes attendus),
  7.4/9.1 (données de facturation), 4.2 (PSI et partenaires)

## Contexte et problème

Le Devis exige un répertoire des partenaires (coordonnées, territoires, services, capacités, responsables,
statuts), un accès partenaire sécurisé « limité aux partenaires autorisés » où l'on retrouve les demandes, documents
et renseignements nécessaires au mandat, une typologie des prestataires (EÉSAD, RPA, RI, RTF, autres fournisseurs)
avec règles propres et séparation stricte des données, des échanges bidirectionnels (demandes, statuts,
acceptations ou refus, commentaires, pièces jointes), la confirmation des services dispensés et le signalement
d'écarts par le partenaire, et des notifications. L'orientation du lot C1 prévoyait le partenaire comme une autre
forme de destinataire, sans la construire.

L'existant : l'orientation vers une équipe et son suivi (ADR-0029); le référentiel des services offerts et les
territoires (ADR-0024); le consentement par finalité, dont « partage avec les partenaires du réseau »
(`TraitementSoumisAuConsentement.PARTENAIRES`, ADR-0028), que rien ne consultait; le registre des mécanismes de
confirmation (`MecanismesDeConfirmation`, ADR-0043); le rôle milieu de vie, borné par le consentement nominatif.
Aucun stockage chiffré de pièces jointes, aucune passerelle d'envoi vers une adresse qui ne soit pas celle d'un
usager (`EnvoiNotification` nomme un usager).

## Facteurs de décision

- Refus par défaut; minimum nécessaire; séparation stricte entre partenaires, vérifiable.
- Tout dynamique : types de prestataires et natures de signalement administrables; les règles par type en attributs.
- Traçabilité : ajout seul imposé par la base; chaque geste journalisé.
- Modules indépendants : le module des partenaires lit les demandes par leurs ports; les demandes et les services
  rendus lisent les partenaires par des ports qu'ils déclarent.
- Ne rien inventer : ni pièces jointes sans stockage chiffré, ni envoi externe sans passerelle, ni tarifs.

## Options envisagées

### A. Titre d'accès du partenaire

1. **Mandat né de l'acceptation d'une orientation, sous une entente qui couvre le service; le partenaire ne voit
   que ses orientations et ses mandats, et seulement si l'usager admet le partage** (retenue).
2. Consentement nominatif au partenaire, comme le milieu de vie (`AccesAuDossier`).
3. Accès par territoire desservi.

### B. Répertoire

1. **Fiche en versions en ajout seul (une version par modification, suspension ou réactivation)** (retenue).
2. Fiche modifiée en place, avec un journal à part.

### C. Notifications (8.6)

1. **Avis du portail relus des faits à chaque lecture (orientations en attente, retraits, fins de mandat,
   messages, prises en charge, échéances de demande, fins d'entente)** (retenue).
2. Table de notifications écrite à chaque événement, avec accusés de lecture.
3. Envoi par courriel ou SMS.

### D. Confirmation par le partenaire (8.5)

1. **Un mécanisme de plus au registre de l'ADR-0043 (`PAR_LE_PARTENAIRE`), sur les occurrences issues de la demande
   mandatée** (retenue).
2. Une confirmation propre au module des partenaires, hors des services rendus.

## Décision

**Module `partenaires`** (contexte `partenaire`), au-dessus des demandes. Liquibase **092**.

**Répertoire (A1/B1).** `Partenaire` : fiche (`FicheDuPartenaire`) en versions — nom, type (référentiel
`type-de-partenaire`, semé des cinq types que nomme le Devis : EÉSAD, RPA, RI, RTF, autre fournisseur autorisé),
coordonnées (téléphone ou courriel exigé), territoires desservis (codes ADR-0024), services offerts (référentiel
`service-offert`), capacité (nombre de mandats tenus à la fois, facultatif, comparée aux mandats en cours, non
bloquante), responsables (1 à 10), statut `ACTIF`/`SUSPENDU` (suspension motivée). Deux **règles par type**, en
attributs du référentiel : `accesAuPortail` (le type reçoit des orientations et ouvre le portail) et
`confirmeLesServices` (ses partenaires confirment les services rendus); semés à vrai pour tous. *Remplacés par les
règles par type versionnées et administrées de l'ADR-0141 (2026-11-27, Liquibase 191-192), qui reprennent ces deux
attributs en version 1.*
**Entente de base** (`EntenteDePartenariat`) : référence, services couverts (offerts par le partenaire), période;
immuable — une entente révisée en est une nouvelle. Ni tarif ni unité.

**Comptes (8.2).** Rôle codé `ROLE_TS_PARTENAIRE` (modèle « Partenaire » : `partenaires.portail.utiliser`,
`services-rendus.services.confirmer-pour-un-partenaire`, profil). L'administration rattache un compte porteur de ce
rôle à **un seul** partenaire (`CompteDePartenaire`), et le retire, motivé, une fois. L'authentification est celle
de tous les comptes (second facteur, fédération par établissement, ADR-0025).

**Orientation (2.4).** `Destinataire.Partenaire` (colonne `destinataire_partenaire`). L'équipe qui porte la demande
oriente vers un partenaire actif, d'un type qui ouvre le portail, qu'une **entente en vigueur couvre pour le service
demandé**, et si l'usager **admet le partage avec les partenaires** (ADR-0028, refus 422). Le partenaire seul accepte
ou refuse, depuis son portail; l'émettrice peut retirer tant qu'il n'a pas répondu. L'acceptation **confie un mandat**
et laisse la demande à l'équipe (contrairement à l'orientation entre équipes, qui la confie).

**Mandat (A1, 8.3).** `Mandat` : partenaire, entente, orientation, demande, usager, équipe émettrice (qui le suit),
service; prend fin une fois, motivé, par l'équipe. C'est le **titre d'accès** : le partenaire ne voit que les
orientations qui lui sont adressées et ses mandats; nom de l'usager, objet, motif, échéance, messages et
signalements ne se lisent et ne s'écrivent que **tant que l'usager admet le partage** — retiré, seul le fait du
mandat reste lisible. Aucune liste d'usagers, aucun dossier.

**Échanges (8.4).** Commentaires sur l'orientation (table de 076), puis messages sur le mandat
(`MessageDeMandat`, côté établissement ou partenaire), en ajout seul. **Pas de pièces jointes** : aucun stockage
chiffré n'existe (critère 3.7). **Pas de disponibilités** des partenaires ni d'API d'échange.

**Confirmation et signalements (8.5).** `ModeDeConfirmation.PAR_LE_PARTENAIRE` (paramètre
`confirmationParLePartenaire`) : permis si un mandat de la personne porte sur la demande de l'occurrence et la
couvrait à son début prévu, et si le type confirme les services. Le partenaire voit l'occurrence au minimum
nécessaire (ni intervenants, ni rapprochement), et la liste de ses occurrences des 31 derniers jours
(`GET /api/services-rendus/partenaire/occurrences`). Signalement (`Signalement`, nature au référentiel
`nature-de-signalement-partenaire` : écart de service, événement nécessitant un suivi) pris en charge une fois,
avec la suite donnée.

**Avis (C1, 8.6).** `FilDesAvis` (domaine) : demandes en attente (tant qu'elles attendent), retraits, fins de
mandat, messages de l'établissement, prises en charge (30 jours), échéances de demande (7 jours d'avance), fins
d'entente (30 jours). L'invitation par courriel à ouvrir le portail quand un avis nouveau l'attend est
l'objet de l'ADR-0059.

**Ports.** Le module des demandes déclare `PartenairesDestinataires`; celui des services rendus,
`MandatsDesPartenaires`; le module des partenaires les sert (`PartenairesPourLesAutresModules`) s'il est actif dans
l'établissement, sinon aucun partenaire n'est connu.

**Persistance (092).** Onze tables, chacune avec l'établissement; mandats, messages et signalements avec l'usager.
`partenaires_en_ajout_seul` (fiches en versions, ententes, messages) et `partenaires_clos_une_fois`
(rattachement, mandat, signalement : seule la clôture s'inscrit, une fois); effacement par les seules destructions
consignées. `orientation_repondue_une_fois` reprend la colonne du partenaire. Contrainte du mécanisme de
`service_rendu_version` élargie.

**Accès** (refus par défaut) : `partenaires.repertoire.consulter` (intervenant, pilotage, administration),
`partenaires.repertoire.gerer` (pilotage, administration), `partenaires.comptes.rattacher` (administration),
`partenaires.mandats.consulter` et `.gerer` (intervenant, pilotage; portée d'équipe), `partenaires.portail.utiliser`
(partenaire). Quinze actes journalisés, en fin d'`ActeJournalise`.

**Écrans** : `/partenaires` (répertoire), `/mandats-partenaires` (suivi), `/portail-partenaire` (portail).

## Conséquences

- Positives : 8.1 démontrable; 2.4 démontrable côté partenaire; 8.2 à 8.6 démontrables en partie, chacun avec ce
  qui manque nommé. Le consentement « partenaires » de l'ADR-0028 est enfin consulté par un traitement. Isolement
  entre partenaires éprouvé par les essais d'application, de points d'entrée et PostgreSQL.
- Négatives : pas de pièces jointes, pas d'envoi externe des avis, pas de disponibilités, pas d'API d'échange; le
  partenaire ne lit aucun document du dossier (adresse et consignes de sécurité comprises) — à décider avec
  l'organisme. Un compte partenaire occupe une licence d'intervenant (`Role.consommeUneLicenceDIntervenant`),
  à valider (question 8.2/8.3). La capacité n'est pas bloquante. Sous H2, l'ajout seul n'est tenu que par les dépôts.
- Option A2 écartée : le consentement nominatif ne dit ni quelle demande, ni quel service, ni jusqu'à quand.
  Option A3 écartée : le territoire n'est pas une barrière (ADR-0024).
- Option B2 écartée : perd la preuve de ce qu'était le partenaire au moment d'un mandat.
- Option C2 écartée : magasin parallèle des faits (AD-26). Option C3 écartée : la passerelle d'envoi ne connaît que
  des usagers; un envoi neutre au courriel du partenaire reste à construire.
- Option D2 écartée : deux chemins de confirmation, un seul rapprochement.

## Décisions à valider avec l'organisme

Acceptation d'une orientation sans changement d'équipe; semences des types (tous ouverts au portail et à la
confirmation); fenêtre des avis (30 jours) et horizon des échéances (7 jours); licence du compte partenaire;
informations du dossier ouvertes au partenaire.
