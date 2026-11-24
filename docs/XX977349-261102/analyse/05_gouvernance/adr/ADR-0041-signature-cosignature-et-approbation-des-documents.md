# ADR-0041 — Signature, cosignature et approbation des documents cliniques : règles versionnées et datées par type de document, rôle exigé, empreinte du contenu, une preuve d'identité par acte

- **Statut** : Proposé — trois décisions restent **à valider** par l'organisme (voir « À valider »)
- **Date** : 2026-11-19
- **Exigences** : Devis **4.8**, lot A4, US-408 — « La SOLUTION permet la signature électronique,
  l'approbation et la cosignature selon le rôle, le type de document et les règles configurées. »
  Achève en partie **4.2** (un PTI en vigueur n'était pas signé). Alimente **16.13** (journaliser les
  signatures).
- **Dépend de** : ADR-0007 (rôles et permissions), ADR-0013 (journal chaîné), ADR-0018 et ADR-0023
  (historique clinique en ajout seul, corrections tracées), ADR-0025 (réauthentification des actions
  sensibles), ADR-0030 (plans d'intervention), ADR-0031 (journalisation complète), ADR-0032 (formulaires
  enrichis, fiches), ADR-0035 (scénarios BDD).

## Contexte et problème

Aucun document clinique n'était signé : les « signatures » du code étaient des empreintes de versions
de configuration (`SignatureDeVersion`). Un PTI « en vigueur » n'était attesté par personne, une fiche
d'évaluation d'une stagiaire ne pouvait pas être cosignée par sa superviseure, et rien ne permettait à un
établissement de dire quels documents exigent quoi. Les documents eux-mêmes existent déjà en écriture
seule : versions de plan (ADR-0030, Liquibase 077) et fiches de formulaire (`reponse_questionnaire`).
Les notes d'intervention, leurs addenda et les corrections de fiches relèvent du lot D2 (ADR-0039) : ce
lot ne touche pas à leurs mécanismes. Une fiche corrigée par D2 est une fiche nouvelle, qui se signe à son
tour; la note n'est pas encore un type signable (une source à ajouter).

## Facteurs de décision

- **Configurable sans livraison** : ce qu'un type de document exige se décide par l'établissement, sans
  liste codée des règles (mandat « tout dynamique »).
- **Rien ne se réécrit** : un document signé ne se modifie plus; la règle appliquée et le contenu signé
  restent lisibles tels qu'ils étaient (ADR-0018).
- **Le rôle décide, l'identité est prouvée** : qui cosigne ou approuve se décide par le rôle
  d'établissement tenu au moment de l'acte; l'acte suit une preuve d'identité récente (ADR-0025).
- **Aucune exigence légale inventée** : le niveau de signature au sens de la LCCJTI est une question
  ouverte de l'avis (point ambigu 4.8).
- Le domaine décide (objet riche, horloge et identifiants injectés), sans E/S.

## Options envisagées

### A. Où tenir les règles

1. **Configuration versionnée et datée** (`regle_de_signature`) : une version par publication, en
   vigueur à compter d'une date qui n'est jamais passée (retenue).
2. Référentiel (ADR-0006) dont chaque valeur serait un type de document avec des attributs « rôle
   cosignataire », « rôle approbateur ». Écarté : un référentiel se modifie en place; une règle changée
   changerait après coup ce qu'on attendait d'un document signé hier.
3. Énumération des règles dans le code. Écartée : contraire au mandat.

### B. Qui peut cosigner ou approuver

1. **Le rôle d'établissement (code de rôle, DYN-04)**, rôles de départ et rôles personnalisés,
   relus à chaque acte (retenue).
2. La profession déclarée au profil. Écartée comme **source d'autorisation** : la profession se déclare
   par son titulaire (`ProfilUtilisateur`, « jamais une source d'autorisation »); une donnée qu'on se
   donne soi-même ne peut pas décider d'un droit. Elle est **consignée** avec chaque acte, à titre de
   renseignement. Un établissement qui veut « cosignature par une infirmière » crée un rôle « Infirmière
   superviseure », attribué par l'administration, et l'exige.

### C. Comment lier la signature au contenu

1. **Empreinte SHA-256 d'une forme canonique explicite** (`FormeCanonique` : une ligne `cle=valeur` par
   champ, dans un ordre fixé par la source, valeurs échappées), conservée à la signature et revérifiée à
   chaque décision suivante et à chaque lecture (« intègre ») (retenue).
2. Empreinte de la représentation textuelle des objets (`toString` des enregistrements). Écartée : un
   attribut ajouté au code changerait l'empreinte d'un document signé avant lui.
3. Copie du document signé dans la table des signatures. Écartée : doublon d'un contenu déjà en
   écriture seule dans sa table.

