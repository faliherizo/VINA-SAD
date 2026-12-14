# ADR-0244 — Compte de l'usager : invitation à usage unique, un compte par établissement, identifiant attribué

- **Statut** : Accepté le 2026-12-12, avec la liaison d'un compte de proche aidant (mise en œuvre par US-641 à US-649)
- **Date** : 2026-12-12
- **Story** : US-638 (ligne « 26 nonies » de `03_roadmap_stories/05_stories_restantes.md`)
- **Étude** : [`analyse/compte-de-l-usager.md`](../../compte-de-l-usager.md)
- **Exigences** : Devis 18.3, 18.5, 18.6, 18.11, 18.13, 18.14, 16.13, 16.15, 16.18, 19.7, 7.6
- **S'appuie sur** : ADR-0025 (fédération par établissement, sessions limitées à l'enrôlement), ADR-0028 (consentements
  par finalité), ADR-0090 et ADR-0223 (cloisonnement), ADR-0130 (tentatives sur compte inconnu), ADR-0158 (identité
  fédérée `iss` + `sub`), ADR-0168 (second facteur), ADR-0235 (Keycloak de démonstration), ADR-0243 (fusion)
- **Migrations** : aucune dans cette décision. Les tables d'invitation viendront avec US-642
- **Attente externe** : ⛔ SQIN (entente avec le ministère de la Cybersécurité et du Numérique) pour l'option fédérée

## Contexte et problème

L'agrégat `CompteUtilisateur` distingue l'identifiant de connexion et l'identité métier, précisément pour que
l'usager se connecte sous un identifiant lisible et soit reconnu par l'UUID de sa fiche (`AccesAuDossier`). Mais
**aucune voie de production n'ouvre un tel compte**. Les six voies de création de la fiche (saisie, dossier clinique,
fichier, index patient, interrogation de l'index, démarrage) n'ouvrent aucun compte. L'écran d'administration pose
`identifiant_metier` = identifiant de connexion, ce qui produit un compte d'usager sans accès à son dossier. Seul le
jeu de démonstration (Liquibase 022) contient un compte d'usager fonctionnel. L'invitation par lien à usage unique est
annoncée dans `OuvrirUnAdministrateurDEtablissement`, mais elle n'a jamais été livrée.

Questions à trancher :

1. quand et par qui le compte s'ouvre;
2. comment l'usager reçoit son accès sans qu'aucun secret voyage en clair ni soit connu d'un tiers;
3. comment un même usager, suivi par deux établissements, garde des comptes cloisonnés;
4. quelle place pour l'identité numérique gouvernementale.

## Options considérées

### Déclenchement

1. **Ouvrir le compte à la création de la fiche.** Écartée : les imports (HL7, fichier, démarrage) créent des
   cohortes, donc des comptes dormants par milliers. Cela contredit la minimisation et 18.3, et ignore la finalité
   « portail » consentie (16.18).
2. **Inscription publique en libre-service.** Écartée : elle oblige à vérifier une identité à distance sans gage
   fiable, et elle ouvre l'énumération (« ce NAM est-il suivi ici ? »).
3. **Geste explicite du personnel, « Inviter au portail », sous consentement « portail » (retenue).** Nouvelle
   permission `usager.comptes.inviter`. L'import peut seulement proposer l'invitation.

### Remise de l'accès

1. **Mot de passe provisoire communiqué par le personnel** (le mécanisme actuel des comptes administrés). Écartée :
   le secret est connu de deux personnes (18.11), et il est souvent dicté ou écrit.
2. **Lien seul par courriel.** Écartée : une boîte partagée ou une adresse périmée suffit à prendre le compte.
3. **Invitation en deux parties sur deux canaux (retenue).** Un jeton de 128 bits dont seule l'empreinte est conservée,
   à usage unique, d'une durée de 72 h par défaut, envoyé par courriel ou texto. S'y ajoute un code de remise donné
   en personne, au téléphone ou par lettre. L'activation exige le code et la date de naissance de la fiche. La
   réponse est indifférenciée, les tentatives sont freinées, et 5 échecs révoquent l'invitation. Le NAM n'est jamais
   demandé, parce que c'est un identifiant et non un secret.

