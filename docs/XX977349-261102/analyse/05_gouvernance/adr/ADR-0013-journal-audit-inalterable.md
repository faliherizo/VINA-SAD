# ADR-0013 — Journal d'audit inaltérable par chaînage d'empreintes

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-301, US-306

## Contexte et problème

Contrat 10.12 : journaux démontrant la **date** et l'**auteur** des opérations sur les données,
conservés **au moins 12 mois**, accessibles à l'organisme sur demande. Écart **G-40** : `telesoin` a un
journal d'utilisation (`domain/journal/*`, `ActeJournalise` en énumération, changelog
`005-journal-utilisation.sql`) sans rétention garantie, sans preuve d'intégrité ni accès « organisme ».

## Facteurs de décision

- Preuve de non-altération (évaluation de la sécurité, TGV, enquête 10.23.05 a iii).
- Aucune donnée de santé dans les journaux techniques.
- Rétention paramétrable ≥ 12 mois, purge elle-même tracée.
- Coût de stockage.

## Options envisagées

1. **Table `evenement_audit` en ajout seul, chaînage SHA-256 par tenant, ancrage quotidien de l'empreinte dans un stockage objet immuable (verrouillage d'objet) au Canada** (retenue).
2. Table simple avec droits restreints.
3. Service SIEM externe.
4. Registre de type blockchain.

## Décision

Option 1. Chaque événement contient `empreinte_precedente` et `empreinte`; le rôle applicatif n'a que
`INSERT` (ni `UPDATE` ni `DELETE`). Un traitement quotidien publie l'empreinte de tête par tenant dans un
stockage objet en mode conformité. Les types d'actes deviennent une capacité déclarée par les modules
(remplace l'énumération `ActeJournalise`). Rétention : paramètre `audit.retention` (min. 12 mois, borne
basse imposée par le code). Écran de consultation et export pour l'organisme (CO-01).

Option 3 envisageable en complément, sous réserve d'hébergement au Canada et d'autorisation (10.13).
Option 4 : complexité sans bénéfice probant.

## Conséquences

**Positives** : altération détectable; preuve exportable.
**Négatives** : volume; la vérification de chaîne doit être outillée et planifiée.

## Conformité

- Test : `UPDATE`/`DELETE` refusés au rôle applicatif (Testcontainers).
- Test : modifier une ligne rompt la vérification de chaîne.
- Test : `audit.retention` < 12 mois refusé.

## Mise en œuvre (2026-11-17, FONC-S02 / FONC-T02)

- **Chaînage** : `journal_utilisation` reçoit `rang`, `empreinte_precedente`, `empreinte` (changelog
  041). Scellement à l'écriture dans `DepotJournalJpa.consigner`, sous verrou exclusif de la ligne
  `journal_tete_de_chaine` de l'établissement (un verrou par établissement). Règle et forme canonique
  dans le domaine (`TeteDeChaine`, `MaillonDuJournal`, `VerificationDeLaChaine`); SHA-256 injecté
  (`FonctionDEmpreinte`, `EmpreinteSha256`).
- **Point de départ** : la migration 041. Les entrées antérieures restent non scellées, comptées à part
  par la vérification — les sceller après coup n'attesterait que leur état du jour.
- **Vérification** : `GET /api/utilisation/journal/integrite` (permission `plateforme.journal.consulter`)
  rend la première rupture (contenu altéré, chaînage rompu, entrée manquante, fin tronquée) et
  l'empreinte de tête, affichée pour être notée hors de la plateforme.
- **Ajout seul** : déclencheur PostgreSQL refusant `UPDATE`, `DELETE`, `TRUNCATE` — en lieu et place
  du retrait des droits du rôle applicatif, propriétaire du schéma dans le déploiement actuel.
- **Export** : `GET /api/utilisation/journal/export` (CSV, même permission, acte `EXPORTER_LE_JOURNAL`).
- **Journal plateforme (DYN-SA-09)** : un acte réussi de l'exploitation portant `@EtablissementVise`
  est versé aussi au journal de l'établissement visé, avec sa provenance.
- **Reste à faire** : ancrage quotidien automatique de l'empreinte de tête dans un stockage immuable;
  `audit.retention` et purge tracée; types d'actes déclarés par les modules (l'énumération demeure).

## Liens

US-301, US-306 · Contrat 10.12, 10.23.05.