### D. Quand exiger la preuve d'identité

1. **Une preuve par acte** : chaque acte de signature consomme la preuve d'identité qui l'autorise; le
   suivant en exige une nouvelle, même dans la fenêtre de réauthentification (retenue, **à valider**).
2. La fenêtre des actions sensibles (ADR-0025, 1 à 60 min, défaut 15) : une personne connectée depuis
   cinq minutes signerait dix documents sans rien confirmer. Écartée pour la signature, gardée pour la
   publication d'une règle (modification de configuration).

### E. Niveau de signature (LCCJTI)

1. **Signature authentifiée** : acte d'une identité authentifiée (session, second facteur selon la
   politique, preuve fraîche), lié au contenu par empreinte, horodaté par le serveur, journalisé au
   journal chaîné (retenue pour la livraison).
2. Signature à **certificat** (infrastructure à clés publiques, clé de l'intervenant, horodatage
   qualifié). Non retenue faute d'exigence exprimée : elle change l'architecture (gestion des clés,
   révocation, carte ou HSM). Le modèle la permet sans réécriture : l'acte porterait en plus la
   signature cryptographique de l'empreinte, dans une colonne ajoutée; la règle pourrait exiger le
   niveau par type de document. **Aucune exigence légale n'est inventée ici** : le choix revient à
   l'organisme (point ambigu 4.8).

## Décision

### Modèle (domaine `signature`)

- `TypeDeDocument` (code) — déclaré par la **source** qui sait lire ses documents; aucun type codé
  ailleurs. Sources livrées : `version-de-plan` (identifiant `{plan}-v{n}`) et `fiche-de-formulaire`
  (fiches d'un formulaire destiné à l'intervenant; la réponse d'un usager n'est pas un document
  clinique de son auteur).
- `ExigencesDeSignature` : signature requise; rôle cosignataire; rôle approbateur — une cosignature ou
  une approbation exige la signature. `RegleDeSignature` (version, date d'entrée en vigueur,
  publication : auteur, instant, motif) et `ReglesDeSignature` (en vigueur un jour donné : date la plus
  récente sans dépasser le jour, puis la dernière publiée; publication jamais rétroactive).
- `DossierDeSignature` naît de la signature de l'auteur : **seul l'auteur signe**; le contenu est figé
  par `EmpreinteDuContenu`, et la règle du jour est figée (`RegleAppliquee`) — une règle publiée après
  coup ne change rien pour ce document. Ensuite, dans l'ordre : cosignature, puis approbation, chacune
  par **une autre personne que l'auteur** qui **tient le rôle exigé**; un **refus se motive** et clôt le
  circuit (le document se corrige par ajout, mécanisme du lot D2 pour les notes; une nouvelle version
  pour un plan). Une étape décidée ne se redécide pas; une décision sur un contenu dont l'empreinte a
  changé est refusée. Chaque acte consigne le nom, le rôle exercé (tous les rôles de l'auteur; le rôle
  exigé pour les autres), la profession déclarée et l'instant; l'heure se montre au fuseau de
  l'établissement.
- État calculé (`EtatDeSignature`) : non signé, à signer, en attente de cosignature, en attente
  d'approbation, signé, refusé. `estSigne()` dit à un autre contexte qu'un document ne se modifie plus;
  `DepotDossiersDeSignature.dossier(…)` est la porte de lecture offerte au lot D2.

### Cas d'utilisation (application `signature`, module « dossier-sante »)

- `SignerLesDocuments` : consulter, signer, cosigner, approuver, refuser — permission, usager dans
  l'établissement et portée d'équipe (FONC-T01), document relu par sa source, actions offertes à la
  personne. `FileDesSignatures` : les documents dont l'étape suivante revient à la personne, dans sa
  portée. `ConfigurerLesSignatures` : lire et publier les règles; un rôle exigé doit être actif.
- Port `SourceDeDocuments` et registre `SourcesDeDocuments` (OCP) : un type de plus s'ajoute en ajoutant
  sa source à `ConfigurationSignatures`, sans toucher aux cas d'utilisation. La source des versions de plan
  vit dans le contexte des plans (`VersionsDePlanSignables`); celle des fiches est rangée avec la signature
  (`FichesDeFormulaireSignables`) parce que le module « questionnaires » ne requiert pas le dossier de santé
  (`ModulesDeclaresArchitectureTest`), alors que l'inverse est vrai. Aucune table n'est lue en dehors des dépôts.
