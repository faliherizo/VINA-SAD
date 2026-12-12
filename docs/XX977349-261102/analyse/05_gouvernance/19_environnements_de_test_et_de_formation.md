# Environnements de test et de formation — constitution des jeux de données et interdiction des copies de production

**Critère** : Devis **16.12** (les environnements de test et de formation n'utilisent que des données synthétiques,
fictives ou adéquatement anonymisées). **Décision d'architecture** :
[ADR-0086](adr/ADR-0086-empreinte-d-environnement-de-la-base.md). **Story** : US-437.
**Statut** : le contrôle technique est réalisé et éprouvé sur PostgreSQL; la procédure est **à faire valider par
l'organisme**. Le script d'anonymisation qu'elle exige (§ 4) est **outillé** (`telesoin/outils/anonymisation`, US-475); sa **liste de champs** reste à arrêter avec l'organisme.

## 1. Règle

Un environnement de test (recette), de formation ou de développement ne reçoit **jamais** de renseignements réels.
Il est constitué :

1. **de préférence**, de données fictives (§ 3) ;
2. **à défaut**, et seulement sur autorisation écrite de l'organisme, d'une copie de production **anonymisée** dans la
   zone de production avant d'en sortir (§ 4).

La restauration d'une sauvegarde de production telle quelle hors de la production est **interdite**, et l'application
la refuse (§ 2).

## 2. Contrôle technique : l'empreinte d'environnement

| Élément | Où | Effet |
|---|---|---|
| Empreinte de la base | Table `empreinte_d_environnement` (Liquibase 126) : nature, identifiant unique, instant, origine | Suit les données dans toute sauvegarde |
| Nature de l'instance | Variable `TELESOIN_ENVIRONNEMENT` : `production`, `recette` (ou `test`), `formation`, `developpement` | La même variable commande le bandeau « données non réelles » de l'interface |
| Vérification | Au démarrage de l'API, avant l'ouverture du port | Instance hors production sur base de production : **refus**; instance de production sur base hors production : **refus**; base dont l'empreinte a été effacée : **refus** |
| Base neuve, ou déployée avant la migration 126 | Estampillée à la nature déclarée au premier démarrage | N'interdit rien |

Le refus s'écrit au journal de l'API (« Démarrage refusé : … ») avec la conduite à tenir; le conteneur ne devient
jamais prêt.

**Déclarer la nature de chaque environnement** dans son `.env` avant le premier démarrage qui suit le déploiement de
cette version : `TELESOIN_ENVIRONNEMENT=production` en production, `recette` en test, `formation` en formation. Une
production qui démarrerait d'abord sous la valeur par défaut (`developpement`) estampillerait sa base comme telle; le
bandeau « données non réelles » le signale, et le premier démarrage déclaré `production` est alors refusé : rétablir
l'empreinte selon le § 5, avec l'autorisation du § 6.

## 3. Constituer un jeu de données fictives (voie normale)

| # | Étape | Qui |
|---:|---|---|
| 1 | Créer une base **neuve** pour l'environnement (jamais une copie) | Exploitation |
| 2 | Déclarer `TELESOIN_ENVIRONNEMENT=recette` (ou `formation`) et `TELESOIN_CONTEXTES_BD=demo` | Exploitation |
| 3 | Démarrer : les migrations créent le schéma et sèment la cohorte de démonstration, entièrement fictive (contexte Liquibase `demo`); la base est estampillée à la nature déclarée | Automatique |
| 4 | Pour la formation, appliquer le modèle de paramétrage de l'établissement pilote (document 14, § 5) : il reproduit la configuration, sans aucun dossier | Exploitation, à la demande de l'organisme |
| 5 | Changer les mots de passe des comptes de démonstration si l'environnement est joignable hors du poste (leur mot de passe commun est publié dans le dépôt) | Exploitation |

