# ADR-0038 — Notes de version publiées avant la mise à jour, export complet en JSON Lines vérifié par réimport

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **15.3** (documentation préalable des mises à jour) et **22.2** (formats documentés et
  exploitables), lot TI 16 (parties 15.3 et 22.2; le critère 19.13 est hors de ce lot).
- **Dépend de** : ADR-0014 (paquet de réversibilité CSV, dictionnaire, manifeste SHA-256), ADR-0007
  (rôles et exploitation), ADR-0031 (journalisation complète), ADR-0035 (scénarios BDD).
- **Questions liées** : Q-15.3 (qui, chez l'organisme, valide le contenu d'une note avant publication?),
  Q-22.2 (l'organisme attend-il aussi un profil FHIR R4 pour les données cliniques?).

## Contexte et problème

**15.3** — « Pour toute mise à jour ayant une incidence sur les utilisateurs […], le SOUMISSIONNAIRE doit
fournir, *préalablement à son déploiement en production*, une documentation en français présentant les
nouveautés, modifications, impacts connus et, lorsque requis, les actions attendues des utilisateurs ou
administrateurs. » Avant ce lot, l'écran « Nouveautés » (FONC-S12) ne montrait que des notes de livraison
tirées de l'historique git (`NoteDeLivraison` : date, commit, titre, références) : elles sont produites
**avec** la version, donc lisibles seulement une fois la version déployée, et n'ont ni impacts ni actions.

**22.2** — l'export complet de l'établissement (`ProducteurDePaquetZip`) donnait un CSV UTF-8 par table,
un dictionnaire et un manifeste SHA-256. Le CSV ne type rien (un nombre, un booléen et une absence s'y
lisent par convention), et rien ne démontrait qu'un paquet se recharge fidèlement.

## Facteurs de décision

- Une note doit être **lisible en production avant** la mise à jour : elle ne peut donc pas vivre dans le
  code de la version qu'elle annonce.
- Compatibilité : les notes de livraison existantes, vérifiées contre git, restent telles quelles.
- Brouillon puis publication; une note publiée ne se réécrit pas (ce qui a été annoncé reste annoncé).
- Rubriques et publics nommés par le critère, sans liste inventée.
- Export : format courant, typé, en flux comme le CSV, sans copie temporaire des renseignements de santé.
- Réimport **démontré automatiquement sur PostgreSQL réel**, par la base elle-même, non par une relecture
  qui partagerait les erreurs de l'écriture.

## Options envisagées

### A. Où vivent les notes de version
1. Étendre le fichier `livraison/notes-de-livraison.json` (rubriques, état, dates).
2. **Une note de version en base, rédigée et publiée par l'exploitation**, à côté des notes de livraison.

### B. Format structuré de l'export
1. FHIR R4 (ressources `Patient`, `Observation`, `QuestionnaireResponse`…).
2. **JSON Lines par table**, un objet par enregistrement, à côté du CSV.
3. Remplacer le CSV par JSON Lines.

### C. Essai de réimport
1. Relire les fichiers en Java et comparer aux lignes lues en Java.
2. **Recharger les JSON Lines dans un schéma vierge de la même base (`jsonb_populate_record`), puis
   comparer comptes et empreintes du contenu calculées par PostgreSQL** de part et d'autre.

## Décision

**A2, B2, C2.**

### Notes de version (domaine `plateforme`)

- `NoteDeVersion` : identifiant, `ContenuDeLaNote` (numéro de version, titre, **publication prévue le**,
  **date d'effet** en production, éléments), signature de rédaction, signature de publication (absente
  pour un brouillon). `EtatDeLaNote` : `BROUILLON` → `PUBLIEE`, calculé de la publication.
- `ElementDeNote` : `RubriqueDeNote` (`NOUVEAUTE`, `MODIFICATION`, `IMPACT_CONNU`, `ACTION_ATTENDUE`) ×
  `PublicDeLaNote` (`UTILISATEURS`, `ADMINISTRATEURS`) × texte (≤ 1000 caractères); au plus 100 éléments.
- Règles : la parution précède **strictement** la date d'effet; une note se publie **avant** la date
  d'effet (refusée le jour même ou après); la publication exige au moins une nouveauté ou une
  modification; une note publiée ne se modifie ni ne se republie; une version n'a qu'une note (casse
  ignorée).
- « Aujourd'hui » est le jour au **calendrier de la plateforme** (`telesoin.fuseau-horaire`) : une mise
  à jour se déploie une fois pour tous les établissements.
- `Nouveautes` gagne `annonces` : les notes publiées dont la date de publication est venue, la date
  d'effet la plus lointaine d'abord; `NoteDeLivraison` est inchangée.

### Notes de version : persistance, adresses, droits, écrans

- Liquibase **084** (PostgreSQL et H2) : `note_de_version` et `note_de_version_element`, `COMMENT ON`
  partout, contraintes de dates, d'état et d'unicité du numéro; sur PostgreSQL, un déclencheur refuse
  toute modification ou suppression d'une note publiée et de ses éléments, et toute troncature. Pas de
  colonne d'établissement : la note est commune à la plateforme. L'export complet emporte les notes
  **publiées** comme données communes (`PerimetreDeLExport`), jamais les brouillons; la destruction de fin
  de contrat les conserve (portée commune).
- Adresses : `GET`/`POST /api/exploitation/notes-de-version`, `PUT /api/exploitation/notes-de-version/{note}`,
  `POST /api/exploitation/notes-de-version/{note}/publication`; `GET /api/nouveautes` gagne
  `notesDeVersion` (numéro, titre, `publieeLe`, `dateDEffet`, `enVigueur`, éléments) — champ ajouté, la
  forme antérieure est préservée.
- Droits : réservé au super-administrateur (porte du transport `/api/exploitation/**` et
  `RedigerLesNotesDeVersion`). La permission `plateforme.notes-de-version.rediger` est déclarée au module
  « plateforme » et **réservée à l'exploitation** (`CatalogueDesPermissions`), comme `modules.gerer` :
  aucun rôle d'établissement ne la compose; aucun modèle de rôle n'est modifié.
- Journal : `REDIGER_UNE_NOTE_DE_VERSION`, `PUBLIER_UNE_NOTE_DE_VERSION`, ajoutés en fin d'`ActeJournalise`.
- Écrans : `/exploitation/notes-de-version` (rédaction par rubrique et par public, une ligne par élément;
  modification d'un brouillon; publication) et « Nouveautés » (carte « Notes de version » : « À venir » ou
  « En vigueur », date d'effet, rubriques, publics), avec leur aide.

### Export JSON Lines (`infrastructure.donnees`)

- Chaque table exportée donne `donnees/<table>.csv` **et** `donnees-jsonl/<table>.jsonl` (UTF-8, LF, un
  objet par enregistrement, toutes les colonnes exportées, dans l'ordre du dictionnaire). Types :
  entiers et décimaux en nombres (décimaux sans exposant), booléens, `null` pour l'absence, `""` pour la
  chaîne vide; dates et horodatages en ISO 8601 (UTC, sans fuseau, comme stockés); binaires en Base64;
  identifiants en texte. Les deux lectures d'une table se font dans la même transaction en lecture
  répétable : mêmes enregistrements dans les deux formats.
- Manifeste : chaque fichier JSON Lines y figure avec lignes, octets et SHA-256; nouveau champ
  `conventionsJsonLignes`. Dictionnaire : `fichierJsonLignes` par table (JSON) et colonne
  `fichier_json_lignes` (CSV). Format porté à `telesoin-paquet-de-donnees/2`.
- Pièces binaires : le schéma n'en a qu'une, la photo du profil (`profil_utilisateur.photo`), exportée en
  Base64 dans les deux formats. **Aucun autre document binaire n'est stocké par la plateforme** à ce jour :
  il n'y a pas d'autres pièces à restituer.
- Essai de réimport (`ReimportDuPaquet`, essais du module de démarrage) : sur PostgreSQL réel, pour
  chaque table, empreinte du fichier = manifeste; lignes du fichier = manifeste = base = rechargées;
  agrégat MD5 des enregistrements triés (forme textuelle PostgreSQL) identique entre la base filtrée sur
  l'établissement et le schéma rechargé. Exécuté par `DonneesDeLEtablissementSurPostgresTest` et par le
  scénario BDD `export-json-lignes-et-reimport.feature`.

## Conséquences

- Positives : une mise à jour s'annonce en production avant d'y arriver, par rubrique et par public, et
  l'annonce ne se réécrit pas; l'export devient typé et sa réversibilité est démontrée à chaque
  construction, non affirmée.
- Négatives : l'archive exportée double à peu près de taille; chaque table est lue deux fois (dans la
  même transaction). Les consommateurs du paquet qui vérifiaient `format = …/1` doivent accepter `…/2`
  (les fichiers CSV et leurs noms sont inchangés).
- Le critère 15.3 demande aussi d'**exemplifier** une fiche : aucune note réelle n'est semée (la
  plateforme n'invente pas d'annonce); la première note sera celle de la prochaine mise à jour.
- Le 22.2 reste partiel au regard d'un format clinique normalisé (FHIR R4) : décision à faire valider
  (Q-22.2).

## Options écartées

- **A1** (fichier versionné) : la note serait livrée avec la version qu'elle annonce, donc lisible en
  production seulement après le déploiement — précisément ce que 15.3 exclut. Le fichier reste la source
  des notes de livraison, vérifiées contre git.
- **B1** (FHIR R4) : profil à établir avec l'organisme (ressources, terminologies, extensions SAD), hors
  de portée de ce lot et sans référentiel convenu; JSON Lines couvre toutes les tables, y compris
  l'administratif et le paramétrage, que FHIR ne couvrirait pas.
- **B3** (JSON Lines seul) : le CSV reste le format attendu des tableurs et des outils de l'organisme; le
  retirer serait un retrait de fonction (FONC-S12).
- **C1** : une relecture en Java partage les conventions de l'écriture et ne prouve pas qu'un autre
  système relit les types; c'est la base, avec ses propres conversions, qui fait foi.
