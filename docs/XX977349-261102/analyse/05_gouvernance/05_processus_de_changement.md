# Processus de changement — mises à jour et correctifs

> Devis **14.7** : « Les mises à jour et correctifs sont validés dans l'environnement de Test/Formation,
> accompagnés de notes de version et d'un plan de retour en arrière; les changements majeurs sont
> soumis au processus d'acceptation convenu. » Liens : chaîne de livraison
> ([09 § 9.3](../02_architecture/09_deploiement.md)), notes de version (lot TI 16,
> [ADR-0038](adr/ADR-0038-notes-de-version-prealables-et-export-json-lines.md)), correctifs de sécurité
> ([03](03_gestion_des_vulnerabilites_et_correctifs.md)), décision [ADR-0046](adr/ADR-0046-chaine-de-livraison-sbom-cyclonedx-et-gestion-des-vulnerabilites.md).
> Révision 2026-11-20.

## 1. Classes de changement

| Classe | Exemples | Approbation | Acceptation de l'organisme |
|---|---|---|---|
| **Standard** | Correctif d'anomalie, montée de version mineure d'une dépendance, texte | Revue d'un pair + portes de la CI | Non (information par la note de version) |
| **Majeur** | Nouvelle fonction, retrait ou modification d'une fonction offerte, changement de schéma non additif, changement d'hébergement ou de sous-traitant, montée de version majeure d'un cadriciel | Comité de changement (CAB) du SOUMISSIONNAIRE | **Oui** : processus d'acceptation convenu (§ 5) |
| **Urgent** | Correctif de sécurité critique ou élevé, panne en production | Responsable de la sécurité ou de l'exploitation (approbation consignée), CAB informé a posteriori | Information immédiate; acceptation a posteriori si le changement est majeur |

Un changement est **majeur d'office** lorsqu'il retire une fonction inscrite à l'inventaire des
fonctions offertes : `FonctionsOffertesArchitectureTest` échoue tant que `telesoin-api/fonctions-offertes.txt`
n'est pas modifié, ce qui rend la décision visible dans la demande de fusion.

## 2. Étapes d'un changement

| # | Étape | Preuve |
|---|---|---|
| 1 | Demande de fusion vers `develop`, liée à la story ou à l'entrée du registre des correctifs | Demande de fusion |
| 2 | Portes automatisées : construction, essais unitaires, intégration PostgreSQL, couverture ≥ 96 % globale et par classe, ArchUnit, E2E + axe-core aux 4 largeurs, sécurité (nomenclature, dépendances, images) | CI verte (`securite-chaine-de-livraison.yml` + construction) |
| 3 | Revue d'un pair et `gitnexus detect-changes` (périmètre touché) | Approbation de la demande |
| 4 | **Note de version** rédigée et **publiée avant la date d'effet** (rubriques nouveautés, modifications, impacts connus, actions attendues, par public) | Écran `/exploitation/notes-de-version`, lue dans « Nouveautés » (ADR-0038); notes de livraison vérifiées contre git |
| 5 | Déploiement en **Test/Formation** de l'artefact qui ira en production (construit une fois, promu sans reconstruction) | Version déployée, nomenclature jointe |
| 6 | **Validation en Test/Formation** : parcours touchés rejoués, essais d'acceptation de l'organisme pour un changement majeur | Fiche de validation (§ 3) |
| 7 | Approbation selon la classe (§ 1); pour un majeur, **acceptation écrite** de l'organisme | Procès-verbal du CAB / acceptation |
| 8 | Répétition en préproduction (migrations, durée, retour arrière) | Durées mesurées |
| 9 | Production : déploiement progressif dans la fenêtre convenue | Journal de déploiement |
| 10 | Vérification après déploiement (sondes de disponibilité, SLO, journaux) et clôture | Fiche de clôture |

## 3. Fiche de validation et de retour en arrière (par version)

Chaque version étiquetée porte une fiche, jointe à la demande de mise en production :

| Rubrique | Contenu attendu |
|---|---|
| Version | Étiquette `vX.Y.Z`, commit, nomenclatures (`SHA256SUMS`) |
| Classe | Standard / majeur / urgent; références (stories, entrées du registre des correctifs) |
| Note de version | Lien vers la note publiée et sa date d'effet |
| Validation Test/Formation | Date, personne, parcours rejoués, résultat |
| Migrations | Ensembles Liquibase ajoutés; **compatibles avec la version précédente** (ajouts seulement : colonne facultative, table, index) — sinon changement majeur en deux temps |
| **Plan de retour en arrière** | Version cible (la précédente), commande de redéploiement de son image, durée répétée en préproduction (**objectif < 10 min**), état des données après retour (le schéma ajouté reste, inutilisé), critère de décision (sonde rouge > 5 min, erreur bloquante, SLO franchi) et personne qui décide |
| Retour impossible | Si une migration n'est pas compatible (suppression, changement de type) : marqué **sans retour**, sauvegarde vérifiée juste avant, approbation du CAB et de l'organisme |
| Acceptation | Personne et date, pour un changement majeur |

Règle du schéma en deux temps (expansion puis contraction) : une colonne ou une table n'est retirée
qu'à la version **suivant** celle qui a cessé de l'utiliser. Ainsi la version précédente fonctionne
toujours sur le schéma de la nouvelle, et le retour arrière ne touche jamais aux données.

## 4. Chemin accéléré (correctif urgent)

Les portes automatisées (§ 2, étape 2) **ne sont jamais contournées**. Ce qui est réduit :
la validation en Test/Formation porte sur le périmètre touché et sur les parcours critiques
(authentification, dossier, téléconsultation); l'approbation est celle du responsable de la sécurité;
la note de version est publiée au plus tard au déploiement, avec la rubrique « impacts connus ».
Délais : ceux de la [politique des correctifs](03_gestion_des_vulnerabilites_et_correctifs.md) (§ 5),
plafond **21 jours**.

## 5. Processus d'acceptation convenu (changement majeur)

À convenir avec l'organisme (question **Q-14.7**) : composition, délai de réponse, forme de
l'acceptation. Proposition : présentation de la note de version et de la fiche (§ 3) au représentant
désigné au moins **10 jours ouvrables** avant la date d'effet; essais d'acceptation par les
établissements en Test/Formation; acceptation écrite consignée; sans réponse, pas de déploiement.

## 6. Ce qui reste à mettre en service

- Exécution réelle de la chaîne (GitHub Actions activées sur le dépôt distant; tâche de construction
  et d'essais à ajouter à côté de `securite-chaine-de-livraison.yml`).
- Déploiement automatisé vers Test/Formation et commande de retour arrière outillée (infrastructure en
  code, 09 § 9.4) : décrits, pas encore réalisés.
- Gabarit de la fiche de validation dans l'outil de suivi retenu par l'organisme.
