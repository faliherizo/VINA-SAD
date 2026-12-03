# 8. Disponibilité, continuité et niveaux de service

> **SLA** = engagement contractuel envers l'organisme (pénalisable, ici surtout par résiliation et
> évaluation de rendement). **SLO** = objectif interne, plus strict que le SLA, qui laisse une marge.
> **SLI** = mesure automatique qui dit si le SLO est tenu. **RTO** = durée maximale pour rétablir le
> service; **RPO** = perte de données maximale acceptable, exprimée en durée.
>
> Le **taux de disponibilité contractuel est au Devis** (Contrat 10.08, absent). Les valeurs ci-dessous
> marquées *proposition* sont nos cibles; elles seront alignées sur le Devis dès réception.

> **Mesure** : la définition calculable de chaque SLI, les essais de charge JMeter et leurs résultats
> sont dans [10 — SLA, SLI, SLO et essais de charge](10_sla_sli_slo_essais_de_charge.md); les seuils
> font foi dans `telesoin/performance/slo/*.csv`.

## 8.1 Engagements contractuels (SLA)

| SLA | Valeur | Source |
|---|---|---|
| Réponse P1/P2 pendant les heures de soutien | 30 min | Contrat 10.19.03 |
| Réponse P1/P2 hors heures | 3 h | Contrat 10.19.03 |
| Résolution P1/P2 (correction ou contournement appliqué) | 3 h | Contrat 10.19.03 |
| Réponse / résolution P3 | 12 h / 12 h (heures de soutien) | Contrat 10.19.03 |
| Réponse / résolution P4 | 48 h / 48 h (heures de soutien) | Contrat 10.19.03 |
| Disponibilité | **Au Devis** | Contrat 10.08 |
| Interruption des opérations du fournisseur | < 5 jours consécutifs, sinon résiliation | Contrat 13.02 d) |
| Extraction de fin de contrat | ≤ 30 jours | Contrat 10.06 |
| Attestation de destruction | ≤ 60 jours | Contrat 10.23.06 b) iv) |
| Signalement d'un événement de sécurité | Immédiat | Contrat 10.23.05 b) |
| Journaux disponibles | ≥ 12 mois | Contrat 10.12 |

## 8.2 Objectifs de niveau de service (SLO) et indicateurs (SLI)

Fenêtre de mesure : 30 jours glissants, par tenant et pour la plateforme.

