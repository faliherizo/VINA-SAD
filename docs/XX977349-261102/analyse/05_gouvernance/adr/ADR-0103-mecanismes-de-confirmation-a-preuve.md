# ADR-0103 — Les mécanismes de confirmation à preuve : signature de l'usager, géolocalisation, appel

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **7.6** (plusieurs mécanismes de confirmation selon les profils, sans mécanisme unique imposé);
  **8.5** (confirmation par le partenaire, déjà livrée, ADR-0047); question **Q-7.6** (« mobile intervenant, signature
  de l'usager, géolocalisation, appel téléphonique, portail partenaire »)
- **Prolonge** : ADR-0043 (registre `MecanismesDeConfirmation`, stratégies `ModeDeConfirmation`), ADR-0047 (partenaire
  sous mandat), ADR-0050 et ADR-0084 (tournée et saisies hors ligne), ADR-0062 (géocodeur et cache des lieux),
  ADR-0093 (port `ServiceDeSignatureElectronique`, VinaSign en mode « empreinte »), ADR-0090 (sécurité au niveau des
  lignes)
- **Migration** : Liquibase 143 · **Story** : US-455

## Contexte et problème

Le registre de l'ADR-0043 offrait trois mécanismes : l'intervenant assigné, la saisie administrative citant sa
provenance, le partenaire sous mandat. La question 7.6 — quels mécanismes l'organisme attend — restait ouverte, et
avec elle le critère : « rien n'est inventé ». Or la question énumère elle-même ses candidats; trois manquaient
(signature de l'usager, géolocalisation, appel). Attendre la réponse laissait 7.6 en suspens sans rien apprendre de
plus : la réponse ne dira que *lesquels activer*.

## Facteurs de décision

- Ouvert-fermé : un mécanisme de plus est une stratégie de plus au registre, sans toucher aux autres.
- Choix de configuration, jamais de code : l'établissement active chaque mécanisme (paramètre du module), le profil le
  permet (permission du rôle), le contexte le borne (usager présent, assignation, portée d'équipe).
- Ce qui était actif le reste; ce qui est nouveau est désactivé par défaut.
- Chaque confirmation par un nouveau mécanisme porte une **preuve**, conservée en ajout seul avec elle.
- Vie privée : aucune donnée de santé chez le fournisseur de signature; aucune coordonnée de l'intervenant conservée.
- Modules indépendants : le suivi des services rendus ne dépend ni du module des signatures ni de celui des routes.

## Options envisagées

1. **Attendre la réponse à Q-7.6** : rien à refaire si la réponse surprend, mais 7.6 reste partiel et la réponse,
   une fois venue, exigerait un lot.
2. **Une confirmation « enrichie » unique** (signature, position et appel facultatifs sur la même confirmation) :
   impose un formulaire à tous les contextes, contraire au critère, et rend la preuve indécidable (laquelle vaut?).
3. **Trois stratégies de plus au registre, chacune avec sa preuve typée, désactivées par défaut (retenue).**

## Décision

Option 3.

- **Domaine** (`domain.servicerendu`) :
  - `ModeDeConfirmation` gagne `SIGNATURE_DE_L_USAGER`, `GEOLOCALISATION`, `APPEL_DE_CONFIRMATION`; chaque mode dit
    s'il est `offertParDefaut()` (les trois anciens) et s'il `exigeUnePreuve()` (les trois nouveaux);
  - `PreuveDeConfirmation`, interface scellée : `SignatureDeLUsager`, `PositionALaConfirmation`,
    `AppelDeConfirmation`; `Signature` (de la version) porte `Optional<PreuveDeConfirmation>` et exige la preuve de
    son mode, et elle seule; un appel se consigne au plus tard à la signature;
  - **une correction ne se propose pas par un mécanisme à preuve** (`VersionDuServiceRendu.CORRECTION_SANS_PREUVE`) :
    la preuve atteste la confirmation; la correction suit son circuit d'approbation (7.5);
  - deux ports : `ScellementDesPreuves` (scelle une empreinte SHA-256 pour l'établissement, rend un `SceauDeLaPreuve`)
    et `LieuxDesPrestations` (coordonnées d'un lieu, s'il est localisable).
- **Application** : trois stratégies au registre (`MecanismesDeConfirmation.livres(OutilsDesPreuves)`) :

  | Mécanisme | Paramètre (défaut) | Permission (rôle de départ) | Contexte | Preuve |
  |---|---|---|---|---|
  | `SignatureDeLUsagerRecueillie` | `signatureDeLUsager` (faux) | `services-rendus.services.recueillir-la-signature-de-l-usager` (intervenant) | assigné à l'occurrence, occurrence d'un usager | signataire, qualité (usager ou représentant), tracé ou nom tapé, récapitulatif signé, sceau |
  | `ConfirmationGeolocalisee` | `geolocalisationDeLIntervenant` (faux), tolérance `toleranceDeGeolocalisationEnMetres` (250, de 25 à 5 000), arrondi `arrondiDeLaDistanceEnMetres` (50, de 50 à 1 000) | `services-rendus.services.confirmer-par-geolocalisation` (intervenant) | assigné à l'occurrence | constat, distance arrondie, tolérance |
  | `AppelDeConfirmationConsigne` | `appelDeConfirmation` (faux) | `services-rendus.services.consigner-un-appel-de-confirmation` (pilotage, limitable à ses équipes) | occurrence d'un usager dans sa portée | instant, joint, interlocuteur, issue |

  La preuve est produite **avant toute écriture** (`MecanismeDeConfirmation.preuve`), puis la version et sa preuve
  s'écrivent dans la même transaction. Une preuve transmise à un mécanisme qui n'en porte pas est refusée.
- **Signature de l'usager** :
  - l'usager, ou son représentant, relit un récapitulatif du service (occurrence, usager, service, statut, période,
    lieu, motif, intervenant), puis trace sa signature — ou, s'il ne peut tracer, tape son nom (alternative au geste de
    pointage, WCAG 2.5.1 et 2.1.1);
  - le tracé est un **chemin vectoriel** « M x y L x y … » dans un cadre de 300 × 150 (au moins 5 segments, au plus
    20 000 caractères) : léger, sans métadonnées d'appareil, identique sur le web et sur mobile;
  - le récapitulatif canonique cite l'empreinte SHA-256 du tracé; **seule l'empreinte du récapitulatif** est scellée
    par le fournisseur de signature de l'établissement (ADR-0093 : VinaSign en mode « empreinte », sinon la signature
    authentifiée interne). Aucune donnée de santé ne part. Fournisseur injoignable : 503, rien n'est confirmé;
  - le récapitulatif est conservé tel que signé; la lecture recalcule son empreinte et dit s'il est intact.
- **Géolocalisation** — minimisation (principe de nécessité de la Loi 25 : ne recueillir et ne conserver que ce qui
  est nécessaire à la fin poursuivie, ici attester la présence au lieu de la prestation) :
  - l'appareil relève la position **une fois**, à la demande de l'intervenant, après un avis qui dit ce qui sera
    gardé; le serveur la compare au lieu de la prestation (cache des lieux, puis géocodeur des routes s'il est
    configuré — seule l'adresse lui est transmise);
  - **seul le constat est conservé** : `DANS_LA_ZONE`, `HORS_DE_LA_ZONE`, `PERMISSION_REFUSEE`,
    `POSITION_INDISPONIBLE`, `PRECISION_INSUFFISANTE` (incertitude au-delà de la tolérance), `LIEU_NON_LOCALISE`, avec
    la distance **arrondie au pas de l'établissement (50 m par défaut)** et la tolérance appliquée. Les coordonnées ne sont écrites nulle part : aucune
    colonne ne les accueille, le journal ne consigne pas le contenu des commandes, les messages d'erreur ne les citent
    pas. La distance arrondie à un lieu connu situe l'intervenant sur un anneau, jamais en un point;
  - le refus de la permission **ne bloque pas** la confirmation : il est consigné comme tel, et l'équipe en juge.
- **Appel de confirmation** : la personne de l'équipe consigne l'appel (quand, joint ou non, qui a répondu, ce qu'il en
  ressort); qui a appelé est l'auteur de la version. **Aucune téléphonie n'est intégrée.** Un adaptateur de téléphonie
  futur (`AppelsDeConfirmationParTelephonie`, journal d'appels d'un PBX ou d'un service infonuagique hébergé au Canada)
  remplirait les mêmes champs derrière le même mécanisme, sans toucher au domaine.
- **Persistance** : Liquibase 143, table `preuve_de_confirmation` (une ligne par version prouvée, une seule partie
  remplie, contraintes par mécanisme), en ajout seul (`services_rendus_en_ajout_seul`), cloisonnée
  (`telesoin_cloisonner`, ADR-0090); emportée par l'export complet, effacée par les destructions de l'usager et de fin
  de contrat. La contrainte `ck_service_rendu_version_mecanisme` admet les trois nouveaux mécanismes.
- **Interfaces** :
  - web, écran « Service rendu » : le mécanisme choisi ouvre sa saisie (récapitulatif, zone de tracé, effacer, nom tapé;
    avis et relevé de position, ou refus; appel); la preuve s'affiche sous chaque version (tracé, sceau, intégrité,
    récapitulatif; constat; appel); les mécanismes à preuve ne sont pas proposés pour corriger;
  - mobile (Expo, `expo-location` en « pendant l'utilisation » seulement, localisation en arrière-plan bloquée) : la
    fiche de visite de la tournée confirme **en ligne** par signature ou géolocalisation (`ConfirmerAvecPreuve`); la
    file hors ligne ne transporte pas de preuve, et l'écran le dit.
- **Point d'entrée** : aucun nouveau; `POST /api/services-rendus/occurrences/{occurrence}` reçoit `preuve`
  (`CommandePreuve`), et chaque version rendue porte `preuve` (`VuePreuve`) — l'OpenAPI, engendrée des contrôleurs,
  les décrit.

## Option documentée, non mise en œuvre : la session de signataire de VinaSign

VS-ADR-007 offre, pour l'utilisateur d'une application cliente, une **session de signature** éphémère (5 minutes,
usage unique) ouverte par le serveur de l'application avec une **attestation** `private_key_jwt` (VS-044) — et, pour
un signataire sans compte, un lien d'**invité** avec code par courriel ou SMS. Pour l'usager qui signe sur l'appareil
de l'intervenant, ce serait une signature *personnelle* attestée par VinaSign plutôt que le cachet de la plateforme
sur l'empreinte. Elle est écartée pour ce lot : l'usager n'a pas de compte attesté par Télésoin (l'attestation
porterait l'identité de l'intervenant), le parcours invité exige un canal vers l'usager (courriel, SMS) et un document
déposé chez VinaSign (mode « document », écarté par l'ADR-0093 pour les données de santé), et le niveau requis relève
de D-04. Si l'organisme l'exige, elle s'ajoutera **derrière le même port** `ScellementDesPreuves` : un adaptateur qui
ouvre la session sur l'empreinte du récapitulatif, sans changer la stratégie ni la preuve conservée (le sceau rendu
serait celui de la session).

## Options écartées

- **Confirmation par code transmis à l'usager** : exige un canal (SMS, courriel) que la plateforme n'a pas vers
  l'usager à domicile; le nom tapé, devant l'intervenant, répond au besoin d'accessibilité sans dépendance.
- **Image matricielle (PNG) du tracé** : plus lourde, porteuse de métadonnées, sans gain de preuve — l'empreinte du
  chemin vectoriel est scellée de la même façon.
- **Conserver les coordonnées, chiffrées** : la nécessité n'est pas démontrée; le constat et la distance arrondie
  suffisent à la vérification de présence, et ce qui n'est pas conservé ne fuit pas.
- **Comparer la position sur l'appareil** : l'appareil devrait recevoir les coordonnées du domicile de chaque usager;
  le calcul au serveur garde la règle (tolérance, arrondi) en un seul endroit.
- **Mettre la preuve en file hors ligne** : la signature doit être scellée et la position comparée au moment de la
  confirmation; une preuve rejouée des heures plus tard ne prouverait plus la même chose. À reprendre si l'organisme
  l'exige (sceau différé, horodatage de l'appareil signé).
- **Dépendre du module des signatures dans le domaine** : `ModulesDeclaresArchitectureTest` l'interdit (le suivi ne
  requiert pas le dossier de santé); le port rend un `SceauDeLaPreuve` propre, que l'adaptateur de composition traduit.

