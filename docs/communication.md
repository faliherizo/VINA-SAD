# Communication — messagerie, appels et espaces par profil

Réponse à la [section 10.6 de l'avis](appel-interet-20260459AI.md) : ce que la solution offre, et
comment le consentement, la confidentialité, la journalisation et la gestion des communications sont
assurés.

**Date** : 18 août 2026 · **Vérifié par** : 21 tests de domaine, 12 tests de cas d'utilisation,
6 tests sur connexion WebSocket réelle, 11 scénarios HTTP, 45 scénarios de bout en bout.

---

## 1. Ce que la solution offre

| Ce que l'avis demande | État | Comment |
|---|---|---|
| Messagerie sécurisée | ✅ | Interne à la plateforme, instantanée par WebSocket, avec repli |
| Appels audio | ✅ | Serveur média SFU, jeton à durée de vie courte |
| Appels vidéo | ✅ | Même chemin, la vidéo en plus |
| Notifications par application | ✅ | Diffusées sur la même voie temps réel |
| Interface conversationnelle automatisée | ◐ | Le relais vocal existe comme mode de collecte ; l'assistant conversationnel n'est pas construit |
| Messages textes | ◐ | Modélisés et journalisables ; aucune passerelle branchée |
| Courriels | ◐ | Idem |
| Appels téléphoniques automatisés | ❌ | Non commencé |
| Autres mécanismes | ✅ | Contenu éducatif remis, rappels dérivés des occurrences |

Ce qui reste ◐ ou ❌ tient à des **passerelles vers des tiers**, non à la plateforme : la barrière qui
interdit d'y faire transiter du contenu clinique est déjà en place et appliquée à la construction de
l'envoi.

---

## 2. Le socle repris du projet BFF-COOKIE-HTTPONLY

Trois choix éprouvés y ont été repris, et un a été écarté.

| Repris | Pourquoi |
|---|---|
| **WebSocket + STOMP** | Séparation nette entre diffusion (`/topic`) et file individuelle (`/user/queue`) — c'est elle qui permet qu'un message refusé ne paraisse nulle part |
| **SFU LiveKit avec jeton signé côté serveur** | Les règles du domaine s'appliquent **avant** l'émission du jeton ; le serveur média n'a aucune décision d'autorisation à prendre |
| **Aucun enregistrement, garanti par construction** | Absence de composant d'enregistrement au déploiement, absence de l'autorisation dans le jeton, valeur unique dans le modèle |

**Écarté : le BFF à témoin HttpOnly.** Il résout un problème que telesoin n'a pas encore — son
identité transite par des en-têtes de développement, et passera à OpenID Connect au lot 7.2.
Introduire un BFF maintenant ajouterait un service à exploiter pour protéger un jeton qui n'existe
pas. La décision est datée : le jour où le témoin de session arrivera, c'est lui qui authentifiera
la poignée de main.

---

## 3. Consentement

**Une seule règle, appliquée partout.** L'accès à la messagerie et aux appels passe par la même
politique que le reste du dossier : identité de l'usager, rôle professionnel, ou consentement actif
de portée suffisante. Aucune règle propre à la communication n'a été écrite — une règle d'accès
dupliquée finit toujours par diverger de l'originale.

Conséquences concrètes, toutes vérifiées :

- un proche sans consentement qui écrit reçoit un refus sur sa file individuelle, et **rien ne part
  sur le fil** ;
- une révocation produit un effet immédiat : le consentement est relu à chaque message, jamais
  conservé côté client ;
- un jeton d'accès au serveur média n'est **jamais émis** à qui n'a pas de titre — le serveur média
  n'a donc rien à refuser.

---

## 4. Confidentialité

### Le serveur média n'apprend rien

Il ne reçoit qu'un **nom de salle opaque** — `appel-<identifiant>` — et un identifiant de
participant. Ni usager, ni établissement, ni motif. C'est ce qui permet d'employer un serveur du
commerce sans lui confier la moindre règle de confidentialité, et c'est éprouvé par un test.

### Aucun appel n'est enregistré

La garantie est **triple**, et chaque niveau tient seul :

| Niveau | Mécanisme |
|---|---|
| Modèle | `PolitiqueEnregistrement` n'a **qu'une valeur**. Une seconde ferait de l'absence d'enregistrement un réglage, et un réglage se change |
| Jeton | L'autorisation `roomRecord` est **absente** des droits accordés |
| Déploiement | Le composant d'enregistrement du serveur média **n'est pas déployé** |
| Schéma | Aucune colonne d'enregistrement. Un champ à faux serait un champ qu'on peut mettre à vrai |

La raison tient en une phrase : *enregistrer un appel clinique crée une catégorie de donnée sensible
qui n'existait pas*. Un enregistrement se conserve, se copie, s'exfiltre et se réquisitionne ; il
change la nature de ce que l'usager accepte quand il accepte un appel. Ce qui doit rester au dossier,
c'est la note d'intervention que l'intervenant rédige — pas la voix de l'usager.

**L'écran le dit à l'usager**, en toutes lettres, avant que l'appel ne commence. Une garantie qu'on
ne peut pas lire n'en est pas une pour la personne qui décroche.

### Le jeton d'accès

Cinq minutes de validité, portée d'une seule salle, demandé à chaque entrée et jamais mis en cache :
un jeton conservé serait un droit d'entrée dans une salle dont on est sorti.

---

## 5. Journalisation

Trois actes s'ajoutent au journal d'utilisation existant : ouverture d'un appel, entrée dans un
appel, fin d'un appel. Tous trois sont **cliniques** au sens de la question 9 de l'avis — ils
comptent donc dans la définition de l'intervenant actif, contrairement à la simple consultation d'une
liste.

Chaque message porte son auteur, son rôle, son horodatage et son accusé de lecture. Chaque appel
porte son initiateur, ses participants, sa nature, et **deux horodatages distincts** : l'ouverture et
le début effectif de la conversation.

La distinction n'est pas cosmétique. Compter la durée depuis l'ouverture gonflerait chaque appel du
temps de sonnerie, et la charge d'intervention mesurée serait fausse **dans le sens qui arrange**.
De même, un appel non rejoint est **manqué**, jamais terminé : les confondre effacerait le signal
d'un usager devenu injoignable — précisément ce qu'un télésuivi doit repérer.

---

## 6. Gestion des communications

### Ce que le temps réel ne décide pas

La diffusion est un **effet de bord de l'écriture, jamais sa condition**. Un message est d'abord
enregistré — avec consentement, cloisonnement et journalisation —, puis diffusé. Si la diffusion
échoue, le message demeure au dossier et sera lu au prochain chargement. L'inverse produirait des
messages visibles à l'écran et absents du dossier.

### Repli

Après trois échecs de poignée de main, l'interface bascule en mode **dégradé** et le dit : « la
liaison instantanée n'a pas pu s'établir — votre réseau la bloque peut-être ». Les messages
continuent d'arriver, à l'ouverture de l'écran plutôt qu'aussitôt.

Un usager qui ignore que sa voie est coupée croit que personne ne lui écrit. C'est pourquoi l'état
dégradé s'affiche au lieu de rester silencieux.

**Une fermeture nette compte comme un échec**, au même titre qu'une erreur. C'est le cas le plus
fréquent en établissement : un mandataire qui n'accepte pas la montée en WebSocket ferme proprement
la connexion, sans rien signaler. Ne compter que les erreurs laissait le client se reconnaître
indéfiniment — en silence, et sans jamais basculer en mode dégradé.

### Qui écrit par où

Le navigateur **écrit par HTTP** et **reçoit par WebSocket**. Ce n'est pas une inconséquence : la
diffusion est un effet de bord de l'écriture, et une écriture qui passerait par la voie temps réel
ferait dépendre l'enregistrement au dossier de l'état d'une connexion. Un message paraîtrait alors à
l'écran sans être au dossier — l'inverse exact de ce qu'on veut.

Le serveur expose bien une destination d'écriture STOMP, éprouvée par six tests sur connexion
réelle ; le client web ne l'emprunte pas. Elle reste disponible pour un client qui n'aurait pas de
voie HTTP commode, et un scénario de bout en bout vérifie que le navigateur, lui, **n'envoie aucune
trame d'écriture**.

### Une limite assumée

Le courtier de messages est **en mémoire**. Il convient à un pilote de 400 usagers sur une seule
instance ; il ne convient pas à plusieurs instances, où deux participants connectés à des nœuds
différents ne se verraient pas. Le passage à un courtier externe est une décision d'exploitation,
non une réécriture : une seule classe change.

### La poignée de main est ouverte, et il faut dire pourquoi

Un navigateur **ne peut poser aucun en-tête** sur une requête WebSocket : l'interface du langage ne
l'expose pas. L'identité ne peut donc pas voyager là où le filtre d'identité la lit. Elle voyage dans
la trame de connexion STOMP, et **l'autorisation est appliquée message par message** par le domaine.
Ouvrir une connexion ne donne accès à rien.

Ce n'est pas la cible. Avec OpenID Connect, le témoin de session authentifiera la poignée de main
elle-même. Une seule ligne de configuration changera.

---

## 7. Espaces par profil

Huit rôles cohabitent, et tous atterrissaient jusqu'ici sur le tableau de bord — écran conçu pour une
intervenante. Un proche aidant y voyait une file d'alertes vide et une navigation dont aucune entrée
ne lui était accessible : **l'application lui paraissait cassée** alors qu'elle refusait simplement
des accès qu'il n'avait pas.

| Profil | Espace | Ce qu'il y trouve |
|---|---|---|
| Usager | `/mon-espace/:id` | Tâches du jour, saisie, questionnaires, fiches, messagerie, appels |
| Intervenante | `/tableau-bord` | File d'alertes, cohorte, tâches, dossiers |
| Pilote clinique | `/protocoles` | Protocoles, questionnaires, contenu éducatif, rapports |
| Agent d'inscription | `/cohorte` | Inscription, épisodes, consentements |
| Magasinier | `/parc` | Inventaire, attribution, objets connectés |
| Analyste | `/extraction` | Jeux de données, dictionnaire |
| **Proche aidant** | `/mes-acces` | **Nouveau** — les personnes accompagnées, et ce qui est autorisé pour chacune |
| **Personnel de milieu de vie** | `/mes-acces` | **Nouveau** — idem |

L'accueil `/accueil` oriente chacun. Deux règles le gouvernent :

- **redirection immédiate quand il n'y a qu'un espace** — un usager n'a rien à choisir, et lui
  présenter un menu d'un seul élément est une étape de plus, pas une clarté de plus ;
- **aucun espace inaccessible n'est montré**, même grisé. Afficher ce qu'on ne peut pas ouvrir
  enseigne à ignorer l'interface.

### L'espace du proche aidant

Ces profils avaient un accès **réel mais inutilisable** : ils pouvaient ouvrir un dossier *à
condition d'en connaître l'adresse*. Un proche aidant ne retient pas un identifiant de trente-six
caractères ; une préposée en résidence en suit plusieurs.

L'écran répond à la seule question qu'ils se posent : de qui suis-je responsable, et que puis-je
faire pour chacun ? Il dit aussi **ce qu'il ne permet pas** — un consentement de consultation seule
n'ouvre pas la saisie, et l'écran l'annonce plutôt que de laisser découvrir le refus au moment
d'envoyer une mesure, quand la personne a déjà fait l'effort de la prendre.

---

## 8. Se connecter, et savoir qui l'on est

### La connexion

L'application démarrait sur une identité d'infirmière que personne n'avait choisie. Le défaut ne
produisait aucune erreur : elle fonctionnait, pour la mauvaise personne. Il n'y a plus de compte par
défaut ; sans session, tout écran conduit à `/connexion`.

Cet écran **ne vérifie aucun mot de passe, et n'en demande pas**. Un champ qui accepte n'importe
quoi ressemble à une protection sans en être une — c'est pire que pas de champ du tout. Il annonce
donc ce qu'il est, et le choix se fait par **métier** plutôt que par code d'habilitation. La cible
reste la fédération OpenID Connect avec le fournisseur d'identité de l'Établissement ; d'ici là,
c'est le serveur qui refuse, et lui seul.

### « Mon compte »

Trois questions que personne ne pouvait poser :

| Question | Ce que l'écran répond |
|---|---|
| Qui suis-je pour cette application ? | Nom, identifiant, établissement |
| Qu'ai-je le droit d'y faire ? | Chaque habilitation **décrite par ce qu'elle permet**, jamais par son code |
| Qui a accès à mon dossier ? | Pour un usager : chaque accès accordé, avec un bouton pour le retirer |

La troisième relève du droit. La section 10.5 exige que le consentement soit révocable — mais un
consentement qu'on ne peut pas **voir** ne peut pas être révoqué en pratique, puisque l'usager
ignore ce qu'il a accordé, et à qui. Le retrait est **immédiat**, ne demande **aucune
justification**, et se confirme dans la page plutôt qu'en boîte de dialogue du navigateur : la
phrase qui dit ce que le retrait fait doit rester lisible pendant qu'on écrit le motif.

Le retrait passe par `POST …/revocation`, non par `DELETE`. Le motif voyage dans le corps, et un
corps sur `DELETE` se perd chez certains mandataires — le motif avec lui.

Les accès **déjà retirés restent affichés**, marqués comme tels : les masquer donnerait à croire
qu'ils n'ont jamais existé, alors que c'est précisément ce que l'usager vient vérifier quand il
doute.

### Recevoir un appel

Il manquait la moitié de la fonction : on pouvait appeler, personne ne pouvait être appelé. Une
bannière écoute désormais le fil d'appels de l'usager. Trois précautions la gouvernent :

- **elle ne décroche pas toute seule.** Une caméra qui s'allume sans geste de l'usager est une
  caméra dans son salon : le consentement à recevoir un appel se donne appel par appel ;
- **elle ne sonne pas chez celui qui appelle**, déjà dans la salle ;
- **elle disparaît quand l'appel se clôt**, y compris à distance. Une invitation qui subsiste après
  que l'appelant a raccroché conduit à rejoindre une salle vide, et à croire la liaison cassée.

Elle rappelle enfin, avant qu'on décroche, que **l'appel ne sera pas enregistré**.

Un appel écarté ne resonne pas : le serveur republie l'état d'un appel à chaque changement, et une
bannière qui reviendrait à chaque republication rendrait l'écran inutilisable.

---

## 9. Vérification

| Ce qui est éprouvé | Comment |
|---|---|
| Invariantes de l'appel | 21 cas de domaine : durée depuis le premier échange, manqué ≠ terminé, plafond de participants, garantie d'enregistrement |
| Messagerie temps réel | 6 cas sur **connexion WebSocket réelle** : diffusion, refus individuel, refus sans diffusion, rôle inconnu, diffusion à plusieurs |
| Chaîne des appels par HTTP | 11 scénarios : ouverture, jeton sans `roomRecord`, entrée du correspondant, natures réservées, compteurs, refus d'un tiers |
| Espaces par profil | 13 scénarios de bout en bout, accessibilité WCAG 2.1 AA comprise |
| Connexion, « Mon compte », retrait de consentement | 20 scénarios, dont l'accessibilité formulaire de retrait ouvert |
| Réception d'appel et messagerie temps réel | 12 scénarios sur **courtier STOMP simulé** : le vrai client se connecte, s'abonne et reçoit de vraies trames |
| Décisions d'autorisation du retrait | 12 tests de cas d'utilisation : l'usager retire, l'équipe retire, un tiers est refusé |

Vérification sur la pile réelle, quatre services en marche :

```
Ouverture         état Ouvert · Suivi programmé · enregistré : false
Salle             appel-839f3802-… (ni usager, ni établissement)
Jeton             HS256 · roomJoin, canPublish, canSubscribe, canPublishData
                  roomRecord ABSENT — aucun enregistrement possible
Entrée de l'usager  En cours · 2 participants
Refus d'un usager   403 « s'ouvre à l'initiative de l'équipe clinique »
```

Le test le plus utile est celui qui éprouve une **absence** : un message refusé arrive bien sur la
file individuelle de son auteur, et rien n'atteint le fil des autres participants. C'est un défaut
qu'aucune relecture de code ne rattrape, parce qu'il ne se voit qu'à deux clients connectés.

---

## 10. Trois défauts que seule la pile déployée révélait

Les tests passaient, et l'appel ne fonctionnait pas. Les trois causes étaient dans la
configuration, invisibles à la relecture comme aux scénarios sur interface simulée.

| Symptôme | Cause | Correction |
|---|---|---|
| « La liaison instantanée n'a pas pu s'établir » sur un poste sain | Le relais ne transmettait que le nom d'hôte, sans le port ; la vérification « même origine » comparait `localhost` à `localhost:4200` et refusait la poignée de main | Origine publique **déclarée** (`TELESOIN_ORIGINES_APPLICATION`), refus par défaut si elle est absente |
| « Appel impossible » à chaque tentative | Le serveur média répondait `404` : `auto_create: false` interdisait la création de la salle, et **rien ne la créait** | Création à l'entrée du premier participant — nul n'entre sans un jeton signé, émis après décision du domaine |
| Idem, sur un poste à jour | Le client `livekit-client` 2.x entre par `/rtc/v1`, que l'image `v1.8` ne sert pas | Image `v1.9` au minimum |

Le premier est le plus instructif : **le message d'erreur accusait le réseau de l'usager** pour une
erreur de configuration du serveur. Un test de poignée de main avec en-tête d'origine le constate
désormais, dans les deux sens — l'origine déclarée passe, toute autre est refusée.

Deux défauts d'interface ont été corrigés au même endroit :

- **une caméra absente n'interrompt plus l'appel.** Un ordinateur sans webcam, une caméra déjà prise
  par une autre application : l'appel audio fonctionne, et le faire échouer privait l'usager de tout
  moyen de parler à son équipe pour un motif qui ne concernait que l'image ;
- **un appel dont la liaison échoue est annulé**, non laissé ouvert. Le correspondant voyait sinon
  une invitation sonner dans le vide, puis un appel ni terminé ni manqué. Annulé, et non terminé :
  un appel terminé de durée nulle est indiscernable d'une conversation très brève.

Enfin, l'espace de l'usager **réclamait au serveur les notes d'intervention**, réservées au personnel
clinique — deux « Accès refusé » à chaque ouverture, pour des données que l'écran ne montrait même
pas. Une requête qu'on sait refusée apprend à l'usager que l'application se plaint sans raison, et le
jour où le refus est réel, il ne le lit plus.

---

## 11. Savoir qui l'on appelle

### La liste des correspondants

L'appel se lançait « vers le dossier », sans que l'appelant sache si quelqu'un était là pour
décrocher. Pour un usager, c'est décisif : composer un numéro qui sonne dans le vide décourage
d'essayer une seconde fois — et le télésuivi perd le seul canal par lequel il aurait signalé qu'il
ne va pas bien.

Chaque dossier présente donc les personnes qui lui sont liées : l'équipe responsable de l'épisode,
les proches consentis, l'usager. Chacune avec **son métier, sa photo et sa présence**, et deux
boutons — appeler, écrire.

| Décision | Pourquoi |
|---|---|
| La liste ne révèle rien de plus que le dossier | Même règle d'accès : un proche sans consentement n'apprend pas qui s'occupe de l'usager |
| L'**équipe de l'épisode**, non tout l'établissement | Présenter l'organigramme complet reviendrait à demander à l'usager de deviner qui l'a soigné |
| « Hors ligne » **n'empêche pas** d'appeler | L'appel sonne, et l'absence de réponse est consignée comme manquée — signal utile. Griser priverait l'équipe de faire sonner un écran en veille |
| La présence est écrite, non seulement colorée | La couleur seule ne porte jamais une information (WCAG 1.4.1) |

La présence vient des **connexions temps réel elles-mêmes** : une personne est joignable si, et
seulement si, une connexion ouverte la relie au serveur. Toute autre source — un « dernier accès »
en base, un battement applicatif — retarde la vérité, et un retard sur la présence se voit
immédiatement. Les sessions sont comptées, non signalées par un drapeau : refermer un onglet sur
deux ne rend pas absent.

### Le métier, et non le code d'habilitation

`ROLE_TS_INTERVENANT` dit ce qu'une personne a le droit de faire ; la **profession** dit qui elle
est. Un usager n'appelle pas « un intervenant clinique » : il appelle son infirmière, ou son
médecin. Les deux notions restent séparées — sans quoi il faudrait une habilitation par métier, et
redéployer la sécurité chaque fois qu'un nouveau métier rejoint l'équipe.

Le profil **n'autorise rien**. Il est modifiable par son titulaire, et une donnée qu'on se donne à
soi-même ne peut pas décider de ce à quoi on a droit : se déclarer médecin n'ouvre aucun dossier.

### La photo, et ce qu'elle emporte avec elle

Le fichier envoyé n'est **jamais** conservé tel quel. Il est décodé, recadré au centre, réduit à
256 pixels et ré-encodé en PNG. Deux effets, et le second est le plus important :

1. ce qui ne se décode pas comme une image n'en est pas une, quel que soit le type déclaré — un
   type d'envoi est une affirmation du client, jamais une preuve ;
2. le ré-encodage **efface les métadonnées**. Une photo prise au téléphone porte l'heure et, très
   souvent, les coordonnées GPS du lieu de la prise — c'est-à-dire le domicile de l'usager.
   Conserver le fichier reviendrait à publier son adresse à son entourage soignant sans qu'il l'ait
   décidé. Un test vérifie qu'aucun octet du fichier d'origine ne survit.

La photo est servie en **cache privé** et de courte durée : une donnée personnelle n'a pas à être
recopiée par un relais partagé, et un retrait doit produire un effet visible sans vider le cache.
Le retrait, justement, est immédiat et sans condition — une image de soi qu'on ne pourrait pas
reprendre serait une publication définitive.

### Écrire à quelqu'un, sans fil privé

« Écrire » conduit à la messagerie du suivi, et l'écran le dit : *les messages sont partagés avec
l'équipe de soins, rien n'est échangé en privé*. Ce n'est pas une limite technique mais un choix :
un échange privé entre l'usager et une seule infirmière soustrairait au reste de l'équipe une
information clinique — l'inverse de ce qu'un dossier doit faire.

### Ne pas offrir ce que le serveur refuse

Un pilote clinique peut lire un dossier — il règle les protocoles — mais n'a pas de relation
clinique avec l'usager et ne lui écrit pas. L'écran lui offrait pourtant la zone de rédaction et le
bouton d'envoi : il rédigeait, envoyait, et lisait « Accès refusé ». La messagerie et les commandes
d'appel sont désormais masquées pour qui ne peut pas s'en servir, avec la phrase qui dit pourquoi.
Offrir un bouton que le serveur refusera apprend à ignorer les messages d'erreur.

---

## 12. L'appel vidéo, et pourquoi il ne marchait pas

La signalisation aboutissait, les deux participants entraient dans la salle, chacun publiait sa
caméra — et aucun ne recevait l'autre. C'est le pire cas de figure : **tout paraît fonctionner**.
Trois causes distinctes, dans trois couches différentes.

| Cause | Ce qu'on voyait | Correction |
|---|---|---|
| Le serveur média annonçait son adresse de conteneur, `172.21.0.3` | Tous les couples de candidats ICE en `failed` ; l'appel échouait au bout du délai d'établissement | Adresse annoncée fournie au démarrage (`--node-ip`), joignable depuis le poste |
| Le repli TCP était configuré mais **jamais publié** | Aucune voie de secours là où l'UDP est bloqué — le cas ordinaire en établissement | Port publié, et **identique des deux côtés** : il est annoncé tel quel dans les candidats |
| Cinquante et un ports UDP publiés un à un | Le relais de Docker ne renvoyait pas les paquets d'abonnement sur le chemin ouvert par le navigateur | Port unique multiplexé, mode recommandé derrière un relais |

### Le défaut le plus instructif : répondre au mauvais appel

Une fois le média rétabli, l'appel échouait encore une fois sur trois — et les deux participants se
retrouvaient dans **deux salles différentes**. L'usager répondait à un appel ouvert une heure plus
tôt.

Fermer un onglet ne prévient pas le serveur : un appel resté « ouvert » y demeurait indéfiniment.
Personne ne s'en apercevait tant que rien ne lisait cette liste — jusqu'à ce que l'écran se mette à
proposer de rejoindre les appels en cours. Deux corrections :

- **la liste ne rend plus que les appels effectivement joignables** — un appel qui sonne depuis plus
  que le délai de réponse n'en est pas un ;
- **un balayage les marque « manqués »** toutes les minutes. Manqués, jamais terminés : un appel
  terminé de durée nulle est indiscernable d'une conversation très brève, et l'on perdrait le signal
  le plus utile d'un télésuivi — un usager devenu injoignable.

### La fenêtre entre l'ouverture de l'écran et l'abonnement

Il s'écoule une seconde ou deux entre le chargement d'une page et l'abonnement effectif au fil temps
réel. Un appel ouvert dans cet intervalle n'arrivait nulle part : le téléphone ne sonnait pas, sans
que rien ne le signale. La bannière interroge donc les appels en cours à trois moments — à
l'ouverture, dès que la voie est établie, puis toutes les quinze secondes. Le dernier est un filet :
il garantit qu'un appel finit toujours par se voir, même si la voie temps réel est coupée.

### Ce que le test simulé ne pouvait pas voir

« Appel en cours » s'affiche dès que la signalisation aboutit — c'est-à-dire **avant qu'un seul
paquet ait circulé**. Tous les scénarios sur interface simulée passaient sur un appel qui ne
transmettait rien.

La vérification qui compte est ailleurs : deux navigateurs, la pile en conteneurs, et l'assertion
que **chacun reçoit la piste de l'autre**. Elle vit dans un projet distinct
(`npm run e2e:pile-reelle`), parce qu'elle exige les quatre services en marche — c'est précisément
son intérêt.

---

## 13. Ce qui reste

1. **Passerelles SMS, courriel et téléphonie** — la barrière de contenu clinique existe déjà et
   s'applique à la construction de l'envoi ; il reste l'adaptateur.
2. **Interface conversationnelle automatisée** — le relais vocal humain existe comme mode de
   collecte ; l'assistant n'est pas construit.
3. **Relais TURN** — nécessaire pour traverser les pare-feux d'établissement. Non déployé : le
   déclarer sans l'éprouver donnerait l'illusion d'une couverture réseau qu'on n'a pas mesurée.
4. **Courtier de messages externe**, si la plateforme dépasse une instance.
5. **Authentification de la poignée de main**, avec OpenID Connect.