- Huit actes en fin d'`ActeJournalise` (`SIGNER_UN_DOCUMENT`, `COSIGNER_UN_DOCUMENT`,
  `APPROUVER_UN_DOCUMENT`, `REFUSER_UNE_SIGNATURE`, `CONSULTER_LES_SIGNATURES`,
  `CONSULTER_LA_FILE_DES_SIGNATURES`, `CONSULTER_LES_REGLES_DE_SIGNATURE`,
  `PUBLIER_UNE_REGLE_DE_SIGNATURE`); contexte `signature` classé « santé » dans
  `LecturesJournaliseesArchitectureTest`.

### Réauthentification (transport)

- `ActionsSensibles` : tout `POST /api/signatures/usagers/*/documents/*/*/*` est un **acte de
  signature** : preuve d'identité dans la fenêtre de l'établissement **et non encore consommée**;
  `FiltreProtectionDesActions` la marque consommée (`telesoin.session.preuve-consommee-a`). La
  publication d'une règle (`POST /api/signatures/regles`) est une modification ordinaire (fenêtre).
  L'interface ouvre « Confirmez votre identité » et rejoue l'acte. Une identité de développement
  (en-têtes) n'est pas contrôlée, comme pour les autres actions sensibles.

### Persistance (Liquibase 087, PostgreSQL et H2)

- `regle_de_signature`, `document_signe` (clé unique établissement × type × document : pas deux
  signatures), `acte_de_signature` (clé unique document × étape : pas deux décisions); établissement sur
  chaque table, usager sur les deux dernières; `COMMENT ON` partout. Déclencheur
  `signatures_en_ajout_seul` : aucune modification ni suppression, sauf la destruction de fin de contrat
  (toutes) et la destruction ciblée d'un usager (ses signatures; les règles, qui ne nomment personne,
  restent). Export complet et destructions sans classement particulier (colonnes `etablissement`,
  `usager_id`).

### Adresses, permissions, écrans

| Adresse | Permission |
|---|---|
| `GET /api/signatures/usagers/{usager}/documents/{type}/{document}` | `dossier-sante.signatures.consulter` |
| `POST …/signature` | `dossier-sante.signatures.signer` |
| `POST …/cosignature` · `POST …/refus` (étape COSIGNATURE) | `dossier-sante.signatures.cosigner` |
| `POST …/approbation` · `POST …/refus` (étape APPROBATION) | `dossier-sante.signatures.approuver` |
| `GET /api/signatures/a-traiter` | `dossier-sante.signatures.consulter` |
| `GET/POST /api/signatures/regles` | `dossier-sante.signatures.configurer` |

Modèles de rôles : Intervenant (consulter, signer, cosigner, approuver), Pilotage clinique (consulter,
cosigner, approuver), Administration (configurer). La permission ouvre la fonction; **le rôle exigé par
la règle décide** de la cosignature et de l'approbation. Un document déjà signé répond **409**.
Écrans : panneau « Signature » sous la version d'un plan et sous chaque fiche, file `/signatures`,
règles `/signatures/regles`, aide `dossier-sante.json`.

## Conséquences

### Positives

- Un établissement configure, par type de document et sans livraison, signature, cosignature et
  approbation; chaque version de règle reste lisible, et chaque document garde la règle de sa signature.
- La signature est liée au contenu (empreinte), à une identité prouvée à l'instant de l'acte, et
  journalisée au journal chaîné avec l'usager (16.13).
- Un type de document de plus (note d'évolution du lot D2, par exemple) s'ajoute par une source.

### Négatives

- Une preuve par acte alourdit les séries de cosignatures (une confirmation par document).
- La recherche d'une fiche par la source parcourt les 500 fiches les plus récentes de l'usager (même
  borne que la liste qui la montre); une fiche plus ancienne ne se signe pas sans une lecture dédiée.
- Les gabarits normés (PTI de l'OIIQ) ne sont pas confirmés (point ambigu 4.2).

## À valider par l'organisme

1. **Rôle, non profession**, pour cosigner et approuver (option B).
2. **Une preuve d'identité par acte de signature** (option D).
3. **Adresses des règles sous `/api/signatures/regles`** plutôt que sous `/api/administration/` : la
   permission décide, la réauthentification s'applique; la porte de transport par rôle codé n'a pas été
   touchée.
4. **Niveau de signature** (option E) : signature authentifiée livrée; certificat à décider.

## Options écartées

Référentiel modifiable en place pour les règles (A.2); profession comme source d'autorisation (B.2);
empreinte de la représentation textuelle (C.2); copie du contenu signé (C.3); fenêtre de
réauthentification pour la signature (D.2); certificat sans exigence exprimée (E.2).

> **Complété par ADR-0093** (2026-11-24) : chaque acte accordé est désormais scellé par le fournisseur de signature
> électronique choisi par établissement (signature authentifiée interne par défaut, ou VinaSign en mode « empreinte »),
> et la signature d'un document se vérifie au panneau.
