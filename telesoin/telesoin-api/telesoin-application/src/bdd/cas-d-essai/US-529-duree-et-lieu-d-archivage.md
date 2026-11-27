# Cas d'essai — US-529 : la durée et le lieu d'archivage, réglés par l'établissement

- **Exigence** : Devis 3.8 — l'export complet du dossier selon les droits, les formats et **les règles d'archivage de
  l'établissement**; Devis 16.19 (archivage au calendrier).
- **Objets essayés** : `ReglesDArchivage`, `ConditionsDeLArchive`, `LieuDArchivage` (domaine);
  `GererLeCalendrierDeConservation`, `ArchivageDesDossiers`, `EpurerSelonLeCalendrier`, `ConsulterLesArchives`
  (application) — ADR-0138, sur l'archivage d'ADR-0092.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/conservation/duree-et-lieu-d-archivage.feature`.
- **Autres preuves** : `ReglesDArchivageTest`, `ArchivageApplicationTest` › réglages, `MentionAuManifesteTest`,
  `ProducteurDuPaquetDArchiveParLExportTest`, `ConfigurationConservationTest`, `ArchivageSurPostgresTest` ›
  conditions, Karma `conservation.spec.ts`, e2e `conservation.spec.ts`.

Les réglages sont des paramètres du module « conservation » : `archivageDureeMois` (0 à 1200, 0 = non déclarée),
`archivageConservationPermanente` (faux), `archivageLieu` (`NON_DECLARE`, `ENTREPOT_DE_LA_PLATEFORME`,
`ENTREPOT_D_ARCHIVES_DEDIE`, `REMISE_HORS_PLATEFORME`), `archivageDestination` (texte). **Défaut : rien n'est
déclaré, et l'archivage est refusé.** Aucune durée n'est inventée.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Réglages par défaut (non déclarés) | On consigne une règle du dossier « archiver » | Refus : « réglages d'archivage de l'établissement sont incomplets », la durée et le lieu nommés | Refus si absents quand l'archivage est exigé |
| CE-02 | Règle « archiver » consignée; réglages retirés avant l'approbation | Une autre personne approuve | Élément « Échec », le refus au rapport; aucun paquet, le dossier demeure | Revérifié à l'exécution |
| CE-03 | 120 mois, remise hors plateforme à « BAnQ — versement » | Une autre personne approuve l'archivage | Archivé; l'archive porte « jusqu'au » (archivage + 120 mois), le lieu et la destination; le manifeste du paquet les inscrit; la liste des archives les montre | Durée et lieu inscrits à l'archive et au manifeste |
| CE-04 | Conservation permanente, entrepôt de la plateforme | Une autre personne approuve l'archivage | L'archive est « en conservation permanente », sans échéance | Archive permanente |
| CE-05 | Entrepôt d'archives dédié déclaré, avec son conteneur | On consigne une règle « archiver » | Refus : l'entrepôt dédié « n'est pas branché à cette installation » | Rien n'est prétendu : le lieu doit être atteignable |
| CE-06 | Réglages par défaut | On consulte le calendrier | Il montre les réglages d'archivage « non déclarés » et ce qui manque | L'écran dit ce qu'il faut fixer |
