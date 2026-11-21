# Propriété des données, changements de localisation, dépendances et plan de sortie

> Livrable documentaire du Devis, critères **20.1** (propriété, aucune utilisation secondaire),
> **20.5** (changement de localisation, de sous-traitant critique ou de chaîne de service), **20.6**
> (évaluation périodique des risques des tiers et dépendances) et **22.3** (délais, efforts, coûts,
> volumes, canaux et assistance de sortie). Révision 2026-11-20. Ce qui relève de l'hébergeur est
> marqué « à confirmer par l'hébergeur »; les coûts, volumes et fréquences sont « à fixer » (§ 5).

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 20.1 Propriété; aucune utilisation secondaire, analytique ou d'IA sans autorisation écrite | § 1 | Contrat 10.09; ADR-0016, ADR-0027 (`RegistreDesAutorisationsIa`, `AutorisationIaRequise`); export libre par l'établissement (`ExporterLesDonnees`, ADR-0014); extraction d'évaluation pseudonymisée réservée à un rôle de l'établissement (`ROLE_TS_EXTRACTION`, sel `TELESOIN_SEL_PSEUDONYMISATION`) |
| 20.5 Changement de localisation, sous-traitant ou chaîne de service communiqué au préalable | § 2 | Contrat 10.13.02 (liste et modifications préautorisées); `05_processus_de_changement.md` § 1 (changement d'hébergement ou de sous-traitant = majeur); région du contrat du tenant parmi des régions canadiennes configurées (`ContratDeLicence.regionDHebergement`, `telesoin.hebergement.regions`); verrou de lieu des moteurs d'IA (ADR-0027) |
| 20.6 Registre des dépendances, évaluation périodique | § 3 | [10](10_gouvernance_raci_tiers_et_composantes.md) §§ 3, 5; [02](02_nomenclature_logicielle_sbom.md) (nomenclature); [03](03_gestion_des_vulnerabilites_et_correctifs.md), [04](04_registre_des_correctifs.md); [01](01_hypotheses_decisions_risques.md) (registre des risques) |
| 22.3 Plan de sortie | § 4 | `domain/donnees/FinDeContrat`, `application/donnees/ConduireLaFinDeContrat` (échéance de 30 jours, paquet, remise, accusé sur empreinte); `ProducteurDePaquetZip` (CSV, JSON Lines, dictionnaire, manifeste SHA-256; ADR-0014, ADR-0038); `DetruireLesDonnees`, `AttestationEnPdf`; e2e `fin-de-contrat.spec.ts` |

---

## 1. Propriété et absence d'utilisation secondaire (20.1)

**Engagement (à signer)** : l'organisme public demeure propriétaire de ses données, documents,
configurations et métadonnées (Contrat 10.09). Le SOUMISSIONNAIRE n'en fait **aucune utilisation
secondaire, analytique ou d'intelligence artificielle** sans autorisation écrite de l'organisme.

Ce que la solution garantit par construction :

| Garantie | Mécanisme |
|---|---|
| Aucun traitement d'IA par défaut | Module `ia-assistance` inactif; règles locales; modèle sollicité seulement sous autorisation écrite en vigueur au registre (ADR-0016, ADR-0027) |
| Accès libre aux données, sans contrepartie | Export complet par l'administration de l'établissement, à tout moment, journalisé (`EXPORTER_LES_DONNEES`) |
| Configurations et métadonnées incluses | Le paramétrage (référentiels, rôles, formulaires, cycles de vie) est dans les tables de l'établissement et sort avec l'export; dictionnaire généré des commentaires PostgreSQL |
| Analyse statistique | Extraction pseudonymisée **par l'établissement** (rôle d'extraction), non par le fournisseur |
| Accès du fournisseur aux données | Seulement par un accès de soutien approuvé par l'établissement, borné et journalisé (ADR-0037) |

Ce que la solution ne garantit pas seule : les accès d'infrastructure (base, sauvegardes) relèvent
de la procédure des accès privilégiés ([13](13_acces_privilegies_comptes_et_avis_de_vulnerabilite.md) § 1)
et de l'hébergeur.

