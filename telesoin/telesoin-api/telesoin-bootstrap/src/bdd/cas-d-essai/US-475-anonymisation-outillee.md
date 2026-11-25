# Cas d'essai — US-475 : anonymisation outillée d'une copie de la base

- **Exigence** : Devis 16.12 — environnements de test et de formation : données synthétiques, fictives ou
  adéquatement anonymisées.
- **Objets essayés** : `outils/anonymisation/anonymiser.sh`, `fonctions.sql`, `champs-identifiants.conf`.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plateforme/anonymisation.feature` (CE-04, CE-05, sans
  rien modifier de la base partagée des essais).
- **Autres preuves** : `AnonymisationSurPostgresTest` (CE-01 à CE-04, base migrée et peuplée de la cohorte de
  démonstration, dans son propre conteneur).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Copie peuplée | Anonymiser | Aucune valeur identifiante d'origine (NAM, nom, prénom, téléphone, courriel des usagers) ne subsiste dans **aucune** colonne textuelle de la base | Anonymisation complète selon la liste |
| CE-02 | CE-01 | Lire les usagers | NAM fictifs valides (chiffre de contrôle) et uniques; naissances au 1er janvier de l'année | Données encore exploitables |
| CE-03 | Copie peuplée | Lancer sur une base qui n'est pas celle nommée | Refus; rien n'a changé | Pas d'anonymisation par erreur |
| CE-04 | Liste avec une colonne absente | Anonymiser | Refus « absente de la base »; rien n'est écrit | Une liste fausse ne passe pas en silence |
| CE-05 | Liste avec un traitement inconnu | Anonymiser | Refus, code 65 | Traitements limitativement énumérés |
