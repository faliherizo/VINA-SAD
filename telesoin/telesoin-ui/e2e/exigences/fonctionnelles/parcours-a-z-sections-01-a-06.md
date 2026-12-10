# Parcours de A à Z — Devis, sections 1 à 6

- **Objet** : pour chaque critère 1.1 à 6.9 de la « Conformité fonctionnelle » du Devis
  (`docs/XX977349-261102/Devis, conformité et bordereau de prix.md`), l'inventaire des **actions visibles** que la
  solution offre réellement — ajouter, modifier, lister, filtrer ou chercher, gérer (assigner, suspendre, fermer,
  rouvrir, transférer…), chemins d'erreur et refus de permission —, avec pour chacune : la surface, le compte, les
  données, les étapes, le résultat attendu et sa **couverture** — déjà éprouvée (essai cité) ou **NOUVELLE**.
- **Plan écrit avant le code** (inventaire tiré de `src/app/app.routes.ts`, des composants et de leurs libellés
  `libelles-*.ts`, des écrans de `telesoin-mobile/src/ecrans`, puis confronté aux essais existants).
- **Nouveaux cas** : identifiants `AZ-<critère>-<n>`; données `../donnees/parcours-a-z-sections-01-a-06.json` (une
  entrée par cas, mêmes identifiants, étapes déclarées); essais `parcours-a-z-01-a-06.spec.ts` (projet Playwright
  `exigences`, API simulée), et, pour les cas 📱, `e2e/mobile-natif/parcours-a-z-mobile.spec.ts`
  (`playwright.mobile.config.ts`, rendu web d'Expo de l'application de l'intervenant).
- **Règle commune** : chaque état atteint passe axe-core (WCAG 2.2 AA / SGQRI 008 3.0, zéro violation) et les
  contrôles de mise en page aux quatre largeurs (390, 768, 1280, 1680 px) : aucun débordement, aucun recouvrement,
  cibles ≥ 24 px sur les écrans de travail du personnel, ≥ 44 px sur le mobile.
- **Légende de couverture** : `EF-x.y-n` = `cas-sections-01-a-04.md` ou `cas-sections-05-a-06.md`; `sc:<fichier>` =
  `e2e/scenarios/<fichier>.spec.ts`; `ex:<fichier>` = `e2e/exigences/<fichier>.spec.ts`; `mob:<fichier>` =
  `e2e/mobile-natif/<fichier>.spec.ts`; `🐳` = pile réelle; **NOUVEAU** = cas `AZ-…` ajouté par ce plan.

Comptes fictifs (`e2e/donnees/comptes.json`) : `intervenant` (inf.tremblay), `pilote` (pilote.clinique),
`administration`, `inscription`, `exploitation`, `usager`, `proche`. Demandes fictives : `{urgente}` =
`d0000001-0000-4000-8000-000000000001` (Boucher, Sophie, reçue), `{suivie}` = `d0000001-0000-4000-8000-000000000002`
(Gagnon, Robert, prise en charge, assignée à inf.tremblay, inscrite en liste d'attente). Fiche `{fiche}` =
`9629ae7d-c43e-47d5-bb40-74b3af9d01a8`; dossier de santé `{sante}` = `11111111-1111-4111-8111-111111111111`.

---

## Section 1 — Exigences générales

### 1.1 — Solution et documentation en français

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire un écran : `lang="fr"`, titres et navigation en français | web | intervenant | Document annoncé en français | EF-1.1-1; ex:transverses |
| Ouvrir le mode d'emploi de l'écran | web | intervenant | Section de l'écran, en français | EF-1.1-2; sc:aide |
| Lire un refus du serveur | web | administration | Message en français | EF-1.1-3; sc:libelles-de-l-interface |
| Mode d'emploi de l'application mobile | mobile | intervenant | Onglets et parcours du domicile, en français | mob:mode-d-emploi-mobile |
| Exporter le guide en PDF | — | — | Non livré (colonne « Reste ») | EF-1.1-4 (NA) |

### 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Ajouter une valeur de liste (code normalisé), doublon refusé | web `/referentiels` | administration | Valeur listée; « existe déjà » | EF-1.2-1 |
| **Modifier le libellé d'une valeur**; libellé vide refusé | web `/referentiels` | administration | « … enregistrée. », ligne relue; sans libellé, rien ne part | **NOUVEAU AZ-1.2-1** |
| **Réordonner une valeur (Monter / Descendre)** | web `/referentiels` | administration | L'ordre proposé change, sans glisser-déposer | **NOUVEAU AZ-1.2-2** |
| Désactiver, masquer les désactivées sur demande, puis réactiver une valeur (jamais supprimer) | web `/referentiels` | administration | « n'est plus proposée », la ligne disparaît une fois masquée, puis « Active » | ex:transverses (FONC-T04) |
| Exporter (CSV), importer un CSV (aperçu, puis application) | web `/referentiels` | administration | Rapport ligne par ligne; tout ou rien | ex:mandat |
| Renommer un libellé de l'interface, revenir au livré, historique | web `/libelles-de-l-interface` | administration | Le rail change, puis revient | EF-1.2-2; sc:libelles-de-l-interface |
| Fixer un paramètre maintenant et à une date future | web `/parametres` | administration | Valeur en vigueur et à venir, historique | EF-1.2-3 |
| Retirer une fonctionnalité d'un module (réglages signés) | web `/exploitation` | exploitation | « Réglages enregistrés », réglage décoché relu | EF-1.2-6, EF-1.2-7 |
| Passer l'interface à l'anglais, choix retenu | web | pilote | Écrans en anglais, `lang="en"` | EF-1.2-5; sc:langue-de-l-interface |
| Publier un cycle de vie, une règle de consignation, une règle de signature | web | administration | Version publiée; état sans sortie refusé | ex:transverses (DYN-08); EF-4.1-1; EF-4.8-4 |
| Concevoir un formulaire (sections, validations) | web `/questionnaires` | pilote | Voir 4.3, 4.10 | EF-4.3-1; sc:formulaires-de-creation |
| Ouvrir l'administration des listes sans droit | web | intervenant | **Refus** : l'écran ne s'ouvre pas | EF-1.2-4 |

### 1.3 — Paramètres distincts par territoire ou unité administrative

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire chaque lieu, sa valeur et sa provenance | web `/parametres-locaux` | administration | « fixée pour le territoire », « valeur de l'établissement » | EF-1.3-1 |
| Fixer une valeur pour une unité, puis revenir à l'héritée | web `/parametres-locaux` | administration | « fixée pour l'unité », historique (2) | EF-1.3-2 |
| Ouvrir l'écran sans droit | web | intervenant | **Refus** | EF-1.3-3 |
| Limiter l'accès au dossier par territoire | — | — | Non fait (QR-06) | EF-1.3-4 (NA) |

---

## Section 2 — Accueil, demandes et orientation

### 2.1 — File de travail filtrable (nouvelles, urgentes, incomplètes, assignées, en attente, échues)

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire la file : compteurs par catégorie, urgente échue en tête | web `/demandes` | intervenant | « Toutes (2) », « Urgentes (1) »… | EF-2.1-1; sc:demandes-de-services |
| Filtrer « Assignées », « En attente » | web `/demandes` | intervenant | Une demande, puis aucune | EF-2.1-2 |
| **Filtrer « Nouvelles »** | web `/demandes` | intervenant | Seule la demande reçue (Boucher, Sophie); « Nouvelles » pressé | **NOUVEAU AZ-2.1-1** |
| Filtrer par territoire (vue de la page E02) | web `/demandes` | intervenant | Territoire choisi dans la liste | sc:page-des-demandes (CE-574-01 à 04) |
| Recevoir une demande au nom d'un usager du registre | web `/demandes` | intervenant, inscription | Demande ajoutée à la file | sc:demandes-de-services; sc:page-des-demandes |
| Ouvrir la file sans droit | web | usager | **Refus** | EF-2.1-3 |

### 2.2 — Prioriser, assigner, réassigner, suspendre, refuser, fermer, rouvrir, avec motif et traçabilité

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Prendre en charge; suspendre sans puis avec motif | web `/demandes/{urgente}` | intervenant | Refus sans motif; historique | EF-2.2-1 |
| Refuser, puis rouvrir avec motif | web | intervenant | Les deux gestes à l'historique | EF-2.2-2 |
| Changer la priorité (motif exigé); assigner | web | intervenant | Refus sans motif; « Assignation enregistrée. » | EF-2.2-3 |
| **Fermer** sans motif (refus), avec motif; puis **rouvrir** | web `/demandes/{suivie}` | intervenant | « « Fermer » exige un motif »; « Fermée »; « Rouvrir » à l'historique avec son motif | **NOUVEAU AZ-2.2-1** |
| **Réassigner** à un autre intervenant sans motif (refus), avec motif; puis **rendre à l'équipe** | web `/demandes/{suivie}` | intervenant | « La réassignation exige un motif. »; « Assignée à dr.gagnon »; puis « Non assignée » | **NOUVEAU AZ-2.2-2** |
| **Reporter l'échéance** sans motif (refus), avec motif; **déclarer la demande complète** | web `/demandes/{urgente}` | intervenant | « exige un motif »; « Échéance enregistrée. »; « Aucun : la demande est complète » | **NOUVEAU AZ-2.2-3** |
| **Suspendre puis reprendre**; la file la compte « En attente » pendant la suspension | web | intervenant | « En attente (1) »; « Reprendre » remet « Prise en charge » | **NOUVEAU AZ-2.2-4** |
| **Annuler une saisie en double**, motif exigé | web `/demandes/{urgente}` | intervenant | « Annulée », motif à l'historique | **NOUVEAU AZ-2.2-5** |
| Déployer tout l'historique | web | intervenant | « Voir tout l'historique (n lignes) » | sc:page-des-demandes (CE-574-11 à 14) |
| Traiter sans droit | web | inscription | **Refus** : pas de « Traiter la demande » | EF-2.2-4; sc:page-des-demandes (CE-574-15) |

### 2.3 — Délais réception → assignation → première intervention → prise en charge

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Déclarer la première intervention; lire les jalons | web `/demandes/{id}` | intervenant, pilote | Délais depuis la réception | EF-2.3-1; sc:demandes-de-services |
| Produire le rapport des délais, filtrer par territoire | web `/rapports` | pilote | Lignes du territoire | EF-2.3-2 |
| Déclarer une cible, lire l'écart | web `/rapports/cibles` | pilote | « Cible atteinte » | EF-2.3-4 |
| Ouvrir les rapports sans droit | web | usager | **Refus** | EF-2.3-3 |

### 2.4 — Orienter vers une équipe ou un partenaire; suivre acceptation, refus, commentaires, statut

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Orienter vers une équipe; commenter | web | intervenant | « Proposée — vers … », commentaire listé | EF-2.4-1 |
| Accepter; refuser (motif exigé) | web | intervenant | « Acceptée », « Refusée » | EF-2.4-2, EF-2.4-3 |
| Orienter vers un partenaire du réseau; le partenaire répond depuis son portail | web | intervenant, partenaire | Le partenaire seul décide | sc:partenaires (« Orientation et mandats »); sc:partenaires-et-portail |
| **Retirer une orientation** sans motif (refus), puis avec motif | web `/demandes/{urgente}` | intervenant | « Un refus ou un retrait d'orientation exige un motif. »; « Retirée — vers … » | **NOUVEAU AZ-2.4-1** |
| Lire les orientations à répondre | web `/demandes/orientations` | pilote | Vue de la page des demandes | sc:page-des-demandes (CE-574-08 à 10) |
| Ouvrir les mandats sans droit | web | usager | **Refus** | EF-2.4-4 |

### 2.5 — Listes d'attente par service (inscription, priorité, changements, délais, historique)

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire la liste d'un service, jours d'attente | web `/listes-d-attente` | pilote | « 12 jour(s) d'attente » | EF-2.5-1 |
| Changer la priorité (motif exigé); historique | web | pilote | Refus, puis « Urgente » | EF-2.5-2 |
| Sortir de la liste avec motif | web | pilote | Liste vide | EF-2.5-3 |
| **Inscrire une demande en liste d'attente depuis la demande**; seconde inscription refusée; lue dans la liste du service | web `/demandes/{urgente}`, `/listes-d-attente` | intervenant, pilote | « Demande inscrite en liste d'attente. »; **refus** « déjà inscrite »; Boucher, Sophie dans « Soins infirmiers » | **NOUVEAU AZ-2.5-1** |
| Déclarer une cible d'attente | web `/rapports/cibles` | pilote | Écart à la cible | EF-2.5-5 |
| Ouvrir sans droit | web | usager | **Refus** | EF-2.5-4 |

### 2.6 — Transmission à I-CLSC

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Suivre le flux sortant `iclsc` | web `/interfaces` | pilote | Flux listé, « Sortant » | EF-2.6-1; sc:interfaces |
| Ouvrir sans droit | web | intervenant | **Refus** | EF-2.6-2 |
| Dépôt nocturne TSI1, HL7 réel | serveur | — | Externe (QR-24) | EF-2.6-3 (NA); BDD `statistiques-iclsc`, `perimetre-des-statistiques-iclsc` |

### 2.7 — Continuité des suivis (changement d'intervenant, absence, remplacement, transfert)

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Remplacer un intervenant absent (avertissements acceptés) | web `/continuite` | pilote | Intervention passée | EF-2.7-1; sc:continuite |
| Transférer en bloc (aperçu, transfert) | web `/continuite` | pilote | Éléments transférés, tâches comprises | EF-2.7-2, EF-5.12-1 à 3 |
| Ouvrir la prise en charge par une équipe | web | intervenant | « Prise en charge ouverte » | EF-2.7-4 |
| Transférer un épisode entre équipes (erreurs dites, clavier) | web | pilote | Départ unique, motif | sc:transfert-de-suivi (E2E-01 à 05) |
| Ouvrir sans droit | web | intervenant | **Refus** | EF-2.7-3 |

---

## Section 3 — Dossier de l'usager

### 3.1 — Création ou rapprochement depuis l'index patient et I-CLSC; prévention des doublons

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Fusionner un doublon (motif exigé); annuler une fusion | web `/doublons-d-usagers` | pilote | « Aucun doublon à décider. »; « Fusion annulée » | EF-3.1-1, EF-3.1-2; sc:doublons-d-usagers |
| Comparer une fiche au dossier clinique avant de rapatrier | web `/registre-usagers` | intervenant | Écarts champ par champ | EF-3.1-3; sc:registre-usagers |
| Créer une fiche : NAM à clé invalide refusé | web | intervenant | Création désactivée | EF-3.1-4; sc:numero-assurance-maladie |
| Décider des faits reçus d'I-CLSC (écarter motivé, porter l'identifiant) | web `/faits-iclsc` | pilote | Décidés listés | EF-3.1-5 |
| Interroger l'index patient (indisponible, puis personnes proposées) | web | inscription | « Fiche créée depuis l'index patient. » | EF-3.1-6 |
| Index régional et I-CLSC réels | — | — | Externe (QR-24) | Matrice, « Reste » |

### 3.2 — Fiche usager (identifiants, coordonnées, personnes-ressources, préférences, langue, allergies, diagnostics)

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire la fiche, afficher le NAM (geste consigné) | web | intervenant | Identifiants, langue, personne-ressource, allergie au bandeau | EF-3.2-1; sc:fiche-usager |
| Modifier l'adresse; ajouter une adresse (historique) | web | intervenant | « Fiche enregistrée. » | EF-3.2-2; sc:fiche-usager |
| **Ajouter une personne-ressource et un identifiant source** | web `/usagers/{fiche}/fiche` | intervenant | « Fiche enregistrée. »; la fiche relue les montre | **NOUVEAU AZ-3.2-1** |
| **Retirer la personne-ressource** | web | intervenant | « Aucune personne-ressource à la fiche. » | **NOUVEAU AZ-3.2-2** |
| Déclarer un milieu de vie | web | intervenant | Milieu déclaré, historique | EF-3.2-5 |
| Suivi de la médication, réaction versée aux allergies | web | intervenant | « Réaction versée au volet allergique. » | EF-3.2-6; sc:medication-en-sad |
| Lire les évaluations du RSIPA | web | intervenant | « Profil ISO-SMAF 4 » | EF-3.2-7 |
| Lire problèmes (diagnostics) et allergies au dossier de santé | web | intervenant | Volets servis, criticité en mots | sc:dossier-sante |
| L'inscription tient la fiche sans lire la santé | web | inscription | **Refus** de la santé | EF-3.2-3 |
| Ouvrir le registre sans droit | web | proche | **Refus** | EF-3.2-4 |

### 3.3 — Recherche par nom, prénom, date de naissance, NAM, numéro de dossier, adresse, identifiant source

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Rechercher sans critère | web | intervenant | **Refus** « Précisez au moins un critère. » | EF-3.3-1 |
| Numéro de dossier + adresse | web | intervenant | « 1 usager(s) trouvé(s). » | EF-3.3-2; sc:fiche-usager |
| Nom introuvable | web | intervenant | « Aucun usager ne répond à tous ces critères. » | EF-3.3-3 |
| **Rechercher par NAM** | web `/registre-usagers` | intervenant | Le critère `nam` part seul; la fiche est trouvée | **NOUVEAU AZ-3.3-1** |
| **Rechercher par prénom et date de naissance** | web | intervenant | Les critères `prenom` et `dateDeNaissance` partent; trouvée | **NOUVEAU AZ-3.3-2** |
| **Rechercher par identifiant source** | web | intervenant | Le critère `identifiantSource` part; le lien mène à la fiche | **NOUVEAU AZ-3.3-3** |
| Ouvrir sans droit | web | usager | **Refus** | EF-3.3-4 |

### 3.4 — Historique des modifications (auteur, date, heure)

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire l'historique de la fiche; modifier et relire | web | pilote, intervenant | « Version 1/2 », auteur, avant/après | EF-3.4-1, EF-3.4-2 |
| Lire l'historique du dossier de santé | web | intervenant | Rubriques, auteur | EF-3.4-3; sc:chronologie-du-dossier |

### 3.5 — Consignes ou interventions requises pour une prestation sécuritaire

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire le bandeau des consignes (fiche, dossier de santé, agenda, tournée) | web, mobile | intervenant | « consignes de sécurité en vigueur » | EF-3.5-1; EF-6.4-1; EF-6.4-3 📱 |
| Ajouter, retirer avec motif | web | intervenant | Consigne au bandeau, puis retirée lisible | EF-3.5-2, EF-3.5-3 |
| Assignation seule bloquée par « intervention à deux » | web | pilote | Assignation bloquée | sc:planification-et-agenda |
| Ajouter sans droit | web | inscription | **Refus** | EF-3.5-4 |

### 3.6 — Vue chronologique et filtres (date, titre, service, intervenant, actes)

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Lire la chronologie, déplier un élément | web | intervenant | Ordre, « Note tardive » | EF-3.6-1 |
| Filtrer par rubrique, par texte; effacer | web | intervenant | Un élément; « Aucun élément… » | EF-3.6-2; sc:chronologie-du-dossier |
| Filtrer par acte et par service | web | intervenant | « Soins infirmiers — Réalisé » | EF-3.6-3 |
| Période inversée | web | intervenant | **Refus** `aria-invalid` | EF-3.6-4 |
| **Filtrer par intervenant (auteur)** | web `/usagers/{sante}/chronologie` | intervenant | Le seul élément de guichet.roy | **NOUVEAU AZ-3.6-1** |

### 3.7 — Pièces jointes selon les droits et la conservation

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Joindre un PDF, télécharger, retirer avec motif; format refusé | web | intervenant | Pièce listée, puis retirée | EF-3.7-1 à 3; sc:pieces-jointes |
| Verdict antivirus (sain, infecté, non analysé) | web | intervenant | Refus du fichier infecté | EF-3.7-5; sc:analyse-antivirus |
| Lire sans pouvoir joindre | web | pilote | **Refus** | EF-3.7-4 |
| Durées de conservation par catégorie | web `/conservation` | administration | Règle consignée | sc:conservation; EF-3.8-5 |

### 3.8 — Export complet du dossier

| Action | Surface | Compte | Résultat attendu | Couverture |
|---|---|---|---|---|
| Exporter en archive, en FHIR R4 (empreinte) | web | pilote | Fichier et empreinte | EF-3.8-1, EF-3.8-2; sc:export-du-dossier |
| Export refusé en clair | web | pilote | **Refus** dit | EF-3.8-3 |
| Exporter sans droit | web | intervenant | **Refus** : bouton absent | EF-3.8-4 |
| Archiver sans réglages | web | administration | **Refus** | EF-3.8-5 |

---

## Section 4 — Documentation clinique

| Critère | Actions inventoriées (surface web sauf mention) | Couverture |
|---|---|---|
| 4.1 — Documentation selon le rôle et le champ d'exercice | Définir une règle de consignation (formulaire retiré refusé); natures de note permises; aucune permise; règle par champ d'exercice au dossier de santé; administration de médicament (dose exigée, non donnée, correction par addendum); refus d'accès aux règles | EF-4.1-1 à 6; sc:consignation-par-champ-d-exercice; sc:consignation-du-dossier-de-sante |
| 4.2 — Plans PTI, PI, PII, PSI | Lire versions; ouvrir (partenaire hors établissement refusé au PTI); réviser (atteint, cessé); lien demande ↔ plan; importer et activer un gabarit; partenaire au plan; remettre le plan à l'usager (PDF, langue); refus au pilotage | EF-4.2-1 à 8; sc:plans-d-intervention; sc:gabarits-de-plan; sc:plans-partages; sc:onglet-plans |
| 4.3 — Formulaires configurables | Sections et validation croisée; calcul; champ conditionnel; finaliser (refus de la validation); conception refusée à l'usager; créer un brouillon (code normalisé, doublon refusé); question tirée d'un référentiel | EF-4.3-1 à 4; sc:formulaires-enrichis; sc:formulaires-de-creation; ex:transverses (DYN-07) |
| 4.4 — Préremplissage avec provenance | Champ prérempli avec sa source; fiche relue; import RSIPA (aperçu, ambiguë tranchée, versement); format décrit | EF-4.4-1 à 4; sc:imports-rsipa |
| 4.5 — Brouillon, reprise, prévention de la perte | Brouillon de note repris après rechargement; boîte « Quitter sans perdre »; saisies en cours de formulaire; mes brouillons à terminer | EF-4.5-1 à 3; sc:notes-progressives; mobile : Maestro `02-brouillon-repris` (non joué ici); EF-4.5-4 (NA, appareil réel) |
| 4.6 — Notes tardives, addendas, corrections | Note tardive signalée; addenda; rectifier (motif) sans masquer l'original | EF-4.6-1 à 3 |
| 4.7 — Correction : auteur, date, motif | Corriger une fiche de formulaire (motif exigé); motif facultatif selon la règle | EF-4.7-1 à 3 |
| 4.8 — Signature, approbation, cosignature | Signer (identité confirmée); cosigner; refuser motivé; publier une règle; vérifier le sceau; signature personnelle VinaSign; circuit par type | EF-4.8-1 à 7; sc:signatures; sc:circuit-de-signatures; sc:signature-personnelle-vinasign |
| 4.9 — Outils selon profession, rôle, service, programme, territoire, contexte | Types de plan non proposés et leur raison; ciblage (code inconnu refusé); gabarits de notes et formulaires selon le contexte | EF-4.9-1 à 4 |
| 4.10 — Créer, modifier, tester, publier, versionner, retirer | Essai en bac à sable; retrait daté d'une version; gabarit de note défini puis retiré; **provenance d'un instrument sous licence : publication refusée tant que le droit d'usage n'est pas confirmé, droit confirmé puis retiré** | EF-4.10-1 à 3; **NOUVEAU AZ-4.10-1** |
| 4.11 — Évolution des plans dans le temps | Lire une version antérieure; comparer deux versions (ajouts, modifications, cessations, motif) | EF-4.11-1 à 3 |

### 4.10 — détail du cas nouveau

| Cas | Compte | Données | Étapes | Résultat attendu |
|---|---|---|---|---|
| AZ-4.10-1 | pilote | `questionnaire`, `source` | `/questionnaires`, ouvrir « Essoufflement quotidien »; « Provenance et droits d'usage » : régime « Sous licence », détenteur; « Enregistrer la provenance »; « Confirmer le droit d'usage »; « Retirer le droit d'usage » | La publication est dite refusée tant que le droit d'usage n'est pas confirmé; puis « Droit d'usage confirmé par pilote.clinique »; retiré, le refus revient |

---

## Section 5 — Planification, horaires, tâches, charges, continuité

| Critère | Actions inventoriées | Couverture |
|---|---|---|
| 5.1 — Horaires, disponibilités, absences, pauses, quarts, secteurs, ports d'attache | Lire sa semaine (absence partielle, port d'attache); déclarer une absence, chevauchement refusé, annuler motivé; nouvelle version datée (rétroactivité refusée), quart de nuit, exception; disponibilités de l'équipe; **retirer un quart d'une version en saisie**; accès refusé à l'usager | EF-5.1-1 à 4; sc:horaires-et-disponibilites; sc:horaires-charges-et-routes; **NOUVEAU AZ-5.1-1** |
| 5.2 — Planifier des interventions uniques ou récurrentes | Série hebdomadaire; date passée refusée; lieu proposé d'après le milieu de vie, remplacé à la main; intervenante sans « Planifier » | EF-5.2-1 à 5; sc:agenda-et-planification (CE-575-08 et 09) |
| 5.3 — Conflits, indisponibilités, qualifications | Compétence manquante bloque; hors disponibilité exige un motif; aucun intervenant choisi refusé; reconnaître puis retirer une compétence; intervention à deux | EF-5.3-1 à 3; sc:planification-et-agenda |
| 5.4 — Changements de situation (ADT) | Suspendre les services d'une hospitalisation; écarter (motif exigé); annulation par la source; banc HL7 🐳; accès refusé | EF-5.4-1 à 7; sc:interfaces |
| 5.5 — Transférer ou réassigner intervention, tâche, rendez-vous | Remplacer avec motif d'acceptation; réassigner une tâche (motif exigé); réassigner une demande (voir AZ-2.2-2); accès refusé | EF-5.5-1 à 3; **AZ-2.2-2** |
| 5.6 — Suivre planifiées, réalisées, partielles, refusées, reportées, annulées, non assignées | Décompte par état; filtre par état et par intervenant; période inversée refusée; **filtrer la file des tâches par état** | EF-5.6-1 à 4; sc:suivi-des-interventions; **NOUVEAU AZ-5.6-1** |
| 5.7 — Tâche ponctuelle, échéance, réalisation | Ouvrir une tâche (échéance exigée); terminer (constat, durée bornée); historique | EF-5.7-1 à 4; sc:formulaires-de-creation |
| 5.8 — Agenda multi-modes | Lire sa semaine, ouvrir une visite, vue jour; agenda d'équipe; déplacer puis annuler motivé | EF-5.8-1 à 3; sc:agenda-et-planification |
| 5.9 — Charge de travail | Planifié contre réalisé; filtre par type d'activité; période inversée refusée; accès refusé | EF-5.9-1 à 4; sc:charges |
| 5.10 — Charges de cas (programme, territoire, paramètres) | Lire cibles et charges; attribuer un pivot (second refusé); terminer une attribution motivée; **filtrer la charge de cas par programme et territoire**; accès refusé | EF-5.10-1 à 4; sc:charges; **NOUVEAU AZ-5.10-1** |
| 5.11 — Suspendre, annuler, reporter, reprendre les services | Suspendre (motif, date non passée); reprise antérieure refusée; reprise notée; annuler ou déplacer une occurrence (voir 5.8) | EF-5.11-1, 2; EF-5.8-3; sc:continuite |
| 5.12 — Transfert en bloc | Même intervenant refusé; aperçu; transfert avec motif | EF-5.12-1 à 3; sc:continuite |

