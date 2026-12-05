# ADR-0105 — Billetterie du soutien : demandes numérotées, délais du Contrat en heures ouvrables, lien avec la supervision

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **14.1** (prise en charge en deux heures ouvrables; « un mécanisme permettant à l'ORGANISME
  PUBLIC de consigner une demande, d'obtenir un numéro de référence et d'en suivre le statut jusqu'à sa fermeture »),
  **14.2** (prise en charge, suivi et résolution des incidents; priorités et délais du Contrat), **14.3** (escalade),
  **13.8** (« délais de prise en charge et de rétablissement » au rapport opérationnel); Contrat **10.19.01 à 10.19.05**
- **S'appuie sur** : ADR-0100 (registre des incidents alimenté par Alertmanager), ADR-0037 (accès de soutien, qui
  cite la référence du billet), ADR-0090 (sécurité au niveau des lignes), ADR-0031 (journal d'utilisation)
- **Migration** : Liquibase **145** (`billet_de_soutien`, `evenement_de_billet`, `compteur_de_billets`)
- **Story** : US-457
- **Dépendance externe** : E-15 (outil de billetterie de l'organisme, s'il en impose un; ligne sans frais, heures de
  soutien technique, astreinte — Q-14.1, Q-14.2)

## Contexte et problème

ADR-0100 a donné une source aux incidents que la supervision détecte, mais le Devis exige davantage : qu'une personne
de l'organisme **consigne une demande**, reçoive un **numéro de référence** et en **suive l'état jusqu'à la
fermeture** (14.1, 14.2), que la demande soit prise en charge dans des délais mesurés (deux heures ouvrables, 14.1;
délais de réponse et de résolution par priorité, Contrat 10.19.03) et que le rapport mensuel en donne les délais réels
(13.8). Aucun outil de billetterie (ITSM) n'est désigné (Q-14.1) : sans mécanisme dans la solution, ces critères ne
peuvent rien prouver. Le nom « demande de soutien » désignait déjà, dans le code, la demande d'**accès** de soutien
(`domain.soutien.DemandeDeSoutien`, ADR-0037) : la billetterie prend un contexte et des noms à elle.

## Facteurs de décision

- Le mécanisme doit exister et être éprouvé sans attendre l'outil de l'organisme, mais ne pas l'empêcher.
- Aucun délai inventé : seuls ceux du Devis 14.1 et du Contrat 10.19.03 sont réglés; ce qui n'est pas fixé se dit.
- Les délais du Contrat se comptent en « heures de soutien » : le calcul doit tenir compte des heures, des fins de
  semaine et des jours fériés du Québec, à horloge injectée.
- Historique inaltérable (preuve au rapport), cloisonnement des établissements, refus par défaut.
- Une alerte P1/P2 ne doit pas attendre qu'une personne la signale.

## Options envisagées

1. **Billetterie interne derrière deux ports (`Billetterie`, `SuiviDesBillets`), réalisation JDBC par défaut**
   (retenue).
2. Attendre l'ITSM de l'organisme et n'écrire qu'un adaptateur.
3. Étendre le registre des incidents (ADR-0100) en billetterie.
4. Réutiliser l'accès de soutien (ADR-0037), qui porte déjà une « référence du billet ».

## Décision

1. **Contexte `billetterie`** (module socle « plateforme ») : `domain.billetterie`, `application.billetterie`.
   L'agrégat `BilletDeSoutien` porte un **numéro de référence** `SOU-AAAA-NNNNNN` (`NumeroDeReference`), sa saisie
   (catégorie, objet, description, gravité perçue), son établissement — ou aucun pour une demande de la supervision,
   avec l'occurrence d'alerte d'origine — et un **historique de faits** (`EvenementDuBillet`) : ouverture,
   qualification, prise en charge, commentaire public ou **note interne**, résolution, fermeture, réouverture,
   rattachement d'une occurrence, rétablissement de l'alerte. L'**état** (`OUVERT`, `PRIS_EN_CHARGE`, `RESOLU`,
   `FERME`), la priorité et les instants se **déduisent de l'historique**; chaque fait exige l'état où il survient
   (`EtatDuBillet.apres`), à la construction comme au geste. Chaque geste rend une nouvelle demande dont le dépôt
   ajoute le dernier fait.
