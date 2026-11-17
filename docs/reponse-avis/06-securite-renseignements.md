# Document 6 — Cybersécurité et protection des renseignements

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond aux sections 15 et 18.5 de l'avis.*

---

## 6.1 Hébergement et localisation des données

| Élément | Réponse |
|---|---|
| **Architecture d'hébergement** | Logiciel-service infonuagique, environnements de production, de formation et hors production strictement séparés (réseaux, données et identités distincts). Aucune donnée de production dans les environnements hors production |
| **Lieu d'hébergement des données** | **Région infonuagique située au Québec.** Aucune donnée de santé n'est stockée hors du Québec, y compris les sauvegardes |
| **Lieux de consultation, de traitement et de sauvegarde** | Traitement au Québec ; sauvegardes au Québec ; accès administratif exclusivement depuis le Canada, par des personnes situées au Québec |
| **Fournisseur infonuagique** | **OVHcloud**, région **Beauharnois (BHS), Québec**. Certifications **ISO/IEC 27001**, **SOC 2 type II**, ISO/IEC 27017 et 27018 ; OVHcloud détient par ailleurs la certification **HDS** (hébergement de données de santé) sur ses infrastructures dédiées. La démonstration en ligne est déployée sur cette infrastructure |
| **Sous-traitants ayant accès aux données** | **Aucun** dans la configuration proposée. Le fournisseur infonuagique est un sous-traitant d'infrastructure sans accès aux données en clair (chiffrement au repos, clés gérées sous notre contrôle). Le partenaire matériel et logistique n'a accès **ni au dossier clinique ni aux mesures** : il ne reçoit que les données strictement nécessaires à la livraison (nom, adresse, appareils à installer), selon le principe de minimisation |
| **Registre des sous-traitants** | Tenu à jour et communiqué à l'Établissement ; tout ajout est soumis à approbation préalable |

## 6.2 Chiffrement

| Élément | Réponse |
|---|---|
| **En transit** | TLS 1.2 minimum, TLS 1.3 privilégié, suites de chiffrement modernes uniquement ; authentification mutuelle (mTLS) pour les flux d'intégration entre systèmes |
| **Au repos** | AES-256 pour la base de données, les sauvegardes et les fichiers ; chiffrement au niveau du volume et de la base |
| **Gestion des clés** | Service de gestion de clés dédié, rotation périodique, séparation des rôles entre l'exploitation et la détention des clés |
| **Appareils et passerelles** | Transmission chiffrée de bout en bout ; les mesures en mémoire tampon sur une passerelle sont chiffrées et effacées après confirmation de réception |
| **Mots de passe** | Hachage robuste avec sel (algorithme à coût paramétrable) ; aucun secret en clair dans le code ou la configuration |

## 6.3 Gestion des identités et des accès

- **Authentification aujourd'hui — état réel.** Un compte, un mot de passe haché avec sel, et une
  session tenue **côté serveur** dont le témoin est `HttpOnly` : le navigateur ne détient aucun jeton.
  La protection contre la falsification de requête intersite est active, et l'établissement provient
  du compte — personne ne le choisit. Une version antérieure de la plateforme faisait voyager
  l'identité dans des en-têtes ; ce mécanisme ne subsiste que sous un drapeau de développement,
  **faux partout ailleurs**, et un essai automatisé vérifie qu'à faux aucun en-tête n'authentifie quoi
  que ce soit.
- **Authentification multifacteur — livrée, et éprouvée.** Un code temporel conforme à la
  RFC 6238, lu dans une application d'authentification, **sans réseau** : il fonctionne là où le
  cellulaire ne passe pas — la situation ordinaire au domicile sur les territoires visés. Cinq
  règles portées par le domaine et vérifiées par des essais automatisés : rien n'est activé sans une
  preuve fournie par la personne ; un code ne sert qu'une fois ; la tolérance d'horloge est d'un pas
  et pas davantage ; le compte se verrouille après cinq échecs ; les codes de secours sont conservés
  sous forme d'empreinte et à usage unique. **Chacun inscrit le sien** ; une administration ne peut
  que le **retirer**, et ce geste — qui ramène volontairement un compte au mot de passe seul — est
  journalisé. La connexion à deux temps est livrée sur le web **et sur l'application mobile**.
