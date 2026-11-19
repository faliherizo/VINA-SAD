# ADR-0031 — Journalisation complète : chaque lecture de santé tracée par règle vérifiée, journaux techniques sans renseignement de santé

- **Statut** : Proposé
- **Date** : 2026-11-19
- **Exigences** : Devis **16.13** et **18.13** (doublons), **16.15** (lot TI 11); voisins : 16.14, 16.16, 19.14
- **Décisions liées** : AD-11 (acte journalisé sur le cas d'utilisation, non sur le contrôleur), ADR-0013
  (journal inaltérable par chaînage d'empreintes), ADR-0025 (authentification)

## Contexte et problème

Le journal d'utilisation est tenu par un aspect (`infrastructure/journal/AspectJournalisation`) qui
consigne toute méthode portant `@Journalise`, échecs compris, dans le journal chaîné de
l'établissement (ADR-0013). Le mécanisme est sûr; son **périmètre** ne l'était pas : un cas
d'utilisation sans l'annotation ne laisse aucune trace, et rien ne le signale. L'inventaire fait au
lot 11 (méthodes publiques des cas d'utilisation qui reçoivent un `ContexteAutorisation`) a relevé,
avant correction :

- des **lectures de renseignements de santé sans trace** : le dossier de santé entier
  (`ConsulterLeDossierDeSante`) et « Ma santé » lu par l'usager ou son **proche aidant**, les notes
  d'intervention, les synthèses d'aide à l'interprétation, les formulaires remplis, les consignes de
  sécurité, les consentements, les messages, les trames d'objets connectés, la file d'alertes d'un
  usager, les files et historiques des demandes et des tâches, le registre des usagers (recherche par
  NAM comprise), l'espace usager;
- des **écritures et actions administratives sans trace** : envoi d'un message (transmission),
  production et remise du paquet de fin de contrat (exportation, transmission), cycle de vie des
  établissements et de leurs contrats, modèles de paramétrage, parc d'appareils, changement de son
  mot de passe, profil;
- des **authentifications incomplètes** : déconnexion, fermeture pour inactivité ou revalidation,
  fermeture d'une session dont le compte est retiré, verrouillage d'un compte ou d'un second facteur,
  refus au second facteur d'un compte verrouillé — aucun n'était journalisé;
- des **journaux techniques** (`Logger`) qui recevaient le critère d'une recherche au dossier
  clinique (NAM ou nom), le message d'erreur d'un client HTTP (qui cite l'adresse demandée, NAM
  compris), celui d'un serveur de courriel (qui cite le destinataire) et le corps d'une notification.

Le critère 16.13 énumère : authentifications, consultations, créations, modifications, extractions,
impressions, transmissions, signatures, suppressions, changements de privilèges, actions
administratives. Le critère 16.15 exige que les journaux contiennent ce qu'il faut pour l'enquête
« sans exposer de renseignements sensibles non nécessaires ».

## Facteurs de décision

- Une règle **vérifiée** par un essai, non une convention : un cas d'utilisation ajouté demain sans
  annotation doit faire échouer la construction.
- **Refus par défaut** : un contexte métier nouveau doit être classé; chaque exception est nommée,
  une par une, avec son motif, et une exception devenue sans objet fait échouer l'essai.
- Une trace par **acte**, non par requête (AD-11) : une lecture composée de quatre volets ne doit pas
  en produire cinq.
- Aucun renseignement de santé ni identité dans les journaux techniques, que l'exploitation et
  l'hébergeur lisent et conservent hors du périmètre protégé.
- Aucune dépendance nouvelle, aucune table touchée : le journal reste celui de l'ADR-0013.

## Options envisagées

### A. Vérifier la couverture des lectures

1. **Essai d'architecture sur le bytecode (ArchUnit) au niveau des cas d'utilisation, avec
   couverture par les appelants** (retenue).
2. Essai au niveau des contrôleurs : toute adresse `GET` doit produire une ligne de journal.
3. Journaliser dans un filtre HTTP chaque requête portant un identifiant d'usager.

### B. Garder les journaux techniques propres

1. **Contrôle statique du texte des appels de journalisation + capture dynamique des journaux
   pendant un parcours réel, et masquage à la source** (retenue).
2. Un masqueur dans la configuration de Logback (expressions régulières sur la sortie).

## Décision

### A. Règle « chaque lecture de santé est journalisée » (`LecturesJournaliseesArchitectureTest`)

Est **soumise** toute méthode publique d'un cas d'utilisation (`application.<contexte>`) qui reçoit
un `ContexteAutorisation` — une personne la déclenche — et qui :

- appartient à un contexte classé **« de santé »** (22 contextes : alerte, assistance, cohorte,
  communication, consentement, demande, données, dossier, éducation, espace usager, évaluation,
  interprétation, intervention, mesure, objet connecté, questionnaire, rapport, santé, suivi, tableau
  de bord, tâche, usager), qu'elle lise ou écrive;
- ou, dans l'un des 15 autres contextes, **désigne un usager** (`IdentifiantUsager`).

Elle est **en règle** si elle porte `@Journalise`, ou si **tous** ses appelants le sont,
récursivement (appels par un port d'interface compris). C'est le « mécanisme équivalent » : les
quatre volets du dossier de santé (`Tenir*.consulter`) sont lus par `ConsulterLeDossierDeSante`, qui
journalise une fois; le résumé (`ResumerLeDossierDeSante.resume`) est lu par `InterpreterLeDossier`,
journalisé (`PRODUIRE_SYNTHESE`). Un seul appelant non journalisé — l'adresse « Ma santé » appelait
les quatre volets directement — et la lecture redevient fautive : c'est ce que l'essai a trouvé, et
ce qui a conduit à `ConsulterLeDossierDeSante.pourLaPersonne`.

L'essai vérifie aussi que `@Journalise` n'est posée que sur une méthode qui reçoit le contexte (sans
lui, l'aspect n'écrit rien), et qu'aucun contrôleur n'est branché sur un dépôt (toute lecture passe
par un cas d'utilisation).

**Exceptions motivées** (47, énumérées dans l'essai avec leur motif) — cinq familles :

| Famille | Exemples | Motif |
|---|---|---|
| Gardes d'accès | `PorteeDuDossier.exiger`, `ExporterLesDonnees.verifier`, `ExtraireJeuDeDonnees.verifierLAcces` | refusent ou laissent passer, ne rendent rien; l'acte gardé est journalisé |
| Dénombrements agrégés | `GererLesTaches.compteurs`, `ConsulterLesDemandes.compteurs`, `ConsulterLaChargeDesTerritoires.consulter` | non nominatifs |
| Configuration et catalogues | `RedigerQuestionnaire.*`, `ConsulterLeCatalogueDesAppareils.*`, `TenirLeProfilMedicamenteux.chercherUnProduit` | sans usager |
| Registres de l'exploitation | `DetruireLesDonnees.lister`, `ExporterLesDonnees.lister`, `ConduireLaFinDeContrat.consulter` | dates, portée, empreintes : aucune donnée de l'établissement |
| Métadonnées sans contenu clinique | `PasserUnAppel.historique`, `ConnecterUnAppareil.appairagesDe`, `GererLeParc.chezLUsager`, `EchangerDesMessages.marquerLu` | l'acte qui porte le contenu est journalisé (appel ouvert, appairage, attribution, lecture du fil) |

Deux exceptions sont à **valider** avec l'organisme (voir « Conséquences ») :
`GererLeContenuEducatif.mesFiches` (fiches génériques lues par la personne à qui elles ont été
remises) et `PasserUnAppel.historique`.

### B. Actes ajoutés (`ActeJournalise`)

- **Consultations** : `CONSULTER_LES_NOTES_D_INTERVENTION`, `CONSULTER_LES_SYNTHESES`,
  `CONSULTER_LES_FORMULAIRES_REMPLIS`, `CONSULTER_LES_CONSIGNES_DE_SECURITE`, `CONSULTER_LES_TRAMES`,
  `CONSULTER_LES_MESSAGES` (cliniques, comme `CONSULTER_DOSSIER`); `CONSULTER_LES_CONSENTEMENTS`,
  `CONSULTER_LE_REGISTRE_DES_USAGERS`, `CONSULTER_LA_FILE_DES_DEMANDES`, `CONSULTER_LES_TACHES`,
  `CONSULTER_L_ESPACE_USAGER` (non cliniques : ils ne font pas d'une personne un intervenant actif).
  Les actes existants servent là où ils disent déjà la chose : `CONSULTER_DOSSIER_DE_SANTE`,
  `CONSULTER_UNE_DEMANDE`, `CONSULTER_FILE_ALERTES`.
- **Transmissions et exportations** : `ENVOYER_UN_MESSAGE`; `TRANSMETTRE_LES_DONNEES` (remise du
  paquet de fin de contrat); la production de ce paquet est `EXPORTER_LES_DONNEES`. Les deux actes de
  l'exploitation sur un établissement sont versés aussi à son journal (`@EtablissementVise`).
- **Actions administratives** : `ADMINISTRER_UN_ETABLISSEMENT` (inscription, suspension,
  réactivation, mise en service, clôture, renommage, contrat, option), `APPLIQUER_UN_MODELE`,
  `ADMINISTRER_LE_PARC`, `CHANGER_SON_MOT_DE_PASSE`, `MODIFIER_SON_PROFIL`.
- **Authentifications** : `FERMER_SESSION` (déconnexion, inactivité, revalidation échue, compte
  retiré — une seule classe ferme, `FermetureDeSession`) et `VERROUILLER_UN_COMPTE` (mot de passe ou
  second facteur, consigné une fois, au moment où le seuil est atteint). Le port
  `JournalDesAuthentifications` gagne `verrouillage` et `fermeture`.

Aucune table n'est touchée : `journal_utilisation.acte` est un `varchar(48)` sans contrainte de
liste; le chaînage (ADR-0013) couvre les nouveaux actes sans changement.

### C. Journaux techniques (`JournauxTechniquesArchitectureTest`)

- **Inventaire** : huit classes seulement écrivent au journal technique, chacune avec ce qu'elle y
  écrit; aucune dans le domaine ni l'application. Une neuvième fait échouer l'essai jusqu'à revue.
- **Arguments interdits** dans tout appel `LOGGER.niveau(...)`, chaînes littérales retirées : noms
  désignant une identité (`nam`, `nom`, `prenom`, `dateDeNaissance`, `telephone`, `courriel`,
  `destinataire`, `identite`), une valeur ou un contenu (`valeur`, `contenu`, `corps`, `texte`,
  `note`, `resume`, `mesure`, `diagnostic`, `terme`, `requete`, `payload`), et **le message d'une
  exception** (`getMessage()`), qui cite chez un client HTTP l'adresse demandée et chez un serveur de
  courriel le destinataire. Le journal reçoit la **nature** de l'échec
  (`getClass().getSimpleName()`). Une seule dérogation nommée : le message d'un `AccesRefuse` du
  domaine, rédigé par le code.
- **Configuration** : aucune propriété au niveau DEBUG ou TRACE, ni `show-sql`, ni journal des
  valeurs liées par Hibernate, ni filtre de trace des corps de requête.
- **Masquage à la source** : `AnnuaireFhirDossierClinique` ne journalise plus le critère cherché ni le
  message de l'exception; `PasserelleJournalSeul` ne journalise plus le corps de la notification;
  `PasserelleCourrielSmtp` ne journalise plus le message du serveur de courriel.
- **Contrôle dynamique** : `JournalTechniqueSansRenseignementDeSanteTest` capture la sortie des
  adaptateurs aux prises avec un NAM, un nom, une adresse de courriel et un corps de message;
  `JournauxTechniquesSurPostgresTest` capture le journal technique au niveau de production pendant
  un parcours HTTP réel sur PostgreSQL (inscription, recherche par NAM, consignes, fiche, saisie
  refusée, accès refusé, authentification refusée) et vérifie l'absence du NAM, du nom, du prénom, du
  téléphone, du texte clinique et de tout motif de NAM — puis que chaque lecture a laissé sa trace au
  journal de l'établissement, l'usager nommé.

Le **journal de sécurité** (`telesoin.securite.authentification`) garde l'identifiant de connexion et
le motif technique : c'est ce qui sert l'enquête (16.15), et ce n'est pas un renseignement de santé.

## Conséquences

- **Positives** : la couverture des lectures est une propriété vérifiée à chaque construction;
  l'oubli d'une annotation, l'ajout d'un contrôleur qui lirait un dépôt, ou d'un `Logger` qui
  recevrait un NAM, échouent avant la revue. Le proche aidant qui lit « Ma santé » laisse sa trace.
- **Volume** : les lectures journalisées ajoutent des lignes (une par écran ouvert, files de travail
  comprises). L'ordre de grandeur estimé au Liquibase 005 (≈ 1,7 M de lignes sur 420 jours pour
  80 intervenants) est à réviser à la hausse, d'un facteur de deux à trois selon l'usage. La rétention
  paramétrable relève du lot 9 (16.14).
- **Indicateur « intervenant actif »** : les nouvelles consultations cliniques comptent comme le
  faisait déjà `CONSULTER_DOSSIER`; les files, le registre et l'espace usager n'y comptent pas.
- **Limites** : l'essai juge la *forme* (contexte, paramètres, annotation, appelants), non le
  contenu rendu : une méthode d'un contexte « sans santé » qui rendrait un renseignement de santé
  sans recevoir d'identifiant d'usager lui échapperait — d'où le classement motivé de chaque
  contexte, à revoir à chaque nouveau contexte. Le contrôle statique des journaux techniques repose
  sur des noms d'arguments; le contrôle dynamique en est le filet.
- **Restent à faire** :
  - **signature** : n'existe pas (US-408); l'acte sera ajouté avec la fonction, et l'essai l'exigera;
  - **impression** : aucune fonction d'impression n'existe dans l'application (l'impression du
    navigateur n'est pas observable par le serveur); un futur export imprimable (dossier en PDF,
    critère 3.8) sera un cas d'utilisation, donc soumis à la règle;
  - **transmissions d'interface** (HL7, I-CLSC, DCI) : lot 5 et journal d'interface (19.14);
  - **notifications émises par l'ordonnanceur** (rappels de mesures manquées) : sans contexte
    d'autorisation, elles ne passent pas par l'aspect; elles sont tracées à la notification elle-même
    (statut, motif d'échec), non au journal d'utilisation;
  - **compte inconnu** à la connexion : refusé sans trace au journal d'un établissement (il n'y en a
    aucun à qui l'imputer); la limitation de débit s'en charge;
  - à valider avec l'organisme : les exceptions `mesFiches` et `PasserUnAppel.historique`.

## Options écartées

- **A2 — essai au niveau des contrôleurs** : AD-11 a placé la trace sur le cas d'utilisation, pour
  qu'un acte déclenché par l'ordonnanceur ou un client mobile soit tracé de la même façon; une règle
  sur les adresses `GET` confondrait aussi rafraîchissement d'écran et consultation.
- **A3 — filtre HTTP** : journaliserait le transport, non l'acte, et dupliquerait les traces du
  journal d'utilisation sans en avoir l'auteur ni le résultat métier.
- **B2 — masqueur Logback** : un masque par expression régulière ne reconnaît que ce qu'il connaît
  (un NAM, oui; un nom ou une valeur clinique, non) et s'applique après coup : le renseignement a déjà
  traversé le journal. Ne pas l'écrire est plus sûr que l'effacer.
