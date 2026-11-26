# 15. Hébergement de production sur Microsoft Azure (régions canadiennes)

> Établi le 2026-11-26 (ADR-0133, US-516), après la décision du soumissionnaire de retenir **Microsoft Azure** comme
> hébergeur de production (E-10). Ce document est une **cible**, non une infrastructure en service : aucun abonnement
> n'est souscrit à cette date, aucune ressource n'existe, aucune mesure n'a été faite sur Azure. Ce qui exige
> l'abonnement, un essai sur l'hébergement réel ou une pièce de Microsoft est marqué ⛔.
>
> **Développement et démonstration** : serveur OVH de Beauharnois ([`docs/deploiement/01-ovh-vps.md`](../../../deploiement/01-ovh-vps.md)),
> pile unique, sans redondance — jamais présenté comme la production.
>
> Documents liés : `08_disponibilite_continuite_slo.md` (SLO, RTO, RPO, relève), `09_deploiement.md` (environnements,
> topologie logique), `11_fiche_reseau_et_securite_des_postes.md` (réseau côté poste), `11_supervision_et_rapport_operationnel.md`,
> `05_gouvernance/10_gouvernance_raci_tiers_et_composantes.md` (matrice des responsabilités).

| Critère du Devis | Section |
|---|---|
| 13.3 Matrice des responsabilités (lignes de l'hébergeur) | § 6 |
| 13.4 Aucune infrastructure chez l'organisme | §§ 1, 3 |
| 13.7 Capacité, redondance | §§ 3, 7 |
| 13.8 Rapport opérationnel (sources) | § 8 |
| 13.9 Schéma physique, flux, ports, frontières de responsabilité | §§ 3, 4 |
| 16.14 Journaux protégés et horodatés | § 9 |
| 17.2 à 17.5 RPO, RTO, sauvegardes, redondance | § 5 |
| 20.3 Données au Canada | § 1 |
| 22.4 Suppression chez le sous-traitant | § 10 |
| 23.10 Prérequis réseau (côté hébergement) | § 4 |

---

## 1. Régions et résidence des données

| Rôle | Région Azure | Lieu | Zones de disponibilité |
|---|---|---|---|
| Principale | **Canada Central** (`canadacentral`) | Toronto (Ontario) | Trois zones utilisées |
| Relève | **Canada East** (`canadaeast`) | Québec (Québec) | Aucune à la date de rédaction (à revérifier à la souscription) |

- Les deux régions forment une **paire de régions** Azure : les services à réplication géographique (stockage,
  sauvegardes géoredondantes de la base, coffre de clés) répliquent de l'une vers l'autre, sans sortir du Canada.
- **Azure Policy « emplacements autorisés »** affectée en refus à chaque abonnement : `canadacentral`, `canadaeast`
  seulement. Une ressource créée ailleurs est refusée à la création.
- **Services globaux** sans donnée de l'organisme : Azure DNS et Traffic Manager (noms, santé des points d'entrée),
  Entra ID (comptes du **personnel d'exploitation** du soumissionnaire, non ceux des utilisateurs de l'organisme, qui
  se connectent par le fournisseur d'identités de leur établissement, ADR-0025). À confirmer par les conditions de
  l'abonnement ⛔.
- **Aucun point de présence mondial** ne termine le TLS : l'entrée publique est régionale (Application Gateway en
  Canada Central). Azure Front Door est écarté pour ce motif (ADR-0133).
- **Rien chez l'organisme** (13.4) : toute la plateforme vit dans les abonnements du soumissionnaire. La passerelle
  d'interface éventuelle (QR-31) serait, elle aussi, hébergée dans le réseau virtuel de production.

## 2. Services retenus

Le tableau de correspondance complet, avec les adaptateurs existants et les écarts, est à **ADR-0133 § 2**. En bref :

