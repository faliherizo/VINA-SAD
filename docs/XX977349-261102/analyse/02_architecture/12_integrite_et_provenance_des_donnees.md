# Intégrité, provenance et historique des données

Critère du Devis : **16.17** — la solution maintient l'intégrité, la provenance et l'historique des données reçues,
créées ou modifiées, et protège les données sources contre les changements non autorisés.

Ce document rassemble les mécanismes en place et la preuve automatisée de chacun. Il ne décrit que ce que le code
fait; ce qui reste à décider est nommé en fin de document.

## 1. Principe : rien ne se réécrit en silence

| Règle | Mécanisme | Preuve automatisée |
|---|---|---|
| Aucune suppression physique en cours de contrat | Retraits motivés (auteur, date, motif) au lieu de suppressions; seule la destruction de fin de contrat ou d'un usager ciblé efface | `AucuneSuppressionPhysiqueArchitectureTest`, `DestructionSurPostgresTest` |
| L'historique clinique est en ajout seul | Notes, consultations et mesures corrigées par une version rectificative qui désigne la précédente (ADR-0018); déclencheurs qui refusent `update` et `delete` | essais `…SurPostgresTest` des historiques |
| La configuration est versionnée | Rôles, réglages de module, cycles de vie, formulaires et protocoles : chaque changement est une version datée, immuable (`role_version`, `reglage_module_version`, `cycle_de_vie_version`, `questionnaire_version`, `protocole_version`) | essais de chaque module |
| Les états qui changent gardent leur passé | Demandes (`demande_evenement`, état avant et après), priorités en liste d'attente (`ChangementDePriorite`), fiche usager (`fiche_usager_version`, `fiche_usager_changement`), services rendus (`service_rendu_version`, correction approuvée par une autre personne), plans d'intervention (`plan_intervention_version`), plans de routes (`version_de_plan_de_routes`) | essais du domaine et sur PostgreSQL de chaque module |
| Une complétion ne s'écrit qu'une fois | Réponse à une orientation, retrait, annulation, prise en charge, fin de mandat : la mise à jour porte une condition sur l'état précédent et inscrit l'auteur et la date | essais sur PostgreSQL des dépôts concernés |
| Les rattachements gardent leur valeur précédente | Territoire de rattachement d'un usager et port d'attache d'un intervenant historisés par déclencheur, en ajout seul (ADR-0075) | `HistoriqueDesRattachementsSurPostgresTest` |

## 2. Provenance des données reçues

| Donnée reçue | Ce qui est gardé | Référence |
|---|---|---|
| Message d'interface HL7 v2, lot I-CLSC, note versée au DCI | Flux, direction, source (MSH-3), type, numéro de contrôle, horodatage, empreinte du contenu chiffré à part, chaque traitement (statut, accusé, code d'erreur, segment, auteur, instant) | ADR-0063, ADR-0064, ADR-0066; critère 19.14 |
| Identité reçue de l'index patient | Identifiants source (`IdentifiantSource` : système et valeur); chaque changement à l'historique de la fiche sous l'auteur `systeme:index-patient`; doublons proposés, jamais fusionnés d'office | ADR-0065 |
| Changement de situation (ADT) | Le message, la source et l'instant qui l'ont signalé; la décision de l'équipe, une fois | ADR-0063 |
| Trame d'objet connecté | Archivée avant décodage avec son résultat (`DECODEE`, `APPAREIL_NON_APPAIRE`, `MODELE_DISCORDANT`, `DECODAGE_REFUSE`); l'usager est déduit de l'appairage, jamais fourni par l'appareil | `RecevoirUneTrame` |
| Service rendu saisi a posteriori | Mécanisme de confirmation et provenance citée | ADR-0043 |

## 3. Protection contre les changements non autorisés

- **Autorisation en refus par défaut** : chaque cas d'utilisation exige sa permission et la portée de l'équipe
  (`NavigationParPermissionTest`, essais d'application).
- **Journal d'utilisation inaltérable** : chaque acte journalisé est chaîné par empreinte, vérifiable et exportable
  (ADR-0013, `VerificationDeLaChaine`); la lecture des renseignements de santé l'est aussi
  (`LecturesJournaliseesArchitectureTest`).
- **Ajout seul imposé par la base** : les déclencheurs refusent la réécriture même à un script d'exploitation qui
  contournerait l'application.
- **Isolement** : chaque table porte l'établissement; les partenaires ne voient que ce que leurs mandats couvrent
  (`IsolementDesPartenairesArchitectureTest`).

## 4. Limites connues

- L'auteur d'un changement de rattachement se lit au journal d'utilisation, non dans l'historique lui-même
  (ADR-0075).
- La rétention et l'ancrage externe des têtes de chaîne du journal relèvent du critère 16.14.
