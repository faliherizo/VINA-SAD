# US-305 — Détruire les données (NIST 800-88) et produire l'attestation (≤ 60 jours)

| Métadonnée | Valeur |
|---|---|
| Épopée | EP-3 Conformité contractuelle |
| Module | `reversibilite` (socle) — espace super-admin |
| Force | SOURCE — Contrat 10.23.06 a) b), 10.23.07 b), annexes 10.23.06 A, B, C |
| Priorité | P0 |
| Release | R3 |
| Dépend de | US-304, US-311 (inventaire des lieux et sous-traitants) |
| ADR | [ADR-0015](../../05_gouvernance/adr/ADR-0015-destruction-crypto-effacement.md) |
| Maquette | SA-06 |
| Écarts couverts | G-43 |

## 1. Récit

**En tant que** super-administrateur,
**je veux** détruire de façon irréversible et prouvable toutes les données d'un tenant — ou une partie, sur instruction en cours de contrat —
**afin de** remettre l'attestation exigée et de ne conserver aucun renseignement après le contrat.

## 2. Analyse

**Clauses.** 10.23.06 a) : destruction en cours de contrat sur instruction, avec reddition de comptes
régulière si exigée. 10.23.06 b) : « ne conserver aucun Renseignement Personnel et Renseignement de Santé
au terme du Contrat », destruction « sécuritaire […] irréversible », attestation (annexe C) et engagements
de confidentialité transmis **dans les 60 jours** suivant la fin. Annexe A : méthodes **NIST 800-88**;
portée : journaux et métadonnées, copies, répliques, sauvegardes, régions, messagerie, outils de partage,
**billetterie**, clés de chiffrement, clés d'API et secrets, caches, préproduction, conteneurs; supports :
serveurs, postes, portables, USB, disques, bandes, infonuagique; **journaux d'effacement** (date, heure,
méthode, données, actions, systèmes, responsable) conservés **3 ans** et transmis en **10 jours ouvrables**;
rapport d'effacement; validation technique; notification écrite; sous-traitants aux mêmes standards;
incident d'effacement signalé immédiatement avec plan de remédiation.

**État actuel.** Les deux agrégats tenant documentent « Suspendre, non supprimer » : aucun chemin de
destruction n'existe (`gitnexus query "destruction effacement"` ne retourne aucun flux; Grep sans résultat
en production).

**Écart.** Processus complet à créer, outillé par l'effacement cryptographique (une clé de chiffrement par
tenant, ADR-0015) complété par des procédures NIST pour les supports hors base.

## 3. Règles métier

| ID | Règle | Source |
|---|---|---|
| RG-305-1 | Destruction de fin : démarrable seulement après l'accusé de réception d'US-304 (ou renonciation écrite). | 10.23.06 b) |
| RG-305-2 | Échéance de l'attestation = fin du contrat + **60 jours** (règle de calcul 0.03.01). | 10.23.06 b) iv) |
| RG-305-3 | La liste de contrôle de portée est générée depuis l'inventaire US-311 (lieux primaire, relève, sauvegarde, billetterie, sous-traitants) + les catégories fixes de l'annexe A; chaque ligne exige une preuve. | Annexe A |
| RG-305-4 | Base de données : effacement cryptographique (destruction de la clé du tenant dans le KMS) **puis** suppression logique des lignes; sauvegardes : expiration chiffrée vérifiée; supports physiques : procédé NIST « Purge »/« Destroy » consigné. | Annexe A |
| RG-305-5 | Chaque opération produit une entrée de **journal d'effacement** (date, heure, méthode, données, action, support, opérateur), conservée **3 ans** hors du tenant détruit. | Annexe A |
| RG-305-6 | Une demande de l'organisme sur les journaux d'effacement est servie en **10 jours ouvrables** (jours fériés = référentiel plateforme). | Annexe A |
| RG-305-7 | Validation technique : contrôle automatisé qu'aucune ligne, objet, réplique, cache ni secret du tenant ne subsiste; résultat joint au rapport. | Annexe A « Validation technique » |
| RG-305-8 | Attestation (gabarit annexe C) générée, signée par la personne autorisée désignée, avec les engagements de confidentialité des opérateurs. | Annexe C, 10.23.06 b) iv) |
| RG-305-9 | Destruction partielle en cours de contrat : périmètre (usager, période, module), même journal, compte rendu à la fréquence fixée par l'organisme (paramètre du tenant). | 10.23.06 a) |
| RG-305-10 | Tout incident d'effacement ouvre un événement de sécurité (US-306). | Annexe A « Gestion des incidents » |

## 4. Données

`OPERATION_REVERSIBILITE` (type `DESTRUCTION`, perimetre, echeance_a, attestation_ref),
`JOURNAL_EFFACEMENT` (operation_id, date_heure, methode_id — référentiel plateforme `methode-effacement`
NIST, donnees, support_id, action_id, operateur, preuve_ref), `CONTROLE_PORTEE_DESTRUCTION`
(operation_id, categorie, lieu_id, etat, preuve_ref). Stockage du journal d'effacement dans un espace
plateforme distinct, rétention = 3 ans (valeur contractuelle, borne minimale non modifiable).

