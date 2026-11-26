# ADR-0086 — L'empreinte d'environnement de la base, vérifiée au démarrage

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **16.12** (les environnements de test et de formation n'utilisent que des données
  synthétiques, fictives ou adéquatement anonymisées)
- **S'appuie sur** : ADR-0053 (amorçage de l'exploitation, gardes de production sans repli), ADR-0049 (plusieurs
  instances sur une même base), ADR-0060 (clés par établissement, coffre propre à chaque environnement)
- **Migration** : Liquibase 126
- **Story** : US-437
- **Procédure** : [19 — Environnements de test et de formation](../19_environnements_de_test_et_de_formation.md)

## Contexte et problème

Les données fictives existaient déjà : la cohorte de démonstration n'est semée que sous le contexte Liquibase
`demo`, jamais en production (profil `prod` : contexte `production` par défaut — un contexte vide chargerait aussi `demo`, ADR-0136 § 7). Mais rien n'empêchait de restaurer une **sauvegarde de
production** dans un environnement de test ou de formation : l'application y démarrait, et servait des
renseignements de santé réels à des personnes en formation, sur une plateforme moins protégée. L'interdiction n'était
qu'écrite. Le devis demande qu'elle soit technique.

## Décision

1. **Chaque base porte une empreinte d'environnement** (`empreinte_d_environnement`, Liquibase 126) : une seule
   ligne — sa nature (`PRODUCTION`, `TEST`, `FORMATION`, `DEVELOPPEMENT`), un identifiant unique, l'instant et
   l'origine de l'estampillage. Une sauvegarde l'emporte avec les données : une base de production restaurée
   ailleurs **reste marquée production**.
2. **Chaque instance déclare sa nature** par `TELESOIN_ENVIRONNEMENT` (propriété `telesoin.environnement.nature`) —
   la variable qui commande déjà le bandeau d'environnement de l'interface, et son vocabulaire : `production`,
   `recette` (ou `test`), `formation`, `developpement`, sans égard à la casse ni aux accents. Une valeur inconnue
   refuse le démarrage (`NatureDEnvironnementInconnue`) plutôt que d'être devinée.
3. **Au démarrage** (`GardeDeLEnvironnement`, après les migrations, avant l'ouverture du port et des tâches
   planifiées), `VerifierLEnvironnementDeLaBase` confronte les deux. Seule la **frontière de la production** est
   gardée :
   - instance non production sur base de production → `BaseDeProductionHorsDeLaProduction` ;
   - instance de production sur base non production → `BaseHorsProductionEnProduction` (données fictives, comptes de
     démonstration au mot de passe publié) ;
   - test sur formation, formation sur développement… → admis : rien de réel n'y est en jeu.

   Chaque refus est une exception typée (`EnvironnementIncompatible`) dont le message dit quoi faire et cite la
   procédure.
4. **Base déjà déployée ou neuve** : la migration 126 pose la ligne **en attente** (colonnes vides) dans toute base.
   Le premier démarrage l'estampille à la nature déclarée, ce qui n'interdit rien. L'estampillage ne touche qu'une
   ligne en attente : deux instances démarrées ensemble n'inscrivent qu'une empreinte, et la seconde est jugée sur
   elle.
5. **Une base qui a perdu sa ligne** (effacée à la main) est refusée (`EmpreinteDisparue`) : effacer la marque d'une
   copie de production ne suffit pas à la rendre utilisable.
6. **Seule la procédure ré-estampille** : une copie de production n'entre en test ou en formation qu'anonymisée,
   puis ré-estampillée (nouvelle nature, nouvel identifiant, origine nommant le procès-verbal et la personne) par la
   personne autorisée. L'application n'offre aucun écran ni aucune adresse pour le faire.

La table est exclue de l'export de l'établissement et de la destruction de fin de contrat : elle décrit la base, pas
l'établissement (`PerimetreDeLExport`, `PerimetreDeLaDestruction`).

`TELESOIN_ENVIRONNEMENT` vaut `developpement` par défaut, comme pour l'interface : une instance de test qui l'oublie
refuse toujours une base de production; la production le déclare explicitement (`docker-compose.yml`, `.env`).

## Options écartées

- **Vérifier avant les migrations** : la base neuve n'a pas encore de table où lire; il aurait fallu deux
  vérifications (avant, si la table existe; après, pour estampiller). La vérification après les migrations laisse une
  copie de production refusée migrée à la version de l'instance, et, sous le contexte `demo`, augmentée des données de
  démonstration : la copie est de toute façon inutilisable et à anonymiser ou à détruire, et rien n'a été servi.
- **Nature déduite du profil Spring** (`prod`) : la pile en conteneurs active `prod` dans tous les environnements
  hébergés, test et formation compris; le profil dit « PostgreSQL et secrets exigés », pas « production ».
- **Nature déduite du contexte Liquibase** (`demo`) : une formation sur copie anonymisée n'a pas de contexte `demo`;
  et la question n'est pas ce qu'on sème mais ce qu'on a restauré.
- **Refuser toute différence de nature** : un test sur une base de formation ne met aucun renseignement réel en jeu;
  le refuser imposerait un ré-estampillage sans gain de protection.
- **Valeur par défaut `production`** : une instance de test qui oublie la variable démarrerait alors sur une base de
  production restaurée — exactement ce qu'il faut interdire.
- **Estampiller une base sans ligne** : impossible de distinguer une base antérieure à la migration d'une copie dont
  on a effacé la marque; la migration pose donc la ligne, et son absence devient un refus.
- **Ré-estampillage par l'application** (écran, adresse) : il ouvrirait au premier compte d'exploitation compromis la
  levée de la protection; l'acte reste une intervention en base, sous double contrôle, tracée au procès-verbal.

## Conséquences

- Positives : une sauvegarde de production restaurée en test, en formation ou sur un poste de développement ne
  démarre pas, et le journal dit pourquoi et quoi faire; une production pointée par erreur sur une base de test ne
  démarre pas non plus (`EmpreinteDEnvironnementTest`, `VerifierLEnvironnementDeLaBaseTest`,
  `GardeDeLEnvironnementTest`, `EmpreinteDEnvironnementSurPostgresTest` — démarrage refusé puis admis après
  ré-estampillage, sur PostgreSQL —, `DemarrageApplicationTest` (H2), BDD US-437).
- Négatives : la protection est technique contre l'erreur et la négligence, pas contre une personne qui dispose des
  droits d'administration de la base et contourne délibérément la procédure (ré-estampillage sans anonymisation,
  restauration sans la table) : ce cas relève des accès privilégiés (document 13) et de la procédure.
- Résiduel : une sauvegarde **antérieure** au déploiement de la migration 126 ne porte pas d'empreinte; restaurée,
  elle serait estampillée à la nature de l'instance. La procédure les traite comme des sauvegardes de production.
- Reste : la validation de la procédure par l'organisme (responsable de la protection des renseignements personnels),
  et le script d'anonymisation qu'elle exige, à établir avec lui (critère 16.12 toujours 🟡).