| # | SLO | SLI (définition exacte) | Cible | Budget d'erreur (30 j) |
|---|---|---|---|---|
| SLO-1 | Disponibilité de l'API | Requêtes HTTP sur `/api/**` à statut < 500, hors 503 de maintenance annoncée ÷ requêtes totales | **99,9 %** *(proposition)* | 43 min d'indisponibilité équivalente |
| SLO-2 | Disponibilité de bout en bout | Sondes synthétiques (connexion + lecture d'un dossier de démonstration) réussies ÷ sondes, toutes les minutes, depuis deux régions canadiennes | 99,9 % | 43 sondes en échec |
| SLO-3 | Latence de lecture | p95 de la durée serveur des `GET /api/**` | < 800 ms | 5 % des requêtes au-dessus |
| SLO-4 | Latence d'écriture | p95 des `POST/PUT/DELETE /api/**` | < 1,5 s | 5 % |
| SLO-5 | Synchronisation hors ligne | Lots de synchronisation acquittés sans erreur serveur ÷ lots reçus | 99,5 % | 0,5 % |
| SLO-6 | Fraîcheur du paramétrage | Délai entre publication d'un référentiel et sa visibilité dans l'API | < 60 s (p99) | — |
| SLO-7 | Notifications | Notifications remises par le relais ÷ notifications émises (hors adresses invalides) | 99 % | 1 % |
| SLO-8 | Soutien | Demandes P1/P2 dont la réponse respecte le SLA ÷ demandes P1/P2 | **100 %** | 0 — tout dépassement est revu |
| SLO-9 | Sauvegarde | Sauvegardes complètes réussies et vérifiées ÷ sauvegardes planifiées | 100 % | 0 |
| SLO-10 | Restauration | Exercices trimestriels de restauration dans le RTO | 100 % | 0 |

**Politique de budget d'erreur :** budget consommé à 50 % → revue des changements à risque; à
100 % → gel des déploiements non correctifs jusqu'au retour sous le seuil, priorité aux correctifs de
fiabilité.

## 8.3 RTO et RPO

| Scénario | RTO | RPO | Mécanisme |
|---|---|---|---|
| Perte d'une instance applicative | < 1 min | 0 | Plusieurs instances sans état derrière l'équilibreur |
| Perte de la base primaire (zone) | < 5 min | 0 | Réplique **synchrone** dans une autre zone, bascule automatique |
| Corruption logique (erreur, suppression accidentelle) | 2 h | **15 min** | Restauration à un instant donné (PITR) : sauvegarde complète quotidienne + archivage continu des journaux de transactions |
| Perte de la région principale | **2 h** *(proposition)* | **15 min** | Réplique asynchrone + archives dans une **2e région canadienne**, procédure de relève répétée |
| Perte du stockage objet | 2 h | 15 min | Réplication inter-région, versionnement des objets |
| Compromission (rançongiciel) | 4 h | **1 h** (Devis 17.2) | Sauvegardes et journaux de transactions archivés au fil de l'eau (60 s au plus) dans un coffre à verrou d'objet en mode conformité, chiffrés, compte de sauvegarde séparé (ADR-0107) |

Réalisation sur Microsoft Azure (ADR-0133) : réplique synchrone = haute disponibilité de zone de Flexible Server en
Canada Central; 2e région = Canada East; stockage objet en RA-GZRS; mécanismes par scénario et preuves restant à
produire au document [15](15_hebergement_de_production_azure.md) § 5. **Aucune cible n'est mesurée sur Azure.**

Justification des cibles : la résolution P1 est de **3 h** (10.19.03); un RTO de 2 h laisse 1 h de
marge entre la détection et la remise en service. Une interruption ≥ 5 jours étant un motif de
résiliation, la relève inter-région est une nécessité contractuelle, pas un luxe.

## 8.4 Plan de continuité et de relève

```mermaid
flowchart LR
  subgraph R1["Région principale — Azure Canada Central (Toronto)"]
    LB1[Équilibreur] --> A1[API ×N] --> P[(PostgreSQL primaire)]
    P -- synchrone --> S[(Réplique zone B)]
    A1 --> O1[(Objets chiffrés)]
  end
  subgraph R2["Région de relève — Azure Canada East (Québec)"]
    LB2[Équilibreur en attente] --> A2[API à froid / à chaud réduit]
    D[(Réplique asynchrone)]
    O2[(Objets répliqués)]
    B[(Sauvegardes immuables)]
  end
  P -- asynchrone --> D
  P -- WAL + complète quotidienne --> B
  O1 -- réplication --> O2
  DNS{{DNS / basculement}} --> LB1
  DNS -.relève.-> LB2
```

| Étape de relève | Responsable (RACI : EXP réalise, RSI-F informé) | Durée cible |
|---|---|---|
| Détection (SLO-2 en échec 5 min) et déclaration d'incident P1 | Astreinte EXP | 10 min |
| Décision de relève régionale | Responsable d'exploitation | 20 min |
| Promotion de la réplique, démarrage des instances de relève | EXP (procédure scriptée) | 45 min |
| Bascule DNS, vérifications synthétiques | EXP | 15 min |
| Communication à l'organisme et aux établissements | Gestionnaire de service | En continu |
| Retour arrière vers la région principale | EXP, fenêtre planifiée | Hors RTO |

Exercices : restauration PITR **trimestrielle**, relève régionale **annuelle**, résultat consigné
(SLO-10) et transmis à l'organisme sur demande (Contrat 10.04).

La restauration (PITR et perte du serveur) et l'immuabilité du coffre sont éprouvées automatiquement à chaque
`mvn verify`, en bac à sable (ADR-0107) : RPO mesuré 29 s, RTO technique 22 s sur la base de démonstration
(2026-11-24). Procédure : `docs/deploiement/02-sauvegardes-immuables-et-tls.md`.

## 8.5 Maintenance

| Type | Fenêtre | Préavis | Effet sur SLO-1 |
|---|---|---|---|
| Déploiement applicatif | Continu, sans interruption (déploiement progressif) | Notes de version (US-308) | Aucun |
| Migration de schéma compatible | Continu (migrations en deux temps : ajout puis retrait) | — | Aucun |
| Maintenance d'infrastructure planifiée — Test/Formation | Dimanche 1 h – 5 h (HNE), annoncée par fenêtre | **Au moins 20 jours ouvrables** (Devis 14.8) | Hors SLO-1 (environnement hors production) |
| Maintenance d'infrastructure planifiée — Production | Un dimanche par mois au plus, 1 h – 5 h (HNE) | **Au moins 30 jours ouvrables** (Devis 14.8; corrigé le 2026-12-01, était 10) | Exclue si annoncée au moins 7 jours civils à l'avance et si le total exclu du mois ne dépasse pas 4 h (17.1); la plateforme refuse une fenêtre exclue qui dépasserait ce plafond (US-586, ADR-0187). Articulation des deux préavis : QR-32 |
| Correctif de sécurité urgent | Immédiat | Dès que possible | Comptée |

## 8.6 Observabilité

| Signal | Outil (proposition) | Rétention | Données de santé |
|---|---|---|---|
| Métriques (SLI) | Micrometer → Prometheus / service géré canadien | 13 mois | Aucune |
| Traces | OpenTelemetry | 14 jours | Aucune (identifiants pseudonymisés) |
| Journaux techniques | JSON structuré | 90 jours | Interdites (essai de journalisation) |
| Journal d'audit métier | Base, chaîné (US-301) | ≥ 12 mois, paramétrable | Références seulement |
| Sondes synthétiques | Deux régions | 13 mois | Compte de démonstration |

Tableau de bord SLO par tenant, accessible au super-admin; rapport mensuel SLA transmis à
l'organisme (US-307).
