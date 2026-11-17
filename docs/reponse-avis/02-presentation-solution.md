# Document 2 — Description de la solution

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond aux sections 8, 10 et 18.2 de l'avis.*

---

## 2.1 Identification de la solution

| Renseignement | Réponse |
|---|---|
| Nom | **VINA TÉLÉSOIN** — plateforme de soins virtuels et de télésurveillance en soutien à domicile |
| Version visée pour le projet | 1.0, livrée dans le cadre du projet pilote |
| Type | Logiciel-service (SaaS) infonuagique, hébergement souverain au Québec |
| Langues | **Français** (langue première de conception, pour les intervenants, les usagers et les proches aidants) ; anglais en option |
| Modes d'accès | Application web pour les intervenants (poste de travail et tablette) ; application mobile usager (Android et iOS) ; voies de rechange sans appareil mobile (voir 2.6) |

### Statut de maturité — déclaration franche

Conformément à la section 20 de votre avis, nous distinguons ce qui existe de ce qui reste à produire.
Deux affirmations tiennent ensemble, et il importe de ne pas confondre l'une avec l'autre :

**La plateforme est construite.** VINA TÉLÉSOIN existe, s'exécute, et se démontre. Le domaine de
télésurveillance — cycle de vie du suivi, protocoles versionnés, calendrier des mesures attendues,
moteur de seuils et d'alertes, tableaux de bord, parc d'appareils, messagerie, appels audio et vidéo,
extraction d'évaluation — est livré du domaine à l'écran, avec son application mobile. Ce n'est pas
une maquette : c'est une application vérifiée par une chaîne d'essais automatisés dont les chiffres
figurent au 2.8, et dont nous pouvons faire la démonstration sur demande.

**Elle n'a jamais servi un seul usager réel.** Aucune cohorte, aucun établissement en exploitation,
aucun appareil médical branché à un domicile. Ce qui reste avant les premiers usagers n'est plus la
construction du cœur clinique, mais l'intégration au matériel effectivement retenu, la configuration
clinique avec vos équipes, l'homologation de sécurité, l'EFVP et les essais terrain.

| Renseignement demandé (§18.2) | Réponse |
|---|---|
| Nombre d'implantations en télésurveillance à domicile | **0** |
| Nombre d'usagers actuellement soutenus en télésurveillance | **0** |
| Niveau de maturité du socle applicatif réutilisé | Élevé — en production dans le réseau (plateforme clinique multi-établissements : dossier usager, alertes, journalisation, rôles, pilotage) |
| Niveau de maturité du domaine télésurveillance | **Construit et vérifié, non éprouvé en clientèle** — voir le tableau d'essais au 2.8 et le reliquat au 2.9 |

Nous assumons ce positionnement, et nous préférons le décrire ainsi plutôt que de nous présenter comme
un produit établi. Un projet pilote d'évaluation appelle un fournisseur capable de **s'adapter au
protocole d'évaluation** et de livrer exactement les données probantes attendues à la section 17 de
votre avis, plutôt qu'un produit figé qu'il faudrait contourner. La contrepartie — l'absence d'usage
clinique réel — est traitée sans détour au document 8.

### Légende utilisée dans les tableaux de fonctionnalités

| Marque | Signification |
|---|---|
| ● | **Livré et vérifié** dans VINA TÉLÉSOIN — code écrit, essais automatisés passants, écran démontrable |
| ◆ | **Capacité éprouvée** sur notre socle en production dans le réseau, réutilisée directement |
| ○ | **À développer** pour le projet |
| ◐ | **Configurable** par un utilisateur autorisé, sans programmation |
| △ | **Fourni par un partenaire** déclaré (matériel, connectivité, logistique) |

Une marque ● signifie que la fonction existe et s'exécute. Elle ne signifie pas qu'elle a été éprouvée
auprès d'usagers réels : aucune ne l'a été, et c'est l'objet même du pilote.

## 2.2 Description générale

