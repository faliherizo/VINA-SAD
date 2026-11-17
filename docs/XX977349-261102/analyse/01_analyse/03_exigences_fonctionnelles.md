# 3. Exigences fonctionnelles

> Révision 2026-11-16. Le **Devis** (annexe 0.01.07) qui porte les exigences fonctionnelles n'est pas fourni.
> Ce document distingue trois niveaux de force :
>
> | Niveau | Signification | Engagement possible |
> |---|---|---|
> | **SOURCE** | Fonction rendue nécessaire par une clause des pièces reçues | Oui |
> | **MANDAT** | Exigence interne du mandat (2026-11-16) : plateforme entièrement dynamique — voir [08_exigences_plateforme_dynamique.md](08_exigences_plateforme_dynamique.md) | Oui (choix du soumissionnaire) |
> | **PROPOSITION** | Capacité usuelle d'une solution SAD au Québec, à confirmer par le Devis | Non, tant que le Devis n'est pas reçu |

## 3.1 Fonctions exigées par les pièces reçues (SOURCE)

| ID | Fonction | Règle source | Acteur | Source | Story |
|---|---|---|---|---|---|
| FONC-S01 | Utilisation sous licence, multi-établissement (chaque établissement lié individuellement) | Droit non exclusif, incessible; usage limité aux fins du contrat | Utilisateurs autorisés | Contrat 1.01, 9.02, préambule D | US-101 |
| FONC-S02 | Journalisation des opérations sur les données | Date + auteur démontrables; conservation **≥ 12 mois**; accès de l'organisme sur demande | Système, auditeur de l'organisme | Contrat 10.12 | US-301 |
| FONC-S03 | Accès libre aux données, sans contrepartie | Format lisible et exploitable, à tout moment | Administrateur du tenant | Contrat 10.09 | US-303 |
| FONC-S04 | Transmission de tout renseignement sur demande | Sans frais, délai fixé par l'organisme, format structuré couramment utilisé | Organisme / fournisseur | Contrat 10.23.03 d) vi) | US-303 |
| FONC-S05 | Extraction de fin de contrat | Remise dans les **30 jours** suivant l'expiration | Super-admin, organisme | Contrat 10.06 | US-304 |
| FONC-S06 | Destruction en cours de contrat sur instruction, avec reddition de comptes | Délai raisonnable; compte rendu régulier si exigé | Super-admin, organisme | Contrat 10.23.06 a) | US-305 |
| FONC-S07 | Destruction de fin de contrat et attestation | NIST 800-88; portée exhaustive; attestation ≤ **60 j**; journaux d'effacement **3 ans**, remis en **10 jours ouvrables** | Super-admin | Contrat 10.23.06 b), annexe A/C | US-305 |
| FONC-S08 | Gestion des événements de sécurité | Détection, signalement **immédiat** (6 rubriques), preuves, enquête, rapport post-événement | Responsable sécurité, organisme | Contrat 10.23.05 | US-306 |
| FONC-S09 | Soutien technique priorisé | 4 niveaux; P1/P2 : réponse 30 min (3 h hors heures), résolution 3 h; P3 : 12 h/12 h; P4 : 48 h/48 h | Utilisateur, soutien | Contrat 10.18-10.19 | US-307 |
| FONC-S10 | Documentation d'utilisateur | Utilisable par un technicien formateur **et** par un utilisateur non technique (dépannage fréquent); remise au déploiement | Fournisseur | Contrat 0.01.08, 10.15 | US-309 |
| FONC-S11 | Formation des utilisateurs | Utilisation optimale; formation initiale = item du Bordereau | Formateur | Contrat 10.20 | US-309 |
| FONC-S12 | Mises à jour et rehaussements | Selon Devis; une mise à jour ne doit **pas retirer** de fonctionnalité importante (13.03 d); défauts corrigés **sans frais** (10.21) | Super-admin, fournisseur | Contrat 10.17, 10.21, 13.03 d) | US-308 |
| FONC-S13 | Gouvernance de l'IA | Aucune fonction IA sans autorisation écrite; registre des usages, données, tiers, lieux; validation humaine des sorties; retrait possible | Super-admin, organisme | Contrat 10.26 | US-310 |
| FONC-S14 | Interface en français | Solution, interfaces, touches de fonction, consignes, documentation | Tous | Contrat 10.03 a) | Transverse |
| FONC-S15 | Minimisation et pseudonymisation | Collecter le nécessaire; utiliser une forme non identifiante quand c'est possible | Système | Contrat 10.23.03 a) | US-302 |
| FONC-S16 | Ajout d'établissements membres en cours de contrat | Mêmes termes et conditions | Super-admin | Contrat 16.00 | US-101 |

## 3.2 Fonctions de plateforme exigées par le mandat (MANDAT)

Résumé — le détail, les règles et les critères sont dans [08_exigences_plateforme_dynamique.md](08_exigences_plateforme_dynamique.md).

| ID | Fonction | Story |
|---|---|---|
| DYN-01 | Espace **super-administrateur** : inscrire, suspendre, réactiver, clôturer un tenant; ouvrir son premier compte admin | US-101, US-102 |
| DYN-02 | **Catalogue de modules** déclaré par le code; activation / désactivation **par tenant**, avec dépendances et dates d'effet | US-103, US-104 |
| DYN-03 | **Référentiels (listes, select box, lookups)** gérés depuis l'espace admin du tenant; aucune liste métier en dur | US-201, US-202, US-203 |
| DYN-04 | **Rôles dynamiques** par tenant, composés de permissions déclarées par les modules | US-204 |
| DYN-05 | **Paramètres** typés par tenant (délais, seuils, fuseau, numérotation) | US-205 |
| DYN-06 | **Modèles** (jeux de référentiels, rôles, formulaires) gérés par le super-admin et appliqués à l'ouverture d'un tenant | US-106 |
| DYN-07 | **Formulaires** dynamiques versionnés | US-207 |
| DYN-08 | **Workflows** (cycles de vie) configurables versionnés | US-208 |
| DYN-09 | **Navigation** calculée par le serveur selon modules actifs et permissions | US-105 |

