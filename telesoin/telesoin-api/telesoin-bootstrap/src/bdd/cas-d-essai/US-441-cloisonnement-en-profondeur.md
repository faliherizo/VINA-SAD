# Cas d'essai — US-441 : le cloisonnement des établissements en profondeur, par PostgreSQL (PostgreSQL réel)

- **Exigence** : Devis 13.9 — démontrer les mécanismes d'isolation logique des données, des traitements et des accès
  entre les clients ou locataires; Contrat 10.23.03 d) i).
- **Objets essayés** : les migrations Liquibase 130 et 133 (politiques `cloisonnement_par_etablissement`, rôle
  `telesoin_application`), `SourceDeDonneesCloisonnee`, `CloisonnementDeLaBase`, `AspectDuCloisonnement`,
  `GardeDuCloisonnement` — ADR-0090, qui réalise ADR-0003.
- **Pourquoi pas de fonctionnalité Gherkin** : la règle n'appartient ni au domaine ni à la couche application — elle
  est précisément ce qui tient *sous* elles quand une requête oublie son filtre. Elle ne s'éprouve que sur la vraie
  base : les cas ci-dessous sont ceux de `CloisonnementEnProfondeurSurPostgresTest` (Testcontainers, PostgreSQL 16).
- **Prérequis** : un démon Docker (comme les autres essais `*SurPostgresTest`).
- **Situation de départ commune** : deux établissements neufs A et B, un usager inscrit dans chacun.
- **Autres preuves** : `CloisonnementDeLaBaseTest`, `SourceDeDonneesCloisonneeTest`, `CloisonnementDesAdaptateursTest`
  (unitaires); toute la suite `*SurPostgresTest` du démarrage, qui s'exécute désormais sous RLS.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Schéma migré | Lire le catalogue : tables portant `etablissement` sans RLS ou sans politique | Aucune; plus de 190 politiques | Toute table, y compris à venir (`telesoin_cloisonner`), est cloisonnée |
| CE-02 | Schéma migré | Lire les attributs de `telesoin_application` | Ni super-utilisateur, ni `BYPASSRLS`, propriétaire de rien; c'est le rôle effectif d'une connexion de l'application | La RLS vise l'application |
| CE-03 | — | `select distinct etablissement from usager`, **sans filtre**, pour A | A seulement | Une requête qui oublie son filtre ne voit pas B |
| CE-04 | — | Insérer un usager de B sous la portée de A | Refus de PostgreSQL : « new row violates row-level security policy » | `WITH CHECK` |
| CE-05 | — | Sous A, mettre à jour les usagers de B; déplacer les usagers de A vers B | 0 ligne; refus | Ni lecture ni écriture de B, ni fuite vers B |
| CE-06 | Fil sans portée ni identité | Compter les usagers; en insérer un | 0; refus | L'oubli du contexte ne rend rien, au lieu de tout rendre |
| CE-07 | Identité authentifiée de A; identité de super-administration | Lire les usagers de A et B | A seulement; A et B | La portée vient de la session; l'exploitation contourne nommément |
| CE-08 | — | Contournement `ordonnanceur`; variable de contournement forcée à une valeur hors inventaire | A et B; 0 | Seuls les sept motifs de l'inventaire contournent, et chacun est admis par la base |
| CE-09 | Transaction ouverte sans restriction | Restreindre à A pendant la transaction, puis en sortir | A seulement, puis A et B | La portée suit la transaction en cours |
| CE-10 | Portée de A | Restreindre à B, puis lire sans filtre | A seulement | Une restriction ne fait jamais changer d'établissement |
| CE-11 | Connexion du propriétaire sans rôle applicatif | Démarrer (`GardeDuCloisonnement`) | Refus de démarrer; la connexion de l'application, elle, passe | Sûr par défaut : pas de service sans cloisonnement en base |
| CE-12 | B publie le protocole X, A une autre version de X et seul Y; règles d'alerte sur X et Y | Exporter les règles d'alerte de A | Règles de Y seulement, aucune de X | Les gardes « aucun autre établissement » voient les autres par une fonction qui ne rend que des codes (Liquibase 133) |
| CE-13 | Même situation | Exécuter le filtre de destruction de A sur les règles d'alerte | Les règles de X, dont celle de B, restent; celle de Y disparaît | La destruction de A n'efface rien de B |
| CE-14 | Un identifiant de connexion et un appareil apparié dans B | Sous A : lire le compte, l'appairage; vérifier leur disponibilité | Lecture vide; « déjà pris » | Unicité sur toute la plateforme, sans rien montrer de B (`verification-d-unicite`) |

CE-12 à CE-14 : `GardesInterEtablissementsSurPostgresTest`; `GardesInterEtablissementsArchitectureTest` interdit toute
inégalité sur l'établissement hors de ce mécanisme.