---

## 2. Procédure de changement de localisation, de sous-traitant critique ou de chaîne de service (20.5)

| # | Étape | Responsable | Référence |
|---:|---|---|---|
| 1 | Identifier le changement : nouvelle région ou nouveau centre d'hébergement, nouveau sous-traitant ou remplacement, nouveau fournisseur de modèle d'IA, nouvel outil de soutien recevant des données | Exploitation / RSI-F | — |
| 2 | Évaluer : lieu (Canada exigé, 20.3), sécurité, contrat (dont « sans entraînement » pour l'IA), RENA (Contrat 10.13.03), effet sur la matrice des responsabilités | RSI-F | [10](10_gouvernance_raci_tiers_et_composantes.md) |
| 3 | **Demande d'autorisation préalable** à l'organisme pour toute modification de la liste des sous-contractants (Contrat 10.13.02) et **avis préalable** pour tout changement de localisation ou de chaîne de service (20.5); délai de préavis *à fixer* (Q-20.5) | Gestionnaire de service | Contrat 10.13.02 |
| 4 | Traiter comme **changement majeur** : comité de changement, acceptation de l'organisme | SOUM, ORG | [05](05_processus_de_changement.md) §§ 1, 5 |
| 5 | Mettre à jour la configuration : régions offertes (`telesoin.hebergement.regions`), région du contrat du tenant, lieu déclaré des moteurs d'IA (le démarrage refuse un lieu hors du Canada) | Exploitation | ADR-0027 |
| 6 | Mettre à jour la liste des tiers, le registre des dépendances (§ 3) et la note de version | Exploitation | — |

Un changement de localisation qui sortirait du Canada est **refusé** : il contreviendrait à 20.3 et
au Contrat 10.23.04; la configuration des moteurs d'IA le refuse déjà au démarrage.

---

## 3. Registre des dépendances et des tiers; évaluation périodique (20.6)

### 3.1 Registre initial

Établi à partir du dépôt; aucune cote de risque n'est inventée : la colonne « Évaluation » se remplit
à la première revue.

| Dépendance | Catégorie | Criticité pour le service | Données reçues | Inventaire source | Évaluation |
|---|---|---|---|---|---|
| Hébergeur canadien | Service infonuagique, sous-traitant | Critique | Toutes | À désigner (QR-30) | À la désignation |
| PostgreSQL | Composant logiciel | Critique | Toutes (exécuté chez l'hébergeur) | Nomenclature, `docker-compose.yml` | Première revue |
| Spring Boot, Java | Composant logiciel | Critique | — | Nomenclature | Première revue (soutien de la branche 3.5 : [10](10_gouvernance_raci_tiers_et_composantes.md) § 5) |
| Angular, nginx | Composant logiciel | Critique | — | Nomenclature | Première revue |
| LiveKit, coturn | Composant logiciel | Élevée (appels) | Flux média chiffrés | `docker-compose*.yml` | Première revue |
| Expo, React Native; magasins d'applications | Composant logiciel, distribution | Élevée (application mobile) | Aucune | Nomenclature, `eas.json` | Première revue |
| Fournisseur d'identités de l'établissement | Service de l'organisme | Critique (connexion) | Identifiant, attributs | ADR-0025 | Hors périmètre du fournisseur; dépendance suivie |
| Relais SMTP de l'établissement | Service de l'organisme | Moyenne | Adresse | `PasserelleCourrielSmtp` | Idem |
| Fournisseur de modèle d'IA | Service tiers | Selon le système | Selon la fiche | [15](15_declaration_de_l_intelligence_artificielle.md) § 4 | Avant toute offre |
| GitHub (dépôt, CI, Dependabot) | Chaîne de livraison | Élevée (livraison) | Aucune | `.github/` | Première revue |
| Billetterie, téléphonie, supervision, coffre, CDN/WAF | Services tiers | À qualifier | Selon l'outil | Non choisis (Q-13.6) | À la sélection |

### 3.2 Évaluation périodique

| Critère d'évaluation | Source |
|---|---|
| Lieu de traitement et de stockage (Canada) | Contrat du tiers, déclaration de lieu |
| Vulnérabilités ouvertes et délais | Registre des correctifs, Dependency-Check, `npm audit`, Trivy |
| Fin de soutien annoncée | Veille des éditeurs ([10](10_gouvernance_raci_tiers_et_composantes.md) § 5) |
| Incidents du tiers ayant touché le service | Registres d'incidents et de sécurité |
| Certifications et attestations du tiers | À obtenir du tiers |
| Solution de remplacement | Ports et adaptateurs : un tiers est un adaptateur remplaçable (ex. moteurs d'IA, passerelle de courriel) |

Fréquence de la revue complète et forme du compte rendu à l'organisme : *à fixer* (Q-20.6). Toute
nouvelle dépendance livrée apparaît à la nomenclature (porte de la chaîne de livraison).

---

## 4. Plan de sortie (22.3)

| Élément (22.3) | Ce que le dépôt établit | À fixer |
|---|---|---|
| **Délais** | Paquet de fin de contrat dans les **30 jours** suivant l'expiration (Contrat 10.06), échéance fixée par le code à l'engagement de la clôture; clôture refusée sans remise consignée; destruction après confirmation de la récupération, attestation dans les **60 jours** (Contrat 10.23.06 b) iv)) | — |
| **Efforts** | Production automatisée du paquet (aucune opération manuelle sur les données); réimport vérifié sur PostgreSQL (ADR-0038) | Assistance humaine à la migration vers une autre solution (Q-22.3a) |
| **Coûts** | La stratégie de sortie prévue au Devis est incluse dans le montant total de la soumission; une assistance qui excède le Devis fait l'objet d'une offre de services (Contrat 10.05) | Ligne du bordereau de prix (Q-22.3b) |
| **Volumes** | Le manifeste de chaque paquet donne lignes et octets par fichier | Volumes prévisionnels par établissement (Q-22.3c) |
| **Formats** | ZIP : CSV UTF-8 (RFC 4180) et JSON Lines typé par table, dictionnaire (JSON, CSV), manifeste SHA-256 (ADR-0014, ADR-0038) | Profil FHIR R4 éventuel (Q-22.2, lot TI 16) |
| **Canaux sécurisés** | Paquet produit par l'exploitation; remise consignée; accusé de réception de l'organisme sur l'empreinte SHA-256; export de l'établissement par session authentifiée et journalisée | Chiffrement de l'archive (lot TI 3, QR-19); canal de remise convenu (Q-22.3d) |
| **Services d'assistance** | Dictionnaire de données et modèle de données (`02_mcd.md`) remis avec le paquet | Durée et forme de l'assistance (Q-22.3a) |

Étapes : (1) l'organisme annonce la fin ou le non-renouvellement; (2) l'exploitation engage la
clôture, l'échéance de 30 jours est fixée; (3) paquet produit, remis, accusé sur empreinte; (4)
l'organisme confirme la récupération; (5) destruction sur instruction, journal d'effacement,
attestation (22.4, 🟡 tant que les sauvegardes et répliques de l'hébergeur ne sont pas couvertes).

---

## 5. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-20.5 | Délai de préavis d'un changement de localisation ou de chaîne de service, et canal de l'avis | Organisme |
| Q-20.6 | Fréquence de l'évaluation des tiers et forme du compte rendu | Soumissionnaire (proposition), organisme |
| Q-22.3a | Nature et durée de l'assistance à la sortie incluse au Devis | Organisme, puis soumissionnaire |
| Q-22.3b | Ligne de prix de la sortie au bordereau | Soumissionnaire |
| Q-22.3c | Volumes prévisionnels de données par établissement | Organisme |
| Q-22.3d | Canal sécurisé de remise du paquet (téléversement chez l'organisme, support chiffré, autre) | Organisme |