| Couche | Service Azure |
|---|---|
| Entrée publique, TLS, pare-feu applicatif | Application Gateway v2 + WAF (redondant interzone); Azure DDoS Network Protection à évaluer (coût à établir) |
| Média des appels (TURN 443, UDP 30300, TCP 7981) | Azure Load Balancer Standard, adresse IP publique dédiée |
| Calcul | Azure Kubernetes Service (AKS), grappe privée, nœuds sur trois zones, identité de charge de travail |
| Base de données | Azure Database for PostgreSQL – Flexible Server 16, HA redondante interzone, réplique interrégion, sauvegardes géoredondantes |
| Clés et secrets | Azure Key Vault Premium (clés protégées par HSM) |
| Objets | Azure Blob Storage (RA-GZRS); conteneurs à immuabilité verrouillée pour les témoins du journal et la copie des sauvegardes |
| Images | Azure Container Registry Premium, géorépliqué |
| Supervision | Prometheus et Alertmanager dans AKS; Azure Monitor (service géré pour Prometheus, Log Analytics); Azure Managed Grafana |
| Posture de sécurité | Microsoft Defender for Cloud |
| Administration | Azure Bastion, Privileged Identity Management (Entra ID) |
| Bascule entre régions | Azure DNS + Traffic Manager (priorité) |

## 3. Schéma physique et frontières de responsabilité (13.9)

```mermaid
flowchart TB
  P[Postes et appareils<br/>réseau de l'organisme / Internet] -->|443 HTTPS, WSS| TM{{Azure DNS + Traffic Manager<br/>priorité : Canada Central}}
  P -->|443 TURN/TLS · 30300 UDP · 7981 TCP| LBM
  subgraph SOUM["Abonnement de production du SOUMISSIONNAIRE — Microsoft : infrastructure physique, hôtes, plateforme des services gérés"]
    subgraph CC["Canada Central — Toronto · zones 1, 2, 3"]
      AGW[Application Gateway v2 + WAF<br/>TLS 1.2+, interzone]
      LBM[Load Balancer Standard<br/>IP publique du média]
      subgraph VNET[Réseau virtuel privé]
        subgraph AKS[AKS — nœuds sur 3 zones]
          UI[Interface nginx ×2+]
          API[API Spring Boot ×3+]
          RT[Courtier Artemis<br/>primaire/secours]
          MED[LiveKit + coturn]
          AV[ClamAV]
          CARTO[OSRM · VROOM · géocodeur · tuiles]
          OBS[Prometheus + Alertmanager]
        end
        PG[(Flexible Server<br/>primaire zone 1)]
        PGS[(Réplique synchrone<br/>zone 2)]
        PE[Points de terminaison privés<br/>Key Vault · Blob · ACR]
      end
      KV[Key Vault Premium]
      BLOB[(Blob RA-GZRS<br/>pièces jointes)]
      IMM[(Blob immuable verrouillé<br/>témoins du journal)]
      MON[Azure Monitor · Log Analytics<br/>Managed Grafana · Defender for Cloud]
      BAS[Azure Bastion + PIM]
    end
    subgraph CE[Canada East — Québec · relève]
      AGW2[Application Gateway en attente]
      AKS2[AKS réduit — sondes synthétiques]
      PGR[(Réplique interrégion<br/>asynchrone)]
      GEO[(Sauvegardes géoredondantes<br/>de la base)]
      BLOB2[(Réplique du stockage)]
      IMM2[(Blob immuable verrouillé<br/>copie des sauvegardes)]
    end
  end
  TM --> AGW
  TM -.relève.-> AGW2
  AGW --> UI --> API
  AGW -->|/rtc| MED
  LBM --> MED
  API --> PG & PE & RT & AV & CARTO
  PE --> KV & BLOB
  API --> IMM
  PG -- synchrone --> PGS
  PG -. asynchrone .-> PGR
  PG -. géoredondance .-> GEO
  PG -. copie immuable .-> IMM2
  BLOB -. réplication .-> BLOB2
  OBS --> MON
  AKS2 -. sondes .-> AGW
  BAS -. administration .-> AKS & PG
```

