# Refonte SAD — validation : exigence → écran → essai

> Révision 2026-12-01. Chaque exigence fonctionnelle du Devis (sections 1 à 12) est servie par au moins un écran de la
> maquette; la colonne « Essai à écrire » dit ce que la story d'intégration de l'écran devra éprouver (cas e2e en `.md`
> et données JSON, axe-core dans chaque état, aucune superposition aux quatre largeurs) — les essais actuels de
> l'exigence (`e2e/exigences/…`, EF-x.y-n) restent la base de non-régression : ils sont **repris tels quels** contre
> les nouveaux écrans, seuls leurs sélecteurs changent.

| Exigence | Énoncé (début) | Écran(s) de la maquette | Essai à écrire / reprendre |
|---|---|---|---|
| 1.1 | La SOLUTION et toute la documentation destinée aux utilisateurs sont offertes en français.… | Tous (cadre § 5, règle 4) | EF-1.1-* repris sur chaque écran : aucun texte en dur (`verifier-libelles.mjs`) |
| 1.2 | Les libellés, listes de valeurs, règles, formulaires et paramètres locaux peuvent être configurés par des admi… | E15 | EF-1.2-* repris contre E15; états propres à l'écran |
| 1.3 | La SOLUTION permet la configuration de paramètres distincts selon les territoires ou unités administratives au… | E05, E15 | EF-1.3-* repris contre E05; états propres à l'écran |
| 2.1 | La SOLUTION présente une file de travail filtrable des demandes nouvelles, urgentes, incomplètes, assignées, e… | E01, E02 | EF-2.1-* repris contre E01; états propres à l'écran |
| 2.2 | La SOLUTION permet de prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec … | E02, E03 | EF-2.2-* repris contre E02; états propres à l'écran |
| 2.3 | La SOLUTION permet de calculer les délais entre la réception, l'assignation, la première intervention et la pr… | E02, E03 | EF-2.3-* repris contre E02; états propres à l'écran |
| 2.4 | La SOLUTION permet d'orienter une demande vers une équipe ou un partenaire autorisé et de suivre son acceptati… | E02, E03 | EF-2.4-* repris contre E02; états propres à l'écran |
| 2.5 | La SOLUTION gère les listes d'attente par service avec la date d'inscription, la priorité, les changements de … | E02, E09, E11 | EF-2.5-* repris contre E02; états propres à l'écran |
| 2.6 | La SOLUTION transmet à I-CLSC, les dates d'ouverture, les statuts, assignations, interventions (statistiques) … | E03 | EF-2.6-* repris contre E03; états propres à l'écran |
| 2.7 | La SOLUTION soutient la continuité des suivis lors d'un changement d'intervenant, d'une absence, d'un remplace… | E10 | EF-2.7-* repris contre E10; états propres à l'écran |
| 3.1 | La SOLUTION crée ou rapproche le dossier usager à partir de l'index patient maître et des identifiants I-CLSC,… | E02, E04 | EF-3.1-* repris contre E02; états propres à l'écran |
| 3.2 | La fiche usager regroupe les identifiants, coordonnées, personnes-ressources, préférences, langue, allergies, … | E05 | EF-3.2-* repris contre E05; états propres à l'écran |
| 3.3 | La SOLUTION permet la recherche par nom, prénom, date de naissance, NAM, numéro de dossier, adresse et identif… | E04 | EF-3.3-* repris contre E04; états propres à l'écran |
| 3.4 | La SOLUTION conserve l'historique des modifications au dossier, incluant l'auteur, la date et l'heure.… | E04, E05, E06 | EF-3.4-* repris contre E04; états propres à l'écran |
| 3.5 | La SOLUTION met en évidence les consignes ou interventions requises pour une prestation sécuritaire.… | E05 | EF-3.5-* repris contre E05; états propres à l'écran |
| 3.6 | La SOLUTION offre une vue chronologique des notes d'évolution cliniques et administratives au dossier de l'usa… | E06 | EF-3.6-* repris contre E06; états propres à l'écran |
| 3.7 | La SOLUTION permet de joindre au dossier des documents, photos et autres médias autorisés, selon les droits et… | E06 | EF-3.7-* repris contre E06; états propres à l'écran |
| 3.8 | La SOLUTION permet l'export complet du dossier selon les droits, les formats et les règles d'archivage de l'ÉT… | E06 | EF-3.8-* repris contre E06; états propres à l'écran |
| 4.1 | La SOLUTION permet à chaque catégorie d'intervenants autorisés de documenter les observations, évaluations, in… | E07 | EF-4.1-* repris contre E07; états propres à l'écran |
| 4.2 | La SOLUTION permet de produire et de suivre les plans requis au SAD, notamment le PTI, les plans de soins, PI,… | E08 | EF-4.2-* repris contre E08; états propres à l'écran |
| 4.3 | La SOLUTION offre des formulaires configurables comprenant des champs obligatoires, listes, textes, calculs, r… | E07 | EF-4.3-* repris contre E07; états propres à l'écran |
| 4.4 | La SOLUTION préremplit les formulaires avec les données déjà disponibles au dossier afin d'éviter leur ressais… | E07 | EF-4.4-* repris contre E07; états propres à l'écran |
| 4.5 | La SOLUTION permet une saisie progressive avec brouillon, reprise ultérieure et prévention de la perte de donn… | E01, E07 | EF-4.5-* repris contre E01; états propres à l'écran |
| 4.6 | La SOLUTION permet les notes tardives, addendas et corrections sans masquer ni remplacer le contenu original.… | E06 | EF-4.6-* repris contre E06; états propres à l'écran |
| 4.7 | Toute correction d'une information clinique est associée à son auteur, sa date, son heure et, lorsque requis, … | E06 | EF-4.7-* repris contre E06; états propres à l'écran |
| 4.8 | La SOLUTION permet la signature électronique, l'approbation et la cosignature selon le rôle, le type de docume… | E01, E08 | EF-4.8-* repris contre E01; états propres à l'écran |
| 4.9 | La SOLUTION offre des formulaires, gabarits de notes, évaluations, plans et outils configurables selon la prof… | E07 | EF-4.9-* repris contre E07; états propres à l'écran |
| 4.10 | La SOLUTION permet aux administrateurs autorisés de créer, modifier, tester, publier, versionner et retirer le… | E07, E15 | EF-4.10-* repris contre E07; états propres à l'écran |
| 4.11 | La SOLUTION permet de consulter l'évolution des plans dans le temps, incluant les ajouts, modifications, cessa… | E08 | EF-4.11-* repris contre E08; états propres à l'écran |
| 5.1 | La SOLUTION gère les horaires, disponibilités, absences, pauses, quarts de travail, secteurs et ports d'attach… | E10 | EF-5.1-* repris contre E10; états propres à l'écran |
| 5.2 | La SOLUTION permet la planification des interventions uniques ou récurrentes avec le service, la durée, la fen… | E09 | EF-5.2-* repris contre E09; états propres à l'écran |
| 5.3 | La SOLUTION détecte les conflits d'horaire, indisponibilités et chevauchements, et signale une assignation inc… | E09 | EF-5.3-* repris contre E09; états propres à l'écran |
| 5.4 | La SOLUTION permet de recevoir ou d'identifier, lorsque l'interface est disponible, à partir des systèmes sour… | E10 | EF-5.4-* repris contre E10; états propres à l'écran |
| 5.5 | La SOLUTION permet de transférer ou réassigner une intervention ou une tâche ou rendez-vous à un autre interve… | E03, E09, E10 | EF-5.5-* repris contre E03; états propres à l'écran |
| 5.6 | La SOLUTION permet de suivre les tâches planifiées, réalisées, partiellement réalisées, refusées, reportées, a… | E01, E12 | EF-5.6-* repris contre E01; états propres à l'écran |
| 5.7 | La SOLUTION permet d'ajouter une tâche ponctuelle, de préciser son échéance et d'en documenter la réalisation.… | E01 | EF-5.7-* repris contre E01; états propres à l'écran |
| 5.8 | La SOLUTION permet de planifier et suivre les visites à domicile, appels, téléconsultations, rencontres interp… | E09 | EF-5.8-* repris contre E09; états propres à l'écran |
| 5.9 | La SOLUTION permet de visualiser la charge de travail d'une équipe et de chacun de ses intervenants selon une … | E01, E10 | EF-5.9-* repris contre E01; états propres à l'écran |
| 5.10 | La SOLUTION  permet la gestion des charges de cas selon le programme, le territoire et les paramètres disponib… | E10 | EF-5.10-* repris contre E10; états propres à l'écran |
| 5.11 | La SOLUTION permet de suspendre, annuler, reporter ou reprendre les services concernés selon les règles applic… | E09, E10 | EF-5.11-* repris contre E09; états propres à l'écran |
| 5.12 | La SOLUTION permet de transférer en bloc une charge de cas sans perdre les tâches, rendez-vous, plans et suivi… | E10 | EF-5.12-* repris contre E10; états propres à l'écran |
| 6.1 | La SOLUTION génère et optimise les routes par professions, catégories d'intervenants et prestataires autorisés… | E11 | EF-6.1-* repris contre E11; états propres à l'écran |
| 6.2 | Le répartiteur peut modifier une route, verrouiller certaines interventions et relancer l'optimisation au beso… | E11 | EF-6.2-* repris contre E11; états propres à l'écran |
| 6.3 | La SOLUTION affiche les routes sur une carte avec la séquence, les distances et les temps de déplacement estim… | E11 | EF-6.3-* repris contre E11; états propres à l'écran |
| 6.4 | La SOLUTION transmet à l'intervenant son horaire, sa route et les renseignements nécessaires à chaque interven… | E11 | EF-6.4-* repris contre E11; états propres à l'écran |
| 6.5 | La SOLUTION permet la réaffectation rapide d'une route ou d'interventions en cas d'absence, d'urgence ou d'imp… | E09, E11, E16 | EF-6.5-* repris contre E09; états propres à l'écran |
| 6.6 | La SOLUTION conserve la route planifiée, la route exécutée et les motifs des écarts.… | E11 | EF-6.6-* repris contre E11; états propres à l'écran |
| 6.7 | La SOLUTION détecte les interventions impossibles à planifier, demeurées non assignées ou avec chevauchement i… | E01, E11, E16 | EF-6.7-* repris contre E01; états propres à l'écran |
| 6.8 | La SOLUTION fonctionne en mode hors ligne sécurisé pour consulter l'horaire et les renseignements nécessaires,… | E11 | EF-6.8-* repris contre E11; états propres à l'écran |
| 6.9 | Les données saisies ou modifiées hors ligne sont synchronisées automatiquement au retour de la connectivité, a… | E11 | EF-6.9-* repris contre E11; états propres à l'écran |
| 7.1 | La SOLUTION permet de confirmer le début, la fin, la durée, le lieu, le service et les tâches réalisées.… | E09, E12 | EF-7.1-* repris contre E09; états propres à l'écran |
| 7.2 | La SOLUTION distingue les services réalisés, partiellement réalisés, non réalisés, refusés, annulés, reportés … | E12 | EF-7.2-* repris contre E12; états propres à l'écran |
| 7.3 | Une justification est requise lorsque le service n'est pas entièrement réalisé, selon des règles configurables… | E12, E15 | EF-7.3-* repris contre E12; états propres à l'écran |
| 7.4 | La SOLUTION compare le service autorisé, planifié, rendu et, lorsqu'applicable, facturé, et signale les écarts… | E12 | EF-7.4-* repris contre E12; états propres à l'écran |
| 7.5 | Toute correction d'un service rendu est journalisée et soumise au flux d'approbation.… | E12 | EF-7.5-* repris contre E12; états propres à l'écran |
| 7.6 | La SOLUTION permet plusieurs mécanismes de confirmation du service selon les profils d'accès autorisés, sans i… | E12, E13 | EF-7.6-* repris contre E12; états propres à l'écran |
| 8.1 | La SOLUTION maintient un répertoire des partenaires avec leurs coordonnées, territoires, services, capacités, … | E13 | EF-8.1-* repris contre E13; états propres à l'écran |
| 8.2 | La SOLUTION offre un accès partenaire sécurisé (portail) limité aux partenaires autorisés du réseau, dans lequ… | E13 | EF-8.2-* repris contre E13; états propres à l'écran |
| 8.3 | La SOLUTION permet de gèrer différents types de prestataires du continuum SAD, dont les EÉSAD, RPA, RI, RTF et… | E13, E15 | EF-8.3-* repris contre E13; états propres à l'écran |
| 8.4 | La SOLUTION permet des échanges bidirectionnels avec les partenaires autorisés relativement aux demandes de se… | E02, E03, E13 | EF-8.4-* repris contre E02; états propres à l'écran |
| 8.5 | La SOLUTION permet aux partenaires de confirmer les services dispensés et de signaler les écarts ou événements… | E13 | EF-8.5-* repris contre E13; états propres à l'écran |
| 8.6 | La SOLUTION notifie les partenaires des nouvelles demandes, modifications, échéances et actions requises.… | E03, E13, E16 | EF-8.6-* repris contre E03; états propres à l'écran |
| 9.1 | La SOLUTION assure que les services facturés concordent avec les services autorisés et réalisés lorsque les do… | E12 | EF-9.1-* repris contre E12; états propres à l'écran |
| 10.1 | Les communications contenant des renseignements personnels sont protégées et limitées aux destinataires autori… | E01, E16 | EF-10.1-* repris contre E01; états propres à l'écran |
| 11.1 | La SOLUTION permet l'extraction de rapports en fonction des données cliniques disponible.… | E14 | EF-11.1-* repris contre E14; états propres à l'écran |
| 11.2 | Les utilisateurs autorisés peuvent filtrer, trier, enregistrer des vues et accéder au détail soutenant un indi… | E14 | EF-11.2-* repris contre E14; états propres à l'écran |
| 11.3 | La SOLUTION fournit un dictionnaire de données documenté et permet l'exploitation autonome des données par l'É… | E14 | EF-11.3-* repris contre E14; états propres à l'écran |
| 11.4 | La SOLUTION permet la gestion d'un dictionnaire configurable des interventions et services pouvant être harmon… | E15 | EF-11.4-* repris contre E15; états propres à l'écran |
| 12.1 | La SOLUTION est conçue pour intégrer progressivement les différentes professions en soutien à domicile, catégo… | E15 | EF-12.1-* repris contre E15; états propres à l'écran |
| 12.2 | Le modèle de données, les formulaires, les rôles et les flux peuvent évoluer pour soutenir de nouvelles pratiq… | E15 | EF-12.2-* repris contre E15; états propres à l'écran |

