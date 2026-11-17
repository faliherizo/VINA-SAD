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

## Mise en œuvre — élément 13 (FONC-S06, FONC-S07), 2026-11-17

Livré une **première étape** de l'option 1, sans le chiffrement par établissement : la décision
reste « Proposé » pour sa part cryptographique.

- **Instruction consignée** (`instruction_destruction`, Liquibase 051) par l'exploitation : qui l'a
  donnée pour l'organisme, sa date, la portée (un usager en cours de contrat, 10.23.06 a; tout
  l'établissement **clôturé** au terme du contrat, 10.23.06 b), l'échéance (délai de l'organisme, ou
  fin du contrat + 60 jours, 10.23.06 b) iv)). Ajout seul; une seule fin de contrat par établissement.
- **Effacement** (`EffaceurDeDonneesJdbc`) : suppression logique (`DELETE` SQL) en une transaction,
  table par table dans l'ordre des clés étrangères, avec nombre de lignes, SHA-256 du contenu effacé et
  recomptage nul avant validation. Fin de contrat : exactement le périmètre de l'export (ADR-0014),
  secrets d'authentification compris. Usager : tables portant `usager_id`, dossier, compte et
  dépendances. Seule suppression SQL admise par `AucuneSuppressionPhysiqueArchitectureTest`.
- **Tables en ajout seul** : le journal (041) et le registre de sécurité (046) cèdent **uniquement**
  à une destruction de fin de contrat en cours (paramètre de transaction vérifié par la base contre
  une instruction ETABLISSEMENT non exécutée d'un établissement CLOTURE). Pour un usager, ils sont
  conservés (chaîne d'empreintes, obligations de conservation réservées par 10.23.06 a), motif inscrit.
- **Journal d'effacement** (`journal_effacement`, `journal_effacement_table`) : en ajout seul,
  conservé au moins 3 ans (date inscrite), jamais atteint par une destruction.
- **Attestation** (annexe C) ou compte rendu, en PDF, rédigée depuis le seul journal : coche
  « autre mode », **ne coche pas** l'effacement physique par réécriture, énumère ce qui n'est pas
  couvert; les champs du signataire restent à remplir.

**Non livré** : chiffrement des colonnes par clé d'établissement et destruction de la clé
(effacement cryptographique); effacement des sauvegardes, WAL et répliques; réécriture NIST 800-88
des supports; journaux d'infrastructure, caches hors base, préproduction; invalidation des sessions
HTTP ouvertes d'un compte détruit; transmission du journal en 10 jours ouvrables (le journal est
consultable et téléchargeable, sans circuit de demande dédié).

## Liens

ADR-0001, ADR-0014 · US-305.
