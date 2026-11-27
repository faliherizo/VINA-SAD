# 4. Exigences non fonctionnelles et techniques

> Révision 2026-11-16 (corrections E-02, E-03, E-08; ajouts O-11, O-12, O-15 à O-17 — voir [07_errata_analyse.md](07_errata_analyse.md)).

## 4.1 Exigences sourcées

| ID | Domaine | Exigence | Précision | Source |
|---|---|---|---|---|
| ENF-001 | Hébergement | Infrastructures hébergeant renseignements personnels, de santé **et confidentiels** situées **au Canada**, y compris redondance, relève et sauvegardes | Explicite; conforme **au dépôt** sous peine de rejet | Contrat 10.23.04, 10.23.07 d) · Régie 1.06.02 |
| ENF-002 | Transfert | Aucune communication hors Canada sans autorisation (art. 70.1 A-2.1, art. 78 R-22.1) | Explicite | Contrat 10.23.04 |
| ENF-003 | Changement de lieu | Consentement préalable; régime juridique et EFVP à fournir; l'organisme est seul juge | Résiliation si changement non autorisé | Contrat 10.23.04, 13.03 e) |
| ENF-004 | Confidentialité | Usage aux seules fins du contrat; collecte limitée au nécessaire; forme non identifiante si possible | Explicite | Contrat 10.23.03 a) |
| ENF-005 | Accès | Réservé aux personnes affectées qui en ont besoin; engagements de confidentialité signés avant tout accès | Explicite | Contrat 10.23.03 d) i-ii |
| ENF-006 | Outils | Uniquement des produits/services technologiques **autorisés par l'organisme** pour traiter à distance les renseignements de santé | Explicite **[ajout]** | Contrat 10.23.03 d) iii) |
| ENF-007 | Cycle de vie | Mesures de sécurité de la collecte à la destruction; proposer les mesures additionnelles offertes aux autres clients | Explicite | Contrat 10.23.02 b) |
| ENF-008 | Responsable sécurité | Nommé dans les 10 jours suivant l'adjudication | Explicite | Contrat 10.23.02 c) |
| ENF-009 | Vérification | Documentation sur demande; audit sur préavis raisonnable; correction des défauts dans le délai fixé | Explicite | Contrat 10.23.02 d) |
| ENF-010 | Intégrité logicielle | Exempt de vers et virus (solution, logiciels, contenu, matériel) | Explicite | Contrat 10.23.01 |
| ENF-011 | Événements de sécurité | Processus de détection, intervention, preuves; signalement **immédiat** (6 rubriques); enquête; rapport post-événement | Explicite | Contrat 10.23.05 |
| ENF-012 | **Journalisation** | Journaux démontrant **date et auteur** des opérations; conservés **≥ 12 mois**; accès de l'organisme sur demande | **Corrigé** (était « à vérifier ») | Contrat 10.12 |
| ENF-013 | **Disponibilité** | Taux exigé **défini au Devis** (non fourni) | **Corrigé** : la clause renvoie au Devis | Contrat 10.08 |
| ENF-014 | Continuité | Mesures atténuant le risque d'interruption; exigences détaillées au Devis | Interruption des opérations du fournisseur ≥ **5 jours consécutifs** = fin du contrat sans préavis **[ajout]** | Contrat 10.04, 13.02 d) |
| ENF-015 | Soutien | Priorités 1-4, délais §4.2; heures de soutien au Devis | Explicite | Contrat 10.18-10.19 |
| ENF-016 | Mises à jour | Selon Devis; une modification qui élimine une fonctionnalité importante ou rend la solution non conforme = motif de résiliation | **[ajout]** | Contrat 10.17, 13.03 d) |
| ENF-017 | Garantie | Défauts corrigés par mise à jour **sans frais**, délai raisonnable | Explicite | Contrat 10.21 |
| ENF-018 | Accès aux données | Libre, lisible, exploitable, **sans contrepartie** | Explicite | Contrat 10.09 |
| ENF-019 | Transmission | Sur demande, sans frais, format structuré couramment utilisé | Explicite | Contrat 10.23.03 d) vi) |
| ENF-020 | Extraction finale | Dans les **30 jours** suivant l'expiration | **[ajout]** | Contrat 10.06 |
| ENF-021 | Destruction | NIST 800-88; portée : journaux, métadonnées, copies, répliques multi-régions, messagerie, partage, **billetterie**, clés de chiffrement, clés d'API, caches, **préproduction**, conteneurs; tous supports | **[ajout]** | Contrat annexe 10.23.06 A |
| ENF-022 | Traçabilité de destruction | Journaux et rapports d'effacement conservés **3 ans**, remis en **10 jours ouvrables**; validation par outil; notification écrite; attestation signée; mêmes standards chez les sous-traitants | **[ajout]** | Annexe 10.23.06 A, C |
| ENF-023 | Attestation | Attestation de destruction et engagements de confidentialité ≤ **60 jours** après la fin | Explicite | Contrat 10.23.06 b) iv) |
| ENF-024 | IA | Autorisation préalable détaillée (finalités, données, mesures, tiers, lieux); refus/retrait possible; documentation des systèmes; validation humaine des sorties | Explicite (voir incohérence I-01) | Contrat 10.26 |
| ENF-025 | Certification | **TGV** du MSSS (sécurité, vie privée, performance, technologie, interopérabilité) maintenue toute la durée, aux frais du fournisseur | Perte = résiliation + frais de transition | Contrat 10.27 |
| ENF-026 | Langue | Solution, interfaces, touches de fonction, consignes, documentation, formation, soutien **en français** | **[ajout]** | Contrat 10.03 |
| ENF-027 | Sous-traitants | Mêmes exigences d'assurance et de sécurité; entente écrite reprenant le Devis | Explicite | Contrat 10.13.08 |
| ENF-028 | Documentation | Utilisable par un technicien formateur et par un utilisateur non technique | Explicite | Contrat 0.01.08 |

