# Cas d'essai — US-619 : extraction pseudonymisée SAD élargie (démarrage)

- **Exigences** : Devis 11.1 — « La SOLUTION permet l'extraction de rapports en fonction des données cliniques
  disponibles. » Devis 11.3 — « La SOLUTION fournit un dictionnaire de données documenté et permet l'exploitation
  autonome des données par l'ÉTABLISSEMENT pour la création de rapports et tableaux de bord. »
- **Écart comblé** : revue finale du 2026-12-10, critère 11.1 — l'extraction pseudonymisée SAD ne couvrait que les
  demandes, les occurrences et les services rendus.
- **Objet essayé** : six vues ajoutées au schéma `analytique` (Liquibase 266, ADR-0222) — `plans`, `evaluations`,
  `notes`, `orientations`, `mandats`, `heures_autorisees` —, lues par les points d'entrée existants sans changement :
  `/api/rapports/analytique/catalogue`, `…/apercu`, `…/csv` (constructeur) et `/api/analytique/odata/{ensemble}` (flux
  OData), application démarrée sur PostgreSQL réel.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/analytique/extraction-sad-elargie.feature`.
- **Essai d'intégration associé** : `ExtractionPseudonymiseeSadSurPostgresTest` (contenu de chaque vue, recoupement
  des pseudonymes, compte de lecture, architecture des vues).

Situation de départ commune : un établissement neuf au dossier SAD complet (`DossierSadDEssai`) — une demande, un plan
en deux versions (trois objectifs : actif, atteint, cessé), deux évaluations du RSIPA, une note rectifiée avec addenda,
une orientation acceptée vers un partenaire, le mandat qui en naît (terminé après 30 jours), deux autorisations d'heures
dont l'une remplace l'autre —, chaque texte libre et chaque compte marqués du nom « Louise Tremblay », du NAM
« TREL40112599 » et du mot « secret »; constructeur de rapports activé.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Dossier SAD | Le pilote lit `GET /api/rapports/analytique/catalogue` | 200; les six vues SAD y figurent | Une vue documentée du schéma entre au catalogue sans code (registre) |
| CE-02 | Dossier SAD | Le pilote compte chaque vue par une colonne structurée (`POST …/apercu`) | 200; 2 plans « Plan d'intervention interdisciplinaire », 2 évaluations « Réévaluation », 2 notes « Suivi à domicile », 1 orientation « ACCEPTEE », 1 mandat « Entreprise d'économie sociale », 2 autorisations « Aide à domicile » | Extraction de rapports sur chaque objet clinique SAD (11.1) |
| CE-03 | Dossier SAD | Le pilote exporte en CSV toutes les colonnes de chaque vue (`POST …/csv`) | 200; aucun identifiant brut du dossier, ni nom, ni NAM, ni texte marqué; le pseudonyme salé de l'usager y est | Pseudonymisation : même pseudonyme que les vues existantes, aucun texte libre |
| CE-04 | Dossier SAD | Le pilote compte les notes par « resume » | 422 | Le texte libre d'une note n'est pas une colonne du dictionnaire |
| CE-05 | Dossier SAD | Le pilote d'un autre établissement compte les plans | 200; aucun compte | Cloisonnement par établissement |
| CE-06 | Dossier SAD | Une intervenante compte les mandats | 403 | Permission `rapports.analytique.construire` |
| CE-07 | Dossier SAD, compte de lecture ouvert, flux OData activé | L'outil de BI lit `GET /api/analytique/odata/heures_autorisees` | 200; aucun identifiant brut, nom, NAM ni texte marqué; le pseudonyme de l'usager y est | Les vues SAD se lisent aussi par l'outil de BI de l'établissement (11.3) |

## Champs exposés et champs retenus

Seuls des champs structurés sortent (référentiels, états, jours, instants, durées, comptes). Les clés des objets
cliniques passent par le même pseudonyme salé que l'usager (`analytique.pseudonyme`), ce qui permet de recouper plans,
orientations et mandats sans les désigner. Les équipes, unités de l'organisation déjà montrées par `occurrences` et
`services_rendus`, restent en clair.

| Vue | Champs exposés | Champs retenus (jamais exposés) |
|---|---|---|
| `plans` | type de plan, version, mise en vigueur, enregistrement, dernière version, objectifs (total, actifs, atteints, cessés), responsabilités de partenaires, demande et plan pseudonymisés, gabarit | titre, problématique, objectifs et moyens rédigés, résultats, motifs de révision et de cessation, auteur, nom des responsables |
| `evaluations` | jour, profil ISO-SMAF, score SMAF, nature, version du format, versement, dernière évaluation, évaluation pseudonymisée | numéro au RSIPA, sommaire OEMC, nom et empreinte du fichier, compte qui a versé |
| `notes` | type, service, durée, intervention, consignation, délai de consignation, rectification, rectifiée, liée à une alerte, nombre d'addenda | résumé, texte des addenda, motif de rectification, auteur, identifiant de la note |
| `orientations` | destinataire (type, équipe ou partenaire pseudonymisé), statut, proposition, réponse, délai, nombre de commentaires, orientation et demande pseudonymisées | motif, motif de réponse, texte des commentaires, comptes |
| `mandats` | type de partenaire, équipe, service, période, en cours, durée, mandat, orientation, demande et partenaire pseudonymisés | nom du partenaire, entente, motif de fin, comptes |
| `heures_autorisees` | service, heures, périodicité, équivalent hebdomadaire, validité, décision, inscription, remplacement, en vigueur, autorisation pseudonymisée | besoins, numéro de décision, compte |