Les annuaires et interfaces externes restent ceux de démonstration ou de bac à sable (annuaire DCI fictif, coffre de
clés et entrepôt de documents propres à l'environnement).

## 4. Constituer une copie anonymisée (voie d'exception)

Réservée aux essais qui exigent le volume ou la diversité de la production (essais de charge, reprise de données).

| # | Étape | Qui |
|---:|---|---|
| 1 | Demande écrite : motif, environnement visé, durée de conservation | Demandeur (exploitation ou organisme) |
| 2 | **Autorisation écrite** de l'organisme (responsable de la protection des renseignements personnels) | Organisme |
| 3 | Restaurer la sauvegarde **dans la zone de production**, sur une base isolée, sans instance applicative : une instance qui ne serait pas de production refuserait d'ailleurs d'y démarrer | Exploitation (accès privilégié, document 13 § 1.2) |
| 4 | Appliquer le **script d'anonymisation validé** (`outils/anonymisation/anonymiser.sh`, listes `champs-identifiants.conf` et `textes-libres.conf` (ADR-0135) : une ligne par colonne, traitements `nam`, `nom`, `prenom`, `date`, `courriel`, `telephone`, `texte`, `vide`, `identifiant` — identifiants de connexion du personnel pseudonymisés `compte-<16 signes>`, stables dans toute la base, non réversibles, clés étrangères revérifiées —, `initiales` — paraphes des registres de plan (trois lettres stables, à la taille de leur colonne) —; `textes-libres.conf` liste par défaut tous les textes libres saisis par une personne (paramétrage de base, US-627, ADR-0237), que l'organisme restreint ou complète; un texte vide reste vide; une même valeur reçoit partout la même valeur fictive; NAM fictifs valides; une colonne absente fait tout échouer; éprouvé par `AnonymisationSurPostgresTest` : aucune valeur identifiante d'origine des usagers ne subsiste dans aucune colonne textuelle de la base de démonstration) : noms, NAM, dates de naissance, adresses, téléphones, courriels et textes libres (notes, motifs, messages) remplacés par des valeurs fictives — non masqués —; pièces jointes, signatures et journaux d'utilisation retirés; comptes réels désactivés et leurs empreintes de mot de passe effacées | Exploitation |
| 5 | **Contrôle par une seconde personne** : échantillon vérifié, aucune valeur réelle retrouvée; puis **ré-estampillage** (§ 5) | Seconde personne distincte, autorisée au § 6 |
| 6 | Sauvegarder la copie anonymisée, la restaurer dans l'environnement cible; détruire la base intermédiaire | Exploitation |
| 7 | Consigner le procès-verbal : autorisation, script et version, contrôleur, identifiant de la nouvelle empreinte | Exploitation, remis à l'organisme |

Le contenu chiffré au repos l'est par les clés de l'établissement au coffre de production (ADR-0060) : l'environnement
cible a son propre coffre et ne peut pas le lire; il doit néanmoins être retiré à l'étape 4.

## 5. Ré-estampiller une base

Le seul geste qui lève le refus d'une copie de production. Il n'existe ni écran ni adresse pour le faire : c'est une
intervention en base, sous accès privilégié, après l'anonymisation contrôlée.

```sql
update empreinte_d_environnement
   set nature = 'TEST',                       -- ou 'FORMATION'
       identifiant = gen_random_uuid(),       -- la copie devient une autre base
       estampillee_le = now() at time zone 'utc',
       origine = 'Anonymisation du <date>, PV <référence>, par <identifiant de la personne>';
```

Pour rétablir l'empreinte effacée d'une base dont l'origine a été établie (§ 2) :
`insert into empreinte_d_environnement (seule, nature, identifiant, estampillee_le, origine) values (true,
'<NATURE>', gen_random_uuid(), now() at time zone 'utc', '<motif, PV, personne>')`.

## 6. Qui en a le droit

| Geste | Qui |
|---|---|
| Constituer un jeu fictif (§ 3) | Exploitation de la plateforme |
| Demander une copie anonymisée | Exploitation ou organisme |
| Autoriser une copie anonymisée | Organisme (responsable de la protection des renseignements personnels), par écrit |
| Restaurer, anonymiser, ré-estampiller | Exploitation, sous accès privilégié à deux approbations (document 13 § 1.2) |
| Contrôler l'anonymisation | Une seconde personne, distincte de celle qui l'a faite |

## 7. Interdictions

- Restaurer une sauvegarde de production hors de la production sans les étapes du § 4 — l'application refuse d'y
  démarrer, et contourner ce refus (ré-estampillage sans anonymisation, restauration sans la table
  `empreinte_d_environnement`) est une faute grave, journalisée par l'accès privilégié.
- Déclarer `production` sur une instance de test ou de formation, ou l'inverse.
- Pointer un environnement de test ou de formation vers les interfaces, le coffre de clés ou l'entrepôt de documents
  de production.
- Traiter une sauvegarde antérieure au déploiement de la migration 126 autrement qu'une sauvegarde de production :
  elle ne porte pas d'empreinte, et l'application ne peut pas la reconnaître.

## 8. Validation

À faire valider par l'organisme : la règle (§ 1), les rôles (§ 6), et le script d'anonymisation (§ 4, étape 4), à
établir avec lui sur la liste des champs qu'il juge identifiants.