**Frontières de responsabilité.** Tout ce qui est dans le cadre « Abonnement de production » est sous la
responsabilité (**A**) du soumissionnaire. Microsoft réalise (**R**) l'infrastructure physique des deux régions, les
hôtes, l'hyperviseur, le réseau de la plateforme, le plan de contrôle d'AKS et la plateforme des services gérés
(Flexible Server, Key Vault, stockage, Application Gateway). L'organisme est hors du cadre : il n'héberge rien et
n'administre rien (13.4, 13.7). Détail par domaine au § 6.

**Isolation** (13.9) : les trois barrières logiques de `05` § 5.7 (établissement tiré de la session, filtre
applicatif, RLS PostgreSQL d'ADR-0090) sont inchangées. S'y ajoutent, côté Azure : base, coffre, stockage et registre
joignables **seulement par points de terminaison privés**; grappe AKS privée; espaces de noms Kubernetes et
politiques réseau par fonction; abonnements distincts par environnement (§ 1 d'ADR-0133).

## 4. Ports et protocoles (13.9, 23.10)

### 4.1 Entrées publiques

| Port | Protocole | Point d'entrée Azure | Vers | Rôle |
|---|---|---|---|---|
| 443 | TCP, TLS 1.2/1.3 (HTTPS, WSS) | Application Gateway v2 + WAF | Interface nginx 8080, API 8080, `/ws/telesoin`, `/rtc` (relais TLS de LiveKit 7443) | Application, API, temps réel, signalisation des appels |
| 80 | TCP | Application Gateway | — | Redirection vers 443 seulement |
| 443 | TCP, TURN sur TLS (passage TLS en couche 4) | Load Balancer Standard, IP dédiée | coturn 5349 | Média relayé (poste limité au 443, ADR-0048) |
| 30300 | UDP | Load Balancer Standard, IP dédiée | LiveKit | Média direct, facultatif |
| 7981 | TCP | Load Balancer Standard, IP dédiée | LiveKit | Repli TCP du média, facultatif |

L'adresse IP dédiée au média règle le reste « 443 public du relais » de la fiche réseau (`11_fiche_reseau…` § 3) :
aucun aiguillage SNI n'est nécessaire. Non éprouvé sur Azure ⛔.

### 4.2 Flux internes (réseau virtuel privé)

| Origine | Destination | Port | Protocole |
|---|---|---|---|
| Application Gateway | Interface, API (AKS) | 8080 | HTTPS (chiffrement de bout en bout vers le service, certificat interne) |
| API | Flexible Server | 5432 | PostgreSQL sur TLS vérifié (ADR-0116) |
| API | Key Vault, Blob, ACR (points privés) | 443 | HTTPS, identité de charge de travail |
| API | Courtier Artemis | 61614 | STOMP sur TLS (ADR-0131) |
| API | ClamAV | 3311 | TLS (ADR-0131) |
| API | LiveKit | 7443 | HTTPS (ADR-0131) |
| API | OSRM, VROOM, géocodeur | ports du service | HTTP interne à l'espace de noms (à passer en TLS selon le schéma d'ADR-0131) |
| Prometheus | API (`/actuator/prometheus`, jeton) | 8080 | HTTPS |
| Prometheus | Azure Monitor (écriture distante) | 443 | HTTPS, identité gérée |
| Alertmanager | Récepteur des incidents de l'API | 8080 | HTTPS, jeton propre (ADR-0100) |
| API | Relais SMTP de l'établissement, fournisseur d'identités, interfaces de l'organisme | selon l'interface | Sorties nommées par liste blanche (pare-feu de sortie) |
| Bastion | Nœuds AKS, outils d'administration | 22 / 443 | SSH / HTTPS, juste-à-temps |

### 4.3 DNS et certificats

- Noms publics dans **Azure DNS**; Traffic Manager oriente vers Canada Central, Canada East en relève.
- Certificats publics conservés au **Key Vault**, lus par Application Gateway (identité gérée); autorité retenue et
  enregistrement CAA à fixer avec les noms définitifs (E-13) ⛔.
- Autorité interne des liens de service : à établir (certificats émis par Key Vault, ou gestionnaire de certificats
  dans AKS); remplace l'autorité d'essai du bac à sable.

## 5. Continuité : RPO, RTO et mécanismes (17.2 à 17.5)

Les cibles sont celles de `08` § 8.3; seul le mécanisme Azure est nommé ici. **Aucune n'est mesurée sur Azure.**

| Scénario | RTO | RPO | Mécanisme Azure | Preuve à produire ⛔ |
|---|---|---|---|---|
| Perte d'une instance applicative | < 1 min | 0 | Plusieurs répliques AKS sur trois zones, sondes `readiness` (ADR-0049) | Arrêt d'un nœud en charge |
| Perte de la base primaire (zone) | < 5 min | 0 | Flexible Server HA redondante interzone : réplique **synchrone**, bascule automatique | Bascule forcée mesurée |
| Corruption logique | 2 h | 15 min | Restauration à un instant donné de Flexible Server (rétention à régler, jusqu'à 35 jours) | Restauration mesurée, vérification table par table (outil d'ADR-0107) |
| Perte de la région principale | 2 h | 15 min | Promotion de la réplique interrégion en Canada East; à défaut, restauration géographique des sauvegardes géoredondantes; bascule Traffic Manager | Exercice de relève annuel (`08` § 8.4); retard de réplique surveillé (alerte au-delà de 5 min) |
| Perte du stockage objet | 2 h | 15 min | RA-GZRS (réplication asynchrone vers Canada East), versionnement | Heure de dernière synchronisation surveillée — Microsoft ne la garantit pas |
| Rançongiciel | 4 h | **1 h** (Devis 17.2) | Copie immuable indépendante des sauvegardes (Blob verrouillé, compte distinct); **repli** pgBackRest `azure` si le service géré ne tient pas 1 h (ADR-0133 § 3) | Essai de restauration depuis la copie immuable, RPO mesuré |

**Disponibilité (17.1)** : la redondance de zone de chaque service et la relève régionale servent la cible de 99,9 %.
Les niveaux de service publiés par Microsoft pour chaque service retenu sont à joindre avec l'abonnement ⛔; ils ne
remplacent pas la mesure de bout en bout (SLO-1, SLO-2). La fenêtre de maintenance de Flexible Server est choisie par
le soumissionnaire; le préavis de Microsoft est à confronter aux 7 jours civils et aux 4 h par mois exigés.

**Sauvegardes (17.4)** : automatiques (service géré), chiffrées (clé gérée par le client), isolées (copie
immuable verrouillée sous un compte distinct), sans impact (prises par la plateforme), restaurations éprouvées
selon le calendrier de `08` § 8.4. La durée du verrou suit la conservation fixée par l'organisme.

## 6. Responsabilités partagées par domaine (13.3)

Reprend les lignes **HÉB** de la matrice (`10_gouvernance…` § 2). SOUM reste **A** partout.

| # | Domaine | Microsoft (R) | Soumissionnaire (R) |
|---:|---|---|---|
| 2 | Systèmes d'exploitation | Hôtes, hyperviseur; système de Flexible Server; image de nœud AKS publiée | Mise à niveau des images de nœud (canal automatique), images de conteneur |
| 3 | Bases de données | Moteur, correctifs mineurs pendant la fenêtre choisie, réplication, sauvegardes gérées | Schéma (Liquibase), rôles et RLS, réglages, fenêtre de maintenance, montées de version majeure, restaurations |
| 5 | Infrastructure | Centres de données, réseau de la plateforme, plan de contrôle d'AKS, Application Gateway et Load Balancer | Réseau virtuel, règles, WAF, dimensionnement, infrastructure en code |
| 6 | Stockage | Durabilité, réplication, chiffrement de service | Comptes, politiques d'immuabilité, clés gérées par le client, cycle de vie |
| 10 | Sauvegardes et restaurations | Exécution des sauvegardes gérées et de leur copie géographique | Politique, copie immuable, essais de restauration, consignation |
| 14 | Continuité et reprise | Disponibilité des régions et des zones | Plan de relève, exercices, décision et bascule |

Confirmation écrite de ces lignes : **conditions de l'abonnement** de Microsoft (conditions des produits, addenda sur
la protection des données, niveaux de service) ⛔.