VINA TÉLÉSOIN permet à une équipe clinique de soutien à domicile de suivre à distance un usager dans
son milieu de vie, du recrutement à la fin du suivi.

Le parcours type est le suivant. Un intervenant **inscrit** un usager, choisit un **protocole de
télésurveillance** correspondant à sa condition (MPOC, insuffisance cardiaque, diabète, suivi
postopératoire, fragilité), **personnalise ses seuils** d'alerte, et lui attribue une combinaison
d'objets connectés. L'usager reçoit ses appareils préconfigurés, avec au besoin une passerelle
cellulaire fournie. Ses mesures remontent automatiquement — ou sont saisies manuellement par lui, un
proche ou le personnel de sa RI ou RPA. La plateforme les compare aux **mesures attendues** du
protocole et aux seuils de l'usager, génère les **alertes** hiérarchisées, les attribue à une équipe ou
à un intervenant, et les priorise dans un **tableau de bord populationnel**. L'intervenant traite
l'alerte, documente son action, la ferme ou l'escalade. Tout est horodaté, versionné et extractible
pour l'évaluation du projet.

## 2.3 Gestion clinique et populationnelle (§8, §10.1)

| Fonctionnalité | Statut | Précision |
|---|---|---|
| Inscription, activation, suspension et fermeture du suivi | ● | Cycle de vie explicite de l'épisode, chaque transition datée, attribuée et motivée |
| Gestion de plusieurs établissements, territoires, équipes et points de service | ● ◆ | Cloisonnement appliqué au domaine et à la persistance, vérifié par des essais d'architecture |
| Profils de suivi individualisés | ● | Protocole + seuils + objets attribués + fréquences |
| Gestion des épisodes de suivi et historique complet | ● | Un usager peut avoir plusieurs épisodes successifs |
| Gestion de plusieurs programmes ou clientèles | ◐ | **Partiel, et nous le disons** : le protocole tient lieu de programme. Un regroupement explicite « programme » reste à ajouter si votre découpage l'exige |
| Recherche et filtrage des usagers | ● | Recherche multicritère, filtrage et tri exécutés en base, pagination |
| Gestion des équipes responsables et attribution | ● | Constitution, ajout et retrait de membres, désactivation ; le dernier membre ne peut être retiré |
| **Tableau de bord populationnel** : cohorte, priorisation par niveau de risque, files d'alertes, filtres | ● | Vue de travail principale de l'intervenant ; tri par niveau puis ancienneté, calculé en base |
| **Tableau de bord individuel** : mesures, tendances longitudinales, adhésion, historique du suivi | ● | Graphique de tendance par paramètre, avec la bande des seuils applicables superposée |
| Documentation des actions cliniques et gestion des tâches | ● | Note d'intervention en écriture seule : une rectification s'ajoute et laisse l'originale lisible |
| Production de rapports | ● | Cinq rapports à colonnes documentées, export CSV |
| Compteurs temps réel : usagers recrutés, actifs simultanés, licences (ouvertes, occupées, inutilisées, suspendues), appareils actifs / de réserve / réattribués (§12) | ● | Les six compteurs de votre section 12 sont livrés, y compris le décompte des licences |

## 2.4 Alertes (§10.2)

| Fonctionnalité | Statut | Précision |
|---|---|---|
| Plusieurs niveaux d'alerte | ● ◐ | Niveaux et libellés configurables |
| Seuils personnalisés par usager | ● ◐ | Seuils de référence au protocole, surchargés par usager |
| **Historique des modifications de seuils** | ● | Chaque version de seuil est datée, attribuée et conservée |
| Règles combinant mesures physiologiques et réponses aux questionnaires | ● ◐ | Moteur déclaratif ; la règle de conjonction lit les mesures **et** les réponses de questionnaire |
| Attribution à un intervenant ou à une équipe | ● | Attribution automatique par règle, réattribution manuelle |
| Horodatage : génération, consultation, prise en charge, fermeture | ● | Chaque transition d'état est horodatée et attribuée |
| Documentation de l'action et de la disposition | ● | Liste de dispositions configurable + texte libre |
| Classification comme **faux positif documenté** | ● | Disposition dédiée, avec motif — indicateur clé de l'évaluation |
| Escalade selon des règles préétablies | ● ◐ | Escalade sur délai de prise en charge non respecté, ou sur aggravation ; justification obligatoire |
| Extraction complète des données d'alerte | ● | Les 14 champs de votre section 17.1, en CSV, XLSX, JSON et PDF (document 7) |

