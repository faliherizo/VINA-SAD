# ADR-0015 — Destruction par effacement cryptographique + NIST 800-88

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-305, US-304

## Contexte et problème

Contrat 10.23.06 b) et annexe 10.23.06 A : destruction irréversible selon **NIST 800-88**, portée
exhaustive (journaux, métadonnées, copies, répliques, sauvegardes, caches, préproduction, conteneurs,
billetterie, clés et secrets), journaux d'effacement conservés **3 ans** et remis en **10 jours
ouvrables**, attestation (annexe C) dans les **60 jours**. Écart **G-43** : `telesoin` ne fait que
suspendre (« Suspendre, non supprimer », `domain/tenant/Etablissement.java`). Dans une base partagée
(ADR-0001), on ne peut pas détruire physiquement les supports d'un seul tenant.

## Facteurs de décision

- Irréversibilité démontrable, y compris dans les sauvegardes déjà écrites.
- Destruction d'un tenant sans toucher les autres.
- Traçabilité de chaque opération.
- Destruction partielle en cours de contrat (10.23.06 a).

## Options envisagées

1. **Clé de chiffrement par tenant (enveloppe KMS au Canada) + suppression logique des lignes + destruction de la clé (effacement cryptographique, NIST 800-88 « Purge »)** (retenue).
2. Suppression des lignes puis attente de l'expiration des sauvegardes.
3. Base par tenant détruite physiquement.
4. Restauration de chaque sauvegarde pour en retirer le tenant.

## Décision

Option 1. Les colonnes sensibles et pièces jointes sont chiffrées avec la clé du tenant; les sauvegardes
contiennent donc des données illisibles une fois la clé détruite. Processus piloté (workflow
`etat-tenant` → `en clôture`) : export validé (ADR-0014) → suppression des lignes, objets, caches,
index, environnements de préproduction → destruction des clés et secrets → vérification
automatisée → journal d'effacement (`JOURNAL_EFFACEMENT`) → attestation signée.

Option 2 écartée : les sauvegardes conservent des données lisibles au-delà de 60 jours.

## Conséquences

**Positives** : destruction par tenant prouvable; s'applique aux sauvegardes.
**Négatives** : chiffrement applicatif des colonnes (recherche limitée sur champs chiffrés); gestion de
clés critique (perte de clé = perte de données) → séquestre et rotation.

## Conformité

- Test : après destruction, la restauration d'une sauvegarde antérieure ne permet pas de lire les données du tenant.
- Test : la liste de contrôle de l'annexe A est entièrement cochée par le traitement (rapport généré).
- Test : journaux d'effacement conservés 3 ans (paramètre borné).

## Liens

ADR-0001, ADR-0014 · US-305.