### Détail des cas nouveaux de la section 5

| Cas | Compte | Étapes | Résultat attendu |
|---|---|---|---|
| AZ-5.1-1 | pilote | `/horaires`, inf.tremblay : « Nouvelle version », ajouter un quart, puis « Retirer le quart 2 » | Le quart retiré quitte la saisie; le premier reste; rien n'est enregistré tant qu'on n'enregistre pas |
| AZ-5.6-1 | intervenant | `/taches` (tâche ponctuelle à faire) : « Filtrer par état » | La file ne garde que l'état choisi; la requête porte le filtre |
| AZ-5.10-1 | pilote | `/charges-de-cas` : « Filtrer la charge de cas » par territoire puis programme | Les charges relues pour le filtre; la requête porte le territoire et le programme |

---

## Section 6 — Routes et terrain

| Critère | Actions inventoriées | Couverture |
|---|---|---|
| 6.1 — Générer et optimiser les routes | Lire « aucun plan »; optimiser; non affectées nommées avec leur raison; moteurs réels 🐳; accès refusé | EF-6.1-1 à 5; sc:routes |
| 6.2 — Modifier, verrouiller, relancer | Monter inactif en tête; descendre; verrouiller puis relancer; ordre refusé (fenêtre dépassée); **déplacer une visite vers la route d'un autre intervenant** | EF-6.2-1 à 4; sc:routes; **NOUVEAU AZ-6.2-1** |
| 6.3 — Carte, séquence, distances, temps | Carte nommée; tableau trajet/distance; téléphone sans débordement; fond auto-hébergé 🐳 | EF-6.3-1 à 4; sc:carte-des-routes; sc:horaires-charges-et-routes (CE-576-07 à 10) |
| 6.4 — Transmettre horaire, route, renseignements | Agenda et panneau de la visite (consigne); « Mon horaire »; 📱 « Ma tournée », fiche de l'usager (consigne, adresse, plan); 📱 **fiche d'un usager sans consigne ni plan : dite telle** | EF-6.4-1 à 4; **NOUVEAU AZ-6.4-1 📱** |
| 6.5 — Réaffectation rapide | Appliquer aux assignations (motif exigé), avis lus; relancer motivé; avis poussé (appareil réel) | EF-6.5-1 à 4; sc:routes; sc:notifications-poussees |
| 6.6 — Route planifiée, exécutée, motifs d'écart | Route exécutée; motiver un écart; sans plan, pas de comparaison | EF-6.6-1 à 4; sc:routes |
| 6.7 — Interventions impossibles, non assignées, chevauchements | Relever les anomalies; avis de la veille; accès refusé | EF-6.7-1 à 3; sc:routes |
| 6.8 — Hors ligne sécurisé : consulter, documenter, confirmer | 📱 bandeau hors ligne, fiche lue sans réseau, note en file; formulaire obligatoire refusé sans réponse; 📱 **service « non réalisé » : motif et précision exigés avant la mise en file** | EF-6.8-1 à 3; mob:etats-des-ecrans-mobiles (TO-01 à 03); **NOUVEAU AZ-6.8-1 📱** |
| 6.9 — Synchronisation automatique, conflits, sans perte | Réconcilier (appliquer, refus si changé, écarter motivé); 📱 retour du réseau : la file part seule; 📱 **saisie refusée par le serveur : dite « Refusée » dans « Mes saisies », sans perte des autres** | EF-6.9-1 à 5; sc:reconciliation-de-saisie; **NOUVEAU AZ-6.9-1 📱** |

