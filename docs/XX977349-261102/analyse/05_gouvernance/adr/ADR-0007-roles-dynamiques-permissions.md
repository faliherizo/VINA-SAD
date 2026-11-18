# ADR-0007 — Rôles dynamiques sur permissions déclarées par les modules

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-204, US-102, US-105

## Contexte et problème

DYN-TA-05 : rôles = ensembles de permissions des modules actifs, avec portée. Écart G-12 et §3.2 :
l'énumération `Role` (`domain/partage/Role.java`, 10 rôles `ROLE_TS_*`) est référencée par **63
fichiers API et 8 fichiers UI**; l'UI recopie les rôles (`ROLES_ACCORDABLES` dans
`administration/administration.ts`, `ROLES_CONNUS` dans `noyau/session.ts`). Ajouter un métier ou un
profil d'accès impose une livraison. Contrat 10.23.03 d) i) : accès limité au besoin d'en connaître.

## Facteurs de décision

- Granularité fine (permission par action), portée (équipe, territoire, relation de soins).
- Le super-admin ne doit jamais obtenir d'accès santé (garantie actuelle de `ROLE_TS_SUPER_ADMIN`).
- Migration progressive des 63 fichiers.
- Calcul de la licence d'intervenant (Contrat 9.04 / bons de commande).

## Options envisagées

1. **Permissions déclarées par les modules (`permission_catalogue`), rôles composés par le tenant, attributions avec portée datée** (retenue).
2. Garder `Role` et ajouter des « profils » configurables par-dessus.
3. ABAC pur par politiques (OPA/Rego) saisies par le tenant.
4. Rôles gérés dans le fournisseur d'identité (Keycloak / Entra ID).

## Décision

Option 1, schéma [06 §6.5](../../02_architecture/06_modele_dynamique_parametrage.md). Les cas
d'utilisation exigent une **permission** (`visite.planifier`), plus jamais un rôle. Le modèle de
paramétrage fournit les rôles actuels comme rôles de départ (ex. « Intervenant » = permissions de
`ROLE_TS_INTERVENANT`) pour une migration à comportement constant. `plateforme.administrer` reste hors
catalogue tenant. La licence est consommée par un rôle dont `consomme_licence = true`.

Option 3 écartée : un administrateur d'établissement ne peut pas raisonnablement écrire du Rego, et
l'erreur de politique est invisible. Option 4 : couple la sécurité métier au fournisseur d'identité
(non imposé par l'AO) et rend la portée par équipe difficile.

## Conséquences

**Positives** : nouveaux profils sans livraison; désactiver un module suspend ses permissions.
**Négatives** : risque d'escalade (un admin s'accorde des permissions santé) → séparation : la
permission `role.administrer` ne permet pas de s'attribuer un rôle à soi-même; journalisation de toute
attribution (US-301).

## Conformité

- ArchUnit : aucune référence à `Role.ROLE_TS_*` dans `application` après migration.
- Test : un rôle ne peut contenir une permission d'un module inactif; auto-attribution refusée.
- Test d'architecture : aucun cas clinique n'accepte `plateforme.administrer`.
- E2E : retirer une permission retire l'entrée de navigation correspondante (ADR-0008).

## Mise en œuvre (élément 4, 2026-11-17)

- **Migration** : toutes les vérifications `exigerUnDes(Role…)` des cas d'utilisation d'établissement
  sont devenues `exigerPermission("module.action", rôles de départ)`; cliquet `PermissionsDesModelesTest`
  à 0. Restent 23 lectures `possede(Role…)` qui *qualifient la personne* au regard de l'usager
  (l'usager lui-même, son proche, son milieu de vie, l'exploitation) — second cliquet, à 23.
- **Portée** : `PorteeDuRole` = `ETABLISSEMENT` | `EQUIPE`, sur les rôles personnalisés seulement
  (Liquibase 053). La portée la plus large détenue l'emporte. Appliquée au traitement des alertes
  (équipe responsable de l'alerte). Le territoire n'est pas offert : aucune donnée d'usager ne le porte.
  Options écartées : portée sur l'attribution (plus fine, mais double l'écran d'attribution sans besoin
  exprimé) ; portée sur chaque permission (illisible pour une administration d'établissement).
- **Adresses** : passées à `authenticated()` seulement quand chacun de leurs cas d'utilisation décide
  par permission; les autres gardent leur filtre par rôle (voir `ConfigurationSecurite`).

## Portée sur les listes et les lectures (FONC-T01, 2026-11-17)

- **Règle** : celle du traitement d'une alerte — la personne est membre de l'équipe responsable, et
  l'équipe est active. `PorteeDesEquipes` lit ses équipes actives une fois par requête et en fait une
  `PorteeDeLecture`, donnée au dépôt qui filtre **dans la requête** : la page, son total et les
  indicateurs ne portent que sur ce qu'elle peut ouvrir (filtrer la page en mémoire ferait mentir
  la pagination).