**Conception clé.** Une alerte conserve, de façon immuable, **le seuil qui s'appliquait au moment de sa
génération**. Modifier les seuils d'un usager ne réécrit jamais l'historique des alertes passées. Ceci
répond directement à votre question 15.

## 2.5 Protocoles, questionnaires et rappels (§10.3)

| Fonctionnalité | Statut | Précision |
|---|---|---|
| Création et modification de protocoles **sans programmation** | ● ◐ | Éditeur destiné aux pilotes cliniques : brouillon, règles, simulation sur données réelles, publication versionnée |
| Configuration des fréquences de mesure | ● ◐ | Par paramètre : quotidien, hebdomadaire, plage horaire, fenêtre de tolérance |
| Création et adaptation de questionnaires | ● ◐ | Échelle, choix, oui/non, numérique, texte ; aide par question, aperçu tel que l'usager le verra |
| Questionnaires validés (sous licence) | ○ | Intégrables lorsque les droits d'utilisation sont détenus par l'Établissement ; nous n'en détenons pas de licence propre. La plateforme **refuse de publier** un instrument déclaré normalisé tant que le droit d'usage n'est pas confirmé |
| Règles conditionnelles et adaptation du parcours | ● ◐ | Questions conditionnelles ; une règle de suite peut ouvrir une tâche à l'équipe |
| Programmation de rappels | ● ◐ | Dérivés des occurrences attendues, sans calendrier parallèle ; heures de silence, avance et délai de grâce réglés par établissement |
| Transmission de contenu éducatif | ● ◐ | Fiches versionnées, remises tracées, accusé de lecture ; contenu fourni par l'Établissement. La remise est consultée dans l'espace de l'usager ; l'envoi *poussé* dépend d'une passerelle (2.7) |
| **Versionnage des protocoles** avec historique | ● | Un usager reste rattaché à la version en vigueur à son inscription ; la migration est un acte explicite et tracé. Une fiche relue est citée **dans la version qui lui a été remise**, non dans la version courante |

## 2.6 Expérience de l'usager, proches aidants, RI et RPA (§10.4, §10.5)

### Expérience de l'usager

| Fonctionnalité | Statut | Précision |
|---|---|---|
| Interface en français | ● ◆ | Interface, messages du serveur et libellés d'erreur en français |
| Utilisation simple, instructions claires, faible littératie numérique | ● | Écrans à action unique, gros caractères, vocabulaire non technique, aucune navigation profonde. L'espace de l'usager est atteignable par une adresse courte, mémorisable, et par une entrée de menu — non par un identifiant technique |
| Accessibilité (limitations physiques, sensorielles, cognitives) | ● | **WCAG 2.2 niveau AA** et **SGQRI 008 3.0**, vérifiés automatiquement par `axe-core` sur chaque écran **et dans chaque état** — formulaire ouvert, menu déployé, message d'erreur affiché. **Zéro violation.** Cibles portées à 44 px dans l'espace de l'usager, au-delà du minimum réglementaire de 24 px |
| Utilisable sur différents appareils | ● | Application mobile Android et iOS ; interface web éprouvée à quatre largeurs (390, 768, 1280 et 1680 px), sans débordement horizontal ni chevauchement |
| Rappels, questionnaires, contenu éducatif | ● ◐ | Voir 2.5 |
| **Aide automatisée du domicile** | ● | Répond aux questions d'organisation en citant sa source dans le dossier ; toute question touchant la santé est **transmise à l'équipe avec un message déjà rédigé**. Voir 2.7 |