### Détail des cas nouveaux de la section 6

| Cas | Compte | Étapes | Résultat attendu |
|---|---|---|---|
| AZ-6.2-1 | pilote | `/routes`, plan optimisé : « Déplacer la visite 1 vers… » la route d'un autre intervenant | Nouvelle version « Modification à la main »; la visite quitte la route d'origine |
| AZ-6.4-1 📱 | intervenant (inf.roy) | Se connecter; ouvrir la fiche de Gagnon, Paul | « Aucune consigne de sécurité en vigueur. », « Aucun plan en vigueur. », adresse lue |
| AZ-6.8-1 📱 | intervenant (inf.roy) | Réseau coupé; fiche de Tremblay, Louise; statut « Non réalisé », motif exigeant une précision; mettre en file sans précision, puis avec | **Refus** sur l'appareil, rien en file; puis « Saisie gardée sur l'appareil » |
| AZ-6.9-1 📱 | intervenant (inf.roy) | Note en file hors ligne; le serveur la refusera; rétablir le réseau | La file part seule; « Mes saisies » dit la note « Refusée » |

---

## Cas nouveaux — table de pilotage

Chaque ligne ci-dessous a son entrée dans `../donnees/parcours-a-z-sections-01-a-06.json`; l'essai de cohérence de
`parcours-a-z-01-a-06.spec.ts` le vérifie dans les deux sens.

