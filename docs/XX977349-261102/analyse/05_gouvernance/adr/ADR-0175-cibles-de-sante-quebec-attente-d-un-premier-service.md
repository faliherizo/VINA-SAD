# ADR-0175 — Cibles de Santé Québec : usagers en attente d'un premier service et durée de l'attente

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 2.3, 2.5 et 11.2, précisés par l'addenda 1 (Q33); story US-560
- **S'appuie sur** : ADR-0029 (demandes, jalons, listes d'attente), ADR-0034 (rapports filtrables, vues, détail
  d'un indicateur), ADR-0043 (première intervention constatée du premier service rendu), ADR-0090 (cloisonnement),
  ADR-0123 (refus à clés), ADR-0166 et ADR-0167 (rapports et fonctionnalités retirables), ADR-0169 (programmes-services
  du cadre normatif), ADR-0170 (I-CLSC)

## Contexte et problème

L'addenda 1 (Q33) répond : les indicateurs MSSS figurent au Répertoire des indicateurs de gestion et ceux du SAD
s'alimentent surtout d'**I-CLSC**, à qui la solution transmet les données (ADR-0170); la solution doit toutefois
permettre le **suivi des cibles de Santé Québec applicables au SAD : délais d'attente et nombre d'usagers en attente
d'un premier service**. Aucun entrepôt de données distinct n'est exigé.

L'existant : les demandes portent leurs jalons horodatés (réception, assignation, première intervention, prise en
charge — ADR-0029, ADR-0043), les listes d'attente par service leurs inscriptions et l'historique de leurs priorités
(critère 2.5), et l'écran `/rapports` des rapports filtrables, triables, exportables, enregistrables en vues, avec le
détail nominatif d'une ligne (ADR-0034). Rien ne compte les usagers **en attente** à une date, ni ne compare un
indicateur à une **cible**.

## Facteurs de décision

- Réutiliser les fondations : mêmes faits que le rapport des délais (critère 2.3) et que les listes d'attente (2.5),
  même écran, mêmes filtres, vues, export et détail (11.2); aucun magasin d'agrégats parallèle (AD-26).
- Tout dynamique : **aucune cible chiffrée livrée** — Santé Québec les fixe, l'établissement les déclare; les
  programmes-services, services et priorités visés sont ses référentiels.
- Versionné : une cible change d'une année de gestion à l'autre; on doit pouvoir dire quelle cible valait à une date.
- Accessible : l'écart et le statut se lisent en texte, jamais par la seule couleur (WCAG 2.2, 1.4.1).
- Lectures nominatives journalisées; cloisonnement par établissement; refus typés à clés fr/en.

## Définitions (à valider par l'organisme)

L'addenda ne fixe pas la définition opérationnelle; celle-ci est retenue et **marquée « à valider par l'organisme »**
à l'écran, dans l'aide et ici :

- **Début de l'attente** : la **réception de la demande** (`demande_service.recue_a`, le jalon de départ du critère
  2.3).
- **Premier service** : la **première intervention** de la demande (premier événement `PREMIERE_INTERVENTION`,
  constaté du premier service rendu rattaché, ADR-0043, ou déclaré à la main).
- **En attente à une date D** : demande reçue avant D, ni servie ni close (fermée, refusée, annulée) avant D. Une
  demande close sans service **sort** de l'attente à sa clôture et ne compte pas dans l'attente écoulée.
- **Usagers en attente** : usagers **distincts** — un usager compte une fois par regroupement, quel que soit le
  nombre de ses demandes.
- **Durée de l'attente** : **en cours** à D (D − réception, pour les demandes en attente) et **écoulée** jusqu'au
  premier service pour les demandes servies sur la période (réception → première intervention). Statistiques en
  jours à une décimale : moyenne, médiane, 90e percentile (interpolés comme ceux du critère 2.3), et répartition par
  tranche — jusqu'à 30, 31 à 90, 91 à 180, 181 à 365, plus de 365 jours révolus (bornes de présentation, à valider).
- **Date de l'indicateur** : la fin de la période du rapport; les cibles s'y lisent au jour du dernier instant de la
  période, au calendrier de l'établissement.

## Options envisagées

### A. Où calculer et montrer les indicateurs

1. **Deux rapports de plus au catalogue (`TypeRapport`), calculés par le domaine (`IndicateursDAttente`) à partir des
   faits relus des demandes (`FaitsDesDemandesEnAttente`)** (retenue).
2. Un écran et une API à part, avec leurs propres filtres et exports.
3. Une table d'agrégats tenue à jour (instantanés quotidiens).