## 3.3 Catalogue fonctionnel SAD (PROPOSITION — à confirmer par le Devis)

Contexte québécois usuel du soutien à domicile (programmes SAPA, DP-DI-TSA, santé physique). Chaque
capacité est un **module activable** : un établissement qui n'en a pas besoin ne le voit pas.

| ID | Module | Capacité | Acteurs | Point à confirmer | Story |
|---|---|---|---|---|---|
| FONC-P01 | `sad-demande` | Recevoir une demande de services (référence hospitalière, GMF, usager, proche); triage, priorité, complétude | Agent d'accueil, professionnel au guichet | Canaux d'entrée, motifs de refus, délais par priorité | US-401 |
| FONC-P02 | `usager` | Identifier un usager (NAM, rapprochement, doublons), coordonnées, proches, milieu de vie | Agent, intervenant | Système maître (index patient), DSQ | US-402 |
| FONC-P03 | `sad-evaluation` | Évaluations standardisées (ex. OEMC, ISO-SMAF) et disciplinaires, versionnées et signées | Professionnel | Outils imposés, licence des outils | US-403 |
| FONC-P04 | `sad-plan` | Plan d'intervention (PI/PII) et plan de services individualisé (PSI) : objectifs, moyens, responsables, révisions | Intervenant pivot, équipe | Gabarits, approbation, signature usager | US-404 |
| FONC-P05 | `sad-planification` | Agenda des intervenants, planification des visites, récurrences, réaffectation, conflits | Coordonnateur, intervenant | Territoires, compétences, temps de déplacement | US-405 |
| FONC-P06 | `sad-terrain` | Tournée du jour, documentation de visite, **hors ligne** et synchronisation | Intervenant à domicile | Appareils, MDM, durée de cache | US-406, US-407 |
| FONC-P07 | `sad-notes` | Notes évolutives, signature, cosignature, correction tracée, verrouillage | Professionnel | Règles de cosignature par profession | US-408 |
| FONC-P08 | `sad-statistiques` | Saisie des statistiques d'intervention et transmission **I-CLSC** | Intervenant, archiviste | Interface I-CLSC exigée? | US-409 |
| FONC-P09 | `sad-services` | Services d'aide (aide à domicile, EÉSAD, chèque emploi-service), équipements, fournitures | Gestionnaire | Périmètre réel | US-410 |
| FONC-P10 | `sad-fin` | Fin d'épisode, congé, transfert inter-équipe / inter-territoire | Intervenant pivot | Motifs, délais de conservation | US-411 |
| FONC-P11 | `communication` | Messagerie sécurisée entre intervenants, notifications configurables | Équipe | Canaux autorisés (10.23.03 d iii) | US-412 |
| FONC-P12 | `tableaux-bord` | Listes d'attente, délais de prise en charge, charge de travail, visites réalisées/non réalisées | Gestionnaire | Indicateurs MSSS attendus | US-413 |
| FONC-P13 | `telesurveillance` | Mesures à distance, protocoles, alertes (actif de la solution actuelle) | Infirmière | Inclus au périmètre? | Existant |
| FONC-P14 | `ia-assistance` | Assistant, aide à l'interprétation (actifs existants) — **désactivé par défaut** | Intervenant | Autorisation 10.26 | US-310 |

## 3.4 Règles fonctionnelles transversales

| ID | Règle | Justification |
|---|---|---|
| FONC-T01 | Toute action est autorisée côté serveur par **permission + tenant + module actif + portée** (équipe, territoire, relation de soins) | Minimisation des accès (Contrat 10.23.03 d i) |
| FONC-T02 | Toute donnée clinique porte auteur, horodatage, provenance et historique de correction; aucune suppression physique en cours de contrat | Journalisation 10.12 |
| FONC-T03 | Aucune valeur de liste, statut, motif, type ou libellé métier n'est codée en dur; le code ne dépend que d'**attributs sémantiques** des valeurs (ex. `est_terminal`) | Mandat — ADR-0004 |
| FONC-T04 | Une valeur de référentiel utilisée ne se supprime pas : elle se **désactive** et reste lisible dans l'historique | Intégrité, export |
| FONC-T05 | Toute configuration publiée est **versionnée et immuable**; chaque donnée saisie référence la version utilisée | Traçabilité |
| FONC-T06 | Un module désactivé masque ses écrans et refuse ses API, **sans détruire** ses données (réactivation possible, export toujours possible) | Mandat · propriété des données 10.09 |
| FONC-T07 | Toute exportation est structurée, documentée (dictionnaire), avec manifeste et empreintes | 10.06, 10.23.03 d vi |

## 3.5 Complétude attendue après réception du Devis

Pour chaque exigence du Devis : identifiant, texte, caractère obligatoire, lot, module, acteur,
déclencheur, scénario nominal et variantes, règles, référentiels touchés, permissions, intégrations,
critères d'acceptation, preuve de conformité, statut (Conforme / Écart / Hors périmètre).