## 7. Capacité (13.7)

- AKS : **mise à l'échelle automatique** de la grappe (nombre de nœuds par zone) et des déploiements (HPA sur
  processeur et sur la latence p95 exposée, ADR-0049); planchers par zone pour tenir la perte d'une zone.
- Flexible Server : taille de calcul et stockage à croissance automatique; seuils d'alerte sur processeur, mémoire,
  connexions et stockage.
- Dimensionnement initial, seuils et coûts : **à établir** après l'essai de charge sur l'abonnement
  (`10_sla_sli_slo_essais_de_charge.md`) ⛔.

## 8. Supervision et rapport opérationnel (13.8, 14.4)

- La chaîne d'ADR-0100 est **conservée telle quelle** : Prometheus dans AKS évalue les règles versionnées, Alertmanager
  alimente le récepteur Télésoin (registre des incidents, délais P1/P2).
- Conservation des métriques : écriture distante vers Azure Monitor (service géré pour Prometheus); la durée de
  conservation offerte est à vérifier contre les **13 mois** exigés par le rapport.
- Sondes synthétiques **depuis Canada East** vers le point public de Canada Central (deux régions canadiennes, exigées par
  `11_supervision…` § 11.2).
- Journaux des conteneurs et de la plateforme dans Log Analytics (Canada Central); Defender for Cloud pour la posture
  et les vulnérabilités des images et des nœuds (16.4).