Exigences sans écran attribué dans les sections E01 à E16 : aucune.

## Couverture

- 70 exigences fonctionnelles; 70 rattachées à une section d'écran.
- 27 schémas SVG (21 portables, 6 téléphone), tous valides (`xmllint`) et sans texte hors cadre ni recouvrement
  (`outils/verifier-svg.py`, 0 défaut).

## Questions ouvertes consolidées (à trancher avant ou pendant l'intégration)

| # | Écran | Question | Proposition |
|---|---|---|---|
| Q-E01-1 | E01 | La tuile « Brouillons » suppose une lecture « tous mes brouillons »; l'API ne lit que par usager | Ajouter `GET /api/notes/brouillons/miens` (lecture journalisée) |
| Q-E01-2 | E01, E09 | « Régler » une anomalie ouvre l'agenda sur l'occurrence | L'agenda accepte `?occurrence=` — tranchée (US-575, ADR-0181 note 8) : lecture `GET /api/planification/occurrences/{occurrence}` |
| Q-E02-1 | E02 | Filtre « Territoire » absent de `GET /api/demandes` | Ajouter le paramètre `territoire` |
| Q-E05-2 | E05 | NAM complet à la fiche | Masqué par défaut, geste « Afficher le NAM » journalisé |
| Q-E07-1 | E07 | Nom de l'onglet | « Notes et formulaires » |
| Q-E16-1 | E16 | Avis réunis composés de cinq lectures | **Tranché** : composition côté interface (US-580, ADR-0181 note 13); adresse unique plus tard si la charge le justifie |
| Q-E16-2 | E16 | Aucun fil d'échange entre intervenants d'une équipe (Q35) | **Tranché** : Q35 l'exige — US-581, ADR-0182 (modèle VINA Urgences-Santé) |
| Q-E09-1 | E09, E11 | L'intervenante voit-elle « Routes » en lecture? | Oui, sa seule route, en lecture |
| Q-E12-1 | E12, E15 | Formats de factures : E12 ou Administration? | E15 (paramétrage), lien depuis E12 |