| Cas | Critère | Surface | Compte | Résultat attendu (résumé) |
|---|---|---|---|---|
| AZ-1.2-1 | 1.2 | web | administration | Libellé de valeur modifié; vide, rien ne part |
| AZ-1.2-2 | 1.2 | web | administration | Valeur montée d'un rang |
| AZ-2.1-1 | 2.1 | web | intervenant | Filtre « Nouvelles » |
| AZ-2.2-1 | 2.2 | web | intervenant | Fermer (motif exigé), rouvrir |
| AZ-2.2-2 | 2.2 | web | intervenant | Réassigner (motif exigé), rendre à l'équipe |
| AZ-2.2-3 | 2.2 | web | intervenant | Échéance reportée (motif exigé), demande complète |
| AZ-2.2-4 | 2.2 | web | intervenant | Suspendre, « En attente (1) », reprendre |
| AZ-2.2-5 | 2.2 | web | intervenant | Annuler une saisie en double (motif exigé) |
| AZ-2.4-1 | 2.4 | web | intervenant | Retirer une orientation (motif exigé) |
| AZ-2.5-1 | 2.5 | web | intervenant, pilote | Inscrire en liste depuis la demande; doublon refusé |
| AZ-3.2-1 | 3.2 | web | intervenant | Personne-ressource et identifiant source ajoutés |
| AZ-3.2-2 | 3.2 | web | intervenant | Personne-ressource retirée |
| AZ-3.3-1 | 3.3 | web | intervenant | Recherche par NAM |
| AZ-3.3-2 | 3.3 | web | intervenant | Recherche par prénom et date de naissance |
| AZ-3.3-3 | 3.3 | web | intervenant | Recherche par identifiant source |
| AZ-3.6-1 | 3.6 | web | intervenant | Chronologie filtrée par auteur |
| AZ-4.10-1 | 4.10 | web | pilote | Droit d'usage d'un instrument sous licence |
| AZ-5.1-1 | 5.1 | web | pilote | Quart retiré d'une version en saisie |
| AZ-5.6-1 | 5.6 | web | intervenant | Tâches filtrées par état |
| AZ-5.10-1 | 5.10 | web | pilote | Charge de cas filtrée |
| AZ-6.2-1 | 6.2 | web | pilote | Visite déplacée vers une autre route |
| AZ-6.4-1 | 6.4 | 📱 | intervenant | Fiche sans consigne ni plan |
| AZ-6.8-1 | 6.8 | 📱 | intervenant | Non réalisé : précision exigée hors ligne |
| AZ-6.9-1 | 6.9 | 📱 | intervenant | Saisie refusée dite, sans perte |

