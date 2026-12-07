# Hypothèses, décisions, risques et traçabilité

> Révision 2026-11-16. Les décisions sont détaillées en format MADR dans [adr/](adr/README.md).

## 1. Hypothèses et limites

| ID | Hypothèse / limite | Impact | Action |
|---|---|---|---|
| H-01 | Devis non reçu | Fonctions SAD, SLA horaires, disponibilité, continuité inconnus | Q-P0-01 |
| H-02 | Bordereau de prix absent | Prix non constructible; rejet automatique si non joint | Q-P0-02 |
| H-03 | Grille de conformité vide | Exigences de conformité inconnues | Q-P0-03 |
| H-04 | Parcours SAD proposés d'après la pratique québécoise | Faux périmètre possible | Ateliers après Devis; parcours paramétrables |
| H-05 | **Pile = celle de `telesoin`** : Angular 21, Spring Boot 3.5 / Java 21, PostgreSQL 16, Expo (corrige l'hypothèse « React/Spring ») | Réutilisation de l'existant | Errata E-01 |
| H-06 | Interfaces et standards non prescrits | Effort d'intégration incertain | Modules d'interface activables |
| H-07 | Les deux lots acceptent une instance partagée cloisonnée | Coût d'exploitation | Q P1-59; ADR-0001 prévoit l'option instance dédiée |
| H-08 | Le texte de 10.26.01 est une erreur de copie | Règle d'autorisation IA implicite | Q-P0-09 — **confirmée par l'addenda no 1 (Q2)** : autorisation écrite préalable |

## 2. Décisions d'architecture

| ADR | Décision | Remplace (ancienne analyse) |
|---|---|---|
| 0001 | Plateforme multi-tenant unique | — |
| 0002 | Agrégat `Tenant` unifié (fin du doublon `Etablissement`/`Locataire`) | — |
| 0003 | `tenant_id` + RLS PostgreSQL | ADR-02 (RBAC/ABAC) en partie |
| 0004 | Le code dépend d'attributs sémantiques, jamais de codes de valeur | — |
| 0005 | Catalogue de modules auto-déclaré, activation par tenant | — |
| 0006 | Référentiels génériques type + valeur | — |
| 0007 | Rôles dynamiques sur permissions déclarées | ADR-02 |
| 0008 | Navigation calculée par le serveur | — |
| 0009 | Modèles de paramétrage plutôt que données en migration | — |
| 0010 | Moteur de formulaires versionné | ADR-01 |
| 0011 | Machine à états déclarative interne | ADR-04 |
| 0012 | Application intervenant hors ligne (Expo) | — |
| 0013 | Journal d'audit chaîné | ADR-05 |
| 0014 | Format du paquet de réversibilité | ADR-06 |
| 0015 | Destruction par effacement cryptographique + NIST 800-88 | — |
| 0016 | IA en module désactivé par défaut | ADR-07 |
| 0017 | Libellés multilingues des référentiels en base | — |

## 3. Registre des risques

| Risque | Prob. | Impact | Mitigation | Responsable |
|---|---|---|---|---|
| Devis manquant ou tardif | Élevée | Critique | Questions P0 avant le 8 déc.; socle dynamique indépendant du Devis | Resp. soumission |
| Rejet automatique (bordereau, intégrité, français, SEAO) | Faible | Critique | Liste de contrôle §2.5 de 02; double revue | Resp. soumission |
| TGV non obtenue à temps — **exigée à l'adjudication** (addenda 2, Q19), sans report du 31 mars 2027 (Q17) | Élevée | Critique | Dossier dès R2; plan en annexe 7.00 dont l'échéancier aboutit **avant l'adjudication** | Direction |
| Adjudication au plus bas prix | Élevée | Élevé | Coût d'exploitation réduit par l'instance partagée et la configuration sans développement | Finance |
| Pénalité 25 % si qualifié d'« Entreprise américaine » | Faible | Élevé | Vérifier l'établissement au Québec / Canada | Juridique |
| SLA P1/P2 (30 min / 3 h) hors heures | Moyenne | Élevé | Astreinte, supervision, procédures | Exploitation |
| Interruption ≥ 5 jours = résiliation | Faible | Critique | Relève dans une 2e région canadienne, exercices | Exploitation |
| Moteur IA distant (`anthropic`, `ouvert`) activable pour toute la plateforme par variable d'environnement → renseignements de santé hors Canada sans autorisation | Moyenne (défaut `local`) | Critique | US-310 + US-311 en R1 : choix par tenant, registre, refus de démarrage si non inscrit | Architecte |
| Migration des énumérations (régressions) | Moyenne | Élevé | `gitnexus impact` avant chaque migration, tests de non-régression | Équipe |
| Porte qualité sans règle par classe; UI à 85 %; mobile sans tests | Certaine | Moyen | US-312 en I1 | Équipe |
| Hébergeur ou outil hors Canada (billetterie, messagerie) | Moyenne | Critique | Registre US-311, revue des outils de soutien | RSSI |
| Changement de contrôle du fournisseur | Faible | Élevé | Informer l'organisme en amont | Direction |

## 4. Traçabilité source → conception

| Source | Exigence | Artefacts |
|---|---|---|
| Régie sommaire, 1.14, 1.15 | Lots, adjudication, pénalité 25 % | 01_synthese |
| Régie 1.03-1.12 | Admissibilité et conformité | 02_exigences_soumissionnaire |
| Formulaire annexes 2.00, 7.00 | Bordereau, déclarations, hébergement, sécurité, grille | 02 §2.2, §2.5 |
| Contrat 1.01, 9.02, 16.00 | Licence multi-établissement | US-101 |
| Contrat 2.02-3.07 | Prix, renouvellement, paiement | 05 §5.2 |
| Contrat 10.01 | Assurances | 05 §5.3 |
| Contrat 10.04, 13.02 d) | Continuité | 01_architecture §1.5 |
| Contrat 10.05-10.06, 10.09 | Sortie, extraction, propriété | US-303, US-304 |
| Contrat 10.12 | Journalisation 12 mois | US-301 |
| Contrat 10.13, 10.23.04 | Sous-traitance, hébergement | US-311 |
| Contrat 10.15, 10.20, 10.03 | Documentation, formation, français | US-309 |
| Contrat 10.17, 10.21, 13.03 d) | Mises à jour | US-308 |
| Contrat 10.19 | SLA | US-307, P12 |
| Contrat 10.23.03 | Confidentialité, minimisation | US-302, US-204 |
| Contrat 10.23.05 | Événements de sécurité | US-306, P10, S8 |
| Contrat 10.23.06, annexes A-C | Destruction | US-305, P11, S9 |
| Contrat 10.26 | IA | US-310, S10 |
| Contrat 10.27 · Régie 1.06.21 | TGV | Roadmap R5 |
| Contrat 11.05 | Évaluation du rendement | 05 §5.7 |
| Mandat 2026-11-16 | Tout dynamique, tenants, modules, référentiels | 08, 06_modele_dynamique, EP-1, EP-2, 06_ecarts |

## 5. Conditions de passage en conception détaillée SAD

Devis et addenda analysés; grille et bordereau obtenus; volumes par lot; systèmes maîtres et
interfaces confirmés; heures de soutien, disponibilité, RTO/RPO précisés; statut TGV décidé.
