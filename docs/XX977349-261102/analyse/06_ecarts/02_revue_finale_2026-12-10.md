# Revue finale de conformité fonctionnelle — 2026-12-10

> Chaque critère de la Partie A du Devis ([matrice 10](../01_analyse/10_exigences_du_devis.md)) relu contre le **code
> livré et ses essais**, pas contre la matrice : cas d'utilisation, adresse REST, écran qui l'appelle, essai
> automatisé. Les attentes externes (§ 3 de [05_stories_restantes](../03_roadmap_stories/05_stories_restantes.md))
> ne comptent pas comme écarts.

## Bilan

| Verdict | Sections 1 à 6 | Sections 7 à 12 | Total |
|---|---:|---:|---:|
| ✅ implémenté | 43 | 15 | **58** |
| ⚠️ partiel | 3 | 5 | **8** |
| ❌ absent | 0 | 0 | **0** |
| ⛔ externe seulement | 3 | 0 | **3** |

Le résultat n'est donc **pas encore 100 %** : les huit partiels deviennent les stories US-613 à US-620
([05_stories_restantes](../03_roadmap_stories/05_stories_restantes.md) § 2).

> **Mise à jour du 2026-12-14 (US-652)** : les huit partiels sont comblés par US-613 à US-620 (1.3, 4.4, 4.10, 9.1, 8.6, 11.2, 11.1, 8.1). À la matrice, seul **7.6** reste 🟡, pour la signature de l'usager dans l'application mobile (US-626) et l'essai de l'écran de confirmation avec preuve sur appareil.

## Écarts et stories

| Critère | Écart vérifié | Story |
|---|---|---|
| 1.3 | Seuls 4 paramètres se règlent par territoire ou unité (charge de cas cible, 3 règles de travail) — **comblé le 2026-12-11** : délais cibles de prise en charge, tolérance d'écart de route, sévérité des conflits, seuil de note tardive et conservation hors ligne déclarés localisables et lus au lieu de l'objet (ADR-0214) | US-613 ✅ |
| 4.4 | Le préremplissage ne fournit que 3 champs de la fiche (naissance, nom, téléphone) — **comblé le 2026-12-11** : prénom, NAM, langue, lieu de prestation, adresses, personnes-ressources, milieu de vie, plan en vigueur, dernière note (ADR-0217) | US-614 ✅ |
| 4.10 | Les gabarits de note n'ont ni essai ni retrait daté et motivé (simple drapeau `actif`) | US-615 ✅ 2026-12-11 (ADR-0219) |
| 9.1 | La conciliation compte tout service rendu de l'usager le même jour, même fait par le CLSC (`FaitsDeFacturationJdbc`) | US-616 — ✅ corrigé le 2026-12-11 (ADR-0216 : seul le réalisé du prestataire, sous son mandat, concorde; écart `REALISE_HORS_MANDAT`) |
| 8.6 | Le partenaire n'est avisé que d'un retrait, d'une fin de mandat ou d'un message | US-617 — ✅ 2026-12-11 (ADR-0218) |
| 11.2 | Le détail d'un indicateur n'existe que pour 2 rapports sur 8, et pas pour les tuiles | US-618 — ✅ 2026-12-11 (ADR-0220) |
| 11.1 | L'extraction pseudonymisée SAD ne couvre que demandes, occurrences et services rendus | US-619 — ✅ 2026-12-11 (ADR-0222, Liquibase 266 : plans, évaluations, notes, orientations, mandats et heures autorisées en vues analytiques pseudonymisées) |
| 8.1, 7.1, 4.6 | Un seul responsable de partenaire éditable à l'écran; la confirmation mobile n'envoie ni lieu, ni service, ni tâches; une fiche d'une version retirée ne se corrige que par l'API — **comblé le 2026-12-11** : plusieurs responsables ajoutés, modifiés et retirés à l'écran; confirmation mobile avec service, lieu et tâches (en ligne et hors ligne); correction à l'écran d'une fiche d'une version retirée, qui garde sa version | US-620 ✅ |

## Matrice à réaligner sur le code

- 1.3 : la limitation de l'accès par territoire est livrée (US-600). **Corrigé le 2026-12-14** : la matrice cite US-600 (ADR-0197) et US-613 (ADR-0214), sans plus dire l'accès territorial « pas fait ».
- 3.8 : `DocumentPdfA` et la validation veraPDF existent; retirer « non PDF/A ».
- 4.2 : `GabaritsDePlanSurPostgresTest` est exécuté et vert.
- 12.2 : les demandes ont aussi leur cycle de vie (`CycleDeVieDesDemandes`).
- 8.1, 11.1, 11.2 : à repasser 🟡 jusqu'aux stories ci-dessus — toutes livrées le 2026-12-11 (8.1 : US-620; 11.1 : US-619, ADR-0222; 11.2 : US-618, ADR-0220).

**Fait le 2026-12-11 (US-620)** : la matrice [10_exigences_du_devis](../01_analyse/10_exigences_du_devis.md) est réalignée sur ces points; 8.1 y reste ✅, comblé par US-620; 11.1 et 11.2 y sont ✅ depuis US-619 et US-618.
- 3.7, 3.8, 4.1, 4.2, 4.5, 4.8, 4.9, 6.x, 8.2 à 8.5 : logiciel complet, reste externe seulement — ✅ avec mention ⛔.

---

## Détail, sections 1 à 6


Date : 2026-12-10 · commit `9b80fe03` (develop) · revue en lecture seule.

Méthode : chaque critère relu en entier, puis vérifié dans le code (cas d'utilisation, contrôleur, écran
routé dans `app.routes.ts` ou écran mobile, essai). Contrôles transverses :
- **Adresses branchées à un vrai écran** : variante de `verifier-adresses.mjs` qui ne compte **ni les e2e ni
  les `*.spec.ts`/`*.test.ts`** (`scratchpad/ecrans-seuls.mjs`) : 17 adresses sur 722 ne sont appelées que par
  des essais. Aucune ne relève des sections 1 à 6 (données/soutien/échanges/objets connectés) ; les 4 adresses
  RSIPA signalées sont un faux positif (base `'/api/registre-usagers/rsipa'` en constante dans
  `registre/service-imports-rsipa.ts:104`).