- **Questions de récupération — livrées, et délibérément faibles.** Rédigées par la personne
  elle-même, réponses conservées sous forme d'empreinte. Elles ne sont **pas un facteur
  d'authentification et ne doivent jamais le devenir** : une connaissance partagée se devine, et les
  organismes de normalisation ont cessé de les admettre comme moyen de récupération pour les accès
  de niveau élevé. Elles ne servent qu'à **gager une demande que l'administration achève** :
  répondre juste ne déverrouille rien. Aucune adresse publique ne les expose — une page qui
  présenterait les questions d'un compte dirait à quiconque si ce compte existe.
- **Fédération OpenID Connect — adaptateur livré, non vérifié.** Le port, l'adaptateur, le
  raccordement à l'écran de connexion et les essais de forme sont écrits ; la fédération est
  **désactivée par défaut**, et une configuration incomplète fait échouer le démarrage plutôt que de
  retomber en silence sur le mot de passe. Nous ne la déclarons pas pour autant conforme : **elle
  n'a jamais été éprouvée contre un fournisseur réel** — ni Microsoft Entra ID, ni le Service
  d'authentification gouvernemental — et il lui manque la **validation cryptographique de la
  signature du jeton d'identité**. Cette limite est écrite dans le code lui-même, à l'endroit où un
  lecteur pressé la trouvera, et non seulement ici. **Le raccordement à votre fournisseur reste une
  condition préalable à la mise en service clinique.**
- **Ce que la fédération ne fera pas, quel que soit le fournisseur.** Aucun compte n'est créé à la
  volée : figurer dans l'annuaire de l'Établissement ne donne pas accès à un outil qui ouvre des
  dossiers de santé. Les **rôles ne viennent jamais du jeton**, mais du compte — un groupe renommé
  dans l'annuaire ne doit ni ouvrir ni fermer de dossiers ici. Un compte désactivé le reste, quelle
  que soit la porte empruntée. Et le **second facteur local demeure exigé** s'il est actif : le
  fournisseur a peut-être demandé le sien, nous n'en avons aucune preuve vérifiable, et une preuve
  que l'on ne vérifie pas ne vaut rien.
- **Intégration au fournisseur d'identité de l'Établissement** : fédération avec le service
  d'authentification retenu par Santé Québec (Microsoft Entra ID ou Service d'authentification
  gouvernemental), afin que la gestion du cycle de vie des comptes reste chez l'Établissement. Cette
  intégration a été réalisée par notre équipe au Service d'authentification gouvernemental.
  **Dans cette plateforme-ci, l'adaptateur est écrit et le raccordement reste à faire** : il suppose
  un fournisseur réel, et nous ne déclarerons vérifié que ce qui aura été éprouvé contre lui.
- **Contrôle d'accès fondé sur les rôles**, en **refus par défaut** : intervenant, pilote, super
  utilisateur, administratif, technique, proche aidant, personnel de RI ou de RPA. Chaque rôle est
  limité à son établissement, à son équipe et à ses usagers attribués.
- **Accès des proches aidants** : subordonné à un consentement daté et révocable, à portée limitée, et
  révoqué automatiquement à la clôture de l'épisode de suivi.
- **Accès du fournisseur à la production** : nominatif, temporaire, approuvé, journalisé et revu
  périodiquement ; aucun accès permanent aux données cliniques.

### Aide automatisée — où vont les renseignements, et qui le décide

L'assistant du domicile (document 2, section 2.7) est le seul traitement susceptible de faire sortir
un renseignement de santé vers un tiers. Il est donc réglé comme tel :

- **Par défaut, rien ne sort.** Le moteur `local` est le défaut, et un moteur mal orthographié y
  retombe. Une faute de configuration fait obtenir moins, jamais plus.
- **L'adresse du fournisseur n'a aucune valeur par défaut.** Une valeur par défaut pointant vers un
  fournisseur commercial ferait sortir des renseignements de santé du Québec sur une ligne omise.
- **Le caractère externe du traitement est déclaré, non deviné.** Aucune adresse ne dit de façon
  fiable si la machine qui répond appartient au parc de l'Établissement. La déclaration vaut
  « externe » par défaut, et c'est sous ce réglage que le refus d'une personne s'oppose à
  l'assistant.