## Conséquences

- Positives :
  - les cinq candidats de la question 7.6 sont livrés : intervenant (web et mobile), signature de l'usager,
    géolocalisation, appel, portail partenaire (ADR-0047). La réponse de l'organisme devient un **choix de
    configuration** : activer, par établissement, les mécanismes retenus, et les permettre aux profils voulus;
  - essais : `PreuvesDeConfirmationTest` (domaine), `PreuvesDeConfirmationApplicationTest` (registre, activation, profil,
    contexte, chaque preuve, fournisseur injoignable, corrections), `ServicesRendusSurPostgresTest` ›
    `confirmationsAvecPreuve` (bout en bout sur PostgreSQL réel : configuration, lieu localisé, trois preuves, ajout
    seul, contraintes, aucune colonne de coordonnées), `DestructionSurPostgresTest`,
    `DonneesDeLEtablissementSurPostgresTest`, `ListesMetierArchitectureTest`, `PermissionsDesModelesTest`,
    `ModulesDeclaresArchitectureTest`; BDD US-455 (CE-01 à CE-12); Karma `preuves-de-confirmation.spec.ts`; e2e
    `confirmation-avec-preuve.spec.ts` (axe sans violation dans chaque état, quatre largeurs, cibles de 44 px);
    mobile `preuves.test.ts`.
