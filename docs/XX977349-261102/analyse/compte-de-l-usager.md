# Compte de l'usager (ou patient) : création en toute sécurité, dans chaque tenant

> Étude **US-638** (ligne « 26 nonies » de [`05_stories_restantes.md`](03_roadmap_stories/05_stories_restantes.md)),
> 2026-12-12. Aucun code de production n'est modifié. La décision structurante est consignée dans
> [ADR-0244](05_gouvernance/adr/ADR-0244-compte-de-l-usager-par-invitation-a-usage-unique.md). Les chemins de code
> sont relatifs à `telesoin/telesoin-api/` (`A/` = `telesoin-application/src/main/java/ca/vinaitsolution/telesoin/application/`,
> `D/` = `telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/`).

## 0. En bref

- **La prémisse de la story ne tient pas dans le code.** Aucun compte n'est ouvert à l'inscription de l'usager.
  `GererLesUsagers` crée ou met à jour la **fiche**, jamais un compte. Les seuls comptes d'usager qui existent sont
  ceux du jeu de démonstration (`louise.tremblay`, Liquibase `022-comptes-de-demonstration.sql`, contexte `demo`).
- **Aucune voie de production ne produit un compte d'usager utilisable.** L'écran d'administration des comptes accepte
  le rôle `ROLE_TS_USAGER`, mais il pose `identifiant_metier` = identifiant de connexion. Or le domaine ne reconnaît
  l'usager que si l'identifiant de la session est l'UUID de sa fiche. Un tel compte s'ouvre, mais n'accède à aucun
  dossier.
- **Le lien d'activation à usage unique est annoncé, jamais livré** : `A/identite/OuvrirUnAdministrateurDEtablissement.java`
  le renvoie aux gabarits de notification (US-209).
- Les **fondations** sont là et se réutilisent : agrégat de compte à deux identités, verrouillage, frein de débit,
  réponse indifférenciée, second facteur TOTP, journal des authentifications, liaison fédérée `iss` + `sub`,
  consentements par finalité (dont la finalité « portail »), passerelle de courriel SMTP.
- **Parcours recommandé** : un geste explicite du personnel (« Inviter au portail ») ouvre une **invitation à usage
  unique**, de courte durée et en deux parties (un lien par courriel ou texto, un code remis en personne ou par un
  second canal). L'usager prouve son identité (code de remise et date de naissance), reçoit un **identifiant attribué
  par le système** et choisit lui-même son mot de passe. Un compte par établissement. L'identité numérique
  gouvernementale viendra en option, liée établissement par établissement (⛔ entente gouvernementale).
- **Neuf stories** sont proposées, de US-641 à US-649 (§ 6).

## 1. L'existant, vérifié dans le code

### 1.1 Création de la fiche : six voies, aucune ne crée de compte

| Voie | Code | Source enregistrée |
|---|---|---|
| Saisie à l'écran | `A/usager/GererLesUsagers.java` `creer` | `SAISIE_MANUELLE` |
| Rapatriement du dossier clinique | `GererLesUsagers.rapatrier` (rapprochement par NAM, arbitrage des écarts) | `DOSSIER_CLINIQUE` |
| Fichier d'usagers | `GererLesUsagers.importerUnFichier` | `FICHIER` |
| Index patient (HL7 A28/A04, ADR-0065) | `A/interfacage/SynchroniserAvecLIndexPatient.java` l. 126 | `INDEX_PATIENT` |
| Interrogation de l'index | `A/interfacage/InterrogerLIndexPatient.java` l. 194 | — |
| Dossiers de démarrage (ADR-0128) | `A/demarrage/ImporterLesDonneesDeDemarrage.java` l. 148 | `FICHIER` |

