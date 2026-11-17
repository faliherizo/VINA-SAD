# ADR-0001 — Une plateforme multi-tenant unique plutôt qu'une instance par lot

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-101, US-104, US-106

## Contexte et problème

L'appel d'offres XX977349-261102 comporte deux lots adjugés séparément : lot 1 Santé Québec Gaspésie
(4 ans + 1 option) et lot 2 Santé Québec Bas-Saint-Laurent (3 ans + 3 options). Chaque contrat lie
**individuellement** l'établissement au fournisseur (Contrat, préambule D) et d'autres établissements
membres peuvent s'ajouter (Contrat 16.00). Le mandat exige que les tenants soient gérés depuis un espace
super-admin avec des modules activables par tenant (DYN-SA-01 à DYN-SA-06).

`telesoin` est déjà une instance unique cloisonnée par établissement : chaque table porte son code
d'établissement et le tenant vient de la session (`telesoin/README.md`, `infrastructure/securite`).
Les écarts G-01 à G-06 portent sur l'administration de ces tenants, pas sur le modèle d'instance.

Faut-il une instance par lot, une base par tenant, ou une plateforme unique partagée?

## Facteurs de décision

- Cloisonnement des renseignements de santé (Contrat 10.23.03) et hébergement au Canada (10.23.04).
- Destruction de fin de contrat **par tenant**, à des dates différentes selon le lot (10.23.06).
- Prix le plus bas (Régie 1.14) : coût d'exploitation par tenant.
- Durées de contrat différentes : un tenant sort pendant que l'autre continue.
- Évolutivité : ajout d'un établissement membre sans nouveau déploiement.
- Continuité de l'actif existant.

## Options envisagées

1. **Plateforme unique, base partagée, colonne `tenant_id` + RLS** (option retenue).
2. Instance applicative et base dédiées par lot.
3. Application partagée, **schéma PostgreSQL par tenant**.
4. Application partagée, base dédiée par tenant (base par locataire).

## Décision

Option 1. Un seul déploiement sert tous les tenants; les données de chaque tenant sont isolées par
`tenant_id` filtré par la session et appliqué par la base (ADR-0003); la destruction d'un tenant
s'appuie sur une clé de chiffrement par tenant (ADR-0015). Le super-admin crée un tenant par donnée,
sans livraison ni migration.

L'option 2 est écartée : deux chaînes de livraison, deux certifications TGV à maintenir, coût doublé
pour un prix adjugé au plus bas. Les options 3 et 4 restent possibles plus tard si un établissement
l'exige (migration outillée par l'export US-303), mais multiplient les migrations Liquibase et la
supervision sans gain de conformité démontré : la clause 10.23.04 vise le **lieu** d'hébergement,
pas la séparation physique.

## Conséquences

**Positives**
- Ouverture d'un tenant en minutes (US-101), sans intervention technique.
- Une seule version à certifier TGV et à maintenir.
- Mise à jour simultanée de tous les tenants (10.17).

**Négatives**
- Un défaut de filtre est une fuite inter-tenant : la défense en profondeur (RLS, tests) est obligatoire.
- Un incident de disponibilité touche tous les tenants à la fois (risque 13.02 d).
- Les volumes d'un tenant influencent les performances des autres : quotas et supervision par tenant.

## Conformité

- Test d'intégration Testcontainers PostgreSQL : deux tenants, aucune requête de l'un ne lit l'autre.
- Test d'architecture ArchUnit : tout dépôt d'entité de tenant reçoit un `TenantId` issu du contexte.
- E2E : un compte du tenant A ne voit jamais un identifiant du tenant B (essai par énumération d'ID).

## Liens

ADR-0002, ADR-0003, ADR-0015 · [US-101](../../03_roadmap_stories/stories/) · Contrat 16.00, 10.23.04.