---

## BDD manquants

Recensement des fichiers de cas d'essai `telesoin-api/*/src/bdd/cas-d-essai/*.md` (convention ADR-0035,
`SCENARIOS-BDD.md`) qui citent chaque critère. Aucun ne cite : **1.1, 1.3, 3.3, 4.3, 4.10, 4.11, 5.1**.

| Critère | Comportement du back-end sans scénario Cucumber | Objet | Suite donnée |
|---|---|---|---|
| 5.1 | Disponibilité effective d'un jour : quarts de l'horaire type, absence qui couvre tout ou partie, exception « jour non travaillé »; absence dont la fin précède le début refusée | `domain.horaire` (`CalculDeDisponibilite`, `Absence`, `HoraireType`) | **Ajouté** : US-425, CE-01 à CE-10 |
| 3.3 | Critères de recherche : au moins un critère, normalisation (NAM, numéro de dossier) | `domain.usager.CriteresDeRecherche` | **Ajouté** : US-402, CE-01 à CE-08 |
| 4.11 | Comparaison de deux versions d'un plan : ajouts, modifications, cessations et leur motif | `domain.plan.ComparaisonDeVersions` | Reste à écrire (l'écran l'éprouve : EF-4.11-1 à 3) |
| 1.3 | Surcharge d'un paramètre localisable : valeur de l'unité, du territoire, héritée de l'établissement | `domain.organisation.SurchargeDeParametre` | Reste à écrire |
| 4.3 | Validations croisées et calculs d'un formulaire enrichi (`somme(…) <= 30`, condition d'affichage) | `domain.questionnaire` | Reste à écrire |
| 4.10 | Cycle de publication d'un questionnaire : publier, versionner, retirer sans altérer les fiches remplies; publication refusée sans droit d'usage | `domain.questionnaire` | Reste à écrire |
| 1.1 | Langue française des refus : couverte indirectement par `refus-dans-la-langue-choisie.feature` (infrastructure) | — | Rien à ajouter |