### B. Ventilation

1. **Une ligne par regroupement, niveau en colonne : l'établissement, chaque programme-service, chaque service (sa
   liste d'attente) et chaque priorité à la date** (retenue).
2. Croisement complet programme × service × priorité.
3. L'établissement seul, la ventilation laissée à l'extraction.

### C. Cibles

1. **Versions de cibles déclarées par l'établissement, en ajout seul (table `cible_indicateur`) : indicateur,
   statistique, portée (établissement, programme-service, service ou priorité), valeur facultative (vide : à fixer),
   période de validité, source; la plus récemment déclarée l'emporte sur les jours qu'elle couvre** (retenue).
2. Cibles comme paramètres de module (ADR-0010), une valeur par indicateur.
3. Cibles semées avec des valeurs indicatives.

### D. Comparaison

1. **Cibles « au plus » : atteinte tant que la mesure ne dépasse pas la cible; écart signé (mesure − cible) et statut
   en colonnes du rapport et en toutes lettres à l'écran** (retenue).
2. Sens de la cible paramétrable (au plus, au moins).
3. Statut par couleur seulement.

## Décision

**A1.** `TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE` (`usagers_en_attente_premier_service`) et
`TypeRapport.DUREE_ATTENTE_PREMIER_SERVICE` (`duree_attente_premier_service`) : rapports du module « rapports », sans
module facultatif, retirables par l'exploitation comme les autres (fonctionnalités `usagersEnAttentePremierService`
et `dureeAttentePremierService`, ADR-0167). Ils héritent des filtres, du tri, des vues, de l'export CSV et du
contrôle des colonnes (ADR-0034). Domaine (`domain/rapport`) : `DemandeEnAttente` (faits d'une demande et
définitions ci-dessus), `IndicateursDAttente` (lignes des deux rapports et détail), `StatistiquesDAttente`,
`TrancheDAttente`. Port `FaitsDesDemandesEnAttente` → `FaitsDesDemandesEnAttenteJdbc` : une requête fixe relit
`demande_service`, `demande_evenement` (première intervention, clôture, priorisations) et `liste_attente_inscription`;
la priorité à la date est la dernière priorisation survenue avant elle, sinon la priorité d'avant la première qui la
suit, sinon la priorité courante; l'inscription en liste est celle qui court à la date. Une demande servie avant la
période n'est pas lue. Sans aucune demande, le rapport est vide (« aucune donnée », pas des zéros); dès qu'il y en a,
la ligne de l'établissement paraît, même à zéro. Option A2 écartée : elle doublerait filtres, vues, export et détail
déjà conformes au critère 11.2. Option A3 écartée : un agrégat tenu à part peut contredire l'extraction (AD-26), et
l'addenda n'exige aucun entrepôt; ~400 usagers se recalculent instantanément.