### Voies de rechange lorsque l'usager n'a ni appareil mobile ni Internet (§10.4)

C'est une exigence structurante compte tenu du territoire de l'Abitibi-Témiscamingue. Nous prévoyons
une chaîne complète de solutions de repli, du plus autonome au plus assisté :

1. **Appareils à transmission cellulaire directe** — l'appareil transmet seul, sans téléphone ni Wi-Fi
   chez l'usager. △
2. **Passerelle cellulaire préconfigurée** fournie avec les appareils — l'usager n'a rien à
   installer ni à appairer ; les appareils Bluetooth transmettent par la passerelle. △
3. **Mémoire tampon et retransmission** — l'appareil et la passerelle conservent les mesures hors
   connexion et les transmettent au rétablissement du réseau, en conservant l'heure réelle de la
   mesure. △ ○
4. **Saisie par un tiers autorisé** — proche aidant, personnel de RI ou de RPA, intervenant en visite,
   avec traçabilité de l'auteur de la saisie. ●
5. **Relais téléphonique** — collecte par appel automatisé ou par l'intervenant, avec saisie dans la
   plateforme. La saisie est livrée ; **l'appel automatisé ne l'est pas** et dépend d'un partenaire
   de téléphonie. ● / ○ △
6. **Mode carnet** — l'usager consigne ses mesures sur papier ; elles sont saisies lors d'un contact,
   avec l'horodatage réel déclaré et distingué d'une mesure transmise automatiquement. ●

Dans tous les cas, la plateforme distingue le **mode de collecte** (automatique, saisie usager, saisie
tiers, relais téléphonique, carnet) — donnée d'évaluation essentielle pour documenter les barrières de
connectivité (votre question 12).

### Proches aidants, RI et RPA

| Fonctionnalité | Statut | Précision |
|---|---|---|
| Accès contrôlé du proche aidant | ● | Portée définie par l'intervenant : consultation seule, saisie de mesures, réception de rappels. Un écran dédié lui montre **les personnes qu'il accompagne et ce qui est autorisé pour chacune** |
| Gestion du **consentement** et des autorisations | ● | Consentement daté, révocable, tracé ; l'accès d'un proche cesse à la révocation et à la clôture de l'épisode. L'usager peut retirer lui-même un accès qu'il a accordé |
| Accès adapté au personnel de RI et de RPA | ● | Vue par milieu de vie, liste des résidents suivis, saisie assistée |
| Rôles distincts professionnels / proches / personnel du milieu de vie | ● ◆ | Huit rôles, refus par défaut, éprouvés par un balayage automatisé des habilitations écran par écran |
| **Traçabilité par catégorie d'utilisateur** | ◆ | Chaque action porte l'identité, le rôle et l'établissement de son auteur |

## 2.7 Communication (§10.6)

| Canal | Statut | Précision |
|---|---|---|
| Messagerie sécurisée intervenant ↔ usager / proche | ● | À l'intérieur de la plateforme, en temps réel, journalisée, jamais par courriel ordinaire. Qui recevra le message est **dit avant de l'écrire** : la liste vient du consentement, non de l'appareil |
| Notifications par application | ● | Rappels, messages, demandes de mesure ; indicateur de messages non lus |
| Messages textes (SMS) | ○ △ | **Non livré.** La barrière qui interdit tout contenu clinique sur un canal externe est en place et appliquée à la construction de l'envoi ; il manque l'adaptateur d'un fournisseur SMS |
| Courriels | ● △ | Passerelle SMTP livrée, **désactivée par défaut** : le canal est `aucun` tant qu'un relais et une adresse d'expéditeur ne sont pas configurés, et le serveur refuse de démarrer si l'un manque. Notifications neutres uniquement — jamais de contenu clinique |
| Appels audio et vidéo | ● | Visioconsultation intégrée : serveur média, jeton à durée de vie courte, **aucun enregistrement**, bannière d'appel entrant sans décrochage automatique |
| Appels téléphoniques automatisés | ○ △ | **Non livré.** Dépend d'un partenaire de téléphonie |
| Interface conversationnelle automatisée | ● ◐ | **Livrée**, avec **choix du fournisseur d'IA par configuration** — assistant local, Anthropic, ou tout modèle parlant le protocole ouvert, y compris hébergé par l'Établissement. Voir l'encadré ci-dessous |

