# ADR-0060 — Service de clés et chiffrement au repos par établissement

- **Statut** : Proposé
- **Date** : 2026-11-22
- **Exigences** : Devis **16.8** (chiffrement au repos par défaut), **16.10** (cycle de vie des clés), **22.4**
  (suppression sécurisée, sauvegardes comprises); prépare **3.7** (pièces jointes chiffrées)
- **Story** : lot TI 3 (chiffrement au repos et cycle de vie des clés)
- **Réalise** : ADR-0015 (destruction par effacement cryptographique), jusqu'ici décrit et non réalisé
- **Migration** : Liquibase 104
- **Question ouverte** : QR-19 (service de clés accepté, région, séquestre, rétention des sauvegardes)

## Contexte et problème

Le Devis rend obligatoires le chiffrement au repos « par défaut » (16.8) et un cycle de vie documenté des clés —
génération, stockage, accès, rotation, révocation, sauvegarde et destruction (16.10). L'annexe 10.23.06 A du Contrat
exige que les clés associées aux données soient remplacées et détruites de manière sécurisée. La plateforme n'avait
aucun service de clés ni chiffrement applicatif. Le service de clés de l'organisme n'est pas choisi (QR-19) : rien
ne pouvait être éprouvé contre un coffre réel.

## Facteurs de décision

- Une clé maîtresse **par établissement** : la détruire efface cryptographiquement ses données, copies de
  sauvegarde comprises, sans toucher les autres établissements de la base partagée.
- La clé maîtresse ne quitte jamais le coffre (module matériel ou logiciel du fournisseur infonuagique au Canada).
- Le domaine ne dépend d'aucun fournisseur : un port, des adaptateurs, une suite de contrat commune (LSP).
- Éprouvable **aujourd'hui**, sans le coffre réel : un bac à sable qui parle la même API.

## Options considérées

1. **Chiffrement en enveloppe, clé maîtresse par établissement dans Azure Key Vault (région Canada), éprouvé sur
   l'émulateur Lowkey Vault** (retenue). Chaque contenu reçoit une clé de données AES-256 tirée au hasard (AES-GCM,
   chiffrement authentifié, établissement lié comme donnée authentifiée); la clé de données est enveloppée par la
   clé RSA 3072 de l'établissement (RSA-OAEP-256) et voyage avec le chiffré.
2. HashiCorp Vault (moteur *transit*) : écartée pour l'instant; aucune offre gérée au Canada n'est connue de
   l'organisme, et l'exploitation d'un Vault autohébergé ajoute un service critique à opérer. Le port l'admettrait
   par un adaptateur de plus.
3. AWS KMS (ca-central-1) : équivalente; le SDK n'est pas dans la chaîne de construction hors ligne du projet, et
   MinIO, son pendant de stockage pour 3.7, n'est plus publié en image libre.
4. Chiffrement de colonnes par `pgcrypto` avec une clé en variable d'environnement : écartée; la clé vivrait avec
   les données et dans les sauvegardes, ce qui annule l'effacement cryptographique.

## Décision

Option 1.

- **Domaine** (`D/cles/`) : ports `ServiceDeCles` (envelopper, désenvelopper, pivoter, détruire),
  `ChiffrementDesDonnees`, `RegistreDesCles`, `EffacementCryptographique`; valeurs `CleEnveloppee`,
  `EvenementDeCle`; exception `CleDetruite` (HTTP 410 : le contenu a existé, il est illisible à dessein).
- **Application** (`A/cles/`) : `ChiffrerAuRepos` (format `TSC1` : version de la clé maîtresse, clé enveloppée,
  vecteur, chiffré et étiquette; aléatoire injecté; clé de données effacée de la mémoire après usage);
  `GererLesCles` (registre, rotation par l'exploitation, effacement cryptographique). Un établissement dont la clé
  est détruite ne se chiffre plus : sans ce refus, le coffre recréerait en silence une clé du même nom.
- **Destruction** : à la fin du contrat, **après** l'effacement validé — jamais avant, la destruction d'une clé est
  irréversible —, `DetruireLesDonnees` détruit la clé de l'établissement (suppression puis purge au coffre).
- **Infrastructure** : `ServiceDeClesAzureKeyVault` (version d'API épinglée à 7.5; opérations de la clé limitées à
  l'enveloppe), `ServiceDeClesIndisponible` (sans coffre, tout est refusé, nommément), `RegistreDesClesJdbc`
  (Liquibase 104, en ajout seul **sans exception**, conservé à la fin du contrat comme le journal d'effacement).
- **Exploitation** : écran d'exploitation, panneau « Clés » : registre (jamais la clé) et rotation motivée
  (`GET/POST /api/exploitation/etablissements/{code}/cles[/rotation]`, action sensible).
- **Configuration** : `telesoin.cles.coffre` (vide : indisponible; obligatoire en production) et
  `telesoin.cles.bac-a-sable` (émulateur : identité factice, domaine hors *.vault.azure.net).

### Bac à sable

L'émulateur **Lowkey Vault** (image `nagyesta/lowkey-vault`, en conteneur Testcontainers) parle l'API Key Vault :
création de clés RSA, enveloppe, versions, suppression et purge. La suite `ContratDuServiceDeCles` s'exécute contre
lui et contre le double en mémoire. Deux écarts de l'émulateur, documentés là où ils sont compensés :

- il s'arrête à la version 7.5 de l'API (le SDK 4.10 parle la 7.6) : la version est épinglée partout, y compris en
  production, où un changement de version devient un choix délibéré;
- il réalise l'enveloppe par un chiffrement et exige donc les opérations `encrypt`/`decrypt` sur la clé : le bac à
  sable les ajoute (`OPERATIONS_DU_BAC_A_SABLE`); la production ne les accorde jamais.

La destruction est éprouvée contre les trois politiques de coffre que l'organisme peut retenir :

- **rétention avec purge permise** (90 jours) : la clé est supprimée puis purgée sur-le-champ;
- **sans rétention** : la clé est effacée dès sa suppression; la purge ne trouve rien, et le journal le dit;
- **protégé contre la purge** (coffre par défaut de l'émulateur) : la clé est supprimée, la purge refusée; plus rien
  ne se désenveloppe, mais la destruction définitive n'a lieu qu'au terme de la rétention — c'est ce délai que
  l'attestation doit nommer (QR-19, point 2).

## Conséquences

- Positives : le cycle de vie exigé par 16.10 est réalisé et tracé (génération, stockage au coffre, accès par
  l'identité gérée de la plateforme, rotation, destruction); l'effacement cryptographique de 22.4 existe; 3.7 peut
  stocker ses documents chiffrés par établissement.
- Négatives : un aller-retour au coffre par contenu chiffré ou déchiffré (à mettre en cache par version de clé si
  les volumes le demandent); un coffre protégé contre la purge ne détruit la clé qu'au terme de sa rétention, et le
  journal le dit.
- Hors portée : chiffrement des volumes, des sauvegardes et des journaux de l'hébergement (🏗️, hébergeur);
  chiffrement de colonnes existantes de la base; archive d'export chiffrée pour l'organisme (clé de l'organisme, non
  de la plateforme).

## Décisions à faire valider (QR-19)

1. Azure Key Vault, région Canada Central ou Canada East, est-il acceptable? Sinon, quel service, pour un adaptateur
   de plus sur le même port?
2. Politique de séquestre et de sauvegarde des clés; protection contre la purge et sa durée de rétention.
3. Fréquence de rotation attendue (proposée : annuelle, et à chaque incident de sécurité).