- **Appliquée à** : la file d'alertes et ses indicateurs (équipe portée par l'alerte, celle que
  vérifie son traitement), la cohorte (équipe de l'épisode), la file des tâches et ses compteurs
  (équipe porteuse de la tâche), la lecture du dossier de télésuivi et des alertes d'un usager
  (équipe de l'épisode ouvert : l'adresse saisie à la main est refusée, 403).
- **Sans équipe responsable** : la donnée relève de l'établissement entier; elle reste fermée à qui
  ne tient sa permission que d'un rôle d'équipe. L'ouvrir ferait de « sans équipe » une équipe dont
  tout le monde est membre. La portée la plus large détenue l'emporte toujours : un rôle de départ
  (portée établissement) n'est pas affecté.
- **Restent hors portée** : la volumétrie (agrégats de l'établissement) et la simulation d'un
  protocole (configuration de l'établissement). Les autres lectures d'un dossier sont portées depuis
  le 2026-11-18 (section suivante).

## Portée sur le dossier d'un usager (FONC-T01, 2026-11-18)

- **Un usager relève de l'équipe responsable de son épisode ouvert** — celle que vérifie déjà le dossier
  de télésuivi. `PorteeDuDossier` (contexte `suivi`, module télésurveillance que requièrent le dossier
  de santé et la communication) la lit pour une lecture ou une écriture unitaire; sans épisode ouvert ni
  équipe responsable, l'usager reste fermé au rôle d'équipe. L'épisode n'est lu que si la permission
  est limitée à l'équipe : les rôles de départ ne paient aucune lecture de plus.
- **Le titre professionnel d'accès au dossier se décide par permission** (`AccesAuDossier.Action`) :
  consulter le dossier (`dossier-sante.dossier.consulter`) et lire une synthèse
  (`dossier-sante.interpretations.consulter`), rôles de départ inchangés (intervenant, pilotage;
  vérifié par `PermissionsDesModelesTest.accesAuDossier`). Sans cela, la portée n'aurait rien eu à
  restreindre : un rôle personnalisé n'ouvrait aucune de ces lectures. Les actes de soin (saisir une
  mesure, écrire un message, rejoindre un appel, demander une synthèse) restaient alors qualifiés par
  le rôle codé; ils ont reçu leur permission depuis (section « Actes de soin par permission »).
- **La règle du domaine refuse le titre professionnel tenu d'un rôle d'équipe** : elle ne connaît
  pas l'équipe de l'usager. `PorteeDuDossier.exigerLAcces` l'accorde sur les usagers de ses équipes,
  là où l'équipe se lit; les titres de l'usager lui-même et du proche consenti ne changent pas. Une
  lecture non portée reste donc **fermée** au rôle d'équipe — refus par défaut — plutôt qu'ouverte à
  tout l'établissement (celles qui le restent : section suivante). Option écartée : passer l'équipe
  responsable à `AccesAuDossier` (chaque appelant aurait dû lire l'épisode, et un oubli aurait ouvert
  l'établissement entier).
- **Appliquée à** : dossier de santé (problèmes, médication, allergies, consultations — lecture,
  consignation, résolution, arrêt, révision, clôture), chronologie (refusée entière), notes
  d'intervention (lecture d'un usager, consignation, rectification), messagerie (fil, lecture d'un
  message, « ma messagerie »), aide à l'interprétation (synthèses d'un usager, synthèse par
  identifiant, file d'attente de revue, revue, suite retenue). Le résumé du dossier de santé
  (`LectureDuDossierDeSante`) n'est lu que par la demande d'une synthèse, acte de soin du rôle codé.
- **Clauses de requête** : la file d'interprétation (`DepotSyntheses.enAttenteDeRevue`) et « ma
  messagerie » (`DepotCommunication.conversations`) sont bornées par une limite; la portée y est une
  clause `exists` sur l'épisode ouvert de l'usager, appliquée avant la limite. Les autres lectures sont
  celles d'un seul usager : le refuser entier suffit à ce que la page et son total ne comptent que ce
  qui s'ouvre.
- **Messagerie** : tout fil est rattaché à un usager (`Message.usager` obligatoire) — c'est une donnée
  de son dossier, lue sous le titre de consultation du dossier, et portée comme lui. La plateforme n'a
  pas de conversation entre professionnels; si elle en reçoit une, elle ne relèvera pas d'un usager et
  se portera par ses participants, non par l'équipe.
- **Hors périmètre** : le territoire (aucune donnée d'usager ne le porte) et la relation de soins
  (aucune attribution nominative d'un usager à une personne).

## Lectures voisines et porte du soin par permission (FONC-T01, DYN-09, 2026-11-18)

- **Portées à l'équipe** (`PorteeDuDossier.exigerLAcces`, titre de consultation du dossier, donc
  `dossier-sante.dossier.consulter`) : les rappels d'un usager (`ConsulterMesRappels`), l'historique et
  les appels ouverts d'un usager (`PasserUnAppel`), les fiches remises et leur lecture
  (`GererLeContenuEducatif`). Remettre une fiche (`education.fiches.remettre`) est porté de même
  (`exiger`) : la permission, déjà décidée, s'exerçait sur tout l'établissement. L'historique d'appels
  est une page d'un seul usager, refusée entière : aucune clause de requête n'est ajoutée.
- **Port du domaine** `PorteeDAccesAuDossier` (contexte consentement), implanté par `PorteeDuDossier` :
  l'éducation ne requiert que le module usager et ne peut dépendre de la télésurveillance, où se lit
  l'équipe d'un usager. Option écartée : faire requérir la télésurveillance à l'éducation (change le
  graphe des modules offert aux établissements, pour une seule vérification).
- **Porte du soin décidée par permission, non par rôle codé** : la garde de classe
  d'`InterpretationController` (intervenant ou pilotage) est levée — chaque adresse décidait déjà par
  permission et portée; elle refusait à un rôle personnalisé la file que son menu lui offre. Le filtre
  par rôle de `GET /api/usagers/*/sante/**` est levé : la vue d'ensemble (`ConsulterLeDossierDeSante`,
  nouveau) et la chronologie exigent `dossier-sante.dossier.consulter`, les synthèses d'un usager
  (`GET /api/usagers/*/interpretations`) `dossier-sante.interpretations.consulter` — ce qui tient
  l'usager et le proche à l'écart comme le faisait la porte (ils lisent « Ma santé » et l'extrait
  relu), et laisse l'inscription refusée comme avant. Les lectures d'appels d'un usager
  (`GET /api/appels/usagers/**`) passent à `authenticated()`. Rôles de départ inchangés
  (`PermissionsDesModelesTest`), conséquence assumée : un proche consenti ne lit plus la synthèse
  entière par le cas d'utilisation (la porte la lui refusait déjà).
- **Interface** : les routes `usagers/:id` et `usagers/:id/sante` sont gardées par
  `gardePermission('dossier-sante.dossier.consulter', intervenant, pilotage)`; la page du dossier de
  santé propose consignation, revue et panneau d'interprétation selon leurs permissions; le dossier de
  télésuivi dit un refus et sa raison au lieu de « Dossier introuvable ».
- **Restaient au rôle codé, faute de permission exacte** : écrire un message, ouvrir ou rejoindre un
  appel, saisir une mesure pour un usager, demander une synthèse. Les permissions voisines existantes ne
  conviennent pas : `communication.messages.echanger` et `telesurveillance.mesures.saisir` sont aussi
  celles de l'usager et de ses proches; `communication.appels.ouvrir` ne décide que de la nature
  réservée à l'équipe. Migrés depuis : section suivante.
- **Restent fermées au rôle d'équipe** : l'espace usager vu par l'équipe (`ConsulterEspaceUsager`; la
  consultation du dossier l'ouvrirait au pilotage, que sa porte exclut — il faudrait
  `espace-usager.espace.apercevoir`), l'assistant (fonction du domicile, que sa porte réserve à
  l'usager, au proche et au milieu de vie : aucune lecture professionnelle n'y correspond), et les
  correspondants d'un usager (`ConsulterLesCorrespondants`, décidé par le titre d'établissement;
  sa portée attend la migration de `Profession`, en cours).