### L'aide automatisée — ce qu'elle fait, et surtout ce qu'elle ne fait pas

Nous recommandions, dans une version antérieure de cette réponse, de ne pas placer l'interface
conversationnelle sur le chemin critique du pilote. Elle est aujourd'hui livrée ; la recommandation
change, la prudence ne change pas.

**Elle est un guide du dossier, jamais un soignant.** Elle répond à ce qu'une personne se demande en
ouvrant son application — quand est ma prochaine mesure, que disait la fiche qu'on m'a remise — en
citant sa source. Dès qu'une question touche l'état de santé, elle passe la main à l'équipe et
**rédige le message à la place de la personne**, pour qu'elle n'ait pas à le retaper. C'est le moment
précis où quelqu'un renonce, et une question sur un essoufflement qui ne part jamais est exactement
celle qu'il fallait recevoir.

Quatre garde-fous sont dans le code, non dans la documentation :

- **Elle ne peut pas répondre sans source.** Une réponse sans provenance est refusée à sa
  construction : il n'existe pas d'état du programme où elle puisse en produire une.
- **Elle ne voit pas les valeurs de mesures.** On ne lui transmet que ce qui est *attendu* de la
  personne et les fiches qui lui ont été remises. Lui donner les valeurs l'inviterait à les commenter,
  et commenter une saturation est un acte clinique que personne n'aurait relu.
- **Rien ne sort de l'établissement par défaut.** L'assistant local est l'implantation par défaut :
  aucun renseignement ne quitte le parc informatique. Un assistant distant existe et s'active
  **par configuration explicite**, jamais implicitement.
- **Le consentement est évalué contre l'assistant effectivement configuré.** Une personne peut
  accepter une aide automatisée locale et refuser que ses données sortent de l'établissement. Changer
  d'assistant ne contourne pas ce refus : l'assistant se tait.

**Le fournisseur d'IA est un réglage, pas une dépendance.** L'assistant se configure vers l'un ou
l'autre de trois moteurs, sans reprise de code :

| Moteur | Ce qu'il est | Les données sortent-elles ? |
|---|---|---|
| `local` — **défaut** | Un jeu de règles déclaré. Deux exécutions sur les mêmes données produisent le même texte | **Non** |
| `anthropic` | Trousse du fournisseur | Oui |
| `ouvert` | **Protocole ouvert de conversation** : OpenAI, Azure OpenAI en région canadienne, Mistral, un fournisseur souverain québécois, ou **un modèle installé sur vos propres serveurs** (vLLM, Ollama). Seule l'adresse change | **Selon l'adresse** — déclaré par l'établissement |

Ce troisième moteur est écrit sans aucune trousse de fournisseur : chacune serait une dépendance de
plus à auditer, pour un protocole qui s'écrit en une centaine de lignes. Trois conséquences pour
vous :

- **Vous choisissez où vont les renseignements de santé**, y compris « nulle part ». Un modèle
  installé sur les serveurs de l'Établissement donne la qualité d'un modèle de langage *et* la
  propriété de ne rien transmettre — c'est, à notre avis, la configuration la plus intéressante pour
  un organisme public québécois, et c'est la seule où une personne ayant refusé toute transmission
  externe peut malgré tout se servir de l'assistant.
- **Le choix reste réversible.** Le pilote court sur douze à quatorze mois ; le paysage des modèles
  se recompose plus vite que cela. S'engager sur un fournisseur pour la durée du projet serait un
  pari inutile.
- **Changer de modèle change la qualité des réponses, jamais leur périmètre.** La consigne, le
  schéma qui contraint la sortie et les invariants du domaine sont communs à tous les moteurs. Un
  essai automatisé vérifie qu'ils ne peuvent pas diverger d'un fournisseur à l'autre.