2. **Priorités** P1 à P4 du Contrat 10.19.01 (`PrioriteDeSoutien`), attribuées par le soutien; la gravité déclarée
   par le demandeur oriente sans lier. **Catégories** fixées par le processus de soutien (12 § 1) : utilisation,
   anomalie, incident, sécurité — communes à la plateforme, puisque la file du soutien les lit toutes ensemble.
3. **Délais cibles réglés, non codés** (`ReglesDuSoutien`, lues par `ReglesDuSoutienParametrees` sous
   `telesoin.billetterie.*`) :
   - **heures de soutien** (`CalendrierDeSoutien`) : 8 h à 17 h, lundi au vendredi, fuseau de la plateforme, jours
     fériés en réglage (ceux du Québec 2026-2027, Loi sur les normes du travail, art. 60, et Loi sur la fête
     nationale); ce sont les heures du soutien aux utilisateurs du Devis 14.1, retenues pour le soutien technique
     **en attendant Q-14.2**;
   - **prise en charge** : la cible générale de toute demande (Devis 14.1 : 2 h ouvrables) et, une fois qualifiée,
     celle de sa priorité (Contrat 10.19.03 : P1/P2 30 min pendant les heures de soutien, 3 h en dehors; P3 12 h,
     P4 48 h ouvrables); la plus proche des deux échéances fait foi; elle court depuis la réception;
   - **résolution** : P1/P2 3 h d'horloge (urgences, 10.19.02), P3 12 h et P4 48 h ouvrables, comptées **depuis la
     prise en charge** (« retour d'appel », 10.19.05);
   - notation courte sur des durées ISO-8601 (`ouvrables:PT2H`, `horloge:PT3H`, `reception:PT30M/PT3H`); une cible
     **vide est « non fixée »** et n'est pas calculée; un réglage illisible fait refuser le démarrage;
   - **délai de réouverture** : aucun n'est fixé par le Devis ni le Contrat — vide, une demande se rouvre tant qu'elle
     n'est pas fermée; réglé (`P7D`…), elle se rouvre jusqu'à ce délai après la résolution, même fermée.
4. **Échéances jugées à l'instant de la question** (`Echeance`, `EcheancesDuBillet`) : respectée, dépassée, en cours,
   sans cible — l'état dépassé se lit à l'écran et au rapport, en toutes lettres. Délais réels en heures d'horloge.
5. **Ports** (ISP) : `Billetterie` (écriture : réserver un numéro, ouvrir, consigner un fait; relire une demande et
   celles d'une alerte) et `SuiviDesBillets` (lecture : par établissement, non fermées, ouvertes pendant une période).
   Réalisation `BilletterieJdbc` et double `BilletterieEnMemoire`, soumis au même **contrat**
   (`ContratDeLaBilletterie`, exécuté sur PostgreSQL réel) : numéros consécutifs par année et uniques sous appels
   simultanés, historique relu dans l'ordre, fait déjà consigné ignoré, geste sur un état périmé refusé.
6. **Stockage** (Liquibase 145) : `billet_de_soutien` et `evenement_de_billet` en **ajout seul** (déclencheurs;
   seule la destruction de fin de contrat de l'établissement les efface); le **rang** de chaque fait est unique par
   demande — deux gestes simultanés se heurtent, le second est refusé; `compteur_de_billets` incrémenté sous verrou de
   ligne (`on conflict … do update … returning`). Les deux premières tables portent `etablissement` : cloisonnées
   (`telesoin_cloisonner`), exportées et détruites avec l'établissement; une demande de la supervision
   (`etablissement` nul) est **commune** et ne s'écrit que sous le contournement nommé `EXPLOITATION`. Le compteur,
   de la plateforme, est exclu de l'export avec son motif.
7. **Cas d'utilisation et droits** :
   - `DemanderDuSoutien` (établissement) : permission **`plateforme.billetterie.demander`** (rôles de départ
     intervenant, pilotage clinique, administration) — ouvrir, lister, suivre, commenter, rouvrir, fermer (accord du
     demandeur); on voit ses demandes, ou toutes celles de l'établissement avec **`plateforme.billetterie.suivre`**
     (administration); une autre est introuvable. Les notes internes ne sont jamais rendues.
   - `TraiterLesDemandesDeSoutien` et `ConsulterLeRapportDuSoutien` (soutien de la plateforme) : permission
     **`plateforme.billetterie.traiter`**, **réservée à l'exploitation** (`CatalogueDesPermissions`) et vérifiée par
     rôle codé `ROLE_TS_SUPER_ADMIN`, comme les autres fonctions de la plateforme : file des demandes non fermées,
     qualification, prise en charge, commentaire public ou interne, résolution, fermeture, rapport du mois.
   - Chaque lecture et geste d'une personne est **journalisé** (`OUVRIR_UNE_DEMANDE_DE_SOUTIEN`,
     `CONSULTER_LES_DEMANDES_DE_SOUTIEN`, `SUIVRE_UNE_DEMANDE_DE_SOUTIEN`, `TRAITER_UNE_DEMANDE_DE_SOUTIEN`,
     `CONSULTER_LA_BILLETTERIE_DU_SOUTIEN`).
8. **Lien avec la supervision** : `RecevoirLesAlertes` passe chaque signal valide à une `SuiteDesSignaux`; la
   billetterie la réalise (`OuvrirLesDemandesDesIncidents`) : une alerte **P1 ou P2** déclenchée ouvre une demande
   (catégorie incident, qualifiée à la gravité de la règle); une nouvelle occurrence de la même alerte, tant que la
   demande n'est pas fermée, s'y **rattache**; la **résolution** de l'alerte s'y note (« alerte rétablie »), la
   demande restant au soutien, qui la résout (cause, mesure corrective). **Idempotent** : appelé pour chaque signal,
   répété ou non, il reconnaît une occurrence à son début et un rétablissement à son instant — une notification
   renvoyée après un échec rattrape ce qui manquait. P3, P4 et alertes non qualifiées restent au seul registre.
9. **Points d'entrée** : `/api/soutien/demandes` (`GET`, `POST`), `/{demande}` (`GET`), `/{demande}/commentaires`,
   `/reouverture`, `/fermeture`; `/api/exploitation/billetterie` (`GET`), `/rapport` (`GET ?mois=AAAA-MM`),
   `/{demande}` (`GET`), `/{demande}/qualification`, `/prise-en-charge`, `/commentaires`, `/resolution`,
   `/fermeture`. Écrans **« Demandes de soutien »** (`/demandes-de-soutien`, menu « À propos ») et **« Billetterie du
   soutien »** (`/exploitation/billetterie`); l'écran « Incidents d'exploitation » ajoute la rubrique **« Délais du
   soutien »** du mois (13.8) : respect des cibles et délais réels de prise en charge et de résolution, cibles en
   clair (« non fixé » sinon), heures de soutien et source.

## Adaptateur externe (ITSM de l'organisme)

Si l'organisme impose son outil (ServiceNow, Jira Service Management, GLPI…), il se branche **derrière les mêmes
ports**, sans toucher aux cas d'utilisation ni aux écrans :

- un adaptateur `BilletterieItsm implements Billetterie, SuiviDesBillets` (paquet `infrastructure.billetterie`), activé
  par réglage (`telesoin.billetterie.realisation=itsm`) au lieu de `BilletterieJdbc` — le choix est une donnée de
  configuration, non une condition du code métier;
- `reserverUnNumero` lit le numéro que l'outil attribue (ou garde `SOU-AAAA-NNNNNN` en champ de corrélation);
  `ouvrir` crée l'incident par l'API REST de l'outil (ex. `POST /api/now/table/incident`); `consigner` y ajoute le
  dernier fait (commentaire public → *comments*, note interne → *work notes*, changement d'état → transition);
  `billet` et les listes relisent l'outil et refont l'historique en faits;
- authentification par client OAuth 2.0 à secret en coffre, jamais dans le dépôt; hébergement de l'outil au Canada
  (Q-14.1); délais toujours jugés par `ReglesDuSoutien` sur l'historique relu, pour que le rapport ne dépende pas des
  calculs de l'outil;
- l'adaptateur passe le **même contrat** `ContratDeLaBilletterie` contre un bac à sable de l'outil (essai
  d'intégration), comme le JDBC contre PostgreSQL. Les gestes de l'outil faits hors de Télésoin y paraissent à la
  relecture. Alertmanager peut en outre notifier l'outil directement (récepteur supplémentaire, `continue: true`).

Aucun adaptateur tiers n'est réalisé : aucun outil n'est désigné.

## Options écartées

- **Attendre l'ITSM de l'organisme** : 14.1 et 14.2 resteraient sans mécanisme ni preuve; rien n'empêche de le
  brancher ensuite derrière les ports.
- **Étendre le registre des incidents** : ses signaux viennent d'Alertmanager, sans personne, sans établissement, et
  ne se modifient pas; une demande a un demandeur, un établissement, des commentaires et un cycle — les mêler
  brouillerait le rapport des incidents et la sécurité au niveau des lignes. Le lien se fait par la suite des signaux.
- **Réutiliser l'accès de soutien (ADR-0037)** : il autorise une lecture bornée, décidée par l'établissement; une
  demande de soutien est l'inverse (l'établissement demande, le soutien traite). L'accès continue de citer la
  référence du billet, désormais un numéro `SOU-…` réel.
- **Catégories et priorités en référentiel d'établissement** : la file du soutien est commune à tous les
  établissements, et les priorités sont celles du Contrat; un établissement qui renommerait « P1 » changerait le
  sens d'un engagement contractuel.
- **État en colonne mise à jour** : l'historique en ajout seul est la preuve; un état dupliqué pourrait le contredire.
- **Délais codés en dur ou par défaut inventés** : les cibles sont des réglages, avec les seules valeurs écrites au
  Devis et au Contrat; le délai de réouverture, que rien ne fixe, reste vide.
- **Compter toutes les cibles à l'horloge** (comme ADR-0100 pour P1/P2) : le Contrat exprime P3/P4 en heures de
  soutien; les compter à l'horloge rendrait des échéances fausses de nuit et en fin de semaine.
- **Numéro par séquence PostgreSQL** : une séquence ne repart pas à 1 chaque année et ne dit pas l'année; le compteur
  par année le fait sous verrou de ligne.
- **Pièce jointe à la demande** : les pièces jointes existantes appartiennent au dossier d'un usager (chiffrées, sous
  ses droits); en joindre à une demande de soutien inviterait des renseignements de santé dans la billetterie. Non
  réalisé; la description invite à n'en inscrire aucun.

## Conséquences

- Positives : 14.1 et 14.2 ont leur mécanisme — numéro de référence, suivi jusqu'à fermeture, prise en charge,
  priorité, résolution, réouverture — éprouvé du domaine à PostgreSQL et aux écrans; les délais du Contrat sont
  calculés en heures de soutien et jugés en continu; les alertes P1/P2 ouvrent une demande d'elles-mêmes; le rapport
  13.8 a enfin une source pour les **délais de prise en charge** (ADR-0100 n'avait que le rétablissement).
- Négatives : deux tables de plus en ajout seul (volume : quelques milliers de demandes par an); les jours fériés sont
  à prolonger chaque année (à l'écran « Jours fériés du contrat » depuis ADR-0192); les demandes de la supervision écrivent sous le contournement
  `EXPLOITATION`, inventorié; la liste « non fermées » relit l'historique complet de chaque demande.
- Reste — **organisation** : la **ligne sans frais**, l'adresse et le portail de soutien (Q-14.1), les **heures de
  soutien technique** et l'**astreinte** des niveaux 1 et 2 (Q-14.2), le **personnel** francophone, les noms de la
  matrice d'escalade (Q-14.3) et les points de contact 24/7 (14.5) ne relèvent pas du code. Les critères restent 🟡 :
  le mécanisme logiciel est livré et prouvé, le service humain n'existe pas encore.
