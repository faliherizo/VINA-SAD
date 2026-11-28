# Politique de gestion des clés cryptographiques

**Critères** : Devis 16.8 (chiffrement au repos), **16.10** (cycle de vie des clés), 22.4 (suppression sécurisée);
Contrat, annexe 10.23.06 A. **Décision d'architecture** : [ADR-0060](adr/ADR-0060-service-de-cles-et-chiffrement-au-repos-par-etablissement.md).
**Statut** : réalisée dans le logiciel et éprouvée sur bac à sable; le coffre réel, sa région et la politique de
séquestre restent à fixer avec l'organisme (**QR-19**).

## 1. Portée

| Clé | Où elle vit | Ce qu'elle protège |
|---|---|---|
| Clé maîtresse d'un établissement (RSA 3072) | Coffre de clés (Azure Key Vault, région Canada) — ne le quitte jamais | Les clés de données de l'établissement |
| Clé de données (AES-256, une par contenu) | Enveloppée par la clé maîtresse, à côté du contenu chiffré; en clair seulement en mémoire, le temps de l'opération | Un contenu (document, pièce jointe) |
| Clés de l'hébergement (volumes, sauvegardes, journaux) | Chiffrement de service d'Azure, **clés gérées par le client** au Key Vault de production (ADR-0133) | Le stockage sous-jacent (🏗️ : à démontrer sur l'abonnement) |

## 2. Cycle de vie

| Étape | Comment | Preuve |
|---|---|---|
| **Génération** | Au coffre, au premier chiffrement de l'établissement (`ChiffrerAuRepos`) : RSA 3072, opérations limitées à l'enveloppe et au désenveloppement | Registre des clés : « Générée », version au coffre |
| **Stockage** | Au coffre seulement, non exportable par l'application; le registre ne contient jamais de clé | Table `registre_des_cles` (Liquibase 104) |
| **Accès** | Par l'identité gérée de la plateforme seulement (aucun secret dans la configuration); chaque usage passe par le port `ServiceDeCles` | Journaux d'accès du coffre (hébergeur) |
| **Rotation** | Par l'exploitation, motivée, à l'écran d'exploitation (« Clés ») : une nouvelle version enveloppe désormais; les anciennes relisent ce qu'elles ont chiffré | Registre : « Pivotée », motif, qui, quand; acte `PIVOTER_UNE_CLE` au journal |
| **Révocation** | Rotation immédiate en cas de soupçon de compromission; désactivation de la version compromise au coffre (procédure d'exploitation) | Registre et journal du coffre |
| **Sauvegarde** | Par le coffre lui-même (réplication dans la région, sauvegarde gérée); aucune copie hors du coffre | Politique du coffre (à fixer : QR-19) |
| **Destruction** | À la fin du contrat, après l'effacement validé des données : suppression puis purge de la clé de l'établissement — ses données deviennent illisibles, copies de sauvegarde comprises (effacement cryptographique) | Registre : « Détruite » (conservé), journal d'effacement, attestation |

### Secret enveloppé : le sel de pseudonymisation des extractions (ADR-0101)

| Étape | Comment | Preuve |
|---|---|---|
| **Génération** | À la première extraction de l'établissement : 32 octets aléatoires, enveloppés par sa clé maîtresse au coffre | Registre : « Sel de pseudonymisation généré » (`sel-v1`) |
| **Stockage** | Enveloppé seulement (`sel_de_pseudonymisation`, Liquibase 142, en ajout seul); jamais en clair, ni en base ni en configuration | Table et déclencheurs; `SelsDePseudonymisationSurPostgresTest` |
| **Accès** | Désenveloppé au coffre, une fois par extraction; jamais écrit dans une trace | Journal de l'extraction (`EXTRAIRE_DONNEES`) |
| **Rotation** | Renouvellement par l'exploitation, motivé, à l'écran « Clés » : une version nouvelle; les pseudonymes déjà remis gardent la leur (version portée par l'extraction) | Registre : « Sel de pseudonymisation renouvelé »; acte `RENOUVELER_LE_SEL_DE_PSEUDONYMISATION` |
| **Destruction** | Avec la clé maîtresse de l'établissement : toutes les versions deviennent illisibles | Registre : « Détruite » |

## 3. Rôles

- **Exploitation de la plateforme** (super-administrateur) : consulte le registre, fait pivoter, exécute la
  destruction de fin de contrat. Chaque modification est une action sensible (preuve d'identité récente).
- **Établissement** : n'a aucun accès aux clés.
- **Organisme** : instruit la destruction; reçoit l'attestation.

## 4. Fréquences proposées

- Rotation **annuelle**, et à chaque incident de sécurité touchant la plateforme ou le coffre.
- Revue du registre à chaque revue trimestrielle des accès privilégiés (document 13).

## 5. Validation

- Suite de contrat `ContratDuServiceDeCles` exécutée contre le double en mémoire **et** l'adaptateur Azure Key Vault
  sur l'émulateur Lowkey Vault (création, enveloppe, cloisonnement entre établissements, rotation, destruction); et
  contre l'adaptateur OpenBao (moteur transit, serveur de démonstration OVH, ADR-0161) — sur un simulateur du
  dialogue, et sur OpenBao réel démarré par les fichiers livrés (`ServiceDeClesSurOpenBaoTest`, à rejouer).
  Révocation d'une version sur OpenBao : `min_decryption_version` (procédure : `docs/deploiement/01-ovh-vps.md` § 7.2).
- Chiffrement authentifié : altération, troncature, contenu étranger et contenu d'un autre établissement refusés
  (`ChiffrementAuReposTest`).
- Destruction : la clé n'est détruite qu'après un effacement validé, et seulement à la fin du contrat
  (`DestructionApplicationTest`).
- Registre en ajout seul sur PostgreSQL (`RegistreDesClesSurPostgresTest`); écran d'exploitation sans violation
  axe-core, aux quatre largeurs (`e2e/scenarios/cles-de-chiffrement.spec.ts`).

## 6. Points à fixer (QR-19)

1. Service de clés accepté et région (Canada Central ou Canada East).
2. Séquestre des clés, protection contre la purge et durée de rétention — qui fixent le délai réel de
   l'effacement cryptographique.
3. Durée de conservation des sauvegardes (17.4).