Si vous souhaitez un fournisseur précis que nous n'avons pas nommé, la question à nous poser est
simplement : **expose-t-il le protocole ouvert de conversation ?** Si oui, c'est une ligne de
configuration. Sinon, c'est un adaptateur d'environ cent lignes, derrière la même interface.

**Réserve que nous formulons nous-mêmes.** L'invite qui gouverne l'assistant distant n'a pas encore
été relue par un clinicien. Nous recommandons que cette relecture soit une condition de son
activation, et que le pilote démarre sur l'assistant **local**, dont les réponses sont
déterministes — deux exécutions sur les mêmes données produisent le même texte, ce qu'un modèle de
langage ne garantit pas.

**Consentement, confidentialité et journalisation.** Chaque canal est activé par usager selon le
consentement recueilli. Aucun renseignement clinique n'est transmis par un canal non chiffré (SMS,
courriel) : ces canaux ne portent que des notifications neutres invitant à ouvrir la plateforme. Toute
communication émise ou reçue est journalisée (auteur, destinataire, canal, horodatage, statut de
remise) sans que le contenu soit accessible en dehors du dossier de l'usager.

## 2.8 Architecture (résumé)

L'architecture détaillée fait l'objet d'un document technique disponible sur demande. En résumé :

- **Architecture hexagonale (ports et adaptateurs) et conception pilotée par le domaine.** Le cœur
  métier — protocoles, calendrier de mesures attendues, moteur de seuils et d'alertes, cycle de vie du
  suivi — est isolé de toute technologie. Les objets connectés, les fournisseurs de données, les
  canaux de communication et le dossier clinique sont des **adaptateurs interchangeables**. C'est ce
  qui permet d'intégrer des appareils de plusieurs fabricants sans réécrire le cœur clinique.
- **Multi-établissements par conception.** Chaque donnée porte son établissement d'appartenance ;
  l'isolement est appliqué au niveau du domaine et de la persistance, et non par simple filtrage
  d'affichage (voir document 6).
- **Modèle de données à écriture seule pour les faits cliniques.** Mesures, alertes, seuils appliqués,
  versions de protocoles et interventions sont conservés de façon immuable et versionnée. Aucune
  modification de paramétrage ne réécrit l'historique.
- **Ingestion asynchrone découplée.** Les mesures entrantes passent par une file de messages qui
  absorbe les pointes, garantit la reprise en cas d'indisponibilité et permet la retransmission
  différée des appareils revenus en ligne.
- **Pile technologique** : services applicatifs Java 21 / Spring Boot, base de données PostgreSQL 16,
  API REST décrite en OpenAPI 3 (**190 adresses**), interface web **Angular** en français, application
  mobile usager React Native pour Android et iOS. L'authentification repose sur un compte, un mot de
  passe, une session côté serveur dont le témoin est `HttpOnly`, et un **second facteur temporel**
  (RFC 6238) disponible sur le web comme sur le téléphone. L'adaptateur de fédération OpenID Connect
  est écrit et désactivé par défaut ; son **raccordement à un fournisseur réel reste à faire**, et
  nous ne le déclarerons vérifié qu'après (voir 2.9 et document 6).

### Ce que la qualité veut dire ici — chiffres mesurés, non visés

Une réponse à un appel d'intérêt affirme volontiers « une couverture de tests élevée ». Nous préférons
donner les nombres, tels que la dernière exécution de la chaîne les a produits :