- **Hors portée** : la charge d'intervention (`dossier-sante.interventions.compter`) est un agrégat
  de l'établissement, comme la volumétrie — aucun usager n'y est lu un à un.

## Actes de soin par permission (FONC-T01, 2026-11-18)

- **Quatre permissions déclarées** par leur module, au modèle du seul rôle de départ qui accomplissait
  l'acte (intervenant; rien n'est retiré à personne, `ChargementDesRoles.alignerSurLesModeles` aligne
  les rôles de départ existants) :

  | Acte | Permission | Module |
  |---|---|---|
  | écrire au dossier d'un usager | `communication.messages.ecrire-au-dossier` | communication |
  | ouvrir ou rejoindre un appel | `communication.appels.participer` | communication |
  | saisir une mesure pour autrui | `telesurveillance.mesures.saisir-pour-autrui` | télésurveillance |
  | demander une synthèse | `dossier-sante.interpretations.demander` | dossier de santé |

- **Décision** : chaque `AccesAuDossier.Action` porte désormais sa permission — il n'y a plus d'action
  décidée par le rôle codé, et `permission()` n'est plus optionnelle. Le titre professionnel est
  `possedePermission(permission, intervenant)` à la portée de l'établissement; tenue d'un rôle d'équipe,
  la permission ne vaut que sur les usagers de ses équipes, accordée par `PorteeDuDossier.exigerLAcces`
  (refus 403 « vos équipes »). `PermissionsDesModelesTest.accesAuDossier` vérifie les six actions.