- **Essais exécutés** : rapports surefire du jour (application 219, bootstrap 282, domaine 264, infrastructure
  205 classes) : **aucun échec ni erreur**. `GabaritsDePlanSurPostgresTest` : 6 essais, 0 échec (10 déc. 11:24).
- **e2e par critère** : `telesoin-ui/e2e/exigences/fonctionnelles/sections-01-a-04.spec.ts` et
  `sections-05-a-06.spec.ts` (cas EF-x.y-n pour **chaque** critère 1.1 à 6.9) ; campagne OVH
  `e2e/ovh/section-01..06.spec.ts` : tout ✅ sauf OVH-2.6-1 et OVH-5.4-1 (⛔), OVH-6.1-2 (palier sans carto).
- **BDD** : 195 `.feature` sous `src/bdd` des quatre modules.

Abréviations : `D/` domaine, `A/` application, `W/` = `telesoin-infrastructure/.../infrastructure/web/`,
`UI/` = `telesoin-ui/src/app/fonctionnalites/`, `M/` = `telesoin-mobile/src/`.

| No | Verdict | Preuve vérifiée | Écart précis (story candidate) |
|---|---|---|---|
| 1.1 | ✅ | UI et mobile en français ; aide par module `GET /api/aide` ; `ModeDEmploiCouvreLaNavigationTest` (bootstrap) ; EF-1.1-1..3 | — |
| 1.2 | ✅ | Libellés : `A/libelle/GererLesLibellesDeLInterface.java`, écran `/libelles-de-l-interface` ; listes `/referentiels` ; règles `/cycles-de-vie`, `/protocoles` ; formulaires `/questionnaires` ; paramètres `/parametres` ; EF-1.2-1..7 | — (la mention « textes restés en français » de la matrice relève de l'anglais, pas de 1.2) |
| 1.3 | ✅ (⚠️ au 2026-12-10, comblé par US-613 le 2026-12-11) | `D/organisation/ParametresLocaux.java`, `A/organisation/GererLesParametresLocaux.java`, `A/organisation/ParametresDesLieux.java`, écran `/parametres-locaux` ; **9 paramètres** déclarés localisables dans `ConfigurationModules.java` : charge de cas cible, 3 règles de travail, et depuis US-613 (ADR-0214) sévérité des conflits, tolérance d'écart de route, conservation hors ligne du paquet de tournée, délais cibles de prise en charge, seuil de note tardive — lus au lieu de l'objet (équipe → unité, intervenante → port d'attache, usager → territoire) ; accès au dossier limité au territoire, réglable (US-600, ADR-0197) ; essais `ParametresAuLieuTest`, `LecteursDesParametresParLieuTest`, BDD US-613 CE-01 à CE-08 ; EF-1.3-1..2 | — (contradiction de la matrice sur l'accès territorial corrigée : US-600 y est cité comme livré) |
| 2.1 | ✅ | `D/demande/CategorieDeFile.java:10-22` (ouvertes, nouvelles, urgentes, incomplètes, assignées, en attente, échues) ; `GET /api/demandes`, `/compteurs` (`W/DemandesController.java:82,93`) ; écran `/demandes` ; EF-2.1-1..2 | Facultatif : filtre par territoire (hors texte du critère). |
| 2.2 | ✅ | `D/demande/CycleDeVieDesDemandes.java:39-48` (prendre en charge, suspendre, reprendre, refuser, fermer, rouvrir, motif exigé) ; `W/DemandesController.java:110,116,122` (transitions, assignation/réassignation, priorité) ; UI `demandes/demande.ts` (spec l.277-305) ; EF-2.2-1..4 | — |
| 2.3 | ✅ | `D/demande/JalonsDeLaDemande.java`, `D/rapport/StatistiquesDeDelais.java`, `POST …/premiere-intervention` (`W/DemandesController.java:140`) ; rapport `delais_des_demandes` ; EF-2.3-1,2,4 | — |
| 2.4 | ✅ | `D/demande/OrientationDeDemande.java`, `A/demande/OrienterLesDemandes.java`, `A/partenaire/PortailDuPartenaire.java` ; `W/DemandesController.java:147-175` (orienter, répondre, commenter) ; écrans `/demandes/orientations`, `/portail-partenaire` ; EF-2.4-1..3 | — |
| 2.5 | ✅ | `D/demande/InscriptionEnListeDAttente.java:93-144` (inscrire, changerDePriorite motivé, sortir, délai) ; `W/DemandesController.java:181-208` (+ historique) ; écran `/listes-d-attente` ; EF-2.5-1..3,5 | — |
| 2.6 | ⛔ externe | Logiciel livré : `A/interfacage/TransmettreAICLSC.java` (HL7/MLLP + repli SFTP), écrans `/interfaces`, `/faits-iclsc` ; EF-2.6-1 ; OVH-2.6-1 ⛔ | ⛔ E-02 / QR-24 : profil HL7 réel I-CLSC et point MLLP Mirth de l'organisme. |
| 2.7 | ✅ | `A/planification/TransfererLaCharge.java`, `ProposerLaContinuite`, `RemplacerUnIntervenant` ; écran `/continuite` ; BDD `points-d-entree-de-la-continuite.feature`, `…seuil-par-type-d-absence.feature` ; EF-2.7-1,2,4 | — |
| 3.1 | ⛔ externe | Logiciel livré : `D/usager/AnnuaireDossierClinique.java`, `D/usager/RapprochementUsager.java`, `A/interfacage/RecevoirDICLSC.java`, `SynchroniserAvecLIndexPatient`, `A/usager/GererLesDoublonsDUsagers.java`, écran `/doublons-d-usagers` ; EF-3.1-1..6 | ⛔ E-01 / QR-24 : essai contre l'index patient maître régional et I-CLSC réels. |
| 3.2 | ✅ | `D/usager/FicheUsager.java`, `A/usager/GererLaFicheUsager.java` ; écran `/usagers/:id/fiche` (identifiants sources, adresses, personnes-ressources, langue, préférences, allergies, problèmes) ; EF-3.2-1..3,5..7 | — |
| 3.3 | ✅ | `D/usager/CriteresDeRecherche.java:21-24` (nom, prénom, naissance, NAM, n° dossier, adresse, identifiant source) ; `A/usager/RechercherDesUsagers.java` ; écran `/registre-usagers` (`registre.ts:129`) ; EF-3.3-1..3 | — |
| 3.4 | ✅ | Versions de fiche en ajout seul, `GET …/fiche/historique`, historique unifié `/usagers/:id/historique` ; EF-3.4-1..3 | — |
| 3.5 | ✅ | `D/usager/ConsigneDeSecurite.java`, bandeau `partage/bandeau-consignes.ts`, consignes à l'agenda et dans `M/ecrans/MaTournee.tsx` ; EF-3.5-1..4 | — |
| 3.6 | ✅ | `A/chronologie/ConsulterLeDossierChronologique.java`, écran `/usagers/:id/chronologie` (filtres période, auteur, équipe, texte, service, acte) ; EF-3.6-1..4 | Mineur : le filtre « acte » ne vise que les services rendus (une note ne porte pas d'acte). |
| 3.7 | ✅ | `A/piecejointe/JoindreAuDossier.java` (catégories, formats, droits, chiffrement, antivirus ClamAV, conservation par catégorie) ; section « Pièces jointes » ; EF-3.7-1..5 | ⛔ compte Azure Blob réel (QR-19) et antivirus retenu (D-11) ; durées par catégorie (Q-16.19). |
| 3.8 | ✅ | `A/chronologie/ExporterLeDossier.java` (pièces jointes comprises), `D/chronologie/FormatDuDossierExporte.java` (ARCHIVE ZIP avec PDF/A, FHIR_R4), `W/ExportDuDossierController.java`, `infrastructure/pdf/DocumentPdfA.java` (veraPDF en essai) ; EF-3.8-1..5 | ⛔ confirmation du format d'archivage et du destinataire par l'organisme (question 3.8). Corriger la matrice : elle dit encore « non PDF/A » dans sa preuve. |
| 4.1 | ✅ | `A/intervention/DocumenterUneIntervention.java`, `D/exercice/RegleDeConsignation.java`, écran `/regles-de-consignation` ; BDD US-421 ; EF-4.1-1..3,5,6 | ⛔ décision de l'établissement sur le partage des champs d'exercice (D-02), aucun code. |
| 4.2 | ✅ | `D/plan/PlanDIntervention.java`, `A/plan/RedigerLesPlansDIntervention.java`, `A/plan/AdministrerLesGabaritsDePlan.java`, écran `/plans-d-intervention` ; `GabaritsDePlanSurPostgresTest` **exécuté : 6/6 verts** ; EF-4.2-1..8 | ⛔ conformité des gabarits PTI/PII/PSI aux formats normés à confirmer. La matrice est périmée (« écrits, non exécutés »). |
| 4.3 | ✅ | `D/questionnaire/EvaluateurDeFormulaire.java`, `D/questionnaire/expression/` ; vecteurs partagés serveur/navigateur/mobile ; EF-4.3-1..3 | — |
| 4.4 | ✅ (US-614, 2026-12-11) | `A/questionnaire/CatalogueDesSourcesDuDossier.java` + 8 familles : `SourcesDeLaFicheUsager` (naissance, nom, **prénom, NAM**, téléphone), **`SourcesDeLaFicheSad`** (langue, lieu de prestation, adresses, personnes-ressources), **`SourcesDuMilieuDeVie`** (milieu et adresse en vigueur, port `MilieuxDeVieEnVigueur`), **`A/plan/SourcesDuPlanEnVigueur`** (problématiques et objectifs actifs, `D/plan/PlanEnVigueur`), **`A/intervention/SourcesDeLaDerniereNote`** (résumé et jour, `D/intervention/DerniereNote`), `SourcesDuDossierDeSante`, `SourcesDesMesures`, `SourcesDuRsipa` ; provenance conservée ; plan et note muets sans permission de consulter ou hors portée d'équipe ; ADR-0217 ; BDD US-614 CE-01..08, `PreremplissageEnrichiSurPostgresTest` ; EF-4.4-1..4 | ~~Story : « Étendre le catalogue des sources de préremplissage »~~ — fait par US-614 (12 sources de plus). |
| 4.5 | ✅ | `D/questionnaire/SaisieEnCours.java`, `A/questionnaire/SaisirUnFormulaire.java`, `D/intervention/BrouillonDeNote.java`, garde `noyau/saisies-protegees.ts` ; coffre mobile ; EF-4.5-1..3 | ⛔ démonstration sur appareil réel (E-21). |
| 4.6 | ✅ | `D/intervention/NoteIntervention.java` (rectifier), `D/intervention/AddendaDeNote.java`, `RemplirUnFormulaire.corriger` ; UI `dossier-usager/formulaires-cliniques.ts:224-251` ; EF-4.6-1..3 | Mineur : la fiche d'une version retirée ne se corrige que par l'API (`formulaires-cliniques.ts:550`), pas à l'écran. **Comblé le 2026-12-11 (US-620)** : l'écran lit la version de la fiche (`GET /api/formulaires/usagers/{usager}/fiches/{fiche}/version`) et la correction garde la version d'origine (BDD US-421 CE-45, CE-46; Karma `formulaires-cliniques.spec.ts`). |
| 4.7 | ✅ | `RegleDeConsignation.motifDeCorrectionExige`, `fiche_correction` (auteur, date, motif) ; EF-4.7-1..3 | — |
| 4.8 | ✅ | `A/signature/ConfigurerLesSignatures.java`, `D/signature/DossierDeSignature.java` ; `W/SignaturesController.java:103-156` (signature, cosignature, approbation, refus, règles, file) ; écrans `/signatures`, `/signatures/regles` ; EF-4.8-1..7 | Addenda Q8 : authentification forte suffit. ⛔ validation par l'organisme du circuit (une personne une fois). |
| 4.9 | ✅ | `D/questionnaire/Applicabilite.java` (profession, rôle, service, programme, territoire, contexte), `D/plan/CiblageDuTypeDePlan.java`, gabarits de note ciblés (`W/NotesProgressivesController.java:136`) ; EF-4.9-1..4 | ⛔ validation : profession tirée du profil déclaré. |
| 4.10 | ✅ (US-615, 2026-12-11) | Formulaires complets : essai `POST /api/questionnaires/{code}/essai`, publication, versions, retrait daté ; gabarits de plan : aperçu/import/activation (`W/GabaritsDePlanController.java:96-123`) ; gabarits de note : ~~version + `actif` seulement~~ → **US-615 (ADR-0219, Liquibase 258)** : essai sans publication `POST /api/interventions/gabarits/{code}/essai`, publication `PUT …/{code}`, versions `GET …/{code}/versions`, retrait daté et motivé `POST …/{code}/versions/{version}/retrait` (`W/GabaritsDeNotesController.java`), le brouillon garde la version du gabarit ; EF-4.10-1..3 | Story : « Essai et retrait daté des gabarits de note » — aperçu/essai avant mise en service et retrait motivé daté (aujourd'hui simple drapeau `actif`), alignés sur les formulaires. |
| 4.11 | ✅ | `D/plan/ComparaisonDeVersions.java`, `GET …/{plan}/comparaison`, versions datées ; EF-4.11-1..3 | — |
| 5.1 | ✅ | `D/horaire/CalculDeDisponibilite.java` ; écrans `/mon-horaire`, `/horaires`, `/disponibilites-de-l-equipe` ; EF-5.1-1..4 | — |
| 5.2 | ✅ | `D/planification/InterventionPlanifiee.java`, `RegleDeRecurrence.java` ; écran `/agenda` (`planification-d-une-intervention.ts`) ; BDD US-405 ; EF-5.2-1..5 | — |
| 5.3 | ✅ | `D/planification/ControleDeLAssignation.java` (chevauchement, indisponibilité, compétence, permission ; dérogation US-585) ; EF-5.3 | — |
| 5.4 | ⛔ externe | Logiciel livré : ADT A01/A03/A04/A08/A31/A11/A13 → alerte ; écran `/changements-de-situation` ; `InterfacesHl7SurPostgresTest` ; EF-5.4 ; OVH-5.4-1 ⛔ | ⛔ E-03 / QR-24 : aucun flux ADT réel branché. |
| 5.5 | ✅ | `A/planification/RemplacerUnIntervenant`, `TransfererLaCharge` ; écran `/continuite` ; EF-5.5 | — |
| 5.6 | ✅ | `D/servicerendu/EtatDeLIntervention.java:13-22` (planifiée, non assignée, réalisée, partiellement, refusée, reportée, annulée…), `SuiviDesInterventions.java` ; écran `/suivi-des-interventions` ; EF-5.6 | Mineur : une occurrence déplacée reste « planifiée » tant qu'aucun constat ne la dit « reportée ». |
| 5.7 | ✅ | `D/tache/NoteDeRealisation.java`, `POST /api/taches` ; écran `/taches` ; EF-5.7 | — |
| 5.8 | ✅ | Agenda unifié `/agenda` (tous les modes, agenda d'équipe, conjointes) ; `grille-de-l-agenda.ts` ; EF-5.8 | — |
| 5.9 | ✅ | `D/charge/ChargeDeTravail.java`, `GET /api/charges/travail` ; écran `/charge-de-travail` (période, territoire, type, heures directes) ; EF-5.9 | — |
| 5.10 | ✅ | `D/charge/AttributionDeCas.java`, `GET /api/charges/cas` ; écran `/charges-de-cas` ; EF-5.10 | — |
| 5.11 | ✅ | `A/planification/SuspendreLesServices.java` (suspension/reprise, motif, occurrences touchées) ; écran `/continuite` ; EF-5.11 | — |
| 5.12 | ✅ | `TransfererLaCharge` + `A/plan/ConfierLesPlans.java` + `A/suivi/ConfierLesSuivis.java` ; transfert temporaire et retour ; EF-5.12 | — |
| 6.1 | ✅ | `A/planification/PlanifierLesRoutes.java`, `D/route/ProblemeDeRoutes.java:28-51` (fenêtres, durées, compétences, priorités, verrou, départ/arrivée), `D/route/CompositionDesRoutes.java`, `CategoriesDesIntervenants.java` ; écran `/routes` ; BDD `composition-des-routes.feature` ; EF-6.1 ; OVH-6.1 | ⛔ E-11 service cartographique hébergé au Canada (démo OSM sur OVH faite). Amélioration possible : la « continuité de services » (intervenant habituel) n'est pas un critère de l'optimiseur (le critère n'en exige qu'un ou plusieurs). |
| 6.2 | ✅ | `D/route/ModificationDeRoute.java`, `POST …/routes/verrous`, `…/modification`, relance ; `UI/planification/routes.ts` ; EF-6.2 | ⛔ E-11. |
| 6.3 | ✅ | `UI/planification/cartographie/rendu-maplibre.ts` branché dans `routes.ts` ; tableau séquence/km/min ; EF-6.3 | ⛔ E-11 (hébergement Canada). |
| 6.4 | ✅ | `GET /api/terrain/tournee` (`M/services/api.ts:821`), `M/ecrans/MaTournee.tsx` (consignes, plans, carte) ; BDD `points-d-entree-de-la-tournee.feature` ; EF-6.4-3 | ⛔ E-21 appareil réel signé ; E-11. |
| 6.5 | ✅ | Réaffectation motivée, `AppliquerLePlanDeRoutes.java`, notifications « Votre tournée a changé » ; EF-6.5 | ⛔ E-16/E-21 passerelle push réelle. |
| 6.6 | ✅ | `D/route/VersionDePlan.java` (ajout seul), `D/route/RouteExecutee.java`, `JustificationDEcart.java` ; `UI/planification/route-executee.ts` ; EF-6.6 | Tracé exécuté éteint par défaut (décision vie privée de l'organisme, sans code). |
| 6.7 | ✅ | `D/planification/AnomaliesDePlanification.java`, `A/planification/SignalerLesAnomaliesDePlanification.java`, `UI/planification/anomalies-de-planification.ts`, notification ; EF-6.7 | — |
| 6.8 | ✅ | Paquet de tournée chiffré (AES-GCM, `expo-secure-store`), formulaires et notes hors ligne ; BDD `tournee-hors-ligne*.feature` ; `M/ecrans/EnvoisEtHorsLigne.tsx` ; EF-6.8 | ⛔ appareil réel ; durée maximale hors ligne (question 6.8). |
| 6.9 | ✅ | `POST /api/terrain/synchronisations` idempotent (`M/services/api.ts:831`), conflit conservé, écran `/taches/:tache/reconciliation`, `ReconciliationApplicationTest` ; BDD `synchronisation-des-saisies.feature` ; EF-6.9 | ⛔ appareil réel. |

## Bilan

| Verdict | Nombre |
|---|---:|
| ✅ implémenté | 43 |
| ⚠️ partiel | 3 |
| ❌ absent | 0 |
| ⛔ externe | 3 |
| **Total** | **49** |

## Écarts à combler (stories candidates)

1. **1.3 — Paramètres localisables** : seuls 4 paramètres (charge de cas cible, 3 règles de travail) se règlent
   par territoire/unité ; déclarer localisables les paramètres SAD lus par lieu (délais cibles, tolérance de route,
   sévérité des conflits, seuil de note tardive, durée hors ligne).
   **Fait le 2026-12-11 (US-613, ADR-0214).**
2. **4.4 — Sources de préremplissage** : la fiche n'offre que naissance, nom, téléphone ; ajouter adresse/lieu de
   prestation, prénom, NAM, langue, personnes-ressources, milieu de vie, plan en vigueur, dernière note.
   **Fait le 2026-12-11 (US-614, ADR-0217).**
3. **4.10 — Gabarits de note** : ajouter essai (aperçu) et retrait daté et motivé, comme pour les formulaires
   (aujourd'hui un simple drapeau `actif`).

Mineurs (sans changer le verdict) : correction à l'écran d'une fiche de version retirée (4.6) ; état « reportée »
dérivé du déplacement (5.6) ; continuité de l'intervenant habituel dans l'optimiseur (6.1).

## Corrections à faire dans la matrice `10_exigences_du_devis.md`

- 1.3 : l'écart dit « limitation de l'accès par territoire pas faite » alors qu'US-600 l'a livrée. **Corrigé** (2026-12-14) : la ligne 1.3 de la matrice cite US-600 et US-613 comme livrés.
- 4.2 : « `GabaritsDePlanSurPostgresTest` écrit, non exécuté » — exécuté et vert (6/6).
- 3.8 : la preuve dit encore « non PDF/A » alors que `DocumentPdfA` et la validation veraPDF existent.
- Section 6 et 3.7, 3.8, 4.1, 4.2, 4.5, 4.8, 4.9 sont marqués 🟡 pour des raisons uniquement externes ou de
  validation par l'organisme : le logiciel est complet ; les afficher ✅ + ⛔ pour ne pas sous-déclarer.

---

## Détail, sections 7 à 12


Méthode : texte intégral de chaque critère (matrice `10_exigences_du_devis.md`), puis vérification dans le code
(`develop` @ 9b80fe03) : cas d'utilisation, point d'entrée REST, écran qui l'appelle, essais (JUnit, BDD `src/bdd`,
Karma, e2e `e2e/exigences/fonctionnelles/sections-07-a-12.spec.ts` sur API simulée, e2e réel `e2e/ovh/section-07|08|10-12`).
Rien n'a été exécuté (ni build, ni Playwright). Les ⛔ externes (stories restantes §3) ne sont pas des écarts.

Abréviations : `A/` = telesoin-application/.../application/, `D/` = telesoin-domain/.../domain/,
`W/` = telesoin-infrastructure/.../infrastructure/web/, `UI/` = telesoin-ui/src/app/fonctionnalites/,
`EF` = e2e exigences (API simulée), `OVH` = e2e sur l'API OVH réelle.

| No | Verdict | Preuve vérifiée | Écart précis (story candidate) |
|---|---|---|---|
| 7.1 | ✅ implémenté | `A/servicerendu/ConfirmerLesServicesRendus.java:89`; `A/servicerendu/CommandeConstat.java:18` (statut, service, début, fin, durée, lieu, tâches); `W/ServicesRendusController.java:59` `POST /api/services-rendus/occurrences/{o}`; `UI/services-rendus/occurrence-a-rendre.ts:306` (tâches réalisées); `ServiceRenduTest`, `ServicesRendusApplicationTest`, BDD `domaine/servicerendu/service-rendu.feature`; EF-7.1-1..4; OVH-7.1-1 | Conforme sur le web. **Écart mobile (hors verdict)** : `telesoin-mobile/src/intervenant/saisie.ts:56-85` et `contrats.ts:190` n'envoient ni service, ni lieu, ni tâches réalisées — « En tant qu'intervenante sur mobile, je confirme aussi le lieu, le service et les tâches réalisées (en ligne et hors ligne) ». **Comblé le 2026-12-11 (US-620)** : la confirmation mobile saisit et envoie le service rendu, le lieu et les tâches réalisées, en ligne et hors ligne (`saisie.ts`, `preuves.ts`, `MaTournee.tsx`; serveur `SaisieDeConfirmation`, `SaisieRejouable`; `TourneeSurPostgresTest.serviceLieuEtTachesHorsLigne`, BDD US-407 CE-07, CE-08). |
| 7.2 | ✅ implémenté | `D/servicerendu/NatureDeRealisation.java:13-19` (7 natures); référentiel `statut-de-realisation`; EF-7.2-1..3; OVH-7.2-1 | — |
| 7.3 | ✅ implémenté | `D/servicerendu/RegleDeJustification.java`, `Justification.java`, paramètre par nature (`justification…`); EF-7.3-1..4 (dont règle paramétrée EF-7.3-3); OVH-7.3-1 | — |
| 7.4 | ✅ implémenté | `A/servicerendu/RapprocherLesServices.java:47`; `D/servicerendu/Rapprochement.java:54` + `NatureDEcart` (SANS/HORS_AUTORISATION, NON_CONFIRME, NON_ENTIEREMENT_REALISE, SERVICE/DUREE différents, FACTURE_EN_ECART); `W/ServicesRendusController.java:86` `GET /ecarts`; `UI/services-rendus/file-des-ecarts.ts`; `RapprochementTest`, BDD `facture-dans-la-file-des-ecarts.feature`; EF-7.4-1..4; OVH-7.4-1 | — (le facturé se rattache par usager/jour/service, voir 9.1). |
| 7.5 | ✅ implémenté | `A/servicerendu/CorrigerLesServicesRendus.java:57` (proposer), `:79` (décider); `W/ServicesRendusController.java:66,74,81`; `UI/services-rendus/corrections-a-approuver.ts`; BDD `confirmer-et-corriger.feature`; EF-7.5-1..3; OVH-7.5-1 | — |
| 7.6 | ✅ implémenté (⛔ reste externe) | `D/servicerendu/ModeDeConfirmation.java:17-42` (6 mécanismes), `A/servicerendu/MecanismesDeConfirmation.java`, `ConfirmationGeolocalisee`, `SignatureDeLUsagerRecueillie`, `AppelDeConfirmationConsigne`, `SignatureSurPlaceDeLUsager`; `W/SignatureSurPlaceController.java:49`; `UI/services-rendus/preuves-de-confirmation.ts`, `fenetre-de-signature-sur-place.ts`; mobile `src/intervenant/preuves.ts`; BDD `confirmer-avec-preuve.feature`, `signer-sur-place.feature`; EF-7.6-1..7; OVH-7.6-1 | ⛔ appareil réel/EAS (§3 « Appareils réels »), choix des mécanismes par l'organisme (Q-7.6), fusion VinaSign `correctifs-telesoin`. Signature sur place VinaSign absente du mobile (tracé seulement) — amélioration, pas un manque du critère. |
| 8.1 | ✅ implémenté (US-620, 2026-12-11) | `D/partenaire/Partenaire.java`, `FicheDuPartenaire.java`; `A/partenaire/GererLeRepertoireDesPartenaires.java:66`; `W/PartenairesController.java:43-80`; `UI/partenaires/repertoire-des-partenaires.ts` (territoires l.127, capacité l.131, responsables l.154); `RepertoireDesPartenairesTest`, `PartenairesSurPostgresTest`; EF-8.1-1..4; OVH-8.1-1 | Le formulaire n'édite qu'**un responsable principal** (`repertoire-des-partenaires.ts:25,342,398,539`) : les autres sont conservés mais ne s'ajoutent, ne se modifient ni ne se retirent à l'écran — « En tant que pilotage, j'ajoute, modifie et retire plusieurs responsables d'un partenaire (nom, fonction, coordonnées) ». **Comblé le 2026-12-11 (US-620)** : le formulaire ajoute, modifie et retire plusieurs responsables (jusqu'à 10; retrait annoncé, focus rendu à la ligne voisine); Karma `repertoire-des-partenaires.spec.ts`, BDD US-424 CE-24 (PostgreSQL). |
| 8.2 | ✅ implémenté (⛔ reste externe) | `A/partenaire/PortailDuPartenaire.java:59`; `W/PortailPartenaireController.java:44`, `PiecesPartageesController.java:68,73`, `HistoriqueDesEchangesController.java:33`, plans partagés (`A/partenaire/LireLesPlansPartages.java`); `UI/partenaires/portail-partenaire.ts`, `pieces-partagees.ts`, `plans-partages.ts`; `PlansPartagesApplicationTest`, `IsolementDesPartenairesArchitectureTest`, BDD `portail-et-mandats.feature`, `points-d-entree-des-plans-partages.feature`; EF-8.2-1..6; OVH-8.2-1 | ⛔ provisionnement/licences des comptes partenaires et liste des renseignements « nécessaires » (décision de l'organisme). |
| 8.3 | ✅ implémenté (⛔ reste externe) | `D/partenaire/ReglesDuTypeDePartenaire.java`, `FonctionDuPortail.java`; `A/partenaire/AdministrerLesReglesDesTypes.java:45`; `W/ReglesDesTypesDePartenairesController.java:31`; `UI/partenaires/regles-des-types-de-partenaires.ts:509`; `ReglesDuTypeDePartenaireTest`, `ReglesParTypeApplicationTest`, `IsolementDesPartenairesArchitectureTest`, BDD `regles-par-type.feature`; EF-8.3-1..7; OVH-8.3-1 | ⛔ règles propres à chaque type à fixer par l'organisme (mécanisme livré, refus par défaut). |
| 8.4 | ✅ implémenté (⛔ reste externe) | Orientation/réponse/commentaire : `W/DemandesController.java:153,169,175` + `W/PortailPartenaireController.java:49,55`; messages `:61` + `W/MandatsDesPartenairesController.java:47`; pièces dans les deux sens `W/PiecesPartageesController.java:54`, `W/PiecesDeposeesController.java:60,99,107`; disponibilités `W/DisponibilitesDesPartenairesController.java:41,50`; API externe `W/externe/ApiExterneDesPartenairesController.java`; groupes transverses `W/EchangesController.java`; UI `partenaires/portail-partenaire.ts`, `mandats-des-partenaires.ts`, `pieces-deposees.ts`, `disponibilites-du-partenaire.ts`, `echanges/`; BDD `api-d-echange-externe.feature`, `pieces-deposees-par-les-partenaires.feature`; EF-8.4-1..6; OVH-8.4-1; e2e `scenarios/echanges.spec.ts` (US-581) | ⛔ antivirus retenu par l'organisme et émetteur de jetons de l'organisme (ClamAV et Keycloak éprouvés en conteneur). |
| 8.5 | ✅ implémenté (⛔ reste externe) | `A/servicerendu/ConfirmationParLePartenaire.java`; `W/ServicesRendusController.java:54`; signalements `W/PortailPartenaireController.java:67`, prise en charge `W/MandatsDesPartenairesController.java:58`; services déclarés `W/ServicesDeclaresController.java:48,62`, `A/servicerendu/RattacherLesServicesDeclares.java`; UI `partenaires/services-declares.ts`; BDD `services-declares-par-les-partenaires.feature`, `services-declares-rattaches.feature`; EF-8.5-1..4; OVH-8.5-1 | ⛔ choix d'allumer `facturerLesServicesDeclares` (organisme). |
| 8.6 | ✅ implémenté (US-617, 2026-12-11) | `D/partenaire/FilDesAvis.java:43-70`, `NatureDAvis.java:9-15`; `A/partenaire/AvisDuPortail.java:41-67`; `A/partenaire/InviterLesPartenaires.java:27` + `CourrierDesPartenairesSmtp`; `MandatsEtAvisTest`, `InvitationAuPortailTest`; EF-8.6-1..3; OVH-8.6-1 | Les « **modifications** » ne sont avisées que par retrait d'orientation, fin de mandat et message. Aucun avis quand l'établissement **change l'échéance ou la priorité** d'une demande confiée (`DemandesController.java:122,128`), **partage ou retire une pièce**, **accepte/refuse un dépôt**, **reconnaît/conteste un service déclaré** ou modifie un plan partagé — « En tant que partenaire, je suis avisé de toute modification de mes demandes et mandats (échéance, priorité, pièces, décisions sur mes dépôts et déclarations) ». **Réglé par US-617 (ADR-0218)** : cinq sources d'avis inscrites (`A/partenaire/SourceDesAvis.java`) relisent, par les ports des modules, la priorité et l'échéance changées après le mandat (`AvisDesDemandesConfiees`), la pièce partagée ou retirée (`AvisDesPiecesPartagees`), la décision sur un dépôt (`AvisDesPiecesDeposees`) ou un service déclaré (`AvisDesServicesDeclares`) et la nouvelle version d'un plan partagé (`AvisDesPlansPartages`); `D/partenaire/FilDesAvis.modification` refuse toute modification d'un autre partenaire (`AvisEtrangerAuPartenaire`); invitation par courriel comprise. Essais : `ModificationsAAviserTest`, `AvisDesModificationsApplicationTest`, `InviterLesPartenairesTest`, `PartenairesSurPostgresTest` › avisDesModifications, `IsolementDesPartenairesArchitectureTest` › sourcesDAvisEnLectureBornee, BDD domaine et application US-617 CE-01 à CE-03. |
| 9.1 | ✅ (⚠️ au 2026-12-10, comblé par US-616 le 2026-12-11; ⛔ format et grilles réels) | `D/facturation/RapprochementDeFacture.java:97-115`, `EcartDeFacture.java`; `A/facturation/RapprocherLesFactures.java`, `ImporterLesGrillesTarifaires.java`, `GererLesFormatsDeFacture.java`; `W/FacturesDesPrestatairesController.java:39-75`, `FormatsDeFactureController`, `GrillesTarifairesController`; `UI/facturation/factures-des-prestataires.ts:411`, `formats-de-factures.ts`, `grille-tarifaire.ts`; `FacturationTest`, `RapprocherLesFacturesTest`, `FacturationSurPostgresTest`, BDD `factures-des-prestataires.feature`; EF-9.1-1..9; OVH-9.1-1 | Le **réalisé n'est pas rattaché au prestataire** : `I/persistance/FaitsDeFacturationJdbc.java:35-42` lit tout service rendu de l'usager (même service, même jour) sans filtrer sur l'occurrence issue du mandat ni sur qui l'a rendu — une visite faite par le CLSC fait « concorder » la ligne de l'EÉSAD. Story : « Le rapprochement d'une facture ne compte comme réalisé que les services rendus sous le mandat du prestataire facturant (occurrence issue de la demande confiée, confirmation par ce partenaire ou service déclaré reconnu) ». ⛔ format réel et grilles réelles de l'organisme. | **Réaligné le 2026-12-14 (US-652)** : US-616 (ADR-0216) ne compte plus que le réalisé du prestataire sous son mandat (`REALISE_HORS_MANDAT`); rapprochement démontré sur données simulées (OVH-9.1-1); ⛔ = fichiers et grilles réels de l'organisme seulement.
| 10.1 | ✅ implémenté | `D/communication/CanalCommunication.java` (AD-18), `InvariantesDeLaCommunicationTest`, `PasserellesDEnvoiTest`; `A/suivi/PorteeDuDossier.java`; `D/communication/echanges/Fil.java`, `A/communication/echanges/AccesAuxEchanges.java`; `W/EchangesController.java:53`; `UI/echanges/service-echanges-securises.ts:179`; `FilTest`, `EchangesSurPostgresTest`, BDD `echanges-entre-intervenants.feature`; EF-10.1-1..3; OVH-10.1-1..2; e2e `scenarios/echanges.spec.ts` | Hors logiciel : joindre l'EFVP au dossier de preuve. |
| 11.1 | ✅ implémenté (US-619, 2026-12-11) | Rapports `W/RapportController.java:48` (8 rapports `D/rapport/TypeRapport.java`, CSV); extraction `W/ExtractionController.java:52`, jeux `D/evaluation/JeuDeDonnees.java:15-74`; vues `analytique.demandes/occurrences/services_rendus`; `UI/extraction/service-extraction.ts`, `UI/rapports/`; `ExtractionDonneesTest`, `ExtractionClasseurEtPdfTest`, `ProduireUnRapportTest`; EF-11.1-1..4; OVH-11.1-1 | L'extraction pseudonymisée (CSV/JSON/XLSX/PDF) ne porte que sur **4 jeux de télésurveillance** (mesures, mesures attendues, alertes, suivis); les données cliniques SAD ne s'extraient que par 3 vues analytiques (demandes, occurrences, services rendus). Absents : **plans (PII/PSI), évaluations, notes d'intervention, orientations et mandats partenaires, heures autorisées AAD** — « Ajouter aux jeux d'extraction et aux vues analytiques documentées les objets cliniques SAD (plans, évaluations, notes, mandats) ». **Comblé le 2026-12-11 (US-619, ADR-0222, Liquibase 266)** : six vues `analytique.plans`, `evaluations`, `notes`, `orientations`, `mandats`, `heures_autorisees` — usager et clés des objets sous le pseudonyme salé des vues existantes, aucun texte libre, filtrées par `etablissement_lu()`; extraites en aperçu et CSV par le constructeur et en OData; `ExtractionPseudonymiseeSadSurPostgresTest`, BDD US-619 CE-01 à CE-07. |
| 11.2 | ✅ implémenté (US-618, 2026-12-11) | `W/VuesDeRapportController.java:45`; `D/rapport` `AffichageDuRapport`, `CatalogueDesDetails`, `DetailsDesRapports`; `I/persistance/Detail*Jdbc.java` (une source par rapport); `W/TableauxDeBordController` `POST /graphique/detail`; `D/analytique/PointAForer`; `UI/rapports/rapports.ts:205-227`, `service-rapports.ts:135`; `AffichageEtVuesDesRapportsTest`, `VuesEtDetailDesRapportsTest`, `DetailDesRapportsJdbcTest`; EF-11.2-1..5; OVH-11.2-1 | Filtre, tri, vues : conformes. **Détail** offert par **2 rapports sur 8** seulement (`DELAIS_DES_DEMANDES`, `USAGERS_EN_ATTENTE_PREMIER_SERVICE`); ni `ACTIVITE_CLINIQUE`, `ADHESION`, `ALERTES`, `DUREE_ATTENTE_PREMIER_SERVICE`, `PARC`, `UTILISATION`, ni les **tuiles des tableaux de bord** (`UI/tableaux-de-bord/`, aucun détail) n'ouvrent les enregistrements qui les composent — « Accéder au détail de tout indicateur (rapports et tuiles), sous le droit de sa donnée ». Mineur : territoire d'une vue non choisi à l'écran. **US-618 (2026-12-11, ADR-0220)** : les **8 rapports** offrent leur détail, chacun par une `SourceDuDetail` inscrite au catalogue, sous le droit de sa donnée et sa portée d'équipe (parc et journal : anonymes, sans lien); chaque **tuile** s'ouvre sur les lignes de la vue analytique qui composent le point, pseudonymisées et cloisonnées par la base. Essais : `CatalogueDesDetailsTest`, `PointAForerTest`, `detail-des-indicateurs.feature` (CE-01 à CE-07), `DetailDesIndicateursSurPostgresTest`, Karma `tableaux-de-bord.spec.ts`. |
| 11.3 | ✅ implémenté (⛔ reste externe) | Dictionnaire `W/RapportController` `/dictionnaire-de-donnees[/csv]`, `I/donnees/DictionnaireDeDonneesDuSchema.java`; constructeur `W/ConstructeurDeRapportsController.java:43`; tableaux `W/TableauxDeBordController.java:49`; OData `W/FluxAnalytiqueODataController.java:45`; UI `rapports/dictionnaire-de-donnees.ts`, `rapports/constructeur-de-rapports.ts`, `tableaux-de-bord/`; `ExploitationAutonomeSurPostgresTest`, `CreationAutonomeAvecMetabaseSurPostgresTest`, BDD `exploitation-autonome.feature`, `tableaux-de-bord.feature`; EF-11.3-1..6; OVH-11.3-1 | ⛔ démonstration sur Power BI de l'organisme. Limite liée à 11.1 levée le 2026-12-11 (US-619, ADR-0222) : l'exploitation autonome porte sur neuf vues analytiques, dont les plans, évaluations, notes, orientations, mandats et heures autorisées. |
| 11.4 | ✅ implémenté | `D/dictionnaire/` (`DictionnaireDesInterventionsTest`), `A/…/GererLeDictionnaireDesInterventions`; `W/DictionnaireDesInterventionsController.java:33`; `UI/dictionnaire-des-interventions/service-dictionnaire-des-interventions.ts:49` (correspondances); BDD `dictionnaire-des-interventions.feature`; EF-11.4-1..4; OVH-11.4-1 | — (codes I-CLSC à saisir par l'établissement). |
| 12.1 | ✅ implémenté | `W/SocleOrganisationnelController.java:27`, `W/ReferentielsController.java:23` (programmes, professions, services, types d'unité); `UI/referentiels`, `UI/rattachements`, `/organisation`; `SocleOrganisationnelSurPostgresTest`, `CadreNormatifDuSadSurPostgresTest`, BDD `programmes-services-du-cadre-normatif.feature`; EF-12.1-1..3; OVH-12.1-1 | Mineur : pas de référentiel « catégorie d'intervenant » distinct de la profession (QR-05). |
| 12.2 | ✅ implémenté | `D/cyclevie/DefinitionDeCycleDeVie.java`, `D/tache/CycleDeVieDesTaches.java`, `D/demande/CycleDeVieDesDemandes.java` (tâches **et** demandes); rôles versionnés `W/RolesController.java:54`; `UI/cycles-de-vie/cycles-de-vie.ts:326`; `ConfigurationVersionneeSurPostgresTest`, `CyclesDeVieSurPostgresTest`, `FonctionsOffertesArchitectureTest`, BDD `publier-un-cycle-de-vie.feature`; EF-12.2-1..4; OVH-12.2-1 | — (la matrice dit « flux = tâches seulement » : dépassé, les demandes ont aussi leur cycle). |

## Décompte

- ✅ implémenté : **15** (7.1–7.6, 8.2–8.5, 10.1, 11.3, 11.4, 12.1, 12.2) — dont 6 avec un reste ⛔ externe (7.6, 8.2, 8.3, 8.4, 8.5, 11.3); 9.1 (⚠️) a aussi un reste ⛔
- ⚠️ partiel : **5** (8.1, 8.6, 9.1, 11.1, 11.2)
- ❌ absent : **0**
- ⛔ externe pur : **0**

## Écarts — stories candidates

1. **9.1** — Rapprochement des factures : ne compter comme « réalisé » que le service rendu sous le mandat du prestataire facturant (`FaitsDeFacturationJdbc.java:35-42` ne filtre pas sur le prestataire).
2. **8.6** — Avis au partenaire pour toute modification : échéance/priorité de la demande confiée, pièce partagée ou retirée, décision sur un dépôt ou un service déclaré, plan partagé modifié.
3. **11.2** — Détail d'indicateur pour les 6 autres rapports et pour les tuiles des tableaux de bord. ✅ Livré par US-618 (2026-12-11, ADR-0220).
4. **11.1** (et 11.3 par ricochet) — Jeux d'extraction et vues analytiques pour plans PII/PSI, évaluations, notes, orientations/mandats, heures autorisées.
5. **8.1** — Plusieurs responsables par partenaire éditables à l'écran (aujourd'hui un seul responsable principal). — ✅ US-620, 2026-12-11.
6. **7.1 (mobile, hors verdict)** — Confirmation mobile avec lieu, service et tâches réalisées (`telesoin-mobile/src/intervenant/saisie.ts`). — ✅ US-620, 2026-12-11.
7. **12.1 (mineur)** — Catégories d'intervenants au-delà de la profession, si QR-05 l'exige.

Remarques de méthode : les cas EF tournent sur une API simulée (`simulerLApi`); la preuve bout en bout réelle repose sur
les cas OVH (un par critère, 21 au total) et les essais `…SurPostgresTest`. Aucun essai n'a été relancé dans cette revue.