| Mesure | Valeur | Comment elle est tenue |
|---|---|---|
| Essais automatisés côté serveur | **2 136** | 1 047 sur le domaine clinique, 631 sur l'application, 157 sur l'infrastructure, 301 sur la pile assemblée |
| Couverture de code **agrégée** | **96,6 % des lignes · 94,0 % des branches** | Mesurée sur un rapport unique à l'échelle du projet, jamais module par module — un module isolé sous-estime la couverture apportée par les couches voisines |
| **Score de mutation** | domaine **93,7 %** · application **95,9 %** | C'est cette mesure, et non la couverture, qui détecte un essai sans assertion : le code est délibérément altéré, et l'essai doit échouer |
| Scénarios de bout en bout sur navigateur | **648** | Accessibilité, mise en page à quatre largeurs, habilitations écran par écran |
| Scénarios sur la **pile réelle en conteneurs** | **45** | PostgreSQL, serveur et relais véritables — là où seul le vrai serveur peut refuser |
| Mise en page et parcours de l'application mobile | **28** | Connexion, second facteur, barre d'onglets et *Mon compte*, à cinq largeurs : aucun libellé tronqué, aucune cible sous le seuil, aucun chevauchement |

- **La porte est un cliquet, non un objectif** : la construction échoue si la couverture *baisse*,
  même en restant au-dessus du seuil. Nous signalons volontiers que cette porte a déjà été prise en
  défaut chez nous — elle vérifiait un fichier que le rapport agrégé ne produit pas, et réussissait
  donc quelle que soit la couverture réelle. Une porte qui laisse tout entrer est pire que pas de
  porte : elle fait croire que le seuil est tenu. Le défaut est corrigé et documenté.
- **Le cloisonnement multi-établissements est une invariante testée**, pas une intention : des essais
  d'architecture vérifient à chaque livraison qu'aucun chemin d'accès ne le contourne.
- **Ce que les essais ne disent pas.** Aucun de ces chiffres ne prouve qu'un usager âgé saura se
  servir de l'application, ni qu'un seuil clinique est bien choisi. Ils prouvent que le logiciel fait
  ce qu'on a écrit qu'il devait faire. Le reste est l'objet de votre pilote, et c'est bien ainsi.

## 2.9 Adaptations requises et feuille de route (§18.2)

### Adaptations requises pour le projet

| Adaptation | Nature | État |
|---|---|---|
| Construction du domaine télésurveillance | Développement | **Fait** — c'était l'essentiel de l'effort, et il est derrière nous |
| Intégration des objets connectés du partenaire retenu | Un adaptateur par famille d'appareils | **À faire**, une fois le partenaire confirmé. Sept protocoles et cinq formats sont déjà décodés, avec un simulateur d'objets ; l'adaptateur du matériel réel reste à écrire |
| Configuration des protocoles cliniques par clientèle (MPOC, insuffisance cardiaque, diabète, fragilité, postopératoire) | Ateliers cliniques + configuration | **À faire avec vos équipes.** L'outil de configuration est livré ; le contenu clinique vous appartient |
| Adaptation aux modes dégradés du territoire de l'Abitibi-Témiscamingue | Conception et essais terrain | Conception faite (file d'envoi hors connexion, horodatage de prise conservé) ; **essais terrain à faire** |
| Extraction des données d'évaluation selon votre protocole | Configuration + rapports | **Fait** pour les quatre formats et neuf jeux de données ; ajustement au protocole d'évaluation à convenir |
| Intégration au dossier clinique informatisé, si souhaitée | Adaptateurs FHIR / HL7 v2 | **À faire** — optionnelle, la solution fonctionne sans (document 7) |
| Fédération OpenID Connect et authentification multifacteur | Branchement au fournisseur d'identité | **À faire** — l'architecture à témoin `HttpOnly` est en place, le fournisseur d'identité reste à fédérer |

### Ce qui reste à construire — la liste complète

Nous préférons énumérer le reliquat que le laisser deviner. Rien d'autre que ceci n'est absent :