- **Le consentement est évalué contre le moteur effectivement configuré.** Une personne peut
  accepter une aide automatisée locale et refuser que ses données sortent de l'établissement.
  Changer de moteur ne contourne pas ce refus : l'assistant se tait.
- **Ce qui est transmis est délibérément étroit** : ni nom, ni numéro d'assurance maladie, ni
  identifiant technique, ni valeur de mesure. Le modèle répond à « ma prochaine mesure » sans savoir
  de qui il s'agit.
- **L'Établissement peut héberger le modèle lui-même** — c'est la configuration que nous
  recommandons si la sortie de renseignements est jugée inacceptable. Elle donne la qualité d'un
  modèle de langage sans transmission externe.

## 6.4 Séparation des données entre établissements

Exigence de votre section 15 et de votre question 13. **Le cloisonnement est appliqué au niveau du
domaine et de la persistance**, pas par un simple filtrage d'affichage :

- chaque enregistrement porte son établissement d'appartenance, non modifiable ;
- toute lecture est portée par un contexte d'autorisation vérifié ; une requête sans contexte
  d'établissement est rejetée, jamais exécutée globalement ;
- les protocoles, questionnaires, tables de référence, rôles et rapports sont propres à chaque
  établissement, avec possibilité de partage explicite si l'Établissement coordonnateur le décide ;
- **des tests d'architecture automatisés** vérifient à chaque livraison qu'aucun chemin d'accès ne
  contourne le cloisonnement — l'isolement multi-établissements est une invariante testée, pas une
  intention. Il est en outre éprouvé sur la **pile réelle en conteneurs**, avec un vrai serveur et une
  vraie base : c'est là, et non en essai unitaire, qu'on constate qu'un refus répond bien 403 et non
  401, ou qu'une fonction disponible sur une base de substitution manque à PostgreSQL ;
- les extractions et rapports sont produits par établissement ; seule l'équipe de coordination de
  l'évaluation peut, sur autorisation explicite, obtenir des données agrégées inter-établissements.

## 6.5 Journalisation, détection et gestion des incidents