## 5. API

| Méthode | Chemin | Permission | Module | Erreurs typées |
|---|---|---|---|---|
| POST | `/api/exploitation/tenants/{id}/destructions` (périmètre, motif, instruction de l'organisme) | `plateforme.detruire` (accordée nominativement, double approbation) | plateforme | `AccuseReceptionManquant`, `ApprobationManquante` |
| POST | `/api/exploitation/destructions/{id}/controles/{ligne}` (preuve) | `plateforme.detruire` | plateforme | `PreuveManquante` |
| POST | `/api/exploitation/destructions/{id}/attestation` | `plateforme.detruire` | plateforme | `ControlesIncomplets`, `ValidationTechniqueEchouee` |
| GET | `/api/exploitation/destructions/{id}/journal-effacement` | `plateforme.administrer` | plateforme | — |

## 6. Parcours BPMN 2.0

| # | Couloir | Élément BPMN | Action utilisateur / système | Écran | Données | Permission | Suite |
|---|---|---|---|---|---|---|---|
| 1 | Système | Événement début (message) | Accusé de réception reçu (US-304) | — | — | — | 2 |
| 2 | Super-admin | Tâche utilisateur | Ouvrir la destruction, joindre l'instruction | SA-06 | Opération | `plateforme.detruire` | 3 |
| 3 | Second super-admin | Tâche utilisateur | Approuver (principe des quatre yeux) | SA-06 | Approbation | `plateforme.detruire` | 4 |
| 4 | Système | Tâche service | Générer la liste de portée depuis l'inventaire US-311 | SA-06 | Contrôles | — | 5 |
| 5 | Système / opérateurs | Passerelle AND (divergente) | Effacer en parallèle : base (crypto), objets, sauvegardes, caches, secrets, billetterie, sous-traitants | — | Journal d'effacement | — | 6 |
| 6 | Système / opérateurs | Passerelle AND (convergente) | Toutes les branches consignées avec preuve | SA-06 | — | — | 7 |
| 7 | Système | Tâche service | Validation technique (recherche de résidus) | — | Rapport | — | 8 |
| 8 | Système | Passerelle XOR | Résidu trouvé ? | — | — | — | 9 / 10 |
| 9 | Super-admin | Tâche utilisateur | Ouvrir un événement de sécurité, remédier | CO-03 | — | — | 5 |
| 10 | Personne autorisée | Tâche utilisateur | Signer l'attestation (annexe C) | SA-06 | Attestation | `plateforme.detruire` | 11 |
| 11 | Système | Événement minuterie (limite) | Fin du contrat + 60 j − `alerte-avant-echeance` | — | — | — | 12 |
| 12 | Système | Tâche d'envoi | Transmettre attestation + engagements à l'organisme; notification écrite | — | — | — | 13 |
| 13 | Système | Événement fin | Tenant « clôturé »; journal d'effacement conservé 3 ans | — | — | — | — |

## 7. Critères d'acceptation

```gherkin
Scénario: Attestation impossible tant qu'un contrôle manque
  Étant donné la ligne "billetterie" sans preuve
  Quand la personne autorisée génère l'attestation
  Alors le refus liste "billetterie" comme contrôle incomplet

Scénario: Effacement cryptographique vérifié
  Quand la clé du tenant BSL est détruite
  Alors toute lecture d'une sauvegarde de BSL échoue au déchiffrement
  Et la validation technique ne trouve aucune ligne portant le tenant BSL

Scénario: Journaux d'effacement servis en 10 jours ouvrables
  Étant donné une demande reçue le 2030-12-21
  Alors l'échéance affichée tient compte des jours fériés du référentiel plateforme

Scénario: Quatre yeux
  Quand le même compte ouvre et approuve la destruction
  Alors l'approbation est refusée
```

## 8. Tests

- Domaine : garde d'ouverture, quatre yeux, calcul des échéances (60 j, 10 jours ouvrables), complétude des contrôles.
- Intégration Testcontainers : tenant de test chiffré, destruction de clé (KMS simulé derrière le port `GestionDeCles`), recherche de résidus en base et en stockage objet.
- Exercice annuel de destruction sur un tenant synthétique (preuve pour l'organisme).

## 9. Impact gitnexus

| Commande | Résultat |
|---|---|
| `gitnexus query "destruction effacement"` (exécutée le 2026-11-16) | Résultats sans rapport (`Etablissement`, `CycleDeVie`, `Assistant`, `GrosBouton`) : aucun flux de destruction — capacité absente |
| À exécuter | `gitnexus impact Etablissement`, `gitnexus impact Locataire` (états de cycle de vie), puis `detect-changes` |

## 10. Risques et questions ouvertes

- Chiffrement par tenant à introduire **avant** la mise en production, sinon l'effacement cryptographique est impossible rétroactivement (ADR-0015).
- Billetterie et messagerie du soutien : outils hébergés au Canada et purgeables par tenant (US-307, US-311).
- Obligations légales de conservation du dossier (R-22.1) vs « ne conserver aucun renseignement » : la conservation incombe à l'organisme après remise (à confirmer).