### Identifiant de connexion et multi-tenant

1. **Le courriel comme identifiant.** Écartée : `compte_utilisateur.identifiant` est une clé **globale**, et le refus
   « déjà pris » révélerait à un établissement qu'une personne a un compte dans un autre.
2. **Une identité de personne commune aux établissements, rattachée à plusieurs dossiers.** Écartée : elle rompt
   l'invariant « un compte, un établissement » et le cloisonnement, et un lien entre établissements est déjà un
   renseignement de santé.
3. **Un compte par établissement, identifiant attribué par le système, non nominatif (retenue).** L'usager suivi par
   deux établissements a deux comptes, sans aucun lien entre eux.

### Identité gouvernementale

1. **Rapprochement automatique par NAM ou attributs transmis.** Écartée : c'est un provisionnement à la volée, déjà
   refusé par `SeConnecterParFederation`, et contraire à 18.2.
2. **Usagers dans l'annuaire de l'établissement (Entra ID).** Écartée : l'usager n'y est pas, par conception
   (`PolitiqueDAuthentification`).
3. **SQIN en option, liée établissement par établissement à l'activation (retenue comme cible).** Liaison
   `iss` + `sub` (ADR-0158) créée seulement après la preuve qu'apporte l'invitation. La garantie attestée peut tenir
   lieu du second facteur. ⛔ Entente externe; une doublure Keycloak « citoyen » sert en démonstration.

## Décision

Le compte de l'usager s'ouvre **uniquement par l'activation d'une invitation à usage unique**, émise par un geste du
personnel autorisé sous consentement « portail ». L'activation donne un compte **de l'établissement de l'invitation**,
avec `identifiant_metier` = UUID de la fiche, `ROLE_TS_USAGER`, un **identifiant de connexion attribué** et un **mot de
passe choisi par l'usager**. Le second facteur est proposé ou imposé, selon un paramètre de l'établissement.
L'écran d'administration cesse d'accorder `ROLE_TS_USAGER`. Le proche et le représentant ont leur propre compte, ouvert
de la même façon, et accèdent par consentement : jamais par le compte de l'usager. Le compte suit le dossier conservé
après une fusion et se suspend à la fin du suivi.

