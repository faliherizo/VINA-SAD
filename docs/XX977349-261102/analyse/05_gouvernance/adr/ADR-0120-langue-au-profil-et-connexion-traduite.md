# ADR-0120 — Langue de l'interface retenue au profil, et écran de connexion traduit

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigence** : Devis **1.2** (libellés configurables, interface servie en français et en anglais)
- **S'appuie sur** : ADR-0087 (libellés surchargés par l'établissement), ADR-0108 (interface servie en anglais)
- **Migration** : Liquibase 162 (`compte_utilisateur.langue_preferee`)
- **Stories** : US-483 (langue au profil), US-484 (connexion traduite)

## Contexte et problème

ADR-0108 sert l'interface en anglais, mais le choix de langue n'était retenu que par le navigateur
(`localStorage`) : une personne qui change de poste retrouve le français. L'écran de connexion, lui, restait en
français (`traduit: false`) parce que la lecture des libellés exige une session.

## Décision

### 1. La langue retenue au profil (US-483)

- Colonne `compte_utilisateur.langue_preferee` (code ISO 639-1, contrainte de forme, nulle par défaut) plutôt qu'une
  table : la préférence naît, se lit et se détruit avec le compte, sans registre de conservation ni RLS propres (la
  table des comptes n'en a pas; l'adaptateur filtre par établissement et identité, sous `restreindreA`).
- Port `DepotPreferencesDeLangue` (domaine), cas d'utilisation `ChoisirLaLangueDuProfil` (application), adaptateur
  `PreferencesDeLangueJdbc`, point d'entrée `GET/PUT /api/mon-compte/langue` ouvert à toute session — chacun ne lit et
  n'écrit que la sienne, l'identité venant de la session. Une langue non livrée est refusée (422); une identité sans
  compte (en-têtes de développement) est introuvable (404).
- Ordre de priorité : **langue du profil**, sinon **langue du navigateur** si elle est livrée, sinon **français**
  (`ChoisirLaLangueDuProfil.langueEffective`). L'interface lit la préférence à la connexion
  (`LibellesDeLInterface.chargerPourLaPersonne`), l'applique et l'inscrit aussi dans le navigateur; tout changement
  de langue par une personne connectée — bouton de l'en-tête ou choix de « Mon compte » (`ts-langue-du-profil`) — est
  retenu au profil. Un profil injoignable n'empêche pas le choix : il vaut alors pour ce navigateur.

## Options écartées

- **Préférence dans une table distincte** : une table de plus à cloisonner, à exporter et à détruire pour une seule
  valeur liée au compte.
- **Décision par le serveur seul** (`/api/interface/libelles` ignorant `Accept-Language` au profit du profil) : la
  page ne saurait plus quelle langue elle sert avant la réponse, et l'en-tête `lang` mentirait pendant l'échange.

## Conséquences

- Le choix suit la personne d'un poste à l'autre; le navigateur garde le dernier choix pour l'écran de connexion.
- Pendant l'enrôlement obligatoire du second facteur, la session limitée n'atteint pas `/api/mon-compte/langue` : la
  langue du navigateur vaut jusqu'à la fin de l'enrôlement.