| Élément | Pourquoi il n'est pas fait |
|---|---|
| **Passerelle SMS** | Dépend d'un fournisseur. La barrière de contenu clinique est déjà en place ; il manque l'adaptateur |
| **Appels téléphoniques automatisés** | Dépend d'un partenaire de téléphonie |
| **FHIR R4 et HL7 v2** | Supposent un partenaire d'intégration et un profil convenu, non un développement isolé. Votre section 16 demande « notamment CSV, XLSX, JSON ou une interface documentée » : les quatre formats et la description OpenAPI sont livrés |
| **Fédération OpenID Connect et authentification multifacteur** | Suppose le fournisseur d'identité de l'Établissement, donc une décision qui ne nous appartient pas |
| **Instruments cliniques normalisés** (PHQ-9, CAT…) | Décision contractuelle avant décision technique — voir 2.5 |
| **Adaptateurs des appareils réellement retenus** | Le partenaire matériel n'est pas confirmé |
| **Regroupement explicite en « programmes »** | Le protocole en tient lieu aujourd'hui ; à ajouter si votre découpage l'exige |

### Feuille de route du produit

| Horizon | Contenu |
|---|---|
| **Livré** | Cycle de vie du suivi, protocoles et questionnaires configurables et versionnés, collecte automatique et manuelle, seuils et alertes, tableaux de bord populationnel et individuel, messagerie temps réel, appels audio et vidéo, rappels, contenu éducatif, parc d'appareils, tâches, rapports, accès des proches aidants et des RI/RPA, aide automatisée du domicile, traçabilité et extraction complètes (section 17), application mobile avec file d'envoi hors connexion |
| **Avant les premiers usagers** | Adaptateurs des appareils retenus, configuration clinique en atelier, fédération OpenID Connect et authentification multifacteur, homologation de sécurité et EFVP, essais terrain de connectivité |
| **En cours de pilote** | Passerelle SMS, appels téléphoniques automatisés, enrichissement des rapports d'évaluation sur données réelles |
| **Au-delà du pilote** | Interopérabilité FHIR R4 et HL7 v2 avec le dossier clinique, aide à la décision sur tendances longitudinales, déploiement à plus grande échelle |

Toute capacité d'aide à la décision reposant sur l'intelligence artificielle, si elle était retenue,
serait soumise aux exigences applicables du réseau. L'aide automatisée déjà livrée (2.7) n'en est pas
une : elle ne porte aucun jugement clinique, et le code l'en empêche.

## 2.10 Clientèles desservies (§7)

| Clientèle | Solution déjà utilisée | Protocole déjà disponible | Adaptation requise |
|---|---|---|---|
| MPOC | Non | Non | Configuration du protocole en atelier clinique |
| Insuffisance cardiaque | Non | Non | Configuration du protocole en atelier clinique |
| Diabète | Non | Non | Configuration du protocole en atelier clinique |
| Personnes âgées en santé fragile | Non | Non | Configuration ; ajout du détecteur de chute et du capteur de mouvement |
| Suivi postopératoire ou posthospitalier | Non | Non | Configuration ; protocole à durée déterminée avec sortie planifiée |
| Personnes en RI ou en RPA | Non | Non | Rôles et vues du milieu de vie |
| Personnes présentant une déficience physique | Non | Non | Accessibilité renforcée, saisie assistée, voies de rechange |

Réponse franche : **aucun protocole clinique n'est préconfiguré aujourd'hui**, et le tableau ci-dessus
n'a pas changé depuis notre première réponse. Ce qui a changé est l'outil : l'éditeur de protocoles et
de questionnaires est livré, avec simulation sur données réelles avant publication. Nous considérons
que c'est préférable pour un projet d'évaluation — les protocoles doivent être définis par vos équipes cliniques,
pas hérités d'un autre système de santé. Nous fournissons l'outil de configuration, l'accompagnement en
atelier et la validation ; la responsabilité clinique du contenu demeure à l'Établissement.

**Critères d'admissibilité et limites d'utilisation.** VINA TÉLÉSOIN est un outil de **suivi à
distance et d'aide à l'organisation des soins**. Ce n'est pas un dispositif de surveillance continue en
temps réel, ni un service de télésurveillance d'urgence 24/7 : les alertes sont traitées selon les
plages de service définies par l'Établissement, et l'usager doit être informé que la plateforme ne
remplace pas le 911. Ce point est repris au document 8.