| Élément | Réponse |
|---|---|
| **Journalisation des accès et des activités** | Toute consultation ou modification d'un dossier d'usager est journalisée : auteur, rôle, établissement, action, objet, horodatage, adresse d'origine. Journaux immuables, horodatés et non modifiables par l'exploitation |
| **Rétention** | Rétention configurable, minimum 180 jours en ligne, archivage au-delà selon les exigences de l'Établissement |
| **Export vers un SIEM** | Journaux normalisés (JSON) exportables vers le SIEM de l'Établissement, notamment Microsoft Sentinel — mécanisme déjà réalisé dans nos mandats antérieurs |
| **Détection des incidents** | Supervision continue, alertes sur comportements anormaux (consultations massives, accès hors plage, échecs d'authentification répétés, exfiltration) |
| **Gestion des vulnérabilités** | Analyse des dépendances (SCA) et du code (SAST) à chaque livraison, analyse dynamique (DAST) périodique, application des correctifs de sécurité selon la criticité (critique : sans délai ; élevée : 7 jours) |
| **Essais de sécurité** | Test d'intrusion avant la mise en service, puis annuellement ; participation aux essais menés par les équipes de Santé Québec ; correction des constats selon un plan convenu |
| **Incidents de confidentialité** | Procédure documentée : confinement, évaluation du risque de préjudice sérieux, notification. **Notification à l'Établissement sans délai et au plus tard 24 heures** après la prise de connaissance, avec rapport préliminaire sous 72 heures. Tenue d'un registre des incidents, conformément à la Loi 25 |

## 6.6 Sauvegardes, continuité et relève

| Élément | Engagement |
|---|---|
| **Sauvegardes** | Quotidiennes, chiffrées, conservées au Québec, avec essais de restauration périodiques documentés |
| **Perte de données maximale (RPO)** | ≤ 24 h pour l'ensemble des données ; ≤ 15 minutes pour les mesures et alertes, grâce à la journalisation transactionnelle continue |
| **Délai de reprise (RTO)** | ≤ 4 h |
| **Continuité côté terrain** | Les appareils et passerelles conservent les mesures hors connexion et les retransmettent au rétablissement du service : une indisponibilité de la plateforme n'entraîne pas de perte de mesures |
| **Procédure de repli clinique** | Convenue avec l'Établissement : conduite à tenir sur les alertes critiques pendant une indisponibilité, communiquée aux équipes lors de la formation |
| **Plan de reprise après sinistre** | Documenté, testé au moins une fois avant la mise en service et une fois pendant le projet |

## 6.7 Réversibilité, conservation et destruction

- **Récupération des données** : à tout moment, sur demande, sans frais d'extraction et sans délai
  déraisonnable, en formats ouverts et documentés (CSV, XLSX, JSON) accompagnés du dictionnaire de
  données.
- **Réversibilité** : à la fin du projet, restitution intégrale — données cliniques, journaux d'audit,
  configuration des protocoles, dictionnaire — de manière à permettre la reprise par un autre système.
  **Aucune donnée n'est retenue comme moyen de pression contractuel** et nous ne revendiquons aucun
  droit de propriété sur les données de l'Établissement.
- **Conservation** : durées de conservation fixées par l'Établissement, appliquées par configuration.
- **Destruction sécurisée** : après restitution et confirmation écrite, destruction des données de
  production, des sauvegardes selon leur cycle, et des données résidentes sur les appareils et
  passerelles récupérés, avec **attestation de destruction** remise à l'Établissement.

## 6.8 Certifications et conformité — déclaration franche

| Élément | Réponse |
|---|---|
| **ISO/IEC 27001 propre à Vina IT Solution** | **Non détenue.** Nous ne prétendrons pas le contraire |
| **SOC 2 propre à Vina IT Solution** | **Non détenu** |
| **Certifications invocables** | Celles du fournisseur infonuagique hébergeant la solution (ISO 27001, SOC 2 type II, ISO 27017/27018) |
| **Ce que nous proposons à la place** | 1) Alignement documenté sur les mesures minimales de sécurité applicables aux solutions du réseau et sur les exigences du Centre opérationnel de cyberdéfense de Santé Québec ; 2) engagement à nous soumettre à toute évaluation de sécurité, homologation ou test d'intrusion exigé avant le déploiement ; 3) engagement d'obtenir une certification reconnue si un déploiement à plus grande échelle était décidé à l'issue du pilote |

**Conformité québécoise** :

- **Loi sur les renseignements de santé et de services sociaux** — cloisonnement, traçabilité des
  accès, finalité limitée, hébergement au Québec.
- **Loi 25** (protection des renseignements personnels) — minimisation, consentement, registre des
  incidents, notification, droit d'accès et de rectification, évaluation des facteurs relatifs à la vie
  privée réalisée conjointement avec le responsable de l'Établissement **avant** la mise en service.
- **Accessibilité** — standard SGQRI 008 3.0 et WCAG 2.2 niveau AA.
- **Aucune utilisation secondaire** des données : les renseignements collectés ne sont utilisés ni pour
  l'entraînement de modèles, ni à des fins commerciales, ni transmis à un tiers, quelle que soit la
  forme d'anonymisation.

**Capacité de participer aux évaluations** : oui, sans réserve — évaluation de sécurité, EFVP,
homologation, questionnaire de sécurité fournisseur, revue d'architecture, test d'intrusion mené par
l'équipe de l'Établissement ou par un tiers qu'elle désigne. Nous prévoyons cet effort dans notre plan
d'implantation plutôt que de le découvrir en cours de projet.

## 6.9 Vie privée par conception — décisions structurantes

Trois décisions qui méritent d'être connues de l'Établissement, parce qu'elles engagent la conception
et non seulement la configuration :

1. **Aucun capteur d'image ni de son au domicile.** Les capteurs de mouvement et de présence retenus
   n'ont ni caméra ni microphone. La surveillance du domicile d'une personne est une intrusion que le
   bénéfice clinique doit justifier ; nous plaçons la limite à la détection d'activité, pas à
   l'observation.
2. **Aucun renseignement clinique par canal non chiffré.** SMS et courriels ne portent que des
   notifications neutres invitant à ouvrir la plateforme.
3. **Le consentement est un objet du système, pas une case.** Il est daté, versionné, révocable, et sa
   révocation produit un effet technique immédiat sur les accès et les canaux.
