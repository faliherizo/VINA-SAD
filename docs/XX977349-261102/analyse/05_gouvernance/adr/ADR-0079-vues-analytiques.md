# ADR-0079 — Vues analytiques pour l'exploitation autonome des données

- **Statut** : Proposé
- **Date** : 2026-11-23
- **Exigence** : Devis **11.3** (dictionnaire de données documenté et exploitation autonome des données)
- **S'appuie sur** : dictionnaire de données (`/dictionnaire-de-donnees`), extraction pseudonymisée (FONC-S03)
- **Migration** : Liquibase 120

## Contexte et problème

Le dictionnaire de données et l'extraction pseudonymisée existaient, mais l'organisme ne pouvait pas brancher son
propre outil (Power BI, Excel, Metabase…) : aucune vue analytique ni accès en lecture. Ce qu'il retiendra comme outil
reste une question ouverte; il faut un comportement de base valide quelle que soit la réponse.

## Décision

Un schéma **`analytique`** de vues de lecture, branchable par tout outil qui parle PostgreSQL :

- `analytique.demandes` (délai avant la première intervention, en heures), `analytique.occurrences`,
  `analytique.services_rendus` (version en vigueur) — libellés en clair, **usager pseudonymisé** (SHA-256 de
  l'identifiant et de l'établissement), jamais de nom, de NAM ni de texte clinique;
- chaque vue est filtrée sur l'établissement du **compte de connexion** (`session_user`, que le client ne peut pas
  changer), lu dans `acces_analytique`; un compte sans accès accordé ne lit rien;
- le rôle de groupe `telesoin_analytique` n'a accès qu'au schéma `analytique` : aucune table.

### Procédure d'exploitation (accorder un accès)

```sql
create role bi_sqcn login password '…' in role telesoin_analytique;
insert into acces_analytique (role_bd, etablissement, accorde_par, accorde_le)
values ('bi_sqcn', 'SQ-CN', 'exploitant', now());
```

Retirer : supprimer la ligne et le rôle. Le mot de passe se conserve au coffre de l'organisme.

## Options écartées

- Un entrepôt de données répliqué : relève de l'hébergeur et d'une décision de l'organisme; les vues s'y transposent.
- Un réglage de session pour désigner l'établissement : contournable par le client.

## Conséquences

- Positives : exploitation autonome démontrable, cloisonnée et pseudonymisée (`VuesAnalytiquesSurPostgresTest`).
- Négatives : les vues lisent la base de production; un usage intensif se déportera sur une réplique en lecture
  (hébergeur).
