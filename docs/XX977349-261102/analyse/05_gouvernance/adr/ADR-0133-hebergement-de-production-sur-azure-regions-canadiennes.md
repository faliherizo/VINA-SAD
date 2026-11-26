# ADR-0133 — Hébergement de production sur Microsoft Azure, régions canadiennes

- **Statut** : Accepté pour le choix de l'hébergeur (décision du soumissionnaire du 2026-11-26, E-10 tranché);
  Proposé pour le détail des services, à confirmer à la souscription de l'abonnement
- **Date** : 2026-11-26
- **Exigences** : Devis **13.2, 13.3, 13.4, 13.6, 13.7, 13.8, 13.9, 13.14**, 14.4, 14.6, 16.4, 16.7, 16.8, 16.9,
  16.14, **17.1 à 17.5**, 18.10, 18.11, 19.2, **20.3, 20.4**, 22.4, 23.5, 23.10
- **S'appuie sur** : ADR-0048 (relais TURN sur 443/TLS), ADR-0049 (haute disponibilité de l'API), ADR-0060 (coffre
  de clés Azure Key Vault), ADR-0061 (pièces jointes sur Azure Blob Storage), ADR-0100 (supervision et registre des
  incidents), ADR-0107 (sauvegardes immuables, restauration éprouvée, relais TLS), ADR-0114 (comptes de la base
  séparés), ADR-0115 (témoins externes du journal), ADR-0116 (TLS vers PostgreSQL), ADR-0131 (courtier temps réel,
  liens internes en TLS)
