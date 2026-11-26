# Cas d'essai — US-520 : identifiants de connexion et textes libres à l'anonymisation d'une copie

- **Exigence** : Devis 16.12 (ADR-0135, après ADR-0086 et ADR-0134).
- **Objets essayés** : `outils/anonymisation/anonymiser.sh`, `fonctions.sql` (traitement `identifiant`,
  `lever_les_cles_etrangeres`, `reposer_les_cles_etrangeres`), `champs-identifiants.conf`, `textes-libres.conf`.
- **Preuves** : `AnonymisationSurPostgresTest` (super-utilisateur) et `AnonymisationSansSuperUtilisateurSurPostgresTest`
  (propriétaire `NOSUPERUSER`, comme sur Azure), sur une base migrée et peuplée de la cohorte de démonstration. Pas de
  scénario Cucumber : l'objet essayé est un script SQL joué sur PostgreSQL réel.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Base de démonstration : comptes du personnel (`admin.capitale`…) et de l'usager titulaire | Anonymiser | Aucun identifiant de connexion d'origine ne subsiste dans aucune colonne textuelle | Identifiants traités |
| CE-02 | Même base | Anonymiser | Chaque compte : `compte-<16 signes>`; identifiant de connexion et identité métier égaux avant le restent après | Pseudonyme stable, cohérent entre colonnes et tables |
| CE-03 | Compte de l'usager titulaire (identité métier = UUID de sa fiche) | Anonymiser | L'UUID reste intact | Aucun lien rompu |
| CE-04 | Rôles, second facteur et questions de récupération reliés au compte par clé étrangère | Anonymiser | Clés reposées et revérifiées; aucun rôle orphelin | Intégrité référentielle |
| CE-04b | Colonnes « *_par » et « auteur » de toutes les tables (motif) | Anonymiser | Chacune traitée, y compris le journal d'utilisation; un motif sans colonne fait tout échouer | Liste qui suit le schéma |
| CE-05 | Liste des textes libres vide (défaut) | Anonymiser | Rien de plus n'est traité | La liste est celle de l'organisme |
| CE-06 | Une colonne de la liste absente | Anonymiser | Échec, rien n'est écrit | Liste fidèle au schéma |
| CE-07 | Propriétaire sans super-utilisateur | Anonymiser | Même résultat; aucun déclencheur resté levé | Azure Flexible Server |
