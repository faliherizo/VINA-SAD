# ADR-0014 — Format du paquet de réversibilité

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-303, US-304

## Contexte et problème

Contrat 10.06 : extraction remise dans les **30 jours** suivant l'expiration, format **lisible,
exploitable et couramment utilisé**. 10.09 : accès libre aux données sans contrepartie. 10.23.03 d) vi) :
transmission sur demande en format **structuré** couramment utilisé. Écarts **G-41**, **G-42** :
`telesoin` n'offre qu'une extraction **pseudonymisée** d'évaluation (`domain/evaluation/JeuDeDonnees`).

## Facteurs de décision

- Lisible par l'établissement sans le logiciel du fournisseur.
- Complet : données, historiques, référentiels, définitions de formulaires/workflows, pièces jointes, journaux.
- Intégrité vérifiable.
- Réimportable dans une autre solution.

## Options envisagées

1. **Archive : JSON Lines par entité + CSV UTF-8 « à plat » + dictionnaire de données (Markdown/JSON Schema) + `manifeste.json` (empreintes SHA-256, volumes) + pièces jointes d'origine** (retenue).
2. Copie de la base PostgreSQL (`pg_dump`).
3. FHIR R4 uniquement (Bundle).
4. Excel.

## Décision

Option 1, produite par tenant, chiffrée, remise par canal approuvé, téléchargement journalisé. Les
valeurs de référentiel sont exportées avec code, libellés, attributs et codes externes; chaque donnée
garde l'`id` et le libellé résolu. Un export FHIR R4 (Patient, Encounter, Observation, CarePlan…) est un
complément optionnel si le Devis l'exige.

Option 2 écartée : dépend du schéma et du moteur du fournisseur, contient d'autres tenants (base
partagée, ADR-0001). Option 3 : ne couvre pas la configuration ni l'audit. Option 4 : limites de volume.

## Conséquences

**Positives** : test de réversibilité réalisable dès les premières versions (test de réimport).
**Négatives** : dictionnaire à maintenir à chaque évolution du modèle (vérifié en CI).

## Conformité

- Test : chaque table de tenant apparaît dans le dictionnaire et l'export (comparaison avec `information_schema`).
- Test : les empreintes du manifeste correspondent aux fichiers.
- Test de réimport dans une base vide : comptages identiques.

## Mise en œuvre (élément 11 : FONC-S03, FONC-S04, FONC-T07)

- **Paquet** : archive ZIP — `donnees/<table>.csv` (UTF-8 sans BOM, RFC 4180, CRLF, une table par
  fichier, valeurs restituées telles quelles), `dictionnaire.json` et `dictionnaire.csv` (table,
  colonne, type, obligatoire, signification, portée, exclusions motivées), `manifeste.json`
  (paquet, établissement, date, auteur, version du schéma, conventions, et pour chaque fichier
  lignes, octets, SHA-256). `GET /api/administration/donnees/export[?demande=]`, permission
  `plateforme.donnees.exporter` (modèle Administration), acte `EXPORTER_LES_DONNEES` journalisé.
- **Synchrone, en flux** plutôt que tâche asynchrone : rien n'est conservé sur le serveur (une
  copie complète des renseignements de santé de plus à protéger et à détruire), des centaines de
  milliers de lignes s'écrivent en moins d'une minute; lecture en une transaction `REPEATABLE READ`
  (photographie cohérente). La plateforme garde la **preuve** (`paquet_de_donnees`,
  `paquet_de_donnees_fichier` : empreinte de l'archive et de chaque fichier).
- **Périmètre** lu dans le catalogue PostgreSQL : toute table portant `etablissement` est exportée
  d'office; les tables filles suivent leur parent; référentiels communs exportés entiers; une table
  non classée fait refuser l'export. Exclus, avec motif écrit au dictionnaire : secrets
  d'authentification, modèle de paramétrage de la plateforme, tables Liquibase.
- **Dictionnaire** : commentaires PostgreSQL (`COMMENT ON`, migration 045), vérifiés par
  `DonneesDeLEtablissementSurPostgresTest` — toute table ou colonne exportée ajoutée sans
  commentaire fait échouer la construction.
- **Demandes de transmission** (10.23.03 d) vi)) : registre `demande_de_transmission` (objet,
  réception, délai fixé par l'organisme); la remise (paquet, date, empreinte) est inscrite par
  l'export qui y répond, jamais saisie.
- **Non livré** : JSON Lines par entité (le CSV par table, avec son dictionnaire, est déjà complet
  et sans perte); chiffrement de l'archive (remise par HTTPS authentifié seulement); pièces jointes
  d'origine hors base (aucune à ce jour : la photo de profil est en base, exportée en Base64);
  test de réimport dans une base vide; consultation du registre par l'exploitation.

## Liens

ADR-0015 · US-303, US-304.