Toutes ces voies appellent `Usager.inscrire` (`D/usager/Usager.java`). Aucune n'appelle `CompteUtilisateur.ouvrir`.
Les seuls appels de production à `CompteUtilisateur.ouvrir` se trouvent dans `GererLesComptes` (écran
d'administration), `OuvrirUnAdministrateurDEtablissement` et `AmorcerLeCompteDExploitation` (ADR-0053).

Le commentaire de `A/identite/GererLesComptes.java` (l. 96-98) dit : « Le compte d'un usager, lui, est ouvert à
l'inscription, où l'on connaît le dossier auquel il se rattache ». Rien ne le réalise. Le modèle IAM
([`20_modele_de_gestion_des_identites_et_des_acces.md`](05_gouvernance/20_modele_de_gestion_des_identites_et_des_acces.md)
§ 2) donne la création « Établissement », avec un « mot de passe provisoire à changer ». Ces deux textes sont à
corriger (US-641) — corrigés le 2026-12-12, et l'écran d'administration refuse désormais ce rôle.

### 1.2 Ce que le compte sait faire

| Élément | Où | Constat |
|---|---|---|
| Deux identités | `D/identite/CompteUtilisateur.java` (`identifiant`, `identifiantMetier`); colonne `compte_utilisateur.identifiant_metier` (Liquibase 021) | L'usager se connecte sous un identifiant lisible; le domaine le reconnaît par l'UUID de sa fiche. Conçu pour l'usager, mais seul le jeu de démonstration s'en sert |
| Reconnaissance de l'usager | `D/consentement/AccesAuDossier.java` `estLUsagerLuiMeme` | `ROLE_TS_USAGER` **et** identifiant de session = UUID du dossier. Refus par défaut |
| Un établissement par compte | `CompteUtilisateur` (invariant), `OuvrirUneSession` | L'établissement vient du compte, jamais de l'appelant |
| Identifiant de connexion | `compte_utilisateur.identifiant` **clé primaire globale** (Liquibase 021) | Unique pour **toute la plateforme**, pas par établissement (voir § 4) |
| Mot de passe | `A/identite/PolitiqueDesMotsDePasse.java`, `GererLesComptes` | ≥ 12 caractères, sans règle de composition (NIST); empreinte seule; « à changer » si fixé par un tiers |
| Verrouillage | `CompteUtilisateur` (5 échecs, 15 min par défaut), `SeuilsDeVerrouillage` par établissement | 18.14 ✅ |
| Frein de débit | `A/identite/FreinDesTentatives.java` | Par adresse et par identifiant, 429 + `Retry-After` |
| Anti-énumération à la connexion | `OuvrirUneSession.compteAuthentifie` | Même message, même délai (empreinte calculée à vide). Les tentatives sur un compte inconnu sont journalisées (`ConsulterLesTentativesSurCompteInconnu`, ADR-0130) |
| Second facteur | `A/identite/GererLeSecondFacteur.java`, `D/identite/PolitiqueDAuthentification.java`; ADR-0025, ADR-0168, ADR-0234 | TOTP et codes de secours. **Imposé** aux comptes privilégiés, aux accès locaux et aux partenaires; **facultatif** pour l'usager, le proche et le milieu de vie |
| Connexion institutionnelle | `PolitiqueDAuthentification.refuseLeMotDePasseLocal` | Ne vise que le personnel. L'usager, le proche et le milieu de vie gardent le mot de passe local, par conception |
| Récupération | `A/identite/GererLesQuestionsDeRecuperation.java` | Questions rédigées par la personne; l'administration **vérifie** les réponses, ce qui ne déverrouille rien et reste journalisé. **Aucune réinitialisation en libre-service**, ni sur le web ni sur mobile |
| Réinitialisation | `GererLesComptes.reinitialiserLeMotDePasse` | Par l'administration : mot de passe provisoire **connu de deux personnes**, drapeau « à changer » |
| Désactivation | `GererLesComptes.desactiver` / `reactiver` | Un compte se désactive, il ne s'efface jamais |
| Destruction | `infrastructure/donnees/PerimetreDeLaDestruction.java` l. 226 | Le compte de l'usager est dans le périmètre (`identifiant_metier` = usager) |
| Fédération | `A/identite/SeConnecterParFederation.java`; ADR-0025, ADR-0158 | **Une** configuration par établissement. Aucun provisionnement à la volée. Liaison `iss` + `sub` à la première connexion |

### 1.3 Proche, représentant, consentement

- **Proche aidant** : compte `ROLE_TS_PROCHE` ouvert par l'administration (`GererLesComptes`), puis proposé à la fiche
  dès trois lettres (`A/usager/ProchesConnus.java`, ADR-0206). Son accès au dossier passe par un **consentement
  actif** dont la portée couvre l'action, réévalué à chaque requête (`AccesAuDossier.estUnTiersConsenti`,
  ADR-0028).
- **Représentant légal** : c'est un **libellé** de rôle de personne-ressource (`D/usager/ReferentielsDeLaFiche.java`
  l. 28) et une **qualité de signataire sur place** (`D/signature/QualiteSurPlace.java`). Il ne porte **aucune règle
  d'accès**. Rien ne modélise l'inaptitude, la tutelle, le mandat de protection ni l'âge de l'usager mineur.
- **Finalité « portail »** : elle existe (`D/consentement/TraitementSoumisAuConsentement.PORTAIL`), mais « aucun
  traitement ne la consulte encore » (commentaire de la classe).

### 1.4 Canaux de remise

| Canal | Où | État |
|---|---|---|
| Courriel | `infrastructure/communication/PasserelleCourrielSmtp.java` (port `D/communication/PasserelleDEnvoi`) | Réel |
| Texto (SMS) | `D/communication/CanalCommunication.SMS` | **Déclaré seulement** : aucune passerelle, sauf `PasserelleJournalSeul` (journal) |
| Notification dans l'application | `CanalCommunication.APPLICATION` | Réel, mais suppose un compte déjà ouvert |
| En personne | — | Aucun écran pour remettre un code |

### 1.5 Fournisseur d'identités de démonstration et mobile