- **Migration** : aucune
- **Story** : US-516 (cible d'hébergement de production et dossier prêt à signer)
- **Livrable** : [`02_architecture/15_hebergement_de_production_azure.md`](../../02_architecture/15_hebergement_de_production_azure.md)

## Contexte et problème

Jusqu'ici, la matrice des exigences laissait l'hébergeur « à désigner » (E-10, Q-13.3, QR-30) : la matrice des
responsabilités (13.3), le schéma physique (13.9), la capacité (13.7), la relève (17.2 à 17.5), la résidence des
données (20.3) et les engagements des sous-traitants (22.4) n'avaient pas de destinataire. Les mécanismes, eux,
sont éprouvés en bac à sable : sauvegardes immuables et restauration (ADR-0107), témoins du journal (ADR-0115),
coffre de clés (ADR-0060), pièces jointes chiffrées (ADR-0061), supervision (ADR-0100).

Le 2026-11-26, le soumissionnaire a tranché : **la production est hébergée sur Microsoft Azure, dans les régions
canadiennes**. Le serveur OVH de Beauharnois (`docs/deploiement/01-ovh-vps.md`) reste l'hébergement de
**développement et de démonstration**; il n'est jamais présenté comme la production.

Il reste à fixer quels services Azure portent chaque pièce de la pile existante, ce que ce choix change pour les
adaptateurs déjà écrits, et ce qui ne pourra être démontré qu'avec l'abonnement réel.

## Facteurs de décision

- Résidence au Canada de **toutes** les données de l'organisme, sauvegardes, relève et journaux compris (20.3).
- RPO 1 h et RTO 4 h (17.2, 17.3), cibles plus fines du document `08` § 8.3, disponibilité de 99,9 % (17.1).
- Deux régions canadiennes distinctes pour la relève (`08` § 8.4).
- Réutiliser les adaptateurs existants plutôt qu'en écrire de nouveaux; nommer ceux qui manquent.
- Ne pas faire porter à l'organisme l'acquisition ou l'administration de ressources (13.4, 13.7).

## Décision

### 1. Hébergeur et régions

- **Hébergeur de production** : Microsoft Azure, sous-traitant du soumissionnaire (13.6). Le soumissionnaire reste
  **A** sur chaque domaine de la matrice des responsabilités; Microsoft est **R** sur l'infrastructure physique,
  les hôtes et la plateforme des services gérés.
- **Région principale : Canada Central (Toronto)**, sur ses trois zones de disponibilité.
- **Région de relève : Canada East (Québec)**, région jumelée de Canada Central. Canada East n'offrait pas de zones de
  disponibilité à la date de rédaction (à revérifier à la souscription) : la relève y fonctionne sans redondance de
  zone, ce qui est admis pour un mode dégradé temporaire.
- **Résidence imposée par politique** : une Azure Policy « emplacements autorisés » limitée à `canadacentral` et
  `canadaeast` est affectée à l'abonnement, en refus. Les services globaux retenus (Azure DNS, Traffic Manager,
  Entra ID des comptes d'exploitation) ne reçoivent **aucune** donnée de l'organisme; ce point est à faire confirmer
  par les conditions de l'abonnement (⛔).
- **Abonnements distincts** par environnement : production, préproduction, test et formation (13.14, `09` § 9.1).

### 2. Correspondance entre la pile et les services Azure

| Pièce de la pile | Service Azure retenu | Adaptateur ou réglage existant | Écart |
|---|---|---|---|
| Interface web (nginx), API Spring Boot, ordonnanceur | **Azure Kubernetes Service (AKS)**, nœuds sur les trois zones de Canada Central, grappe privée, identité de charge de travail | Images du dépôt; `readiness` et arrêt gracieux (ADR-0049) | Manifestes Kubernetes à écrire (aucun dans le dépôt) — **réalisés par ADR-0136** (chart Helm, installation sur l'abonnement ⛔) |
| Serveur média LiveKit et relais TURN coturn | AKS (groupe de nœuds dédié) derrière **Azure Load Balancer Standard** avec une **adresse IP publique dédiée** au 443 du relais | `docker-compose.relais.yml`, ADR-0048, ADR-0131 | Passage TLS de bout en bout en couche 4, non éprouvé sur Azure |
| Courtier temps réel ActiveMQ Artemis | AKS, paire primaire / secours | Profil `courtier`, ADR-0131 | Haute disponibilité d'Artemis non éprouvée |
| Antivirus (ClamAV, D-11) et moteurs cartographiques (OSRM, VROOM, géocodeur, archive PMTiles) | AKS | ADR-0094, ADR-0062, ADR-0097 | Produit antivirus et extrait cartographique de la région complète inchangés (D-11, E-11) |
| PostgreSQL 16 | **Azure Database for PostgreSQL – Flexible Server**, **haute disponibilité redondante interzone** (réplique synchrone dans une autre zone, bascule automatique), accès privé seulement; **réplique en lecture interrégion** en Canada East; **sauvegardes géoredondantes** | RLS (ADR-0090), compte d'exécution séparé (ADR-0114), TLS vérifié (ADR-0116) | Migrations Liquibase sous un administrateur non superutilisateur (`azure_pg_admin`) à éprouver — **éprouvé par ADR-0134** (aucune extension requise; script du compte d'exécution et anonymisation corrigés); autorité du certificat de la base à configurer |
| Coffre de clés | **Azure Key Vault Premium** (clés protégées par HSM), Canada Central | `ServiceDeClesAzureKeyVault` (ADR-0060), identité gérée par `DefaultAzureCredential`; sel de pseudonymisation (ADR-0101) | Aucun pour l'adaptateur; Managed HSM seulement si l'organisme exige un HSM dédié (adaptateur non éprouvé contre lui) |
| Pièces jointes chiffrées | **Azure Blob Storage**, compte en stockage géoredondant interzone avec accès en lecture (RA-GZRS) | `EntrepotDeDocumentsAzureBlob` (ADR-0061, éprouvé sur Azurite) | Aucun pour l'adaptateur |
| Témoins externes du journal (16.14) | Blob Storage, conteneur à **immuabilité au niveau de la version**, politique de rétention temporelle **verrouillée** ≥ 366 jours | Port `CoffreDesAncrages` et son contrat (ADR-0115) | **Azure Blob ne parle pas l'API S3** : l'adaptateur `CoffreDesAncragesS3` ne s'y branche pas. Un adaptateur Blob est à écrire derrière le même port et sous le même contrat (vérifier, avant tout dépôt, que la politique est verrouillée et ≥ 366 jours). Aucune passerelle S3 n'est retenue. **Réalisé par ADR-0134** (`CoffreDesAncragesAzureBlob`, essai sur l'abonnement ⛔) |
| Sauvegardes de la base (17.2, 17.4) | Sauvegardes gérées de Flexible Server (restauration à un instant donné, copie géoredondante en Canada East) **et** copie immuable indépendante (§ 3) | ADR-0107 : procédure, preuve d'immuabilité et vérification table par table | Voir § 3 |
| Terminaison TLS publique et pare-feu applicatif | **Azure Application Gateway v2 avec WAF**, redondant interzone, en Canada Central; politique TLS 1.2 minimum, suites de la liste du relais (ADR-0107); certificats au Key Vault | Réglages du relais nginx (`RelaisTlsTest`) | Équivalence des suites et de l'agrafage OCSP à vérifier par un scan du point public; authentification mutuelle (19.2) non éprouvée |
| Bascule entre régions | Azure DNS et Traffic Manager (routage par priorité) | `08` § 8.4 | — |
| Supervision (13.8, 14.4) | Prometheus et Alertmanager **dans AKS**, qui évaluent les règles versionnées d'ADR-0100 et alimentent le récepteur Télésoin; écriture distante vers un espace **Azure Monitor (service géré pour Prometheus)** pour la conservation; **Azure Managed Grafana**; journaux des conteneurs dans Log Analytics (Canada Central); sondes synthétiques depuis Canada East vers Canada Central | Règles éprouvées par `promtool test rules`, récepteur webhook (ADR-0100) | Les alertes natives d'Azure Monitor ont un autre format que celui qu'accepte le récepteur : elles ne le remplacent pas sans adaptateur |
| Sécurité de la posture (16.4) | **Microsoft Defender for Cloud** (posture, conteneurs, registre, stockage, Key Vault, bases relationnelles) | Porte de sécurité du dépôt (ADR-0106) | À activer sur l'abonnement |
| Registre d'images | Azure Container Registry Premium, géorépliqué en Canada East | Images du dépôt | — |
| Administration (16.7, 18.10) | **Azure Bastion** (offre permettant l'enregistrement des sessions), **Privileged Identity Management** d'Entra ID (accès juste-à-temps, MFA, double approbation), comptes « bris de glace » distincts | Procédure PAM (`13_acces_privilegies…` § 1) | Conservation des sessions (Q-16.7b) |
| Chiffrement au repos (16.8) | Chiffrement de service d'Azure sur disques, stockage et base, **clés gérées par le client** au Key Vault | Clé par établissement en enveloppe (ADR-0060) | À démontrer sur l'abonnement |
| Horloge (16.14) | Synchronisation de l'heure des hôtes par la plateforme Azure | Horodatage UTC de l'application | Attestation de Microsoft à joindre |

### 3. Sauvegardes et RPO : ce que le service géré change à ADR-0107

ADR-0107 a éprouvé pgBackRest **dans l'image de la base**, avec `archive_command` vers un coffre S3 à verrou
COMPLIANCE. Flexible Server est un service géré : il **ne permet pas** de poser un `archive_command` ni d'installer
pgBackRest sur le serveur. Conséquences retenues :

1. **Perte de zone, corruption logique, perte de région** : mécanismes gérés de Flexible Server (réplique synchrone
   interzone, restauration à un instant donné, réplique interrégion et sauvegardes géoredondantes en Canada East).
   Les cibles de `08` § 8.3 sont conservées; elles devront être **mesurées** sur l'abonnement, Microsoft ne garantissant
   pas contractuellement le retard d'une réplique asynchrone.
2. **Rançongiciel (RPO 1 h du Devis 17.2)** : il faut une copie que les comptes de l'abonnement ne peuvent ni purger
   ni raccourcir avant échéance. La voie retenue est une copie immuable des sauvegardes de la base dans un stockage
   Azure à immuabilité **verrouillée**, avec un compte de sauvegarde distinct; la fréquence qu'offre réellement le
   service géré, et donc le RPO tenu, est **à établir à l'essai** (⛔). **Repli décidé d'avance** si l'essai ne tient
   pas 1 h : PostgreSQL 16 autogéré (même image que le bac à sable) sur AKS, avec pgBackRest en dépôt de type
   `azure` vers un conteneur Blob à immuabilité verrouillée — le mécanisme d'ADR-0107 reste alors entier, seul le
   type de dépôt change. Ce repli ferait perdre la haute disponibilité gérée : il demanderait une réplique synchrone
   administrée par le soumissionnaire.
3. L'immuabilité au niveau de la version **verrouillée** d'Azure Blob est retenue comme l'équivalent du mode
   COMPLIANCE de S3 (ni le titulaire du compte ni Microsoft ne lèvent la rétention avant échéance). Cette équivalence
   est **documentée, non éprouvée** dans le dépôt : la preuve rejouable `eprouver-l-immuabilite.sh` parle S3.

### 4. Responsabilités partagées

Les lignes **HÉB** de la matrice des responsabilités (`10_gouvernance…` § 2) sont attribuées à Microsoft selon le
modèle des services retenus : infrastructure physique, hôtes, hyperviseur, réseau de la plateforme, plan de contrôle
d'AKS, système et moteur de Flexible Server (correctifs mineurs pendant la fenêtre choisie par le soumissionnaire),
réplication du stockage. Le soumissionnaire réalise tout le reste : charges de travail, images des nœuds (canal de
mise à niveau automatique), réseau virtuel et règles, identités, clés, politique de sauvegarde, supervision,
incidents, relève. Le détail par domaine est au livrable `15`, § 6.

### 5. Ce que ce choix ne règle pas (⛔, externe)

- **Abonnement à souscrire** (contrat Microsoft du soumissionnaire) : sans lui, aucun essai sur l'hébergement réel —
  bascule de zone, relève en Canada East, restauration mesurée, scan TLS du point public, charge, sondes.
- **Engagement écrit de sous-traitance** de Microsoft (conditions des produits et addenda sur la protection des
  données) : résidence, confidentialité, suppression en fin de contrat (22.4), à joindre.
- **Attestations** SOC 2 et ISO 27001 / 27017 / 27018 de Microsoft, à tirer du portail de confiance de Microsoft
  avec l'abonnement et à joindre; aucune n'est au dépôt.
- **Qualification au regard de la cote Pb-E-M** (20.4, QR-30) : à confirmer par l'organisme ou le gouvernement.
- **Coûts** : à établir après dimensionnement (calculateur de prix d'Azure); aucun montant n'est inscrit ici.
- **Préavis de maintenance** de Microsoft à confronter aux 7 jours civils et aux 4 h par mois du 17.1.

## Options écartées

- **OVH (VPS ou Public Cloud) en production** : le VPS de Beauharnois est un serveur unique — ni zones, ni deuxième
  région canadienne gérée, ni base gérée en haute disponibilité, ni coffre de clés compatible avec l'adaptateur
  existant. Il reste l'hébergement de développement et de démonstration.
- **Amazon Web Services (Canada Central, Calgary)** : deux régions canadiennes aussi, et le verrou S3 que parlent
  directement pgBackRest et `CoffreDesAncragesS3`. Écarté par la décision du soumissionnaire; techniquement, il aurait
  obligé à réécrire les adaptateurs du coffre de clés (ADR-0060) et des pièces jointes (ADR-0061), déjà écrits pour
  Azure.
- **Hébergeur souverain québécois ou canadien (centre de données privé, infonuagique d'un fournisseur local)** :
  résidence plus simple à démontrer, mais en général sans base PostgreSQL gérée en haute disponibilité de zone, sans
  stockage objet à immuabilité verrouillée ni coffre HSM disponibles dans deux régions, ce qui aurait laissé au
  soumissionnaire l'exploitation de toutes ces pièces. Réévaluable si la cote Pb-E-M l'exige (QR-30).
- **Azure Front Door avec WAF** comme point d'entrée : service mondial, le TLS y est terminé au point de présence le
  plus proche de l'utilisateur, possiblement hors du Canada — contraire à 20.3 pour des données en clair. Application
  Gateway, régional, le remplace.
- **Azure Container Apps** au lieu d'AKS : plus simple, mais le relais TURN et le serveur média demandent une entrée
  de couche 4 dédiée et les relais TLS de service d'ADR-0131 des conteneurs voisins; AKS les porte sans contorsion.
- **Passerelle S3 devant Azure Blob** (pour garder `CoffreDesAncragesS3` et pgBackRest en S3) : aucune passerelle
  maintenue ne porte le verrou d'objet de S3 sur Blob; ajouterait une pièce à exploiter. Écartée au profit d'un
  adaptateur Blob derrière le port existant.

## Conséquences

- **Positives** : E-10 est tranché; la matrice des responsabilités, le schéma physique, le tableau des ports, la
  relève et la déclaration de lieu ont un hébergeur nommé; les adaptateurs du coffre de clés et des pièces jointes
  servent tels quels; la résidence est imposée par une politique vérifiable, non par la seule configuration.
- **Négatives** : la sauvegarde de la base ne repose plus sur le mécanisme éprouvé d'ADR-0107 mais sur un service
  géré, dont le RPO en scénario de rançongiciel reste à démontrer (repli décidé, § 3); un adaptateur Blob du coffre des
  témoins et les manifestes Kubernetes sont à écrire; la dépendance envers un seul fournisseur infonuagique est
  inscrite au registre des dépendances (`16_proprietes…` § 3), atténuée par l'export complet et l'architecture en
  ports.
- **Aucun critère ne passe à ✅ par cette décision** : chaque critère touché attend encore l'abonnement, un essai sur
  l'hébergement réel ou une pièce de Microsoft.