### BDD ajoutés (module `telesoin-domain`, lanceur `ScenariosDuDomaineBddTest`)

| Critère | Cas d'essai (écrits d'abord) | Fonctionnalité | Étapes |
|---|---|---|---|
| 5.1 | `src/bdd/cas-d-essai/US-425-horaires-disponibilites-et-absences.md` | `bdd/domaine/horaire/horaires-disponibilites-et-absences.feature` (10 scénarios) | `domain.bdd.horaire.EtapesDesHorairesEtDisponibilites` |
| 3.3 | `src/bdd/cas-d-essai/US-402-criteres-de-recherche-d-un-usager.md` | `bdd/domaine/usager/criteres-de-recherche-d-un-usager.feature` (8 scénarios) | `domain.bdd.usager.EtapesDesCriteresDeRecherche` |

## Écarts

Fonctions exigées par le texte des critères 1.1 à 6.9 et **absentes** de la solution (rien n'est inventé pour les
simuler; chaque écart reprend la colonne « Reste » de la matrice quand elle le nomme) :

| Critère | Ce qui manque | Source |
|---|---|---|
| 1.1 | Export PDF du guide d'usage (non livré; à prévoir seulement si l'organisme l'exige) | Matrice, EF-1.1-4 |
| 1.3 / 2.1 | Limitation de l'**accès** au dossier et filtre de la file par **territoire de rattachement de l'usager** au-delà de l'équipe (attend QR-06) | Matrice |
| 6.6 | **Tracé** de la route exécutée : seules les heures et l'ordre réels sont connus, aucune position n'est recueillie (choix de vie privée à trancher) | Matrice |
| 6.4 | Carte **hors ligne** sur l'appareil (tuiles gardées sur l'appareil) : non fait | Matrice |

