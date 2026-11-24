# Cas d'essai — US-443 : l'archivage du dossier à l'échéance (conservation semi-active)

- **Exigence** : Devis 16.19 — appliquer les calendriers approuvés de conservation, **archivage**, gel et épuration
  par type de donnée ou document, avec rapports d'exécution.
- **Objets essayés** : `GererLeCalendrierDeConservation`, `EpurerSelonLeCalendrier`, `ArchivageDesDossiers`,
  `ConsulterLesArchives`, `GardeDesDossiersArchives` (application); `ActionALEcheance`, `ElementDEpuration`,
  `EpurationApprouvee`, `LectureSeuleDesArchives` (domaine) — ADR-0091 § 5, ADR-0092.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/conservation/archivage-semi-actif.feature`.
- **Autres preuves** : `ArchivageTest` (domaine), `ArchivageApplicationTest`, `ExporterLeDossierTest` › archiver,
  `GererLesUsagersTest` › dossiers archivés, `AspectLectureSeuleDesArchivesTest`,
  `LectureSeuleDesArchivesArchitectureTest`, `ArchivageSurPostgresTest`, `DestructionSurPostgresTest`, Karma
  `conservation.spec.ts`, e2e `conservation.spec.ts` (écrit, non exécuté).
- **Hors de la plateforme** : le versement réel à BAnQ (format, bordereau, canal) et les calendriers approuvés
  eux-mêmes (Q-16.19) — aucun cas ne les simule.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Règle du dossier à 24 mois après l'inscription, « archiver »; un usager inscrit en 2020 | « admin.a » propose une épuration | Un élément, à archiver | Le calendrier dit « archiver » à l'échéance |
| CE-02 | Même proposition | « admin.b » l'approuve | Le rapport dit « Archivé », nomme l'usager et l'empreinte du paquet; le dossier existe encore; aucune destruction | L'archivage scelle un paquet et ne détruit rien |
| CE-03 | Même proposition; une clé du destinataire enregistrée | « admin.b » l'approuve | Le paquet est chiffré en OpenPGP et nommé « .gpg » | Le paquet est chiffré s'il y a une clé (ADR-0083) |
| CE-04 | Même proposition; « admin.a » gèle l'usager après la proposition | « admin.b » l'approuve | L'élément est épargné; aucun paquet | Les gels retiennent l'archivage |
| CE-05 | Même proposition | « admin.a » l'approuve elle-même | Refus faute de droit; aucun paquet | Une autre personne approuve |
| CE-06 | Un dossier archivé | On écrit à son dossier (dépôt d'une pièce jointe) | Refus : « en lecture seule » | Le dossier archivé est en lecture seule |
| CE-07 | Un dossier archivé | On le consulte | Permis | La lecture reste permise |
| CE-08 | Un dossier archivé | « admin.a » relit son paquet | Le paquet est remis, empreinte vérifiée | Le paquet archivé se relit |
| CE-09 | Un dossier archivé | « admin.a » propose une nouvelle épuration | Rien à proposer; la raison dit « déjà archivé » | Un dossier ne s'archive qu'une fois |
| CE-10 | Règle du journal qui dirait « archiver » | On la consigne | Refus : « Seul le dossier d'un usager s'archive » | Rien d'autre que le dossier ne s'archive |
