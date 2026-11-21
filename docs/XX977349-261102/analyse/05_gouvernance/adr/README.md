# Registre des décisions d'architecture (ADR)

Format MADR. Statut de toutes les décisions au 2026-11-16 : **Proposé** — à accepter en revue
d'architecture avant le début de la release concernée.

| ADR | Titre | Écarts | Stories | Release |
|---|---|---|---|---|
| [0001](ADR-0001-plateforme-multi-tenant-unique.md) | Une plateforme multi-tenant unique plutôt qu'une instance par lot | G-01 à G-06 | US-101 | R1 |
| [0002](ADR-0002-unification-agregat-tenant.md) | Unifier `Etablissement` et `Locataire` en un seul agrégat `Tenant` | G-01, G-02, G-04 | US-101, US-102 | R1 |
| [0003](ADR-0003-cloisonnement-rls-postgresql.md) | Cloisonnement par colonne tenant + RLS PostgreSQL | — (défense en profondeur) | US-101 | R1 |
| [0004](ADR-0004-attributs-semantiques-plutot-que-codes.md) | Le code dépend d'attributs sémantiques, jamais de valeurs de liste | G-10 à G-15 | US-201, US-203 | R1 |
| [0005](ADR-0005-catalogue-modules-auto-declare.md) | Catalogue de modules auto-déclaré et activation par tenant | G-05, G-06 | US-103, US-104 | R1 |
| [0006](ADR-0006-modele-generique-referentiels.md) | Modèle générique de référentiels (type + valeur) | G-10 à G-15 | US-201 à US-203 | R1 |
| [0007](ADR-0007-roles-dynamiques-permissions.md) | Rôles dynamiques sur permissions déclarées par les modules | G-12 | US-204 | R1 |
| [0008](ADR-0008-navigation-calculee-serveur.md) | Navigation calculée par le serveur | G-07 | US-105 | R1 |
| [0009](ADR-0009-modeles-de-parametrage.md) | Modèles de paramétrage plutôt que données en migration | G-08 | US-106 | R2 |
| [0010](ADR-0010-moteur-formulaires.md) | Moteur de formulaires versionnés | G-21 | US-207, US-403 | R2 |
| [0011](ADR-0011-moteur-workflow.md) | Machine à états déclarative interne plutôt qu'un moteur BPMN | G-22 | US-208 | R2 |
| [0012](ADR-0012-hors-ligne-intervenant.md) | Application intervenant hors ligne (Expo) | G-34 | US-406, US-407 | R4 |
| [0013](ADR-0013-journal-audit-inalterable.md) | Journal d'audit inaltérable par chaînage d'empreintes | G-40 | US-301 | R2 |
| [0014](ADR-0014-format-reversibilite.md) | Format du paquet de réversibilité | G-41, G-42 | US-303, US-304 | R2 |
| [0015](ADR-0015-destruction-crypto-effacement.md) | Destruction par effacement cryptographique + NIST 800-88 | G-43 | US-305 | R3 |
| [0016](ADR-0016-ia-desactivee-par-defaut.md) | IA en module désactivé par défaut avec registre d'autorisation | G-46 | US-310 | R1 |
| [0017](ADR-0017-libelles-multilingues-referentiels.md) | Libellés multilingues des référentiels en base | G-14 | US-202 | R1 |
| [0018](ADR-0018-historique-clinique-ajout-seul.md) | Historique clinique en ajout seul, imposé par le dépôt et par la base | FONC-T02 | US-301 | R2 |
| [0019](ADR-0019-fuseau-des-rappels.md) | Fuseau des rappels : celui de l'établissement, surcharge explicite facultative | DYN-05 | US-205 | R1 |
| [0020](ADR-0020-qualification-aide-interpretation-ia.md) | Aide à l'interprétation : soumise à l'autorisation d'IA quand un modèle la rédige, déclarée non-IA quand des règles la rédigent | FONC-S13 | US-310 | R1 |
| [0021](ADR-0021-appel-sans-reponse-constate-par-le-serveur.md) | Un appel sans réponse est constaté par le serveur, non par un navigateur | FONC-S12 | — | R1 |
| [0022](ADR-0022-identite-de-la-voie-temps-reel.md) | Identité de la voie temps réel : la session HTTP de la poignée de main, jamais la trame CONNECT | FONC-S06, FONC-S07 (sécurité) | US-101, US-204 | R1 |
| [0023](ADR-0023-corrections-tracees-et-motivees.md) | La réassignation d’une tâche s’inscrit à son historique; toute correction est motivée | Devis 2.7, 4.6, 4.7, 5.5 | — | R1 |
| [0024](ADR-0024-structure-organisationnelle-et-parametres-par-lieu.md) | Structure SAD : entités pour les lieux, référentiels pour les listes, paramètres surchargés par lieu | Devis 1.3, 12.1 | Lot A1 | R1 |
| [0025](ADR-0025-federation-oidc-par-etablissement.md) | Fédération OpenID Connect par établissement (PKCE, jeton validé), comptes locaux limités, second facteur imposé, sessions encadrées | Devis 18.1 à 18.14 | — | R1 |
| [0026](ADR-0026-fiche-usager-sad-historique-et-consignes.md) | Fiche usager SAD : complément de l'identité, historique champ par champ en ajout seul, consignes de sécurité retirées sans suppression | Devis 3.2, 3.3, 3.4, 3.5 | Lot B1 | R1 |
| [0027](ADR-0027-moteur-ia-par-etablissement-et-verrou-de-souverainete.md) | Moteur d'IA retenu par l'établissement, verrou de souveraineté au démarrage et à l'usage, inventaire exporté | Devis 20.3, 21.1-21.4 | Lot TI 15 | R1 |
| [0028](ADR-0028-consentements-par-finalite.md) | Consentements par finalité : référentiel de finalités, historique de preuve en ajout seul, vérification par chaque traitement concerné | Devis 16.18 | Lot TI 10 | R1 |
| [0029](ADR-0029-demandes-de-services-cycle-de-vie-et-listes-d-attente.md) | Demandes de services : cycle de vie configurable, historique en ajout seul, orientation interne, listes d'attente par service | Devis 2.1, 2.2, 2.3, 2.4, 2.5 | Lot C1 | R1 |
| [0030](ADR-0030-plans-d-intervention-versions-en-ajout-seul.md) | Plans d'intervention SAD : agrégat typé par référentiel, versions complètes en ajout seul, comparaison calculée | Devis 4.2, 4.11 | Lot D1 | R1 |
| [0031](ADR-0031-journalisation-complete-lectures-et-journaux-techniques.md) | Journalisation complète : chaque lecture de santé tracée par règle vérifiée (exceptions motivées), actes de transmission, d'administration et d'authentification, journaux techniques sans renseignement de santé | Devis 16.13, 16.15, 18.13 | Lot TI 11 | R1 |
| [0032](ADR-0032-moteur-de-formulaires-enrichi.md) | Moteur de formulaires enrichi : langage d'expressions partagé serveur/navigateur, préremplissage par sources déclarées, saisie progressive, applicabilité, essai et retrait daté | Devis 1.2, 4.3, 4.4, 4.5, 4.9, 4.10 | Lot A3 | R1 |
| [0033](ADR-0033-horaires-disponibilites-et-absences-des-intervenants.md) | Horaires des intervenants : horaire type daté sans rétroactivité, exceptions, absences annulables, disponibilité effective au fuseau de l'établissement offerte par un port | Devis 5.1 (fondation de 5.3) | Lot E1 | R1 |
| [0034](ADR-0034-rapports-vues-enregistrees-et-dictionnaires.md) | Rapports : filtres et tri sur colonnes déclarées, vues enregistrées sans résultat, détail sous la portée de la donnée, dictionnaires des données et des interventions | Devis 11.2, 11.3, 11.4 | Lot K1 | R1 |
| [0035](ADR-0035-scenarios-bdd-par-module.md) | Scénarios BDD par module (Cucumber, Gherkin en français, `src/bdd`), cas d'essai écrits d'abord | Définition de « terminé » | toutes | R1 |
| [0036](ADR-0036-conservation-gel-et-epuration.md) | Conservation, gel et épuration : calendrier versionné par catégorie (référentiel), gel motivé, épuration proposée puis approuvée par une autre personne via le moteur de destruction, rapport d'exécution, journal épuré par son début sous ancre | Devis 16.19, 16.14 | Lot TI 9 | R1 |
| [0037](ADR-0037-acces-de-soutien-encadre.md) | Accès de soutien encadré : demandé par la plateforme, autorisé, refusé ou révoqué par l'établissement, borné dans le temps et à une portée fermée, vérifié à chaque requête, signalé par un bandeau, rattaché à l'accès et versé au journal de l'établissement | Devis 16.7 | Lot TI 12 | R1 |
| [0038](ADR-0038-notes-de-version-prealables-et-export-json-lines.md) | Notes de version rédigées et publiées par l'exploitation avant la date d'effet (rubriques par public, figées une fois publiées, lues dans « Nouveautés »); export complet aussi en JSON Lines typé, au manifeste et au dictionnaire, vérifié par réimport sur PostgreSQL | Devis 15.3, 22.2 | Lot TI 16 | R1 |
| [0039](ADR-0039-consignation-par-champ-d-exercice-addenda-et-corrections-motivees.md) | Consignation par champ d'exercice : champs reconnus aux comptes par l'administration (référentiel « profession »), règle par type de note et par formulaire vérifiée au serveur, motif de correction réglé par type (exigé par défaut), addenda distinct, note tardive au seuil paramétré, correction des fiches par ajout | Devis 4.1, 4.6, 4.7 | Lot D2 (US-421) | R1 |
| [0040](ADR-0040-planification-des-interventions-conflits-et-agenda-unifie.md) | Planification des interventions : série récurrente bornée (sous-ensemble RFC 5545) et occurrences matérialisées, contrôles d'assignation (chevauchement, indisponibilité, compétence, permission) à gravité configurable avec avertissements acceptés et motivés, agenda unifié multimode par intervenant et par équipe | Devis 5.2, 5.3, 5.8 | Lot E2 | R1 |
| [0041](ADR-0041-signature-cosignature-et-approbation-des-documents.md) | Signature, cosignature et approbation des documents cliniques : règles versionnées et datées par type de document, rôle d'établissement exigé (la profession n'est que consignée), contenu figé par empreinte SHA-256, une preuve d'identité par acte, refus motivé, file à cosigner ou à approuver; niveau LCCJTI (certificat) à décider | Devis 4.8 (4.2, 16.13) | Lot A4 | R1 |
| [0042](ADR-0042-chronologie-unifiee-et-historique-du-dossier.md) | Chronologie unifiée et historique du dossier : assemblés à la lecture par sources déclarées, chaque rubrique sous ses propres droits, rien de recopié | Devis 3.4, 3.6 | Lot B2 | R1 |
| [0043](ADR-0043-services-rendus-justification-correction-et-rapprochement.md) | Services rendus : constat par occurrence en versions en ajout seul, justification réglée par nature, correction approuvée par une autre personne, mécanismes de confirmation enfichables, rapprochement autorisé / planifié / rendu | Devis 7.1 à 7.6, 9.1, 2.3 | Lot G | R1 |
| [0045](ADR-0045-charges-de-travail-et-charges-de-cas.md) | Charges de travail et charges de cas : planifié contre réalisé lu par un port (équipe et intervenant, période, territoire, type d'activité), attributions datées d'un usager à un intervenant en ajout seul (rôle exclusif ou partagé), charge comparée à la cible du port d'attache; heures directes et indirectes non distinguées | Devis 5.9, 5.10 | Lot E4 | R1 |
| [0046](ADR-0046-chaine-de-livraison-sbom-cyclonedx-et-gestion-des-vulnerabilites.md) | Chaîne de livraison : nomenclature CycloneDX (profil Maven `sbom`, cyclonedx-npm, repli hors ligne, une commande), OWASP Dependency-Check, `npm audit`, Trivy, Dependabot; politique des correctifs (critique ≤ 21 jours, mesure compensatoire approuvée), registre et processus de changement | Devis 13.11, 16.3, 16.4, 16.5, 14.7 | Lot TI 14 | R1 |
| [0048](ADR-0048-relais-turn-sur-443-tls.md) | Relais TURN sur 443/TLS (coturn distinct, TLS seul, borné au serveur média) : identifiants éphémères calculés par l'API et remis avec le jeton d'appel au seul participant admis, secret jamais transmis, démarrage refusé sans adresse `turns:…:443` | Devis 23.5, 23.10 | Lot TI 17 | R1 |
| [0047](ADR-0047-partenaires-mandats-et-portail.md) | Partenaires : répertoire en versions (type en référentiel, règles par type), ententes de base, compte rattaché au rôle partenaire, orientation vers un partenaire dont l'acceptation confie un **mandat** — titre d'accès borné par le consentement par finalité —, échanges et signalements en ajout seul, confirmation par le partenaire comme mécanisme de plus, avis du portail relus des faits | Devis 2.4, 8.1 à 8.6 | Lot I (US-424) | R1 |

Décisions de l'ancienne analyse (ADR-01 à ADR-07 synthétiques) : reprises et détaillées ici; le choix
« React / PWA » est **abandonné** au profit de la pile réelle (Angular 21, Spring Boot 3.5, PostgreSQL 16,
Expo) — voir errata E-01.