Les autres « restes » des critères 🟡 sont **externes** (systèmes réels de l'organisme, hébergement au Canada,
appareil réel, décisions de l'organisme) et non des fonctions absentes; ils figurent comme cas non applicables dans
`cas-sections-01-a-04.md` et `cas-sections-05-a-06.md`.

## Synthèse

Compte des lignes d'action des tableaux ci-dessus (sections 4 à 6 : une action par élément séparé d'un
point-virgule). « Non couvertes » : cas non applicables déjà déclarés dans les campagnes 1-4 et 5-6, tous externes
(systèmes réels de l'organisme, appareil réel, hébergement au Canada) ou absents (voir « Écarts »).

| Section | Actions inventoriées | Déjà couvertes | Nouvelles (AZ) | Non couvertes (motif) |
|---|---:|---:|---:|---|
| 1 | 21 | 17 | 2 | 2 — export PDF du guide (non livré); accès par territoire (QR-06) |
| 2 | 40 | 31 | 8 | 1 — dépôt TSI1 vers I-CLSC réel (QR-24) |
| 3 | 42 | 35 | 6 | 1 — index régional et I-CLSC réels (QR-24) |
| 4 | 51 | 49 | 1 | 1 — brouillon chiffré sur appareil réel (EF-4.5-4) |
| 5 | 51 | 47 | 3 | 1 — systèmes sources réels de l'organisme (EF-5.4-5) |
| 6 | 39 | 29 | 4 (dont 3 📱) | 6 — EF-6.1-5, 6.3-4, 6.4-4, 6.5-4, 6.8-3, 6.9-5 (appareil réel, hébergement au Canada, service cartographique) |
| **Total** | **244** | **208** | **24** | **12** |
