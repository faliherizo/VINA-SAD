# ADR-0121 — Dates, nombres et refus du serveur dans la langue choisie

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigence** : Devis **1.2** (interface servie en français et en anglais)
- **S'appuie sur** : ADR-0108 (interface servie en anglais), ADR-0120 (langue au profil)
- **Migration** : aucune — Liquibase 163, réservé, n'a pas servi
- **Stories** : US-485 (refus et valeurs du serveur), US-486 (dates et nombres)

## Contexte et problème

Une page servie en anglais montrait encore ses dates et ses nombres au format français (`LOCALE_ID` fixé à `fr-CA`
au démarrage, et `Intl` appelé avec `fr-CA` en dur), quelques tailles avec un point décimal anglais dans une page
française (`toFixed`), et des refus du serveur toujours rédigés en français.

## Décision

### 1. Dates et nombres à la région de la langue servie (US-486)

- Tubes `date` et `number` propres (`noyau/formats-regionaux.ts` : `DateRegionale`, `NombreRegional`), mêmes noms et
  mêmes arguments que ceux d'Angular, qu'ils enveloppent : la région est celle de la langue servie (`fr-CA`,
  `en-CA`), une région explicite l'emporte. **Impurs** : ils relisent la langue servie, un signal, à chaque rendu —
  un changement de langue remet chaque date à jour sans recharger la page, y compris sous `OnPush` sans zone.
- Substitution mécanique dans les écrans (81 fichiers) : l'import change, les gabarits restent les mêmes. Les écrans
  encore servis en français (aide, mode d'emploi, nouveautés, dictionnaire de données, gouvernance de l'IA) gardent
  les tubes d'Angular, au français.
- Les dates et montants composés dans le code suivent `regionDuDocument()` (la langue que la page annonce); les
  tailles de fichiers sont mises en forme par `Intl.NumberFormat` (virgule décimale en français, unités `B/KB/MB` en
  anglais pour la conservation).
- Les données régionales `fr-CA` et `en-CA` sont enregistrées avec les tubes.

### 2. Refus et valeurs du serveur dans la langue choisie (US-485)

- L'interface joint la langue choisie (`Accept-Language`) à **chaque** requête (`intercepteurContexte`), sauf à
  celles qui fixent la leur : les valeurs que le serveur localise déjà (référentiels, `libelles().en(langue)`)
  suivent la langue de l'interface.
- `GestionnaireErreurs` rédige ses **titres** et les refus qu'il compose lui-même (habilitations, fichier trop
  volumineux, requête invalide) dans la langue de la requête, depuis `i18n/refus_<langue>.properties`, chargés et
  vérifiés comme les libellés (mêmes clés, mêmes paramètres, repli sur le français). Les refus **du domaine** restent
  rédigés en français. Chaque problème porte une propriété **`langue`** : la langue de son `detail`.
- L'interface retient chaque refus avec sa langue déclarée (`RefusDuServeur`) et l'annonce dans cette langue
  (`tsRefusDuServeur`); une phrase traduite qui **cite** un refus (« Publication refused: … ») l'annonce par morceau
  (`ts-phrase-avec-refus`) : le refus dans sa langue, le reste dans celle de l'écran. Un refus reçu en `Blob`
  (export du dossier) est déclaré par le service qui le lit.

## Options écartées

- **Traduire chaque message du domaine** (plusieurs centaines, souvent composés de données) : à faire par clés de
  message dans le domaine, story distincte; d'ici là, ils s'annoncent en français.

- **`LOCALE_ID` choisi au démarrage puis rechargement de la page à chaque changement de langue** : perd l'état de
  l'écran et contredit ADR-0108 (changement sans rechargement).
- **Passer la région en argument dans chaque gabarit** : 200 appels à modifier, et un oubli ne se voit qu'en anglais.

## Conséquences

- Les essais Karma qui attendaient le format américain par défaut de l'environnement d'essai (« 1,234 », « 3.0 Mo »)
  attendent désormais le français canadien, comme en production.
- Une valeur déjà lue du serveur (liste de choix) garde sa langue jusqu'à la prochaine lecture de l'écran. Les
  listes de référentiel des formulaires se relisent désormais au changement de langue; les refus du domaine passent
  aux clés par lots (ADR-0123).
- Les tubes impurs se réévaluent à chaque rendu de leur écran : coût négligeable devant la mise en forme elle-même.
