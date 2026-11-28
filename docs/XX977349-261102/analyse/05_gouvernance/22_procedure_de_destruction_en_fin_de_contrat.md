# Procédure de suppression sécurisée en fin de contrat, sauvegardes et sous-traitants compris

> Livrable documentaire du Devis, critère **22.4** (après confirmation par l'organisme de la récupération des données,
> suppression sécurisée dans les environnements sous le contrôle du soumissionnaire, sauvegardes comprises; engagements
> des sous-traitants; attestation remise). Révision 2026-11-25. **Rédigé à partir du code** (FONC-S06, FONC-S07,
> ADR-0015, ADR-0060, ADR-0107). Révision 2026-11-26 : l'hébergeur de production est désigné — **Microsoft Azure**, régions Canada Central et Canada
> East (ADR-0133); son engagement écrit n'est pas encore obtenu (⛔, § 4).

## 1. Préalable : la récupération confirmée

1. Paquet de réversibilité produit (`EXPORTER_LES_DONNEES`), remis (`TRANSMETTRE_LES_DONNEES`), empreinte SHA-256
   jointe (ADR-0014).
2. **Accusé de réception de l'organisme** portant l'empreinte de l'archive remise (`AccuseDeFinDeContratController`,
   contournement `fin-de-contrat`) : sans lui, la destruction de fin de contrat est refusée.

## 2. Suppression dans la base en service (logiciel)

| # | Étape | Mécanisme | Trace |
|---:|---|---|---|
| 1 | Instruction de destruction de fin de contrat, par l'exploitation | `DetruireLesDonnees` | Instruction inscrite |
| 2 | Effacement de toutes les lignes de l'établissement, table par table, dans une transaction | `EffaceurDeDonneesJdbc` (périmètre `PerimetreDeLaDestruction` : chaque table classée, un essai échoue sur une table oubliée) | Journal d'effacement : tables, lignes, empreintes avant/après |
| 3 | Vérification par recomptage (zéro ligne restante) | Même transaction | Journal d'effacement |
| 4 | **Effacement cryptographique** : destruction de la clé maîtresse de l'établissement au coffre de clés | ADR-0060 (éprouvé sur l'émulateur Lowkey Vault); sur un coffre OpenBao auto-hébergé (serveur de démonstration, ADR-0161), suppression définitive au moteur transit | Registre des clés conservé |
| 5 | Attestation de destruction (annexe C), PDF | `AttestationEnPdf` | Remise à l'organisme; journal d'effacement conservé 3 ans |

Conservé délibérément : le journal d'effacement (preuve), sans donnée de santé.

## 3. Sauvegardes et copies

| Support | Ce qui est fait | État |
|---|---|---|
| Sauvegardes pgBackRest au coffre à verrou (ADR-0107) | **Rien ne peut les effacer avant l'échéance du verrou** (COMPLIANCE), par conception : elles expirent à l'échéance (rétention ≤ verrou, 35 jours par défaut). Les données chiffrées au repos par la clé de l'établissement (ADR-0060) y deviennent illisibles dès la destruction de la clé | Expiration naturelle à constater et à inscrire à l'attestation (date de la dernière sauvegarde contenant l'établissement + durée du verrou) |
| Témoins du journal (ADR-0115) | Rang et empreinte seulement, sans donnée de l'établissement; expirent à l'échéance de leur verrou | Aucun renseignement personnel |
| Répliques et copies chez Microsoft (réplique synchrone de zone, réplique interrégion et sauvegardes géoredondantes de Flexible Server en Canada East, réplique RA-GZRS des pièces jointes, copie immuable) | Suppression des répliques et des conteneurs; sauvegardes gérées et copie immuable expirées à l'échéance de leur rétention, illisibles dès la destruction de la clé de l'établissement ([`02_architecture/15`](../02_architecture/15_hebergement_de_production_azure.md) § 10) | Dates d'échéance à inscrire à l'attestation; engagement de Microsoft sur les supports physiques ⛔ |
| Copies du volume du coffre OpenBao (`donnees-cles`, serveur de démonstration OVH seulement, ADR-0161) | Une copie antérieure à la destruction contient encore la clé : elle expire à l'échéance de sa rétention (30 jours, `docs/deploiement/01-ovh-vps.md` § 14.2) | Date de la dernière copie contenant la clé + rétention, à inscrire à l'attestation |
| Environnements de test et de formation | Ne contiennent que des données fictives ou anonymisées (document 19; empreinte d'environnement, ADR-0086) | Vérifier qu'aucune copie anonymisée de l'établissement n'est conservée au-delà de son usage |

## 4. Sous-traitants

Pour **chaque sous-traitant** qui héberge, sauvegarde ou traite des données de l'organisme — inscrit au registre des
tiers (document 10) — le soumissionnaire obtient, avant la mise en service, un engagement écrit couvrant :

1. la suppression des données de l'organisme dans ses environnements, **sauvegardes et répliques comprises**, dans un
   délai convenu après l'avis du soumissionnaire;
2. une méthode de suppression reconnue, ou l'effacement cryptographique par destruction de clé;
3. une attestation écrite, remise au soumissionnaire puis jointe à l'attestation remise à l'organisme.

À la fin du contrat, le soumissionnaire avise chaque sous-traitant, recueille son attestation et la joint à la sienne.
**Aucun engagement de sous-traitant n'est obtenu à ce jour.** Le sous-traitant d'hébergement est désigné — Microsoft
(Azure, ADR-0133) —; son engagement prend la forme de ses conditions des produits et de son addenda sur la protection
des données, à joindre avec l'abonnement et à confronter aux trois points ci-dessus (⛔).

## 5. Attestation remise à l'organisme

Contenu : établissement, instruction, date, tables effacées et vérification, clé détruite (identifiant, date),
sauvegardes (dernière date, échéance du verrou), attestations des sous-traitants jointes. Le PDF produit par la
plateforme couvre la partie logicielle; le reste est ajouté par l'exploitation. L'attestation n'affirme aucune
conformité NIST qui n'a pas été vérifiée (FONC-S06).