## 9. Journalisation (16.14)

- Journal d'utilisation chaîné en base (ADR-0013), inchangé.
- **Témoins externes** (ADR-0115, ADR-0134) : conteneur Blob à immuabilité au niveau de la version, politique de
  rétention temporelle par défaut **verrouillée** ≥ 366 jours, posée par l'exploitation sur le plan de contrôle.
  Adaptateur `CoffreDesAncragesAzureBlob` derrière le port `CoffreDesAncrages`, choisi par
  `TELESOIN_ANCRAGE_TYPE=azure-blob` (adresse : point Blob du compte; `TELESOIN_ANCRAGE_SEAU` : le conteneur;
  identité gérée, rôle *Storage Blob Data Contributor* sur ce seul conteneur). Il n'écrase jamais (`If-None-Match: *`),
  refuse de démarrer si le conteneur n'a pas l'immuabilité au niveau de la version, et relit chaque témoin déposé :
  rétention `Locked` d'au moins 366 jours depuis sa création, sinon refus. Contrat du port éprouvé en mémoire, sur
  MinIO (S3) et sur Azurite; Azurite n'appliquant aucune politique d'immuabilité, leur effet réel (refus de
  suppression, versions retenues, en-têtes renvoyés) est à constater sur l'abonnement ⛔.
- Horloge : synchronisation de l'heure des hôtes par la plateforme Azure (nœuds AKS et services gérés); attestation de
  Microsoft à joindre ⛔.
- Accès : rôles Azure limités, lecture des journaux de la plateforme sous PIM.

## 10. Suppression en fin de contrat (22.4)

Procédure : `05_gouvernance/22_procedure_de_destruction_en_fin_de_contrat.md`. Côté Azure :

| Emplacement | Moyen |
|---|---|
| Base en service et sa réplique synchrone | Effacement vérifié (procédure § 2), puis suppression du serveur |
| Réplique interrégion, sauvegardes géoredondantes | Suppression de la réplique; sauvegardes gérées expirées à l'échéance de leur rétention, illisibles dès la destruction de la clé de l'établissement (ADR-0060) |
| Copie immuable et témoins | Expiration à l'échéance du verrou (indestructible avant), illisible une fois la clé détruite |
| Pièces jointes (RA-GZRS) | Suppression du conteneur de l'établissement, chiffré par sa clé |
| Clés (Key Vault) | Destruction de la clé de l'établissement, puis purge à l'expiration de la suppression réversible |
| Supports physiques | Microsoft, selon ses engagements de destruction ⛔ (à joindre) |

## 11. Ce qui reste externe (⛔)