- Négatives et restes :
  - **niveau de la signature de l'usager** (D-04) : le sceau est le cachet de la plateforme sur l'empreinte; une
    signature personnelle de l'usager passerait par la session de signataire de VinaSign (ci-dessus);
  - **mobile hors ligne** : la confirmation avec preuve exige le réseau; l'écran mobile n'est éprouvé que par sa
    logique (essais Node), pas encore sur appareil;
  - **téléphonie** : l'appel est consigné, non passé; l'adaptateur de téléphonie reste à brancher si l'organisme le
    demande;
  - **géocodage** : sans géocodeur configuré (ADR-0062, service hébergé au Canada à fixer), seul le cache des lieux
    répond, et un lieu jamais localisé donne `LIEU_NON_LOCALISE`;
  - les rôles déjà créés dans un établissement reçoivent les trois permissions par leur modèle; un rôle personnalisé
    les reçoit de l'administration (`identite.roles.administrer`);
  - décisions à valider avec l'organisme : refus de position non bloquant,
    signature par un représentant.

## Complément du 2026-11-25 — arrondi réglable

La tolérance (250 m) et l'arrondi (50 m) sont acceptés comme valeurs par défaut et se règlent par établissement
(`toleranceDeGeolocalisationEnMetres`, `arrondiDeLaDistanceEnMetres`). Le pas va de 50 à 1 000 m : un réglage renforce la
minimisation évaluée, il ne l'affaiblit pas; un pas plus fin exigerait de réviser l'évaluation des facteurs relatifs à la
vie privée, donc ce code. Chaque preuve garde le pas appliqué (Liquibase 147, `arrondi_metres`); une preuve antérieure
n'en porte pas (50 m) et n'est pas réécrite. Objet valeur `ReglesDePosition`. Option écartée : arrondir à l'affichage —
la distance fine resterait en base.

Le critère 7.6 est ramené à 🟡 tant que l'écran mobile n'a pas été essayé sur un appareil.

## Complément du 2026-11-25 (US-464) : essais de l'écran mobile

L'écran `ConfirmerAvecPreuve` a ses essais automatisés, par le rendu web d'Expo : signature tracée ou tapée, position
accordée, refusée ou indisponible, mécanismes non offerts, refus et pannes, accessibilité, cibles et orientations
(`telesoin-mobile/src/ecrans/essais/cas-d-essai-confirmer-avec-preuve.md`,
`telesoin-ui/e2e/mobile-natif/confirmer-avec-preuve.spec.ts`). Ils ont relevé des défauts, corrigés avec eux : la
connexion n'ouvrait pas la tournée à un intervenant; tracer effaçait le nom déjà écrit; un tracé qui ne se voyait plus
restait envoyé; l'absence de réseau se disait en anglais; un choix n'était pas annoncé coché au rendu web. **Aucun essai n'a
été fait sur appareil physique** : la démonstration Android et iOS reste à faire.