## 4.2 Délais de soutien (Contrat 10.19.03)

| Priorité | Définition | Réponse — heures de soutien | Réponse — hors heures | Résolution |
|---|---|---:|---:|---:|
| 1 | Solution inopérante ou intégrité des données compromise | 30 min | 3 h | 3 h |
| 2 | Module/fonction essentielle inopérante (inconvénient majeur) ou sauvegarde/récupération affectée | 30 min | 3 h | 3 h |
| 3 | Fonction non essentielle inopérante / non conforme, contournement acceptable | 12 h | — | 12 h |
| 4 | Autre problème ou demande d'information | 48 h | — | 48 h |

- Seuls P1 et P2 sont des **urgences** donnant droit à intervention hors heures (10.19.02). Les heures de soutien sont au **Devis**.
- **Réponse** : de la demande suffisamment décrite jusqu'au rappel du technicien. **Résolution** : du rappel jusqu'à la correction **ou** au contournement acceptable appliqué avec succès (10.19.04-05).
- La priorité est attribuée par le soutien; contestation immédiate auprès du directeur du soutien (10.19.01).

## 4.3 Exigences non fonctionnelles du mandat

| ID | Exigence | Mesure |
|---|---|---|
| ENF-M01 | Zéro valeur métier figée (code, SQL, UI) | Tests ArchUnit, schéma, UI ([08 §8.5](08_exigences_plateforme_dynamique.md)) |
| ENF-M02 | Changement de référentiel visible sans redéploiement | ≤ 1 rechargement d'écran |
| ENF-M03 | Activation d'un module sans redéploiement | Effective à la date d'effet |
| ENF-M04 | Accessibilité SGQRI 008 3.0 / WCAG 2.2 AA, 4 largeurs, sans chevauchement, aucun contrôle collé (≥ 8 px) | E2E Playwright + axe-core par écran et par état, thèmes clair et sombre; espacements, focus (2.4.7, 2.4.11), limites (1.4.11), texte espacé (1.4.12), redistribution (1.4.10) — ADR-0146 |
| ENF-M05 | Qualité : couverture ≥ 96 % globale et par classe, MSI ≥ 80 % | Porte JaCoCo + PIT (US-312) |
| ENF-M06 | Budgets : unitaires < 60 s, chaîne de PR < 20 min | CI |

## 4.4 Dépendances au Devis

Taux de disponibilité, RTO/RPO, heures de soutien, fenêtres de maintenance, politiques de sécurité
applicables (10.23.03 c), restrictions de sous-traitance (10.13.07), échéancier (10.07), volumes.