| Reste | Pourquoi externe | Critères |
|---|---|---|
| Souscrire les abonnements Azure (production, préproduction, test et formation) | Contrat du soumissionnaire avec Microsoft | Tous |
| Essais sur l'hébergement réel : bascule de zone, relève en Canada East, restaurations mesurées, scan TLS du point public, charge, sondes | Exigent l'abonnement | 13.7, 13.14, 16.9, 17.1 à 17.5, 23.5, 23.10 |
| Engagement écrit de sous-traitance de Microsoft (conditions des produits, addenda sur la protection des données) | Pièce de Microsoft | 13.6, 20.3, 22.4 |
| Attestations SOC 2, ISO 27001 / 27017 / 27018 | Portail de confiance de Microsoft, avec l'abonnement | 13.6, 16.x |
| Qualification pour la cote Pb-E-M | Organisme ou gouvernement (QR-30) | 20.4 |
| Noms de domaine et certificats publics définitifs | Choix des noms (E-13) | 16.9, 23.10 |
| Coûts | Dimensionnement puis calculateur de prix | Bordereau |
| Effet réel de l'immuabilité verrouillée sur le conteneur des témoins (refus de suppression, versions retenues, en-têtes de politique renvoyés) | Azurite ne l'applique pas; exige le compte de stockage réel (ADR-0134) | 16.14 |
| Rôles prédéfinis réellement portés par `azure_pg_admin`, version du serveur, `log_statement` à `none` | Constat sur le serveur réel; l'essai vaut pour le cas le plus strict (ADR-0134) | 16.12, 18.11 |

Restes logiciels nommés par ce choix : manifestes Kubernetes — **réalisés le 2026-11-26 (ADR-0136)** : chart Helm
`telesoin/deploiement/kubernetes/telesoin`, vérifié sur une grappe locale, guide [`docs/deploiement/04-azure-aks.md`](../../../deploiement/04-azure-aks.md). **Réalisés le 2026-11-26 (ADR-0134)** :
l'adaptateur Azure Blob du coffre des témoins, et l'essai des migrations sous un administrateur non super-utilisateur
(§ 12).

## 12. Base sans super-utilisateur (Flexible Server, ADR-0134)

L'administrateur du serveur Flexible Server est `NOSUPERUSER INHERIT CREATEDB CREATEROLE`, membre d'`azure_pg_admin`;
seul Microsoft est super-utilisateur. L'essai `MigrationsSansSuperUtilisateurSurPostgresTest` rejoue ce modèle (avec
un `azure_pg_admin` sans aucun rôle prédéfini, le cas le plus strict) : création de la base, compte d'exécution
(`compte-d-execution.sh`, ADR-0114), **toutes** les migrations Liquibase, puis l'application sous
`telesoin_execution`.

- **`azure.extensions` : vide.** Aucune migration ne crée d'extension (`plpgsql` est intégrée; `gen_random_uuid()` est
  du cœur de PostgreSQL). `shared_preload_libraries` n'a rien à porter pour Télésoin.
- **Aucune migration corrigée** : aucune n'exige le super-utilisateur (ni `ALTER SYSTEM`, ni attribut réservé).
- **Paramètre de serveur** : `log_statement` reste à `none` (défaut d'Azure) — le script du compte d'exécution ne peut
  plus masquer lui-même son `ALTER ROLE … PASSWORD` des journaux, ce réglage étant réservé au super-utilisateur.
- **Outillage corrigé** : le script du compte d'exécution ne nomme plus `SUPERUSER`, `REPLICATION` ni `BYPASSRLS` que
  s'ils sont portés; l'anonymisation d'une copie (16.12) lève les déclencheurs d'ajout seul table par table, sous le
  propriétaire, et les rétablit avant la validation (`AnonymisationSansSuperUtilisateurSurPostgresTest`).
- La révocation d'un compte de lecture analytique n'interrompt ses sessions ouvertes que si `azure_pg_admin` porte
  `pg_signal_backend`; sinon elles perdent l'accès avec le groupe (comportement prévu par Liquibase 139).