- **Titres inchangés** : l'usager lui-même (écrit à son équipe, rejoint son appel, saisit ses mesures,
  demande son rapport) et le proche ou le milieu de vie consentis agissent à leur propre titre
  (identité, consentement), jamais par ces permissions. Un tiers ne demande toujours pas de synthèse.
- **Cas d'utilisation** : `EchangerDesMessages.envoyer` (déjà porté), `PasserUnAppel.ouvrir` et
  `rejoindre`, `SaisirMesureParUsager` et `InterpreterLeDossier` passent par la portée
  (`PorteeDAccesAuDossier`, port du domaine : l'espace usager et l'interprétation n'ont pas à connaître
  l'épisode). La nature d'appel réservée à l'équipe reste décidée par `communication.appels.ouvrir`.
- **Adresses** : `POST /api/appels`, `POST /api/appels/*/entree`, `POST /api/espace-usager/*/mesures` et
  `POST /api/usagers/*/interpretation` passent à `authenticated()` — le cas d'utilisation décide, plus
  étroit que l'ancienne porte (le pilotage et l'extraction, qu'elle admettait aux appels, restent
  refusés par le titre). Les autres gestes sur un appel (sortie, fin, annulation, sans réponse) et le
  questionnaire gardent leur porte par rôle.
- **Reste fermé au rôle d'équipe** : répondre à un questionnaire pour l'usager
  (`RepondreAuQuestionnaire`, même action `SAISIR_UNE_MESURE` mais jugée par la règle du domaine, qui
  ignore l'équipe — refus par défaut). Sa migration vers la portée attend celle d'`OrigineTache`, en
  cours dans le même fichier. Conséquence assumée : un rôle personnalisé d'établissement portant
  `saisir-pour-autrui` y est admis par le cas d'utilisation, mais la porte de l'espace usager le
  refuse encore s'il n'a pas de rôle codé admis.
- **Interface** : les gestes suivent la permission (`noyau/actes-de-soin.ts`, `possedeLaPermission`) —
  rédaction et appel au dossier (`echanges`, `appel-entrant`) pour l'équipe, l'usager et ses proches
  à leur titre; « Demander une lecture » au dossier de santé. Aucun écran de saisie de mesure pour
  autrui n'existe côté web : la permission n'y change rien d'affiché.
- **Option écartée** : réutiliser `communication.messages.echanger` et `telesurveillance.mesures.saisir`
  (le modèle de l'usager et du proche les porte : un rôle personnalisé copié sur eux aurait gagné
  l'écriture au dossier de tous les usagers).

## Liens

ADR-0005, ADR-0008 · US-204.
