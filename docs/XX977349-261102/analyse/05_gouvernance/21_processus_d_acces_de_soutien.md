# Processus d'accès de soutien aux données

> Livrable documentaire du Devis, critère **16.7** (« Toute prise en charge à distance d'une session ou tout accès de
> soutien aux données est autorisé, signalé à l'utilisateur lorsque pertinent, limité dans le temps et journalisé. »
> — preuve attendue : processus et exemple de journaux). Révision 2026-11-25. Rédigé à partir du code (ADR-0037);
> les valeurs à faire valider sont marquées. Aucune personne n'est nommée.

## 1. Ce qui existe, et ce qui n'existe pas

- **Aucune prise en main à distance d'une session** n'existe dans la plateforme : ni partage d'écran, ni connexion
  « en tant que » un utilisateur.
- **L'accès de soutien** est le seul moyen, pour l'exploitation de la plateforme (`ROLE_TS_SUPER_ADMIN`), de voir ce
  que voit un établissement. Sans accès en cours, elle ne lit aucune donnée de l'établissement.

## 2. Étapes

| # | Étape | Qui | Mécanisme |
|---:|---|---|---|
| 1 | Billet de soutien ouvert (numéro `SOU-AAAA-NNNNNN`) | Demandeur ou supervision | Billetterie (ADR-0105) |
| 2 | Demande d'accès : motif, **référence du billet**, portée(s), durée en heures | Analyste de soutien (exploitation) | Écran `/exploitation/soutien`; journalisée `DEMANDER_UN_ACCES_DE_SOUTIEN`, versée au journal de l'établissement visé |
| 3 | Signalement à l'établissement | Plateforme | Bandeau « Accès de soutien en cours / en attente » pour l'administration de l'établissement |
| 4 | Décision : approbation (durée ≤ demandée) ou refus motivé | Administration de l'établissement (`plateforme.soutien.decider`), **jamais le demandeur** | Écran `/soutien`; journalisée |
| 5 | Utilisation, bornée à la portée accordée : `CONFIGURATION` (paramètres en vigueur), `JOURNAL` (journal d'utilisation sans l'usager concerné) | Le demandeur seul | Vérifiée **à chaque requête**; chaque lecture inscrite à `acte_sous_acces_de_soutien` et versée au journal de l'établissement |
| 6 | Fin : échéance atteinte, ou révocation motivée à tout moment | Plateforme / établissement | Situation calculée à l'instant (`EXPIRE`, `REVOQUE`); aucune lecture admise après |
| 7 | Revue | Établissement | `GET /api/administration/soutien/acces/{acces}/actes` : chaque acte fait sous l'accès |

## 3. Limites

| Limite | Valeur | Réglage |
|---|---|---|
| Durée maximale d'un accès | Paramètre de l'établissement `soutienDureeMaximaleHeures` | **8 h par défaut — à faire valider** par l'organisme |
| Portées | Liste fermée : `CONFIGURATION`, `JOURNAL` | Code (ADR-0037); aucune lecture de dossier |
| Données de santé | Aucune | Le rôle d'exploitation n'en lit aucune (ADR-0003) |

## 4. Exemple de journaux

Les entrées suivantes apparaissent au journal d'utilisation de l'établissement (écran « Journal des accès »,
export CSV) — forme réelle des actes, valeurs d'exemple :

| Acte | Auteur | Provenance | Précision |
|---|---|---|---|
| `DEMANDER_UN_ACCES_DE_SOUTIEN` | compte de l'analyste | EXPLOITATION | — |
| `APPROUVER_UN_ACCES_DE_SOUTIEN` | compte de l'administration de l'établissement | — | — |
| `LIRE_LA_CONFIGURATION_SOUS_SOUTIEN` ou `LIRE_LE_JOURNAL_SOUS_SOUTIEN` (une par lecture) | compte de l'analyste | EXPLOITATION | — |
| `REFUSER_UN_ACCES_DE_SOUTIEN` (le cas échéant) | compte de l'administration de l'établissement | — | — |
| `REVOQUER_UN_ACCES_DE_SOUTIEN` | compte de l'administration de l'établissement | — | — |

Les noms d'actes exacts sont ceux de `domain/journal/ActeJournalise`; la vérification de la chaîne et la confrontation
aux témoins externes (ADR-0115) couvrent ces entrées comme toutes les autres.

## 5. Accès d'administration de l'infrastructure (bastion)

L'accès aux hôtes, à la base et à la console de l'hébergeur passe par un **bastion juste-à-temps** proposé
(`02_architecture/09_deploiement.md` § 9.2) et par la procédure des accès privilégiés (document 13 § 1.2 : deux
approbations, secret retiré du coffre puis renouvelé, session enregistrée). **Le bastion, sa journalisation et la
conservation des enregistrements de session sont à confirmer par l'hébergeur.**

## 6. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-16.7a | Plafond par défaut (8 h), portées et destinataires du signalement | Organisme |
| Q-16.7b | Bastion de l'hébergeur et conservation des sessions enregistrées | Hébergeur |