**Liaison d'un compte de proche aidant (décision du 2026-12-12).** Le compte d'un proche aidant se lie à celui de
l'usager par le mécanisme qui existe déjà : un consentement actif de l'usager, dont la portée couvre l'action
(`AccesAuDossier`, ADR-0028), révocable avec effet immédiat. Deux voies : inviter un nouveau proche (même invitation
à usage unique, compte `ROLE_TS_PROCHE` de l'établissement) ou lier un compte de proche **déjà ouvert** dans
l'établissement, choisi par autocomplétion dès trois lettres (`ProchesConnus`, US-603, ADR-0239). La liaison ne
partage jamais le compte de l'usager (18.6) et se consigne au journal; le proche ne voit pas les autres proches.

**Nombre de proches liés : illimité (décision du 2026-12-12).** Aucun plafond, comme aujourd'hui : un plafond fixe
(2, le père et la mère) bloquerait des cas légitimes (beau-parent, tuteur en plus des parents, plusieurs enfants
aidant un parent âgé). Chaque liaison reste soumise au consentement de l'usager et révocable. Des parents séparés ont
chacun leur compte et leur consentement; aucun ne voit l'autre ni ses échanges.

**Accord explicite et demande d'accès par l'usager (décision du 2026-12-12).** L'invitation exige toujours l'**accord
explicite** de l'usager à la finalité « portail » : le silence ne suffit pas, l'accès au portail ouvrant la lecture de
renseignements de santé à distance. Cet accord se donne de deux façons :

1. **Par le personnel** : l'intervenante consigne l'accord, puis invite (US-642).
2. **Par l'usager lui-même** : un formulaire public « Demander l'accès au portail » (nom, date de naissance, courriel,
   case d'accord explicite). La réponse est **toujours la même**, qu'une fiche corresponde ou non (anti-énumération),
   avec frein des tentatives et défi anti-robot. La demande n'ouvre **aucun compte** et n'envoie rien d'elle-même : elle
   entre dans une file de l'établissement. Si nom et date de naissance concordent avec une seule fiche **et** que le
   courriel saisi est celui déjà inscrit à la fiche, l'accord est consigné (source « demande de l'usager ») et
   l'invitation part par courriel à cette adresse; sinon, la demande attend qu'une intervenante la rapproche ou la
   rejette. Le lien du courriel ne suffit pas : l'activation (US-643) redemande la date de naissance et impose
   l'enrôlement du second facteur pour un compte venu d'une demande, faute de code remis en personne.

Écarté : l'ouverture d'un compte dès le formulaire (création non vérifiée, énumération), et l'envoi à un courriel non
inscrit à la fiche (prise de contrôle par un tiers qui connaît le nom et la date de naissance).

**Canaux de remise (mise en œuvre US-644, 2026-12-12).** Le lien d'activation et le code de remise ont chacun leur
canal : courriel (à la seule adresse de la fiche), texto (au seul téléphone de la fiche), lettre imprimée, ou écran
(code QR du lien, code affiché une seule fois). Règle des deux canaux, tenue par `RemiseDeLInvitation` : un lien envoyé
à distance voyage sans son code, et le code ne part **jamais** par courriel (une boîte partagée ne doit pas suffire);
un lien remis en main propre emporte son code. Une invitation de proche se remet en main propre, la fiche ne portant
pas ses coordonnées. La remise à distance part **avant** l'enregistrement de l'invitation : un envoi qui échoue n'en
laisse aucune active. Les messages (fr-CA, en-CA, texte brut et HTML, marque VINA seule, aucune donnée clinique)
partent de l'expéditeur de l'établissement (paramètre `expediteurDesInvitations`), à défaut de celui de la plateforme.
Le journal garde les deux canaux, jamais le jeton, le code ni la coordonnée. Le texto n'a pas de fournisseur
(⛔ Q-638e) : indisponible par défaut et dit au démarrage; simulé vers la boîte de démonstration hors profil `prod`
(`telesoin.invitations.texto=simule`).

## Conséquences

- **Positives** : aucun secret connu d'un tiers (18.11); aucun compte dormant; aucune surface publique d'énumération;
  cloisonnement intact entre établissements; parcours identique sur le web et sur mobile; voie ouverte vers le SQIN
  sans refonte.
- **Négatives** : l'usager suivi par deux établissements gère deux identifiants, jusqu'au SQIN; la remise du code
  demande un geste humain; l'identifiant attribué est moins mémorable qu'un courriel. L'appareil mobile le retient,
  et la lettre le rappelle.
- **À faire** : US-641 (correctif), US-642 à US-645 et US-647 (parcours et cycle de vie), US-646 (représentation,
  sous réserve des réponses de l'organisme), US-648 (énumération), US-649 (SQIN, ⛔).
- **Documents à réaligner** : modèle IAM (`20_modele_de_gestion_des_identites_et_des_acces.md` § 2), commentaire de
  `GererLesComptes`, matrice 18.6 et 18.11 (avec US-641).

## Avenant US-648 (2026-12-12) — anti-énumération entre établissements (E10)

- **Problème** : l'identifiant de connexion est une clé **globale**; « L'identifiant « x » est déjà pris » apprenait à
  l'administration d'un établissement qu'un compte porte cet identifiant ailleurs, et citait la valeur. La passe
  d'intrusion a aussi mesuré un **oracle de délai** à la connexion : l'empreinte leurre d'un compte inconnu était figée
  à BCrypt 10 tours, les comptes réels à 12 (~78 ms contre ~274 ms).
- **Options** : (1) refus neutre, unicité globale conservée; (2) unicité par établissement, clé
  `(etablissement, identifiant)`; (3) statu quo documenté.
- **Décision** : (1). Refus typé `IdentifiantIndisponible` (« Identifiant indisponible : choisissez-en un autre. »,
  fr-CA/en-CA), le même octet pour octet ici et ailleurs, sans écho, à l'écran des comptes comme chez l'exploitant;
  une seule lecture d'unicité pour tous les cas. Un geste d'administration sur un compte d'un autre établissement
  répond « Compte introuvable » (404), comme pour un compte inexistant. L'empreinte à vide est calculée par le port
  (`EmpreinteMotDePasse.eprouverAVide`), au coût des comptes réels, au lieu d'une constante qui vieillit.
- **Écartées** : (2) exige de connaître l'établissement avant l'authentification et de refaire la clé primaire de
  `compte_utilisateur` (PostgreSQL et SQL Server), les liaisons institutionnelles et le registre des tentatives —
  structurel, proposé en suite; (3) laisse l'écart E10 ouvert.
- **Conséquences** : l'administration sait encore qu'un identifiant est indisponible, jamais où; l'essai
  `telesoin-pentest/tests/11-enumeration.test.mjs` rejoue création, activation et délai (médianes, 1,5 × et 50 ms).

## Avenant US-650 (2026-12-12) — demande d'accès au portail par l'usager

- **Problème** : mettre en œuvre la seconde voie de l'accord explicite (ci-dessus) sans ouvrir d'oracle d'existence
  d'une fiche, sans test visuel inaccessible, et sans code de remise, puisque personne ne le remet en main propre.
- **Établissement visé** : le formulaire liste publiquement les établissements **en service** (code et nom, ceux que
  l'écran de connexion nomme déjà par ses offres de fédération), présélectionne celui de `?etablissement=CODE` ou le
  seul offert. Un code inconnu ou hors service reçoit le même accusé et ne dépose rien. Écartée : la résolution par
  l'hôte, absente du socle.
- **Anti-énumération** : le dépôt (`POST /api/demandes-d-acces`, public) ne lit **aucune** fiche; il range la demande
  et répond toujours `202 {"statut":"RECUE"}`. Seules la forme de la saisie (400) et le frein (429) diffèrent, et ni
  l'une ni l'autre ne dépend des données. La concordance se fait **hors de la requête**, chaque minute, par
  l'ordonnanceur (`TraiterLesDemandesDAcces`, sous verrou), ce qui retire aussi l'oracle de délai.
- **Défi anti-robot** : preuve de travail signée (HMAC-SHA256 d'un instant et d'un aléa, valide 10 min, à usage
  unique, difficulté 16 bits) que le navigateur résout seul, plus un champ piège invisible. Aucun casse-tête visuel ni
  cognitif (WCAG 2.2, 3.3.8), aucun tiers (pas de reCAPTCHA). Un défi faux est ignoré en silence, avec le même accusé.
  Avec plusieurs instances, la clé est partagée (`telesoin-demandes-d-acces-cle-du-defi` au Key Vault).
- **Frein** : 5 envois par adresse et par heure, 500 pour toute la plateforme, comptés sous une clé propre au
  formulaire : une adresse partagée (CLSC) ne mêle pas ses connexions à ses demandes.
- **Accord et invitation** : la concordance unique (prénom, nom et date de naissance normalisés, sans accents ni
  traits d'union, **et** courriel égal à celui de la fiche) consigne l'accord « portail » au moyen
  `DEMANDE_D_ACCES_AU_PORTAIL` (par « systeme », ou par l'intervenante qui rapproche), puis émet l'invitation d'origine
  `DEMANDE_DE_L_USAGER`. Tout ce qui ferait échouer l'invitation (compte ouvert, invitation active, fiche sans
  courriel, courriel ou adresse publique indisponibles) se vérifie **avant** l'accord. Un refus laisse la demande en
  file, examinée une seule fois.
- **Canal du code pour ce parcours** : aucun. Le lien seul part au courriel de la fiche (`PartDeLInvitation.
  LIEN_SANS_CODE`, `…/activation#jeton=…&demande=1`); `OrigineDeLInvitation.exigeLeCodeDeRemise()` est faux pour
  cette origine : l'activation compare toujours le code (temps constant) mais n'en tient pas compte, exige la date de
  naissance et impose le second facteur. L'écran d'activation masque le champ du code.
- **File du personnel** : écran « Demandes d'accès au portail » sous `usager.comptes.inviter` : lecture paginée,
  rapprochement d'une fiche par autocomplétion, rejet motivé; chaque geste au journal. Délai de conservation :
  paramètre `delaiDesDemandesDAccesEnJours` du module « usager » (DYN-05, 30 j, 1 à 365), puis épuration.
- **Écartées** : envoi direct depuis la requête publique (oracle de délai, couplage au relais SMTP); code de remise
  par courriel (une boîte partagée suffirait); CAPTCHA visuel ou tiers (accessibilité, données à un tiers).

## Avenant US-647 (2026-12-12) — le compte de l'usager à la fusion de dossiers (E8)

- **Problème** : la fusion (ADR-0065, ADR-0243) ne touchait pas aux comptes : le compte dont `identifiant_metier`
  nomme le dossier versé n'ouvrait que ce dossier, plus vivant; si les deux dossiers avaient un compte, la même
  personne en gardait deux; les consentements à ses proches restaient au dossier versé.
- **Identité de la session — options** : (1) la résoudre dans `AccesAuDossier` à chaque décision d'accès; (2) la
  résoudre à l'ouverture de session, au seul point qui compose l'identité (`OuvrirUneSession.ouvrirPourDeBon`, commun
  au mot de passe, au second facteur et à la fédération); (3) réécrire `identifiant_metier` à la fusion.
- **Décision** : (2). Pour un compte `ROLE_TS_USAGER`, la session porte le **dernier dossier conservé** de la chaîne
  (`ReseauDesFusions`, lu par le port `DossiersEnVigueur` sous le contexte système de l'établissement du compte), et
  le journal des authentifications le dit (« session ouverte au dossier conservé »). La session garde aussi
  l'identité du compte lui-même (`identiteDuCompte`) : le filtre de chaque requête et la voie temps réel relisent le
  compte par elle, et coupent la session si le réseau ne mène plus au dossier qu'elle a ouvert — une fusion annulée
  ferme aussitôt la session ouverte sur l'autre dossier. Une fusion décidée pendant une session la laisse sur le
  dossier versé jusqu'à la prochaine connexion (lecture seule, sans risque).
- **Écartées** : (1) ferait du domaine, fonction pure de l'identité reçue, un lecteur du réseau des fusions à
  chacun de ses dizaines d'appels, et laisserait deux identités à comparer; (3) n'est pas annulable sans perte (un
  compte qui a changé deux fois de dossier) et contredit la fusion logique.
- **Deux comptes** : le compte du dossier versé (et de ceux déjà versés en lui) est **suspendu** pour un motif typé
  (`MotifDeSuspension.FUSION_DE_DOSSIERS`, table `suspension_de_compte`); son titulaire est avisé par courriel au seul
  courriel de la fiche, par la messagerie des invitations (US-644, part `AVIS_DE_FUSION` : lien de connexion seul,
  aucune donnée clinique ni nom de l'autre dossier); sans courriel, relais ou adresse publique, rien ne part et la
  fusion n'en est pas empêchée (compte au journal). L'autre compte reçoit un avis à sa connexion
  (`avis_au_compte`, « AUTRE_COMPTE_SUSPENDU »); un compte seul redirigé reçoit « DOSSIER_REGROUPE ». Aucun canal
  nouveau.
- **Consentements aux proches (ADR-0028)** : **reportés** au dossier conservé, plutôt que redemandés : le
  consentement actif du versé est révoqué (« Reporté au dossier conservé par la fusion des dossiers ») et un
  consentement identique est accordé au conservé, sauf si celui-ci en a déjà un actif pour ce proche (le sien prime).
  Un nouveau recueil couperait le proche sans que l'usager l'ait voulu; laissé au versé, le consentement ne serait
  plus révocable par l'usager, dont la session ouvre le conservé — or ADR-0028 le veut révocable à tout moment. Chaque
  report est gardé (`report_de_consentement`).
- **Annulation** : dans la même transaction que la décision, elle lève les suspensions que **cette** fusion a
  causées et réactive les comptes, rend au versé les consentements reportés que l'usager n'a pas révoqués entre-temps
  (et révoque le report au conservé), avise chaque compte touché d'un « FUSION_ANNULEE ». Rejouée, elle ne refait
  rien. La file des doublons montre l'effet de chaque fusion sur les accès (`VueEffet`), et le journal de la décision
  le précise sans nom ni NAM.
  La transaction passe par un port du module usager (`DecisionEnUnBloc`), branché à la composition sur la transaction
  unique de la continuité : le module usager ne dépend pas du module planification (ModulesDeclaresArchitectureTest).
- **Conséquences** : Liquibase 380 (PostgreSQL) et 381 (SQL Server), trois tables cloisonnées; points d'entrée
  `GET /api/mes-avis-de-compte` et `POST /api/mes-avis-de-compte/{avis}/lu` (compte lu dans la session, jamais dans la
  requête); encart « Avis sur votre compte » à « Mon suivi ». Essais : domaine, application, BDD CE-01 à 07, contrats
  des dépôts et HTTP sur PostgreSQL et SQL Server, Karma, e2e CF-1 à 6.

## Avenant US-645 (2026-12-13) — cycle de vie du compte de l'usager (E6, E7)

- **Réémission** : `POST /api/registre-usagers/{usager}/portail/invitations/reemission` (permission
  `usager.comptes.inviter`, accord « portail » exigé) émet une invitation de l'usager, la remet par les canaux choisis
  (US-644), puis **seulement une fois la remise faite** révoque l'invitation active précédente de l'usager (celles des
  proches ne bougent pas) : un envoi en échec laisse la précédente utilisable. Acte `REEMETTRE_L_INVITATION`.
- **Reprise du compte** : activée, une invitation réémise dont la fiche a déjà un compte **reprend** ce compte au lieu
  d'en ouvrir un second : même identifiant de connexion, nouveau mot de passe (politique), verrou levé, second facteur
  et consentements conservés; l'invitation est consommée au nom de ce compte. Le second facteur imposé ne se relâche
  jamais (imposé par les règles **ou** à l'ouverture). Déjà inscrit, l'activation rend `secondFacteur: "INSCRIT"` et
  n'ouvre aucune session d'enrôlement. Compte suspendu entre-temps : refus indifférencié d'US-643, rien de consommé.
  Acte `REPRENDRE_LE_COMPTE_PAR_LA_REEMISSION`, au nom du titulaire.
- **« Mot de passe oublié » — options** : (1) point d'entrée public dédié, par identifiant de connexion ou courriel;
  (2) la demande d'accès d'US-650, telle quelle; (3) réémission automatique dès la concordance.
  **Décision** : (2) + (3) **en option**. Le lien « Mot de passe oublié ? » de l'écran de connexion ouvre le formulaire
  d'US-650 (même accusé `202`, même délai, même examen hors requête), présenté en mode « oubli » : aucune surface
  publique nouvelle, et l'anti-énumération d'US-648 est héritée. Quand la fiche concordante a déjà un compte,
  l'acceptation **réémet** au lieu d'inviter (aucun accord reconsigné, lien seul au courriel de la fiche, l'active
  précédente révoquée). La concordance automatique ne réémet que si l'établissement a ouvert le libre-service (DYN-05
  `reemissionEnLibreService`, module « usager », **faux par défaut**, comme le recommande l'étude); sinon la demande
  attend l'intervenante. **Écartées** : (1) ajoute une surface d'énumération par identifiant et un second circuit à
  freiner; (3) par défaut enverrait un lien de reprise sur la seule foi de l'identité et du courriel, sans personne
  pour le voir.
- **Second facteur** : `POST /api/registre-usagers/{usager}/portail/compte/second-facteur/reinitialisation`
  (permission `usager.comptes.inviter`) exige une `VerificationDIdentite` : `EN_PERSONNE` (pièce avec photo attestée)
  ou `QUESTIONS_VERIFIEES` (réponses comparées aux empreintes des questions de récupération; un échec compte et peut
  les verrouiller). Le mode va au journal (`REINITIALISER_LE_SECOND_FACTEUR_DE_L_USAGER`), jamais les réponses; la
  lecture des énoncés est elle-même journalisée (`CONSULTER_LES_QUESTIONS_DE_L_USAGER`). L'usager en inscrit un
  nouveau à sa connexion suivante.
- **Fin du suivi — options** : (1) brancher la suspension et la réactivation dans chaque cas d'utilisation qui clôt
  ou ouvre un épisode (inscription au suivi, prise en charge, import); (2) un ordonnanceur qui compare l'état des
  comptes au suivi des fiches. **Décision** : (2), toutes les 5 minutes par défaut (`OrdonnanceurDeLaFinDesSuivis`,
  ShedLock), par établissement en service : le compte actif d'une fiche sans épisode ouvert dont le dernier épisode est
  clos depuis le délai DYN-05 `delaiDeSuspensionApresLeSuiviEnJours` (30 j par défaut, 1 à 365) est suspendu
  (`FIN_DU_SUIVI`, cause = l'épisode); un épisode rouvert lève cette suspension (réactivation en 5 minutes au plus).
  Le module usager lit le suivi par un port étroit (`SuivisDesFiches` : ouvert ou date de la dernière clôture), sans
  entité d'épisode. **Écartée** : (1) coupler trois modules à celui des comptes, et oublier la prochaine voie
  d'ouverture d'épisode.
- **Décès** : le signal `DECES` reçu par l'interface ADT (US-521) suspend **sur-le-champ** le compte (`DECES`, cause =
  le changement de situation) et révoque toutes les invitations actives de la fiche, proches compris; son annulation
  par la source (A13) lève cette suspension-là, les invitations révoquées restant révoquées. Le module d'interfaçage
  ne connaît pas les comptes : il appelle un port (`ComptesAuxChangementsDeSituation`) branché à la composition.
- **Règles communes** : une suspension levée ne réactive le compte que si aucune autre n'est en vigueur (une fin de
  suivi levée ne rouvre pas le compte d'un usager décédé). Un compte suspendu ne se réémet ni ne s'invite
  (`CompteDUsagerSuspendu`). Actes `SUSPENDRE_LE_COMPTE_DE_L_USAGER` et `REACTIVER_LE_COMPTE_DE_L_USAGER`, motif et
  nombre d'invitations révoquées en précision.
- **Conséquences** : Liquibase 382 (PostgreSQL) et 383 (SQL Server) : motifs `FIN_DU_SUIVI` et `DECES` admis par la
  contrainte de `suspension_de_compte`, index (établissement, compte); aucune table nouvelle. La carte « Accès au
  portail » de la fiche montre le compte (identifiant, état, motif et date de suspension, second facteur) et ses
  gestes; l'écran de connexion offre « Mot de passe oublié ? ». Essais : domaine, application, BDD CE-01 à 07,
  contrats des lectures et HTTP sur PostgreSQL et SQL Server, Karma, e2e.
- **Reste** : la réémission et la réinitialisation du second facteur ne visent que le compte de l'usager, non celui
  d'un proche (à traiter avec US-646). La levée des suspensions de fusion (US-647) suit désormais la même règle : le
  compte ne se réactive que si aucune autre suspension (un décès, par exemple) ne le tient encore.

## Avenant US-646 (2026-12-14) — représentation, inaptitude et mineur

Décidé dans [ADR-0263](ADR-0263-representation-inaptitude-et-mineur.md). En résumé, pour ce qui touche au compte de
l'usager :

- **Inaptitude** consignée à la fiche (`POST /api/registre-usagers/{usager}/representation/inaptitude`) : l'usager
  n'est plus invité ni accepté par la demande d'accès (`UsagerInapte`, 422), son compte est suspendu au motif
  `INAPTITUDE` (contrainte de `suspension_de_compte` élargie), ses invitations à lui révoquées, celles des proches
  gardées. Levée, elle lève cette suspension seule (règle commune de l'avenant US-645).
- **Mineur** sous le seuil d'âge (DYN-05 `seuilDAgeDuCompteDeLUsager`, 14 ans) : même refus (`UsagerSousLeSeuilDAge`);
  c'est le titulaire de l'autorité parentale ou le tuteur qui est invité, comme représentant.
- **Représentant** : son propre compte `ROLE_TS_PROCHE`, ouvert par une invitation de portée « représentation »
  (colonne `invitation_au_portail_usager.representation`) ou lié s'il existe déjà; le consentement de portée
  « représentation » (colonne `consentement.representation`) naît à l'activation ou à la liaison. Jamais le compte de
  l'usager.