- Royaumes Keycloak `telesoin/deploiement/ovh/keycloak/royaumes/telesoin-sq-{cn,at}.json` (ADR-0235) :
  `registrationAllowed`, `resetPasswordAllowed` et `verifyEmail` à faux; `bruteForceProtected` vrai, `failureFactor`
  5. Les comptes (`utilisateurs-de-demonstration.json`) sont ceux du **personnel** (`inf.tremblay`, `dr.gagnon`…).
  **Aucun usager** n'y figure, ce qui est cohérent : l'usager n'est pas dans l'annuaire de l'établissement.
- Application mobile `telesoin/telesoin-mobile` : connexion par mot de passe puis code TOTP ou code de secours
  (`src/ecrans/Connexion.tsx`, `/api/session`, `/api/session/second-facteur`). Changement du mot de passe
  (`ChangerMotDePasse.tsx`) et questions de récupération (`QuestionsDeRecuperation.tsx`). **Aucun écran
  d'activation, aucun lien profond d'invitation, aucun déverrouillage biométrique** (aucune dépendance
  `expo-local-authentication`).

### 1.6 Fusion de dossiers (US-637, ADR-0243)

La fusion est **logique** et annulable. Le dossier versé mène au dossier conservé (`ReseauDesFusions`). **Elle ne
touche pas aux comptes.** Un usager dont le compte vise le dossier **versé** (`identifiant_metier` = UUID du versé)
continuerait de n'accéder qu'au versé, en lecture seule, et pas à son dossier vivant. Aujourd'hui, l'effet est sans
conséquence, faute de compte d'usager en production. Il deviendra réel dès US-643.

