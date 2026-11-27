# ADR-0141 — Règles et accès propres à chaque type de prestataire : versions administrées, refus par défaut, appliquées par le portail

- **Statut** : Accepté pour le logiciel; les règles elles-mêmes restent à l'organisme (⛔)
- **Date** : 2026-11-27
- **Exigences** : Devis **8.3** (types de prestataires, règles et accès propres à chaque type, séparation stricte,
  minimum nécessaire); touche **8.2** (renseignements « nécessaires » au mandat) et **8.4** (pièces partagées et déposées)
- **Stories** : US-534 (règles, application, BDD), US-535 (écran d'administration, e2e)
- **Migration** : Liquibase 191 (`regles_type_partenaire`), 192 (reprise des deux attributs)
- **Remplace en partie** : ADR-0047 § « Règles par type » (deux attributs booléens du référentiel `type-de-partenaire`)
- **S'appuie sur** : ADR-0004 (le code lit des attributs, jamais des codes), ADR-0028 (consentement par finalité),
  ADR-0047 (partenaires, mandat comme titre d'accès), ADR-0057/FONC-T05 (configuration versionnée, signée, immuable),
  ADR-0080 (pièces partagées), ADR-0081 (services déclarés), ADR-0089 (pièces déposées), ADR-0090 (cloisonnement RLS),
  ADR-0096 (API d'échange externe), ADR-0123 (refus par clés), ADR-0135 (services déclarés rattachés)

## Contexte et problème

Le critère 8.3 demande de « gérer différents types de prestataires du continuum SAD (EÉSAD, RPA, RI, RTF et autres
fournisseurs autorisés), avec des règles et accès propres à chaque type », une séparation stricte des données de chaque
partenaire et le principe du minimum nécessaire. Le lot I (ADR-0047) portait les règles par type dans deux attributs
booléens du référentiel : `accesAuPortail` (le type ouvre le portail et reçoit des orientations) et
`confirmeLesServices`. Tout le reste — les fonctions du portail, ce que le partenaire voit du dossier, les catégories de
pièces, la durée d'un mandat, le second facteur, les heures d'accès, le nombre de comptes, l'approbation des services
déclarés — était le même pour tous les types. La matrice restait 🟡 : « règles par type limitées à deux attributs ».

Quelles règles donner à quel type est une décision de l'organisme, que le Devis ne tranche pas et qu'on n'invente pas.
Il faut un mécanisme que l'établissement complète **par configuration**, sans développement, et qui refuse par défaut.

## Options considérées

1. **Ajouter des attributs au référentiel `type-de-partenaire`.** Les attributs n'admettent qu'un booléen, un entier,
   un choix unique ou un texte (`ChampDeConfiguration`) : ni liste de fonctions, ni liste de catégories, ni plages
   horaires. Les valeurs sont modifiées en place, sans motif; leur défaut est celui de la semence, donc « ouvert » pour
   les types semés. **Écartée** : ni le refus par défaut, ni les règles composées, ni une version motivée.
2. **Un réglage de module par établissement** (`reglage_module_version`). Un seul jeu de valeurs pour tous les types :
   **écartée**, ce n'est pas une règle « propre à chaque type ».
3. **Des règles par type, agrégat à part, versionnées comme la configuration (FONC-T05)** — retenue.

## Décision

### Le modèle (domaine `partenaire`, sans dépendance)

`ReglesDuTypeDePartenaire`, objet valeur immuable :

| Règle | Forme | Appliquée par |
|---|---|---|
| Fonctions du portail ouvertes | ensemble de `FonctionDuPortail` : `ORIENTATIONS`, `MESSAGES`, `SIGNALEMENTS`, `CONFIRMATION_DES_SERVICES`, `SERVICES_DECLARES`, `DISPONIBILITES`, `PIECES_PARTAGEES`, `DEPOT_DE_PIECES`; aucune : pas de portail | chaque geste du portail (`AccesAuxPartenaires.exigerLaFonction`); `recoitDesOrientations` du répertoire et du port des demandes; la confirmation des visites (`PartenairesPourLesAutresModules.mandatsDeLaPersonne`) |
| Renseignements du dossier montrés (minimum nécessaire) | ensemble de `RenseignementDuDossier` : nom de l'usager, objet de la demande, motif de l'orientation, échéance; le service demandé et le fait du mandat restent lisibles | `RedactionDesPartenaires.auPortail` (orientations et mandats) |
| Catégories de pièces visibles | valeurs du référentiel `categorie-de-piece-jointe` | partage par l'équipe (refusé hors catégorie, pièces disponibles filtrées), lecture et téléchargement au portail (refermées si la règle change) |
| Catégories de pièces déposables | idem | acceptation d'une pièce déposée (catégorie refusée hors règle; catégories proposées filtrées) |
| Durée maximale d'un mandat | jours depuis la confiance, 1 à 3650, ou « sans limite » choisi | écrire, signaler, déclarer, déposer (refus); lecture au portail (renseignements retenus); pièces partagées; confirmation des visites |
| Second facteur exigé | booléen | ouverture du portail (refus si le compte n'a pas de facteur TOTP actif) |
| Plages horaires d'accès | jours de la semaine, première et dernière minute, à l'heure de l'établissement; aucune : aucune heure | ouverture du portail et confirmation des visites |
| Nombre maximal de comptes | 0 à 10 000 comptes actifs par partenaire, ou « sans limite » choisi | rattachement d'un compte (refus du compte de trop) |
| Approbation des services déclarés | booléen | décochée : le service déclaré est reconnu **d'office**, décision signée `regle-du-type-de-partenaire`, motif « Reconnu d'office… »; il n'est **pas** rattaché à un service rendu (cette saisie administrative se signe par une personne, ADR-0135) |

- **Refus par défaut** : un type sans version a `ReglesDuTypeDePartenaire.fermees()` — aucune fonction, aucun
  renseignement, aucune pièce, aucune plage, **zéro compte**, second facteur exigé, approbation exigée. Un type ajouté
  au référentiel par l'établissement est donc fermé tant qu'on ne l'a pas réglé.
- **« Sans limite » est un choix** : l'écran coche explicitement « Aucune durée maximale » ou « Aucun nombre
  maximal »; la saisie ne devine rien.
- **Versions** : `VersionDesReglesDuType` — numéro croissant sans trou par type, signature (qui, quand, motif
  obligatoire), refus d'une version qui ne change rien; la plus récente fait foi.
- **Ports** : `DepotReglesDesTypes` (versions), `SecondsFacteursDesComptes` (lecture du second facteur, sans les
  secrets), `CategoriesDesPieces` (catégories actives : le référentiel appartient au dossier, que le module des
  partenaires ne requiert pas).

### Application et administration

- `AccesAuxPartenaires` lit les règles du type du partenaire de la personne à chaque geste : portail ouvert si au moins
  une fonction l'est, puis conditions d'accès (second facteur, plage), puis fonction. L'API d'échange externe
  (ADR-0096) étant une façade des mêmes cas d'utilisation, elle applique les mêmes règles. Son compte de service n'a
  pas de second facteur : un type qui l'exige ferme l'API à ses partenaires (dit dans l'aide).
- `AdministrerLesReglesDesTypes` : consulter (tous les types du référentiel, actifs ou non, avec leurs règles en
  vigueur ou fermées), relire les versions d'un type, publier la suivante. Permission
  `partenaires.regles.administrer`, au seul modèle « Administration »; actes `CONSULTER_LES_REGLES_DES_TYPES_DE_PARTENAIRES`
  et `PUBLIER_LES_REGLES_D_UN_TYPE_DE_PARTENAIRE` au journal. Valeurs inconnues, catégories inactives, heures mal
  formées, réponses booléennes absentes : refus clés (ADR-0123).
- Adresses : `GET /api/administration/regles-des-types-de-partenaires`, `GET|POST …/{type}/versions` (OpenAPI généré
  par springdoc); écran `/regles-des-types-de-partenaires` (menu Administration), aide FR/EN.
- Le portail (`VuePortail.fonctions`) dit les fonctions ouvertes; l'interface n'affiche que celles-là.

### Persistance (Liquibase 191 et 192)

- `regles_type_partenaire` (établissement, type, version, `regles` en JSON trié, motif, signataire, instant) : clé
  `(etablissement, type_valeur_id, version)` — une publication concurrente perd et se recharge; en ajout seul
  (`partenaires_en_ajout_seul`, seule la destruction de fin de contrat efface), sans troncature, cloisonnée
  (`telesoin_cloisonner`, ADR-0090); classée à `DestructionSurPostgresTest`.
- **Reprise (192)** : chaque type existant reçoit la version 1, signée `plateforme`, qui ne change rien à ce que le
  portail offrait — toutes les fonctions si `accesAuPortail` était vrai (la confirmation seulement si
  `confirmeLesServices` l'était), sinon aucune; tous les renseignements; les catégories de pièces actives; toute heure;
  sans second facteur ni limite; approbation exigée. Les deux attributs sont retirés du référentiel (et de sa semence).
  Ce n'est pas une règle de l'organisme : c'est la traduction exacte de l'existant, que l'établissement resserre.

## Conséquences

- Positives : chaque type a ses règles, administrées sans développement, versionnées et journalisées; refus par
  défaut pour tout type nouveau; chaque règle est appliquée côté serveur et éprouvée par un refus (domaine 100 %,
  `ReglesParTypeApplicationTest`, `PartenairesApplicationTest`, BDD US-534 CE-01 à CE-09 et points d'entrée CE-19 à
  CE-21 sur PostgreSQL, `ReglesDesTypesSurPostgresTest`, Karma, e2e `regles-des-types-de-partenaires.spec.ts`).
- Négatives : un établissement neuf (types semés sans version) a ses portails fermés tant que l'administration n'a
  pas réglé ses types — c'est le défaut voulu, à dire à la mise en service. Les essais qui ouvrent le portail publient
  d'abord des règles (`ReglesOuvertesDEssai`).
- Hors du logiciel (⛔) : **les règles de chaque type** (quelles fonctions, quels renseignements, quelles durées, quels
  horaires, combien de comptes) sont à fixer par l'organisme; le **provisionnement et les licences des comptes
  partenaires** (question 8.2/8.3) restent ouverts.