**B1.** Colonnes `niveau` (ETABLISSEMENT, PROGRAMME, SERVICE, PRIORITE) et `regroupement` (libellé). Une demande sans
programme-service ne compte dans aucun programme (elle compte à l'établissement, à son service et à sa priorité). Le
rapport des usagers compte aussi les demandes en attente **inscrites en liste** (critère 2.5). Le détail
(critère 11.2) s'ouvre sur une ligne des usagers en attente (dimensions `niveau`, `regroupement`) : les demandes en
attente qu'elle compte, la plus ancienne d'abord (usager, équipe, réception, service, priorité, attente, inscription),
sous `rapports.detail.consulter` **et** `demandes.demandes.consulter` avec sa portée d'équipe, journalisé
(`CONSULTER_LE_DETAIL_D_UN_INDICATEUR`), 500 éléments au plus. Option B2 écartée : illisible, et chaque niveau suffit
aux cibles connues. Option B3 écartée : Q33 vise aussi le suivi par liste.

**C1.** `CibleDIndicateur` (indicateur `USAGERS_EN_ATTENTE` en usagers, statistique `NOMBRE`; `DUREE_DE_L_ATTENTE` en
jours, statistique `MOYENNE`, `MEDIANE` ou `PERCENTILE_90`), `PorteeDeCible`, `CiblesDeLEtablissement`
(`enVigueur`, `etat` : en vigueur, à venir, remplacée, échue). Refus à clés (`refus.domaine.rapport.*`,
`refus.application.rapport.*`, fr/en) : valeur négative ou à plus d'une décimale, statistique hors indicateur,
validité qui finit avant de commencer, portée sans valeur. Table `cible_indicateur` (Liquibase **216**) : en ajout
seul par déclencheur (`cible_indicateur_en_ajout_seul()`, seule la destruction de fin de contrat l'efface — aucune
ligne ne nomme un usager), cloisonnée (`telesoin_cloisonner`), commentée colonne par colonne, contraintes de
cohérence; exportée avec l'établissement. Cas d'utilisation `GererLesCiblesDIndicateurs` : lire sous
`rapports.rapports.consulter` (lecture non journalisée : aucun usager), déclarer sous **`rapports.cibles.gerer`**
(nouvelle permission du module « rapports », rôle de départ Pilotage), acte `DECLARER_UNE_CIBLE_D_INDICATEUR`; la
valeur visée doit être active dans le référentiel du niveau. Aucune valeur de départ : chaque indicateur s'affiche
« À fixer par l'établissement » tant qu'aucune version ne le fixe. Option C2 écartée : un paramètre n'a ni portée par
service ni historique lisible à une date. Option C3 écartée : une cible inventée serait prise pour celle de Santé
Québec.

**D1.** `EcartALaCible` : statut `A_FIXER` (aucune version ou version sans valeur), `ATTEINTE`, `NON_ATTEINTE`, ou
`SANS_MESURE` (série vide sur la période); écart signé (« +1 », « -10.0 »). Colonnes `statistique_ciblee`, `cible`,
`ecart`, `statut_cible` des deux rapports. Option D2 écartée : les deux cibles de Q33 sont des maximums; un sens
ajouté le sera avec une cible qui en a besoin. Option D3 écartée : 1.4.1.

**Interface.** Écran `/rapports` (aucun écran nouveau) : les deux rapports au catalogue, et, sous les rapports, la
carte « Cibles de Santé Québec » (`cibles-d-indicateurs.ts`) : la définition « à valider par l'organisme », le **suivi
à une date** (lignes de l'établissement des deux rapports pour les 30 jours qui finissent ce jour-là : mesure, cible
et statistique, écart signé, statut en toutes lettres doublé d'un symbole), les versions des cibles, et, pour qui
peut déclarer, le formulaire de déclaration. Adresses : `GET|POST /api/rapports/cibles`, `GET /api/rapports/{code}`,
`…/csv` et `…/detail` pour les deux codes.

## Conséquences

- Positives : Q33 démontrable — le nombre d'usagers en attente d'un premier service et la durée de l'attente, à une
  date, par programme-service, liste et priorité, comparés aux cibles fixées par l'établissement, filtrables,
  exportables, enregistrables en vue et détaillés par usager pour les autorisés. 2.3, 2.5 et 11.2 s'en trouvent
  précisés. Aucun entrepôt, aucun chiffre qui puisse contredire l'extraction ou I-CLSC (mêmes jalons).
- Négatives : les définitions restent à valider (point de départ — réception plutôt qu'inscription ou décision —, et
  premier service — première intervention plutôt que prise en charge); les changer touche `DemandeEnAttente` et la
  requête des faits, pas le reste. Une portée dont aucune demande n'est en attente n'a pas de ligne (sa cible ne
  s'affiche donc pas à zéro). Les libellés des regroupements sont ceux du français, comme les autres rapports. Les
  tranches sont fixes. Les cibles d'autres indicateurs du Répertoire des indicateurs de gestion ne sont pas couvertes :
  elles s'ajouteraient comme un indicateur de plus.

## Preuves

- Domaine (100 % lignes et branches) : `IndicateursDAttenteTest`; BDD `rapport/cibles-de-l-attente-d-un-premier-service.feature`
  (CE-01 à CE-11, cas `US-560-cibles-de-l-attente-d-un-premier-service.md`).
- Application : `CiblesDIndicateursApplicationTest`; contrat `ContratDuDepotDesCiblesDIndicateurs` (mémoire et JDBC).
- Infrastructure : `IndicateursDAttenteDeLEtablissementTest`, `DetailDesRapportsJdbcTest`.
- PostgreSQL : `CiblesDeLAttenteSurPostgresTest` (contrat, indicateurs relus des demandes — priorité à la date,
  clôture sans service, liste —, comparaison à la cible, CSV filtré, détail journalisé et fermé à l'extraction, ajout
  seul, RLS, commentaires, refus fr/en); `DestructionSurPostgresTest`, `DonneesDeLEtablissementSurPostgresTest`,
  `DepotRapportsSurPostgresTest`.
- Interface : Karma `cibles-d-indicateurs.spec.ts`, `service-cibles-d-indicateurs.spec.ts` (100 % des lignes); e2e
  EF-2.3-4, EF-2.5-5 et EF-11.2-5 (axe-core et recouvrement à chaque état).
