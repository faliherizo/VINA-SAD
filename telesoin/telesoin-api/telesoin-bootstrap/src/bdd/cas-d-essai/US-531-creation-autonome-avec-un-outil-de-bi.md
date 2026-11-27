# Cas d'essai — US-531 : création autonome avec un outil de BI réel, branché sur le compte de lecture analytique

- **Exigence** : Devis 11.3 — « Démonstration de création autonome » : l'établissement crée ses rapports et tableaux
  de bord **avec son outil**, sans développement.
- **Objet essayé** : un outil de BI libre réel, **Metabase** (`metabase/metabase:v0.64.9`, licence AGPL-3.0, en
  conteneur), branché par sa seule configuration sur PostgreSQL avec un **compte de lecture analytique** ouvert par
  l'application (ADR-0098); questions et tableau de bord créés par l'API publique de l'outil — les gestes que l'écran
  de l'outil enregistre — sans une ligne de code côté Télésoin (ADR-0139).
- **Essai** : `telesoin-bootstrap/src/test/java/ca/vinaitsolution/telesoin/persistance/CreationAutonomeAvecMetabaseSurPostgresTest.java`
  (PostgreSQL et Metabase en conteneurs; ignoré sans démon Docker).

| Cas | Situation de départ | Geste dans l'outil | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Compte `bi_…` ouvert pour l'établissement A | L'outil est configuré : base PostgreSQL, hôte, compte et mot de passe de lecture | La base est acceptée; la synchronisation découvre les vues `analytique.demandes`, `occurrences`, `services_rendus` | Branchement standard, sans pilote propre |
| CE-02 | Base synchronisée | Lecture du modèle découvert par l'outil | Aucune table source (`public.*`) ni table de secret n'est visible; les colonnes des vues sont celles du dictionnaire | Le compte n'atteint que les vues |
| CE-03 | Demandes en A (2 « RECUE », 1 « ANALYSEE ») et en B (2) | Question construite (requête structurée, sans SQL) : nombre de demandes par état, en barres | Lignes de A seulement : `ANALYSEE=1`, `RECUE=2` | Cloisonnement par la base, sous le compte |
| CE-04 | Question enregistrée | Création d'un tableau de bord et ajout de la question | Le tableau de bord porte la carte; rejoué, il rend les mêmes lignes | Tableau de bord créé dans l'outil |
| CE-05 | Question en SQL libre dans l'outil | `select * from public.demande_service` | Refus de la base (permission) | Aucune table source, même en SQL |
| CE-06 | — | Power BI de l'organisme | ⛔ non éprouvé : outil propriétaire hors du poste | Reste externe |