**Levé par US-647 (avenant d'ADR-0244, 2026-12-12)** : la session d'un compte d'usager s'ouvre au dernier dossier
conservé; si les deux dossiers ont un compte, celui du versé est suspendu (motif typé), son titulaire avisé par
courriel et l'autre à sa connexion; les consentements aux proches sont reportés au dossier conservé; l'annulation
rétablit l'état antérieur, une seule fois, et coupe la session ouverte sur l'autre dossier.

## 2. Cadre réglementaire et exigences

| Source | Ce qui en découle pour le compte | Certitude |
|---|---|---|
| **Loi sur les renseignements de santé et de services sociaux** (LRSSS, L.Q. 2023, c. 5, en vigueur le 2024-07-01) | Les renseignements tenus par l'établissement relèvent de cette loi. Mesures de sécurité propres à assurer la confidentialité, **journalisation des accès**, droit de la personne d'accéder à ses renseignements, rôle des personnes qui peuvent agir pour elle | Principes : sûrs. **Articles précis : à confirmer** avec le responsable de la protection des renseignements de l'organisme |
| **Loi 25** (L.Q. 2021, c. 25) et **LPRPSP** | Le soumissionnaire, entreprise privée, agit comme **prestataire** de l'organisme : il est lié par l'entente et par les mesures de sécurité exigées. Minimisation, confidentialité par défaut, déclaration des incidents de confidentialité | Sûr dans son principe; la répartition exacte LRSSS / LPRPSP pour le prestataire est **à confirmer** |
| **Code civil du Québec**, art. 14 | Le mineur de **14 ans et plus** consent seul aux soins requis par son état de santé. En deçà, c'est le titulaire de l'autorité parentale ou le tuteur | Sûr pour le consentement aux soins. **L'accès du parent au dossier d'un mineur de 14 ans et plus est à confirmer** sous la LRSSS |
| Régimes de protection du majeur (tutelle, mandat de protection homologué, assistant au majeur, réforme en vigueur le 2022-11-01) | Le représentant agit pour l'usager inapte : il ne se connecte jamais **sous** son identité. Il a son propre compte, assorti d'une preuve de qualité | Principe sûr; preuves à exiger **à confirmer** par l'organisme |
| **Service québécois d'identité numérique** (SQIN, ministère de la Cybersécurité et du Numérique) | Authentification gouvernementale des citoyens, offerte aux organismes par **entente**. Protocole, niveaux de garantie, attributs transmis et admissibilité d'un établissement de Santé Québec : **à confirmer** | ⛔ Externe |
| OWASP ASVS 4.0.3, V2.3.1 et V2.5 | Codes d'activation tirés au hasard, ≥ 6 caractères, **expiration courte**; aucun mot de passe initial envoyé; récupération sans indice ni question de connaissance comme seul gage | Sûr |
| NIST SP 800-63B | Questions de connaissance déconseillées comme facteur; secrets ≥ 8 (ici 12); vérification contre les mots de passe compromis recommandée | Sûr |

**Critères du devis** ([`10_exigences_du_devis.md`](01_analyse/10_exigences_du_devis.md)) :

| Critère | Lien avec le compte de l'usager | État actuel | Après les stories |
|---|---|---|---|
| 18.3 | Les comptes locaux ne sont pas le mécanisme normal pour le **personnel**. Le compte de l'usager est local par nature, hors de l'annuaire | ✅ inchangé | Préciser au modèle IAM |
| 18.5 | MFA imposée aux comptes « non gérés par le service institutionnel », aux comptes privilégiés et aux accès distants | Pour l'usager : facultative | Paramètre de l'établissement (imposer, proposer). **Lecture de 18.5 pour l'usager : à confirmer** (QR) |
| 18.6 | Identifiant unique, aucun compte partagé | 🟡 | Le proche ne se sert jamais du compte de l'usager (§ 3.2) |
| 18.11 | Aucun mot de passe connu d'un tiers à la mise en service | 🟡 | ✅ pour l'usager : il choisit le sien, aucun provisoire |
| 18.13 / 16.13 | Journal des créations, authentifications, changements de privilèges | 🟡 | Actes d'invitation, d'activation, de réémission et de révocation journalisés |
| 18.14 | Force brute, bourrage, pulvérisation | ✅ | Étendu au jeton et au code d'activation |
| 16.15 | Journaux sans renseignement sensible superflu | ✅ | Le jeton n'est jamais journalisé, seule son empreinte est conservée |
| 16.18 | Consentement « portail » | 🟡 (finalité sans traitement) | La finalité « portail » devient la condition de l'invitation |
| 3.1 / 19.7 | Doublons, fusion | ✅ / 🟡 | Le compte suit le dossier conservé (US-647, ✅) |
| 7.6 | Confirmation du service par l'usager (signature sur place, mobile) | 🟡 | Suppose un compte d'usager réel sur mobile |

## 3. Parcours recommandé, par tenant

### 3.1 Parcours nominal

```text
Personnel (inscription / intervenante)        Plateforme                              Usager
──────────────────────────────────────        ──────────                              ──────
1. Fiche existante (6 voies, § 1.1)
2. Consentement « portail » consigné  ──────► vérifie : fiche active, finalité
   (ADR-0028)                                  « portail » accordée, aucun compte actif
3. « Inviter au portail »             ──────► Invitation : jeton 128 bits (empreinte
   choix du canal du lien                      seule en base), code de remise 8 car.,
                                               échéance 72 h (paramètre), 1 seule active
                                       ──────► lien par courriel ou texto ───────────► 4. ouvre le lien
4'. code de remise : affiché à l'écran                                                     (web ou appli,
    une seule fois, remis en personne,                                                       lien profond)
    lu au téléphone ou imprimé (lettre)  ────────────────────────────────────────────► 5. saisit code de
                                                                                          remise + date de
                                       ◄──────────────────────────────────────────────    naissance
                                       6. jeton valide, non échu, non consommé, code
                                          et date justes → sinon refus indifférencié,
                                          échec compté (5 au plus, puis invitation
                                          révoquée)
                                       7. identifiant de connexion attribué ──────────► 8. choisit son mot
                                          (non nominatif, ex. « u7kq-3mpx-9w »)            de passe (≥ 12,
                                                                                          politique de
                                                                                          l'établissement)
                                       9. Compte ouvert : identifiant_metier = UUID ──► 10. second facteur
                                          de la fiche, ROLE_TS_USAGER, établissement       proposé, ou imposé
                                          de l'invitation, mot de passe non « à            par paramètre
                                          changer »; jeton consommé; journal                (TOTP, codes de
                                                                                          secours)
                                                                                     11. connexion web ou
                                                                                         mobile
```

**Choix et raisons** :

| Question | Recommandation | Raison |
|---|---|---|
| Qui déclenche ? | Un **geste explicite** du personnel autorisé (nouvelle permission `usager.comptes.inviter`, rôles de départ : inscription, intervenante). Jamais à la création de la fiche | Les voies d'import créent des cohortes entières (HL7, fichier, démarrage). Ouvrir un compte à chacune créerait des comptes dormants, contre la minimisation et contre 18.3. Le portail est aussi une **finalité consentie** (16.18) |
| Demande de l'usager | Passe par son équipe (téléphone, visite), qui fait le geste. **Pas d'inscription publique en libre-service** | Une inscription publique obligerait à vérifier l'identité à distance, sans gage fiable, et ouvrirait une surface d'énumération (« ce NAM est-il suivi ici ? ») |
| Import ADT / index patient | Ne crée rien. Peut **proposer** l'invitation dans une file (« usagers sans accès au portail ») | Même raison; le consentement n'est pas transmis par l'ADT |
| Remise | **Deux parties sur deux canaux** : un lien (courriel ou texto de la fiche), un code de remise (en personne, au téléphone, sur une lettre) | Ni le courriel seul (boîte partagée, adresse périmée) ni le code seul ne suffit. Aucun mot de passe ne voyage |
| Vérification d'identité | Code de remise **et** date de naissance comparée à la fiche | La date de naissance seule est trop connue; le code prouve la remise. **Le NAM n'est pas demandé** : c'est un identifiant, pas un secret, et le faire saisir l'exposerait sans rien prouver. Le « code de l'intervenante » est le code de remise |
| Identifiant de connexion | **Attribué par le système**, non nominatif, montré à l'activation. Le courriel n'est **pas** l'identifiant | L'identifiant est unique pour toute la plateforme (§ 1.2) : un courriel choisi et déjà pris dans un autre établissement le révélerait (§ 4) |
| Mot de passe | Choisi par l'usager, `PolitiqueDesMotsDePasse` de l'établissement; liste de mots de passe compromis en option | 18.11 : personne d'autre ne le connaît |
| Second facteur | Paramètre de l'établissement `secondFacteurDeLUsager` : `propose` (défaut) ou `impose` | Population âgée : un TOTP imposé exclut une partie des usagers. La décision revient à l'organisme (18.4, 18.5 à confirmer) |
| Durées | Jeton : 72 h par défaut (de 15 min à 7 jours). Code : 5 essais | ASVS V2.3.1 : expiration courte; 72 h couvrent une fin de semaine |
| Mobile | Le lien ouvre l'application si elle est installée (lien universel / App Link), sinon le web. Mêmes points d'entrée | Une seule logique d'activation, deux interfaces |

### 3.2 Cas particuliers

| Cas | Traitement recommandé |
|---|---|
| **Usager inapte** | Aucun compte d'usager. Le **représentant** (tuteur, mandataire homologué) reçoit son propre compte `ROLE_TS_PROCHE`, avec un consentement de portée « représentation », une **qualité** (référentiel : tuteur, mandataire, titulaire de l'autorité parentale, proche aidant), une **pièce justificative** au dossier et une échéance de revue. L'inaptitude se consigne à la fiche. Si un compte d'usager existait, il est suspendu. **Fait (US-646, ADR-0263)** : carte « Représentation et inaptitude » de la fiche; l'inaptitude consignée suspend le compte (`INAPTITUDE`) et bloque l'invitation de l'usager; le représentant est désigné (compte de proche lié) ou invité, avec sa qualité, sa pièce décrite (exigée selon la qualité) et son échéance de revue (DYN-05 : 12 mois, préavis 30 jours, retrait à l'échéance — ⛔ Q-638c); avis à l'équipe par une tâche |
| **Mineur** | Seuil d'âge paramétrable par l'établissement (défaut 14 ans, CCQ art. 14). En deçà : invitation du titulaire de l'autorité parentale ou du tuteur, comme représentant. Au-delà : compte propre. À l'anniversaire : avis à l'équipe, qui décide (aucun basculement automatique). **L'accès du parent après 14 ans est à confirmer**. **Fait (US-646, ADR-0263)** : seuil DYN-05 `seuilDAgeDuCompteDeLUsager` (10 à 18, défaut 14); sous le seuil, l'usager ne s'invite pas (`UsagerSousLeSeuilDAge`); à l'anniversaire, une tâche avise l'équipe; l'accès du parent est **maintenu par défaut** (`accesDuParentApresLeSeuil`), retiré au seuil si l'établissement le décide — ⛔ Q-638b |
| **Proche aidant mandaté par l'usager** | Son propre compte, sa propre invitation, **jamais** le compte de l'usager (18.6). Accès par le consentement de l'usager (ADR-0028), révocable avec effet immédiat. **Décision du 2026-12-12** : on invite un nouveau proche ou on **lie un compte de proche déjà ouvert** dans l'établissement (autocomplétion `ProchesConnus`, US-603), la liaison étant ce consentement |
| **Sans courriel ni téléphone** | Activation **en personne** : l'intervenante affiche un code QR (jeton) sur l'application mobile ou à l'écran, en visite ou en clinique; l'usager le lit avec son appareil, ou le personnel ouvre la page d'activation sur l'appareil de l'usager. Sinon, une **lettre** imprimée (lien court et code) remise en main propre. Sinon, pas de compte : un proche ou une RI/RPA consentie agit à sa place |
| **Réémission** (lien échu, code perdu, mot de passe oublié) | Le personnel réémet : l'invitation précédente est **révoquée**, une nouvelle part. Pour un compte déjà actif, la réémission remplace le mot de passe à l'activation; le second facteur est réinitialisé seulement si la vérification d'identité est **en personne** (ou par questions de récupération vérifiées, journalisées). Libre-service par courriel : option ultérieure, désactivée par défaut. **Fait (US-645, avenant ADR-0244)** : réémission par la carte « Accès au portail »; l'activation reprend le compte (même identifiant, second facteur gardé); « Mot de passe oublié ? » passe par la demande d'accès d'US-650, réémise d'office seulement si DYN-05 `reemissionEnLibreService` est vrai (faux par défaut) |
| **Fin du suivi** | À la clôture du **dernier** épisode actif, le compte est **suspendu** après un délai paramétrable (défaut 30 jours, pour lire les derniers messages et documents). Il est réactivé à une réinscription, sans nouvelle invitation si le délai de conservation n'est pas échu. Jamais effacé, sauf par la destruction réglementaire (périmètre existant). **Fait (US-645)** : ordonnanceur toutes les 5 min, DYN-05 `delaiDeSuspensionApresLeSuiviEnJours` (30 j), motif `FIN_DU_SUIVI` |
| **Fusion de dossiers** | Le compte suit le **dernier dossier conservé** (`ReseauDesFusions`). Si les deux dossiers ont un compte, celui du versé est suspendu et l'usager est avisé. L'annulation de la fusion rétablit l'état antérieur. Tout est journalisé |
| **Décès** (changement de situation `DECES` reçu par l'interface ADT, `D/interfacage/NatureDeSituation.java`) | Compte suspendu sans délai, invitations révoquées. **Fait (US-645)** : motif `DECES`; l'annulation du signal par la source lève cette suspension |

## 4. Isolation multi-tenant, journal, anti-énumération, tentatives

**Un même usager dans deux établissements** (SQ-CN et SQ-AT) : **deux comptes**, deux invitations, deux
consentements. C'est l'invariant du compte (« un compte appartient à un seul établissement ») et le cloisonnement RLS
(ADR-0090, ADR-0223) qui le veulent. Aucun lien entre les deux comptes n'est tenu par la plateforme : savoir qu'une
personne est suivie ailleurs est déjà un renseignement de santé.

**Le piège actuel** : `compte_utilisateur.identifiant` est une clé **globale**, et `GererLesComptes.creer` répond
« L'identifiant « … » est déjà pris » (l. 83-87). Si l'usager pouvait choisir son courriel comme identifiant,
l'établissement B apprendrait que ce courriel existe dans un autre établissement. **D'où l'identifiant attribué par
le système** (§ 3.1). Le même défaut touche déjà les comptes créés par l'administration, mais il ne révèle que
l'existence d'un identifiant choisi par un administrateur. À signaler, sans le corriger ici.

**Levé par US-648 (2026-12-12)** : la création refuse un identifiant pris par un refus **neutre** typé
(`IdentifiantIndisponible`, « Identifiant indisponible : choisissez-en un autre. », fr-CA/en-CA), le même octet pour
octet que le doublon soit dans l'établissement ou dans un autre, sans écho de la valeur, à l'écran des comptes comme
chez l'exploitant (`OuvrirUnAdministrateurDEtablissement`); une seule lecture d'unicité, la même pour tous les cas. La
passe a aussi trouvé et corrigé un **oracle de délai à la connexion** : l'empreinte leurre d'un compte inconnu était
figée à BCrypt 10 tours contre 12 pour les comptes réels (~78 ms contre ~274 ms); elle est désormais calculée par le
port, au coût des comptes réels (`EmpreinteMotDePasse.eprouverAVide`). L'activation (US-643) répondait déjà de même au
jeton inconnu et au code faux. Essais : `telesoin-pentest/tests/11-enumeration.test.mjs`, contrats HTTP sur PostgreSQL
et SQL Server.

**Suite proposée, non faite (structurel)** : l'unicité **globale** demeure. Un administrateur apprend toujours qu'un
identifiant n'est pas disponible — sans savoir s'il l'est ici ou ailleurs, ce qui suffit à l'anti-énumération entre
établissements tant que les identifiants choisis à l'écran restent des noms d'utilisateur et non des courriels ou des
numéros. Une unicité **par établissement** (clé composée `(etablissement, identifiant)`) supprimerait le signal, mais
exigerait de connaître l'établissement avant l'authentification (sous-domaine ou sélection à la connexion), de revoir
la clé primaire de `compte_utilisateur` sur PostgreSQL et SQL Server, les liaisons institutionnelles et le registre
des tentatives : à décider par un ADR, hors de cette story.

**Avec l'identité gouvernementale** (§ 5) : une seule identité pour la personne, et une **liaison par établissement**
(`LiaisonInstitutionnelle(etablissement, iss+sub, compte)`, ADR-0158), créée à l'activation dans chaque
établissement. Une personne, un identifiant gouvernemental, deux comptes cloisonnés.

| Mesure | Détail |
|---|---|
| Journal | Nouveaux actes `INVITER_AU_PORTAIL`, `ACTIVER_LE_COMPTE_DE_L_USAGER`, `REEMETTRE_L_INVITATION`, `REVOQUER_L_INVITATION`, `SUSPENDRE_LE_COMPTE_DE_L_USAGER` (journal de l'établissement, ajout seul). Les échecs d'activation passent par `JournalDesAuthentifications`. Ni jeton ni code au journal |
| Anti-énumération | Le point d'activation répond **de la même façon** et dans le même délai à un jeton inconnu, échu, consommé ou révoqué, ou à un code faux. Aucun point public ne prend en entrée un courriel, un NAM ou un nom |
| Tentatives | `FreinDesTentatives` étendu au point d'activation (par adresse et par jeton). 5 codes faux révoquent l'invitation, et l'équipe est avisée |
| Jeton | 128 bits d'un générateur cryptographique, **seule son empreinte** (SHA-256) est en base; usage unique; lié à l'établissement et à la fiche; jamais dans un journal ni une URL de redirection |
| Session d'activation | Courte (15 min), limitée aux seuls points d'activation, comme la session d'enrôlement du second facteur (ADR-0025) |

## 5. Identité numérique gouvernementale et fédération

| Option | Ce que c'est | Avis |
|---|---|---|
| A. Compte local par invitation (§ 3) | Mot de passe et TOTP gérés par la plateforme | **Retenue d'abord** : seule voie réalisable sans dépendance externe |
| B. SQIN en option, par établissement | Un second fournisseur « citoyen » par établissement, en OIDC. Liaison `iss` + `sub` établie **à l'activation** (l'invitation prouve le lien avec la fiche), jamais à la volée. Le niveau de garantie attesté peut tenir lieu du second facteur, comme `amr` pour le personnel (18.4) | **Cible**. ⛔ **Entente avec le ministère de la Cybersécurité et du Numérique** et admissibilité de l'organisme, protocole et attributs **à confirmer**. Simulable en démo par un royaume Keycloak « citoyen » (doublure, ADR-0235). **Réalisée en démonstration le 2026-12-14** (US-649, ADR-0264) |
| C. Rapprochement automatique par NAM ou attributs SQIN | Créer ou lier le compte dès que SQIN transmet un NAM ou une date de naissance | **Écartée** : provisionnement à la volée, déjà refusé par `SeConnecterParFederation`; le NAM n'est pas un attribut d'authentification, et la minimisation (18.2) s'y oppose |
| D. Annuaire de l'établissement (Entra ID) pour les usagers | Inscrire les usagers comme invités B2B ou B2C | **Écartée** : l'usager n'est pas dans l'annuaire (`PolitiqueDAuthentification`); la charge et la gouvernance reviendraient à l'organisme |

**Écart structurel pour B** : `SeConnecterParFederation` suppose **une** configuration de fédération par établissement,
celle du personnel. Il faudra une configuration par établissement **et par public** (personnel, citoyen), et un
bouton « Se connecter avec l'identité gouvernementale » distinct du bouton institutionnel.

## 6. Écarts et stories de mise en œuvre

### 6.1 Écarts

| # | Écart | Gravité |
|---|---|---|
| E1 | Aucun compte d'usager ne peut être ouvert en production; le commentaire de `GererLesComptes` et le modèle IAM disent le contraire | Haute |
| E2 | L'écran d'administration accepte `ROLE_TS_USAGER` sans dossier : il produit un compte sans accès | Moyenne |
| E3 | Aucune invitation à usage unique, ni jeton ni code de remise | Haute |
| E4 | Aucun écran d'activation (web, mobile), aucun lien profond | Haute |
| E5 | Aucun canal SMS réel; aucune remise en personne ni lettre | Moyenne |
| E6 | Aucune réinitialisation sans mot de passe provisoire partagé | Moyenne — ✅ levé par US-645 |
| E7 | La fin du suivi et le décès ne touchent pas le compte | Moyenne — ✅ levé par US-645 |
| E8 | La fusion ne réoriente pas le compte de l'usager | Moyenne (dès que E1 est levé) — ✅ levé par US-647 |
| E9 | Inaptitude, représentation légale et âge : libellés sans règle d'accès | Haute |
| E10 | « Identifiant déjà pris » révèle un identifiant d'un autre établissement | Faible à moyenne — ✅ levé par US-648 (refus neutre; unicité par établissement : suite proposée, § 4) |
| E11 | Fédération : une configuration par établissement, aucun public citoyen | Comblé en démonstration (US-649, ADR-0264 : public citoyen par établissement); ⛔ entente SQIN pour la production |

### 6.2 Stories proposées (ordre de traitement)

Tailles : S ≤ 2 j, M 3-5 j, L 6-10 j.

| Ordre | Story | Objet | Critères d'acceptation | Taille | Écarts |
|---|---|---|---|---|---|
| 1 | **US-641** | Correctif préalable | `GererLesComptes.creer` refuse `ROLE_TS_USAGER` (refus traduit, « le compte d'un usager s'ouvre par invitation »); commentaire corrigé; modèle IAM § 2 et matrice 18.6 réalignés; test d'architecture : aucun appel à `CompteUtilisateur.ouvrir` avec `ROLE_TS_USAGER` hors du futur cas d'activation | S | E1, E2 |
| 2 | **US-642** | Invitation au portail | Agrégat `InvitationAuPortailDeLUsager` (domaine pur, horloge et aléa injectés) : jeton 128 bits dont seule l'empreinte est stockée, code de remise 8 car. sans caractères ambigus, échéance paramétrée (défaut 72 h), une seule active par fiche, révocable; exige la finalité « portail » accordée et une fiche non archivée; permission `usager.comptes.inviter`; Liquibase PostgreSQL et SQL Server; RLS; journal `INVITER_AU_PORTAIL`; tests de contrat du dépôt sur les deux SGBD; BDD | M | E3 |
| 3 | **US-643** | Activation par l'usager, web et mobile | Point public `POST /api/activation` : refus indifférencié (jeton inconnu, échu, consommé, révoqué, code ou date faux) en temps constant; `FreinDesTentatives`; 5 échecs révoquent l'invitation; identifiant attribué; mot de passe choisi (politique); compte ouvert avec `identifiant_metier` = UUID de la fiche; second facteur proposé ou imposé (paramètre `secondFacteurDeLUsager`); écrans Angular et Expo (lien universel), axe-core sans violation dans chaque état, 360/390/768/1280/1680 px sans chevauchement; e2e de bout en bout (invitation → activation → connexion → « Ma santé ») | L | E4 |
| 4 | **US-644** | Canaux de remise | Lien par courriel (`PasserelleCourrielSmtp`, gabarit traduit, aucune donnée clinique); par texto (port prêt, ⛔ fournisseur SMS de l'organisme, simulé en démo); code affiché une fois au personnel; lettre imprimable (PDF); QR en personne depuis l'application de l'intervenante; le canal retenu est journalisé | M | E5 |
| 5 | **US-645** | Cycle de vie du compte | Réémission (révoque la précédente), « mot de passe oublié » par réémission; réinitialisation du second facteur seulement après vérification en personne ou par questions vérifiées; suspension après la clôture du dernier épisode (délai paramétrable, défaut 30 j), réactivation à la réinscription; suspension immédiate au décès; actes journalisés | M | E6, E7 |
| 6 | **US-646** | Représentation, inaptitude, mineur | Qualité du représentant (référentiel : tuteur, mandataire, autorité parentale, proche aidant), pièce justificative, échéance de revue; invitation d'un proche lié à un consentement de portée « représentation »; inaptitude consignée à la fiche, qui bloque l'invitation de l'usager; seuil d'âge paramétrable (défaut 14 ans) et avis à l'anniversaire; règles d'accès dans `AccesAuDossier`, tests de contrat. **Règles d'accès du parent après 14 ans à confirmer par l'organisme** avant la fusion | L | E9 |
| 7 | **US-647** | Compte et fusion | À l'ouverture de session, `identifiant_metier` résolu au dernier dossier conservé (`ReseauDesFusions`); compte du versé suspendu si les deux en ont un; annulation de la fusion : état rétabli; avis à l'usager; journal | M | E8 |
| 8 | **US-648** | Anti-énumération entre établissements | Refus neutre (« identifiant indisponible ») sans écho de la valeur; essais d'intrusion ajoutés à `telesoin-pentest` (US-640) : énumération par l'activation, par la création, par le délai | S | E10 |
| 9 | **US-649** | Identité gouvernementale (SQIN) en option | Configuration de fédération par établissement et par public; liaison `iss` + `sub` à l'activation; garantie attestée tenant lieu du second facteur; doublure Keycloak « citoyen » en démo. ⛔ Entente MCN, protocole et attributs à confirmer : livrable en démonstration seulement tant que l'entente manque | L | E11 |
| 10 | **US-650** | Demande d'accès par l'usager | Formulaire public (établissement en service, nom, date de naissance, courriel, accord explicite), accusé `202` identique en toute situation, preuve de travail signée et champ piège, frein par adresse; file de l'établissement; concordance unique (identité normalisée **et** courriel de la fiche) examinée hors requête ⇒ accord consigné et lien seul au courriel de la fiche; activation sans code, date de naissance et second facteur imposé; file du personnel (rapprochement, rejet motivé), délai DYN-05 et épuration (avenant ADR-0244) | M | — |

**Ordre** : 641 d'abord (rapide, il ferme une porte trompeuse). Ensuite 642 → 643 → 644, qui donnent le parcours
nominal. Puis 645 et 647, qui en dépendent. 646 attend les réponses de l'organisme sur la représentation. 648 peut se
faire avec US-640. 649 en dernier (⛔).

## 7. Questions à l'organisme

| Réf. | Question |
|---|---|
| Q-638a | La MFA est-elle exigée des usagers (lecture de 18.5), ou laissée au choix de l'établissement ? |
| Q-638b | Accès du titulaire de l'autorité parentale au portail d'un mineur de 14 ans et plus, sous la LRSSS |
| Q-638c | Preuves exigées d'un représentant (tutelle, mandat homologué) et fréquence de revue |
| Q-638d | Admissibilité au SQIN et calendrier d'une entente; protocole et attributs transmis |
| Q-638e | Fournisseur de texto de l'organisme (envoi de liens d'activation) |
| Q-638f | Délai de suspension après la fin du suivi; l'usager garde-t-il une lecture de ses documents ? |
