# ADR-0115 — Témoins externes du journal (WORM) et épuration du journal sous gel

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **16.14** (journaux protégés contre l'altération, conservés au moins 12 mois), en appui de
  **16.19** (gel)
- **S'appuie sur** : ADR-0013 (chaînage d'empreintes), ADR-0036 (épuration par le début, ancres), ADR-0107 (coffre S3 à
  verrou COMPLIANCE, MinIO au bac à sable)
- **Migration** : aucune
- **Story** : US-471

## Contexte et problème

La chaîne d'empreintes trahit une entrée modifiée, mais pas qui la **recalcule tout entière** avec la base en main :
l'empreinte de tête n'était conservée hors de la plateforme que si une personne la notait. Les ancres d'épuration
étaient dans la même base. Par ailleurs, tout gel actif suspendait l'épuration du journal entier.

## Décision

1. **Port `CoffreDesAncrages`** (domaine) : déposer un témoin (`AncrageDuJournal` : établissement, nature `TETE` ou
   `EPURATION`, rang, empreinte), relire tous les témoins d'un établissement. Contrat : un témoin ne se modifie ni ne se
   retire avant son échéance, redéposé il ne se double pas, la relecture voit aussi ce qu'un marqueur masquerait.
2. **Adaptateur `CoffreDesAncragesS3`** : le témoin est la **clé** de l'objet
   (`journal/<établissement>/<nature>/<rang>-<empreinte>`); dépôt après `HEAD`; relecture par **liste des versions**
   paginée; signature AWS v4 écrite à la main (trois verbes; la trousse AWS ajouterait des dizaines de bibliothèques).
   Avant tout dépôt, le verrou par défaut du seau doit être **COMPLIANCE** d'au moins `verrou-minimal` (366 jours) —
   sinon rien n'est déposé. TLS exigé (`https`), autorité configurable.
3. **Préparation** `outils/sauvegarde/outillage/preparer-le-coffre-des-temoins.sh` : seau à verrou, rétention
   COMPLIANCE ≥ 366 jours (400 par défaut), compte des témoins limité à déposer, lire, lister les versions et lire le
   verrou; suppressions, marqueurs, rétention, verrou et politique refusés.
4. **`AncrerLeJournal`**, chaque heure sous verrou ShedLock (`OrdonnanceurDesAncrages`) : tête de chaîne et dernière
   ancre de chaque établissement. Non journalisé (il allongerait sans fin ce qu'il atteste).
5. **`VerifierLesAncragesDuJournal`** (`GET /api/utilisation/journal/ancrages`, permission
   `plateforme.journal.consulter`) : confronte la chaîne aux témoins — `EMPREINTE_DIFFERENTE` (chaîne réécrite),
   `ENTREES_DISPARUES` (rang attesté que le journal n'atteint plus). Les témoins antérieurs à l'ancre locale attestent
   d'entrées épurées; l'ancre elle-même doit concorder. États distincts : non configuré, injoignable, aucun témoin,
   concordant, discordant — une panne n'est jamais une concordance. Bouton « Confronter aux témoins » à l'écran du
   journal.
6. **Gel** : un gel d'**usager** n'arrête plus que l'épuration à la première entrée scellée qui le désigne (et ce qui
   suit, la chaîne ne s'épurant que par le début); les entrées antérieures au scellement qui le désignent sont gardées.
   Un gel de **catégorie** ne désigne aucune entrée du journal par sa catégorie : il suspend toujours l'épuration du
   journal entier, et la raison le dit.

## Options écartées

- **Horodatage RFC 3161 des têtes** : prouve la date, non l'absence de suppression du témoin; possible en complément
  (VinaSign, ADR-0093).
- **Copie complète du journal au coffre** : volume, et données personnelles hors base sans nécessité; le témoin ne
  porte qu'un rang et une empreinte.
- **Épuration avec trous sous gel** (ancres multiples) : romprait la vérification linéaire d'ADR-0013 pour un gain
  mineur.

## Conséquences

- Positives : une réécriture ou une troncature cohérentes de la chaîne, faites avec les droits du propriétaire, sont
  décelées tant que le coffre garde ses témoins. Preuves : `VerificationDesAncragesTest`,
  `AncrageDuJournalApplicationTest`, `CoffreDesAncragesS3Test` (simulateur), `AncrageDuJournalSurMinioTest` (MinIO,
  verrou COMPLIANCE réel : ni suppression, ni levée, ni compte racine), `ConfigurationDesAncragesTest`,
  `ConservationSurPostgresTest` › gel, BDD US-471, Karma `journal.spec.ts`, e2e `journal-inalterable.spec.ts`.
- Négatives : une altération dans l'heure qui suit un dépôt, avant le suivant, n'a pas de témoin de tête plus récent
  que la précédente; le coffre de production (hébergeur, E-10) et l'heure synchronisée (NTP) restent externes.
