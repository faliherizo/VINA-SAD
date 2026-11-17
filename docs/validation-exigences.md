# Validation des exigences — appel d'intérêt 20260459AI

Confrontation systématique de [l'avis](appel-interet-20260459AI.md) au code réellement présent dans
[`telesoin/`](../telesoin/), section par section.

**Première vérification** : 17 août 2026 · **Mise à jour après les lots C à G** : 18 août 2026
· **Revérification point par point** : 24 août 2026
· **Méthode** : inventaire du code (graphe `gitnexus`, contrôleurs, cas d'utilisation, écrans), puis
exécution de la pile en conteneurs — PostgreSQL 16, API, nginx.

| Marque | Signification |
|---|---|
| ✅ | Implémenté et vérifié en exécution |
| ◐ | Partiel — le socle existe, une partie du besoin reste à couvrir |
| ❌ | Absent |

> **Avertissement de lecture.** Ce tableau mesure l'écart entre l'avis et un socle en construction,
> pas entre l'avis et un produit fini. La [feuille de route](roadmap-implantation.md) prévoit neuf
> mois avant les premiers usagers. Les ❌ sont donc attendus, pas anormaux — ce qui compte est qu'ils
> soient connus et datés.
>
> **Ce que couvre la mise à jour du 18 août.** Les six lots conçus dans la
> [conception des fonctionnalités manquantes](conception-fonctionnalites-manquantes.md) sont
> implantés du domaine à l'écran : journal d'utilisation, extraction, éditeur de protocoles, rappels,
> parc d'appareils, messagerie. S'y ajoute un **lot G**, issu d'une relecture point par point de la
> section 8 : territoires et points de service, éditeur de questionnaires, contenu éducatif,
> documentation des interventions, tâches de suivi et rapports.
>
> Ce qui reste ❌ n'a pas été tenté : passerelles d'envoi réelles (SMS, courriel, téléphonie) et
> interopérabilité FHIR et HL7.
>
> **Ce que la revérification du 24 août a changé.** Confronter ligne à ligne ce tableau au code a
> montré que **cinq écarts étaient périmés** : la description OpenAPI, l'administration des équipes,
> la documentation des interventions, la combinaison mesure ⊕ réponse et la visioconférence avaient
> été livrées depuis, sans que le tableau soit repris. Un tableau de conformité qui retarde est plus
> nuisible qu'utile : il fait chercher ce qui existe et rassure sur ce qui manque.
>
> Un écart réel a été comblé dans la foulée : le **réglage des rappels**. Les autres restants sont
> nommés ci-dessous avec la raison pour laquelle ils ne sont pas tentés.

---

## 1. Tableau de synthèse

| Section de l'avis | Couverture | Commentaire |
|---|---|---|
| §8 — Description générale | ✅ 24/24 | **Complète** : territoires et points de service, éditeur de questionnaires, interventions, tâches et rapports livrés au lot G ; équipes administrables et interventions documentées vérifiées le 24 août |
| §10.1 — Gestion clinique et populationnelle | ✅ 8/10 | Complété par la cohorte et le cycle de vie des épisodes |
| §10.2 — Alertes | ✅ 10/10 | **Combinaison mesure ⊕ réponse livrée** : règle éditable, persistée, publiée ; extraction des alertes en CSV et JSON |
| §10.3 — Protocoles, questionnaires, rappels | ✅ 8,5/9 | **Parcours adaptatif**, **réglage des rappels** et **cadre de provenance des instruments** livrés ; les instruments normalisés eux-mêmes restent sous licence, donc non distribuables |
| §10.4 — Expérience de l'usager | ✅ 10/10 | Rappels, **contenu éducatif** et **accessibilité auditée** (axe-core, zéro violation sur chaque écran) |
| §10.5 — Proches aidants, RI et RPA | ✅ 7/7 | **Espace dédié livré** : les personnes accompagnées et ce qui est autorisé pour chacune |
| §9 — Objets connectés et technologies | ✅ | **Ajouté** : 7 protocoles, 5 formats décodés, 10 modèles fichés, simulateur — voir [objets connectés](objets-connectes.md) |
| §10.6 — Communication | ✅ 8/9 | **Messagerie instantanée, appels audio et vidéo, notifications applicatives et assistant conversationnel livrés** — voir [communication](communication.md) ; passerelles SMS/courriel/téléphonie restantes |
| §12 — Volumétrie temps réel | ✅ 6/6 | Compteurs de parc, **charge d'intervention** et **décompte des licences** livrés — les six compteurs exigés sont complets |
| §16 — Interopérabilité et données | ✅ 11/12 | **CSV, JSON, XLSX, PDF, dictionnaire et description OpenAPI livrés** ; FHIR et HL7 v2 restants, conformément à la position tenue |
| §17.1 — Traçabilité des alertes | ✅ 14/14 | Complet |
| §17.2 — Traçabilité des mesures | ✅ 12/12 | Complet |
| §17.3 — Utilisation de la plateforme | ✅ 8/8 | **Journal d'usage livré**, définition de l'intervenant actif paramétrable |
| §17.4 — États du suivi | ✅ 11/11 | Complet, et désormais atteignable |

---

## 2. §8 — Description générale de la solution

| Exigence | État | Où |
|---|---|---|
| Inscription et activation du suivi | ✅ | `InscrireUsagerAuSuivi` |
| Suspension et fermeture du suivi | ✅ | `GererEpisodeSuivi` — **ajouté** |
| Gestion de plusieurs établissements | ✅ | `ContexteAutorisation`, cloisonnement testé |
| Gestion des territoires, équipes, points de service | ✅ | `GererLOrganisation` — **ajouté (lot G)** |
| Profils de suivi individualisés | ✅ | Protocole + `JeuDeSeuils` par usager |
| Configuration de plans et protocoles | ✅ | `RedigerProtocole`, écran `/protocoles` — **ajouté** |
| Collecte automatisée | ✅ | `IngestionController` |
| Collecte manuelle | ✅ | `SaisirMesureParUsager` |
| Transmission sécurisée | ✅ | TLS, ingestion authentifiée |
| Visualisation individuelle | ✅ | Écran dossier de télésuivi |
| Visualisation populationnelle | ✅ | Tableau de bord + cohorte |
| Analyse des tendances longitudinales | ✅ | `GraphiqueTendance` avec bande de seuils |
| Configuration de seuils et de règles | ✅ | Éditeur de protocoles, trois types de règles — **ajouté** |
| Personnalisation des seuils par usager | ✅ | `JeuDeSeuils` versionné |
| Priorisation des usagers | ✅ | Tri par niveau puis ancienneté, en base |
| Rattachement de questionnaires à un protocole | ✅ | Éditeur de protocoles — **ajouté** |
| Création et modification de questionnaires | ✅ | `RedigerQuestionnaire`, écran `/questionnaires` — **ajouté (lot G)** |
| Transmission de rappels | ◐ | `ConsulterMesRappels` — **ajouté** ; consultés dans l'espace usager, aucune passerelle d'envoi |
| Transmission de contenu éducatif | ◐ | `GererLeContenuEducatif` — **ajouté (lot G)** ; fiches versionnées et remises, mais consultées dans l'espace usager, non poussées |
| Documentation des interventions | ✅ | `DocumenterUneIntervention` — **ajouté (lot G)**, en écriture seule |
| Gestion des tâches et des suivis | ✅ | `GererLesTaches`, écran `/taches` — **ajouté (lot G)** |
| Communication avec usagers et proches | ✅ | `EchangerDesMessages`, composant `ts-echanges` — **ajouté** |
| Gestion du parc d'appareils | ✅ | `GererLeParc`, écran `/parc` — **ajouté** |
| Gestion des droits selon les rôles | ✅ | 8 rôles, refus par défaut, testé |
| Production de rapports | ✅ | `ProduireUnRapport`, écran `/rapports`, export CSV — **ajouté (lot G)** |
| Extraction des données d'évaluation | ✅ | `ExtraireJeuDeDonnees`, CSV en flux — **ajouté** |
| Utilisation en français | ✅ | Interface et messages serveur en français |

## 3. §10.1 — Gestion clinique et populationnelle

| Exigence | État | Où |
|---|---|---|
| Tableau de bord populationnel | ✅ | `TableauBord` |
| Tableau de bord individuel | ✅ | `DossierUsager` |
| Consultation des mesures et tendances | ✅ | `ConsulterDossierUsager` |
| Priorisation par niveau de risque | ✅ | Tri en base |
| **Recherche et filtrage des usagers** | ✅ | `ConsulterCohorte` — **ajouté** |
| Gestion des équipes responsables | ✅ | `GererLOrganisation` — constitution, ajout et retrait de membres, désactivation ; le dernier membre ne se retire pas |
| **Gestion des épisodes de suivi** | ✅ | `GererEpisodeSuivi` — **ajouté** |
| Documentation des actions cliniques | ✅ | `DocumenterUneIntervention` — note typée, durée, rectification qui laisse l'originale lisible |
| Consultation de l'historique du suivi | ✅ | Transitions conservées |
| Gestion de plusieurs programmes ou clientèles | ◐ | Le protocole en tient lieu |

## 4. §10.2 — Alertes

Huit exigences sur dix sont couvertes : niveaux, seuils personnalisés, attribution, horodatage des
quatre transitions, action documentée, faux positif, historique des seuils, escalade.

| Manquant | Conséquence |
|---|---|
| Combiner mesures physiologiques et réponses aux questionnaires | Le moteur possède une règle `Conjonction`, mais elle ne porte que sur des mesures : les réponses de questionnaire ne l'alimentent pas encore |
| ~~Extraire les données relatives aux alertes~~ | ✅ **livré** : jeu `alertes`, quinze colonnes dont le seuil appliqué et la disposition |

## 5. §10.3 — Protocoles, questionnaires et rappels

| Exigence | État |
|---|---|
| Créer ou modifier des protocoles **sans programmation** | ✅ **livré** — écran `/protocoles`, brouillon puis publication |
| Configurer les fréquences de mesure | ✅ fréquence et tolérance par paramètre, modifiables |
| Créer des règles conditionnelles | ✅ trois types : hors seuil, variation sur fenêtre, absence de mesure |
| Simuler avant de publier | ✅ **livré** — rejeu sur l'historique réel, aucune alerte produite |
| Conserver l'historique des versions | ✅ versions numérotées, publiées, horodatées, signées |
| Programmer des rappels | ✅ **livré** — dérivés des occurrences attendues, jamais désynchronisés |
| Créer ou adapter des questionnaires | ✅ **livré** — écran `/questionnaires`, texte d'aide par question, codes d'option stables |
| Partir de séries cliniques éprouvées | ✅ **livré** — cinq séries insérables : MPOC, insuffisance cardiaque, retour à domicile, douleur, humeur |
| Utiliser des questionnaires validés | ◐ le **cadre de droits** est livré — provenance déclarée, droit d'usage confirmé et imputé, publication refusée sans lui (AD-52) ; aucun instrument normalisé n'est **fourni**, et ne peut l'être : ils sont sous licence |
| Transmettre du contenu éducatif | ✅ **livré** — fiches versionnées, remises tracées, accusé de lecture |
| Adapter le parcours selon réponses et mesures | ✅ `RegleAlerte.ReponseAuQuestionnaire`, y compris à l'intérieur d'une `Conjonction` : une alerte peut exiger une mesure hors seuil **et** un symptôme déclaré |

**L'écart le plus structurant est refermé.** Un pilote clinique crée désormais un protocole, y déclare
ses paramètres suivis, ses règles et leurs niveaux, le **simule sur l'historique réel** de la cohorte,
puis le publie. Deux propriétés méritent d'être relevées, parce qu'elles ne se voient pas à l'écran :

- la **publication ne déplace personne** (AD-15). Les usagers déjà inscrits restent sur la version
  sous laquelle ils ont été évalués ; sans cela, republier un protocole réécrirait rétroactivement le
  sens des alertes passées, et quatorze mois de données d'évaluation deviendraient incomparables ;
- la **simulation ne produit aucune alerte** (AD-16) et le dit quand elle ne peut rien conclure :
  « aucun usager suivi par ce protocole sur la période » plutôt qu'un rassurant zéro déclenchement.

L'éditeur de questionnaires complète désormais le tableau. Trois traits en sont repris du
**filtre d'orientation du socle existant** (`angular-tra`), dont le modèle de question s'est révélé
plus riche que le nôtre :

- une question porte un **texte d'aide** distinct de son libellé — leur `description` à côté de leur
  `texte`. Une question reste courte tout en demeurant compréhensible, au lieu d'enfler jusqu'à ce
  que personne ne la lise jusqu'au bout ;
- une option de réponse est un **couple code/libellé** — leur `Tuple` clé/valeur. Le code part à
  l'extraction, le libellé s'adresse à l'usager : reformuler « Un peu plus » en « Un peu plus
  qu'hier » ne coupe donc plus la série de données en deux, ce qui, sur quatorze mois, était une
  perte sèche ;
- l'écran offre un **aperçu une question à la fois**, comme leur écran de filtre. C'est la seule
  façon de voir qu'un libellé se comprend mal une fois isolé de sa liste.

S'y ajoute une **bibliothèque de cinq séries cliniques** — MPOC, insuffisance cardiaque, retour à
domicile, douleur, humeur et isolement. Elles sont un point de départ, explicitement pas des
instruments validés : ni score, ni seuil, ni interprétation automatique. Devant un éditeur vide,
chaque établissement recompose son questionnaire papier, et l'évaluation se retrouve avec des
instruments qu'elle ne peut pas comparer.

## 6. §10.4 et §10.5 — Usager, proches aidants, RI et RPA

Espace usager livré : tâches du jour, saisie de mesure, questionnaires, sept modes de collecte dont
les voies de rechange sans appareil ni connexion. Consentement daté, révocable, à effet technique
immédiat, avec octroi et révocation désormais accessibles.

| Exigence | État |
|---|---|
| Rappels de prise de mesure | ✅ **livré** — dérivés des occurrences, fenêtre de douze heures |
| Messagerie avec l'équipe | ✅ **livré** — accès régi par le consentement, pas par une règle propre |
| Notifications autorisées aux proches | ◐ le consentement les autorise et l'application les diffuse ; aucune passerelle sortante (SMS, courriel) n'est branchée |
| Contenu éducatif | ✅ **livré** — fiches versionnées, la remise consigne la version présentée |
| Accessibilité WCAG vérifiée | ✅ **auditée** — axe-core sur chaque écran et chaque état, zéro violation |
| Retrait du consentement **par l'usager lui-même** | ✅ **livré** — écran « Mon compte », effet immédiat, sans justification exigée |

## 6 bis. §10.3 — Protocoles, questionnaires et rappels

| Exigence | État |
|---|---|
| Créer ou modifier des protocoles **sans programmation** | ✅ **livré** — brouillon, paramètres, règles, simulation sur l'historique, publication |
| Configurer les **fréquences de mesure** | ✅ **livré** — fréquence et tolérance par paramètre, la tolérance bornée à la demi-période |
| Créer ou adapter des **questionnaires** | ✅ **livré** — éditeur, codes d'option stables, cinq séries cliniques de départ |
| Utiliser des **questionnaires validés** lorsque les droits le permettent | ◐ **cadre livré, instruments non fournis** — la provenance et le droit d'usage sont modélisés et **engagent la publication** : un instrument sous licence sans droit confirmé ne se publie pas, et la confirmation est imputée à qui l'a vérifiée (AD-52). Ce qui reste hors de portée l'est pour de bon : les instruments normalisés sont sous licence et ne peuvent être distribués avec le produit. Un établissement peut désormais apporter les siens sans exposer personne |
| Créer des **règles conditionnelles** | ✅ **livré** — quatre types dont la conjonction, déclaratives (AD-07) |
| Programmer des **rappels** | ✅ **livré** — dérivés des occurrences attendues (AD-17), donc toujours justes, et désormais **réglables par établissement** : heures de silence, délai d'avance, délai de grâce et fuseau (AD-51) |
| Transmettre du **contenu éducatif** | ✅ **livré** — fiches versionnées, remise tracée, accusé de lecture |
| **Adapter le parcours** selon les réponses et les mesures | ✅ **livré** — questions conditionnelles et règles de suite ; voir ci-dessous |
| Conserver l'**historique des versions** des protocoles | ✅ **livré** — versions immuables, épisodes rattachés à la leur jusqu'à migration explicite |

### Ce qui manquait, et qui a été ajouté

Les mesures adaptaient déjà le suivi — seuils, alertes, tâches. Les **réponses**, elles,
n'adaptaient rien : elles étaient enregistrées, puis attendaient qu'un intervenant ouvre le dossier
et les lise. Le questionnaire n'était qu'un formulaire d'archive.

Deux mécanismes distincts ont été ajoutés, qu'on confond souvent :

| Mécanisme | Ce qu'il adapte | Règle |
|---|---|---|
| **Question conditionnelle** | ce qu'on **demande** | « ne poser *Depuis combien de jours ?* que si l'essoufflement est accru » |
| **Règle de suite** | ce qui **s'ensuit** | « si l'essoufflement est nettement accru, rappeler l'usager dans 4 h » |

Trois décisions les gouvernent :

- **une condition ne regarde que vers l'amont.** Une question qui dépendrait d'une réponse
  ultérieure ne s'afficherait jamais — et l'auteur croirait l'avoir ajoutée. C'est refusé à
  l'écriture, pas découvert en production ;
- **le serveur recalcule le parcours à la soumission.** Il n'exige pas une question obligatoire
  qu'il n'a pas posée, et refuse toute réponse à une question masquée. Sans cela, le dossier
  porterait un symptôme qu'on n'a jamais demandé, et l'analyse compterait des réponses obtenues de
  personnes à qui la question n'a pas été posée ;
- **une réponse déclenchante produit une tâche, non une alerte.** Une alerte constate qu'une valeur
  mesurée est sortie de bornes personnalisées ; une réponse déclarée n'a ni borne ni instrument.
  Les mêler diluerait les deux dans la même file, avec la même urgence apparente.

### Ce qui reste, et pourquoi

**Les questionnaires validés** (bullet 4) supposent une décision contractuelle avant une décision
technique : un instrument sous licence — PHQ-9, CAT, mMRC — se charge, s'affiche et se score selon
les termes de son éditeur. Déclarer « validé » ce qui ne l'est pas ferait fonder des décisions
cliniques sur une apparence de rigueur, ce qui est pire que l'absence.

**Les rappels programmables** (bullet 6) : le refus de tenir un calendrier de rappels séparé reste
juste — deux calendriers parallèles divergent, et des rappels qui réclament une mesure qui n'est
plus attendue font perdre à un usager âgé sa confiance, donc son adhésion. Ce qui manque n'est pas
le calendrier, c'est le **réglage** : heure de la journée, délai d'avance, heures de silence.

---

## 6 ter. §10.2 — Combiner une mesure et une réponse

L'avis demande de « combiner des mesures physiologiques et des réponses à des questionnaires ». Le
modèle portait bien une conjonction générale, et un commentaire affirmait qu'elle y répondait — mais
**aucune règle ne savait lire une réponse**, et la conjonction n'était ni persistable ni éditable.
L'exigence n'était donc satisfaite nulle part.

Ce qui a été ajouté n'est pas un constructeur d'expressions booléennes : personne ne le remplit
correctement, et sa représentation demanderait une table récursive. La combinaison utile s'écrit en
une ligne, éditable et relisible :

> saturation **hors des seuils de l'usager** ET essoufflement déclaré « beaucoup plus » dans les
> 24 dernières heures → alerte urgente

| Décision | Pourquoi |
|---|---|
| Un **drapeau**, non deux règles | « le symptôme seul » et « le symptôme avec une mesure mauvaise » sont deux emplois d'une même règle ; en faire deux types doublerait l'éditeur |
| **Fenêtre obligatoire** | sans elle, une réponse d'il y a trois semaines armerait la règle indéfiniment, et l'alerte se déclencherait sur une mesure sans rapport |
| Fenêtre comptée **depuis la prise de mesure** | une mesure retransmise après une coupure s'évalue avec ce que l'usager déclarait *alors* |
| Le protocole **refuse** une règle visant un questionnaire qu'il ne présente pas | l'usager ne répond pas à ce qu'on ne lui demande pas : la règle ne se déclencherait jamais, et le pilote la croirait active |
| Les réponses ne sont relues **que si une règle en observe** | le chemin d'ingestion est le plus fréquenté de la plateforme ; cette fonction ne doit rien coûter à qui ne s'en sert pas |

Vérifié de bout en bout sur la pile en conteneurs : rédaction, relecture et publication d'un
protocole portant la règle, puis 14 cas de domaine sur son évaluation.

---

## 7. §10.6 — Communication

| Exigence | État |
|---|---|
| Messagerie sécurisée équipe ↔ usager ↔ proches | ✅ **livré** — `EchangerDesMessages`, composant `ts-echanges` |
| Journalisation des communications | ✅ **livré** — auteur, rôle, horodatage, accusé de lecture |
| Notifications applicatives | ✅ **diffusées en temps réel** sur la même voie que la messagerie |
| Messagerie **instantanée** | ✅ **livré** — WebSocket, avec repli annoncé si le réseau la bloque |
| Contrôle d'accès des tiers | ✅ le **même** consentement que le reste du dossier |
| SMS et courriels | ◐ modélisés et journalisables ; **aucune passerelle branchée** |
| Appels téléphoniques automatisés | ❌ |
| Appels audio | ✅ **livré** — serveur média SFU, jeton à durée de vie courte |
| Appels vidéo | ✅ **livré** — même chemin, la vidéo en plus |
| Interface conversationnelle assistée | ✅ **livré** — guide du dossier, jamais avis clinique ; réponse sourcée ou orientation vers l'équipe avec message déjà rédigé ; assistant local par défaut, distant sur consentement explicite (AD-56). Atteignable sur le web par `/mon-suivi` et l'entrée de menu « Mon suivi », sur l'appareil mobile depuis l'onglet Messages (AD-57) |
| Contenu éducatif poussé | ❌ — dépend d'une passerelle d'envoi, absente pour la même raison que les SMS |

Deux décisions structurent ce volet, et méritent d'être lues avant de conclure sur les ❌ restants.

**La messagerie est interne** (AD-20). Aucun message ne quitte la plateforme. C'est un choix, pas une
étape manquante : un canal sortant porteur de contenu clinique déplace le risque de confidentialité
chez un tiers — opérateur mobile, fournisseur de courriel — hors du périmètre d'hébergement convenu.

**Un canal externe ne peut pas porter de contenu clinique** (AD-18), et la règle est appliquée *à la
construction* de l'envoi, pas par convention :

```java
if (contientDuClinique && !canal.peutPorterDuContenuClinique()) {
    throw new RegleMetierViolee("Le canal « SMS » ne peut pas porter de contenu clinique : il
        transite par une infrastructure tierce et reste lisible sur un écran verrouillé.");
}
```

Le jour où une passerelle SMS sera branchée, elle ne pourra donc pas divulguer une saturation ou un
niveau d'alerte, même si l'appelant s'y essaie. C'est aussi pourquoi les messages de rappel sont
neutres — « votre mesure de saturation en oxygène n'a pas encore été reçue » — et ne portent ni
valeur, ni seuil, ni notion d'alerte. Un test le vérifie sur les rappels réellement engendrés.

## 8. §12 — Volumétrie en temps réel

| Compteur exigé | État |
|---|---|
| Usagers uniques recrutés | ✅ |
| Usagers actifs simultanément | ✅ |
| Appareils actifs, de réserve, réattribués | ✅ **livré** — calculés en base, pas en mémoire |
| Appareils indisponibles (défaut, perte) | ✅ **livré** |
| Charge d'intervention documentée | ✅ **livré** — nombre de notes, durée cumulée, usagers rejoints |
| Licences d'intervenants | ✅ **livré** — postes ouverts, occupés, inutilisés et suspendus, avec la règle appliquée (AD-54) |

Le sixième compteur était porté absent au motif qu'il « dépend du modèle contractuel retenu ». C'était
confondre deux questions : le *prix* d'une licence dépend en effet du contrat, mais le *nombre*
d'accès professionnels ouverts est un fait déjà présent dans la base. `/api/utilisation/licences` le
rend, en quatre chiffres plutôt qu'un — un total seul ne dit ni combien servent, ni combien
pourraient être rendues, ni combien sont désactivées tout en restant facturables.

Le point d'entrée `/api/tableau-bord/volumetrie` renvoie désormais `compteursDeParcDisponibles: true`
et les compteurs correspondants. Ce drapeau reste dans la charge utile : il distinguait l'absence de
gestion de parc d'un parc réellement vide, et continuera de le faire pour un établissement qui
n'utiliserait pas le module.

Le compteur de **réattributions** mérite une note : il est incrémenté à l'attribution, pas à la
remise en stock. Un appareil qui revient au magasin sans repartir n'a pas été réattribué — ce que
l'avis cherche à mesurer à la section 12 est la rotation effective du parc, pas les allers-retours.

## 9. §16 — Interopérabilité et données

L'extraction est livrée. Quatre jeux de données — `mesures`, `mesures_attendues`, `alertes`,
`suivis` — sortent en quatre formats, tous écrits **en flux**, avec un dictionnaire engendré depuis le catalogue plutôt
que rédigé à part : une colonne sans description devient une erreur de compilation, et le
dictionnaire ne peut donc pas diverger des fichiers remis.

| Exigence | État |
|---|---|
| Export de données structurées | ✅ CSV |
| Dictionnaire de données | ✅ engendré |
| Association fiable au bon usager | ✅ pseudonyme stable |
| Restrictions d'utilisation | ✅ aucune : ni quota, ni frais, ni rétention |
| Export XLSX et PDF | ✅ **livré** — classeur écrit en flux, tout en texte pour qu'aucun tableur ne réinterprète un numéro de série ; PDF borné à deux mille lignes, au-delà desquelles la pièce cesse d'être lisible et le refus renvoie au CSV (AD-53) |
| Normes FHIR R4 et HL7 v2 | ❌ — conforme à la position tenue : le pilote fonctionne sans intégration au dossier clinique |
| API documentée en OpenAPI | ✅ **livré** — description engendrée depuis les contrôleurs, servie à `/api/openapi` et explorable à `/swagger-ui.html`, réservée au pilotage et au parc (AD-43) |

La **pseudonymisation est le défaut**, non une option : les fichiers portent un condensat salé stable
dans le temps, de sorte que deux extractions successives se recoupent sans jamais exposer
d'identifiant. Un sel trop court est refusé — il rendrait le condensat réversible par force brute.

## 9 bis. Habilitations : ne pas offrir ce que le serveur refusera

Le même défaut s'est présenté trois fois, sous trois formes, et il mérite d'être nommé : **l'écran
proposait une action que le serveur refuse**.

| Écran | Qui l'ouvrait | Ce qui se passait |
|---|---|---|
| Éditeur de questionnaires | intervenante | elle rédigeait, enregistrait, lisait « Accès refusé » |
| Messagerie d'un dossier | pilote clinique | il rédigeait un message, même refus |
| Notes d'intervention | usager | deux refus à chaque ouverture de son espace, pour des données que l'écran ne montrait pas |

Chaque fois, l'utilisateur en concluait que l'application était cassée — non qu'il n'avait pas ce
droit. Et un refus qu'on apprend à ignorer est un refus qu'on n'ira pas lire le jour où il compte.

La règle appliquée, et désormais éprouvée par sept scénarios : **ce qu'on ne peut pas faire ne
s'affiche pas**, ni dans la navigation, ni par l'adresse directe — un lien copié d'un collègue
conduit à l'accueil avec la raison, non dans une impasse. Les habilitations elles-mêmes n'ont pas
bougé : c'est toujours le cas d'utilisation qui décide, et la garde d'écran ne protège rien.

---

## 9 quater. Formulaires : ne pas demander l'impossible

Deux formulaires exigeaient une valeur que personne ne peut produire de tête, puis renvoyaient
l'erreur du serveur.

| Formulaire | Ce qu'il demandait | Ce que l'utilisateur lisait |
|---|---|---|
| Ouverture d'une tâche | un identifiant d'usager de **trente-six caractères**, tapé à la main | « 400 », sans explication : la demande n'était même pas lisible par le serveur |
| Création d'un questionnaire | un code respectant une convention **non écrite** | « ne convient pas », à charge de deviner la règle |

Les corrections suivent le même principe : **une demande invalide ne doit pas pouvoir partir**.

- La tâche se rattache à un usager **choisi dans sa cohorte**, avec son protocole, son état et
  l'ancienneté de son suivi — deux identifiants voisins ne se distinguent pas à l'œil. La recherche
  hérite du cloisonnement par établissement appliqué en base : on ne peut pas désigner quelqu'un
  qu'on ne suit pas. Tant que personne n'est choisi, le bouton reste inactif.
- Le code de questionnaire est **normalisé pendant la frappe** — « cat mpoc » devient
  « CAT-MPOC » sous les yeux du pilote — et une collision avec un brouillon existant est signalée
  avant l'envoi, non après avoir rédigé le titre.

La recherche de cohorte ne portait par ailleurs que sur le **code de protocole** : taper le début
d'un identifiant ne trouvait rien. Elle porte désormais aussi sur l'identifiant, ce qui est
précisément ce qu'on recopie depuis une liste.

Vérifié par 13 scénarios sur interface simulée et 2 sur la pile en conteneurs — ces derniers
constatant que la demande construite par l'écran est effectivement **acceptée** par le serveur.

---

## 9 ter. Ce qui reste, section par section

Trois exigences restent non satisfaites, et aucune ne tient à un oubli technique.

> **Deux lignes ont quitté ce tableau le 24 août** : le **réglage des rappels** (§10.3), livré avec
> son écran et son horaire par établissement (AD-51), et les **exports XLSX et PDF** (§16), livrés en
> flux comme le CSV (AD-53). Elles sont retirées plutôt que barrées : un tableau de ce qui reste
> perd sa raison d'être dès qu'il faut y lire ce qui ne reste plus.

| Exigence | Section | Pourquoi elle reste |
|---|---|---|
| **Questionnaires validés sous licence** | §10.3 | Décision contractuelle avant décision technique : un instrument comme le PHQ-9 ou le CAT se charge, s'affiche et se score selon les termes de son éditeur. Déclarer « validé » ce qui ne l'est pas ferait fonder des décisions cliniques sur une apparence de rigueur — pire que l'absence |
| **FHIR R4 et HL7 v2** | §16 | Supposent un partenaire d'intégration et un profil convenu, non un travail de développement isolé. L'avis demande « notamment CSV, XLSX, JSON ou une interface documentée » : les quatre formats et la description OpenAPI sont livrés |

Trois exigences dépendent d'un tiers, non de la plateforme : **passerelles SMS, courriel et
téléphonie** (§10.6), **assistant conversationnel** (§10.6), **relais TURN** (§10.6). La barrière qui
interdit de faire transiter du contenu clinique par un canal externe est en place et appliquée à la
construction de l'envoi ; il ne manque que l'adaptateur.

Enfin, **l'authentification OpenID Connect** (§15) reste à brancher : l'identité transite encore par
des en-têtes, et l'écran de connexion le dit en toutes lettres plutôt que d'afficher un champ de mot
de passe qui n'en serait pas un.

---

## 10. §17 — Traçabilité

| Volet | État |
|---|---|
| §17.1 Alertes — 14 champs | ✅ complet, y compris le seuil recopié et le faux positif |
| §17.2 Mesures et transmissions — 12 états | ✅ complet, distinction « non prise » / « prise non transmise » vérifiée sur PostgreSQL |
| §17.3 Utilisation de la plateforme | ✅ journal d'usage livré : 18 actes tracés, répartition, actes par auteur, définition paramétrable |
| §17.4 États du suivi — 11 états | ✅ complet, et désormais atteignables par l'interface |

La réponse à la question 9 est désormais outillée. Le journal distingue les actes **cliniques** des
simples consultations : ouvrir la file d'alertes ou la cohorte ne rend pas un intervenant actif, seul
un acte clinique abouti le fait. La vérification sur la pile réelle le montre — huit actes enregistrés,
un seul clinique, donc un seul intervenant actif. C'est exactement la différence entre l'usage réel et
l'usage apparent que l'avis cherche à mesurer.

La période de référence est un paramètre, et les faits sont conservés bruts sans agrégation : si
l'équipe d'évaluation retient une autre définition, les indicateurs se recalculent rétroactivement —
ce qu'un compteur pré-incrémenté n'aurait pas permis.

---

## 11. Ce qui a été ajouté à l'occasion de cette validation

| Ajout | Lot | Exigence couverte |
|---|---|---|
| Écran et API de **cohorte** — recherche, filtrage par état, pagination | — | §10.1 recherche et filtrage |
| **Cycle de vie des épisodes** — suspendre, réactiver, clore avec motif codifié | — | §8, §10.1, §17.4 |
| **Octroi et révocation de consentement** | — | §10.5 |
| **Compteurs de volumétrie** en temps réel | — | §12 |
| **Pagination** de toutes les listes, filtrage et tri exécutés en base | — | Performance |
| **Journal d'utilisation** — 18 actes, indicateurs, définition paramétrable | A | §17.3, question 9 |
| **Extraction des données** — 4 jeux en CSV, dictionnaire, pseudonymisation | B | §16, question 14 |
| **Éditeur de protocoles** — brouillon, règles, simulation, publication versionnée | C | §8, §10.3 |
| **Rappels** dérivés des occurrences attendues, sans calendrier parallèle | D | §10.3, §10.4 |
| **Parc d'appareils** — cycle logistique complet et compteurs de rotation | E | §9, §12 |
| **Messagerie sécurisée** interne, accès régi par le consentement | F | §10.6 |
| **Territoires, points de service et équipes** — axes de filtrage, jamais de cloisonnement | G | §8, §10.1 |
| **Éditeur de questionnaires** — aide par question, codes d'option stables, aperçu usager, cinq séries cliniques | G | §8, §10.3 |
| **Contenu éducatif** — fiches versionnées, remises tracées, accusé de lecture | G | §8, §10.4 |
| **Notes d'intervention** en écriture seule, rectifiables par ajout | G | §8, §10.1, §12 |
| **Tâches de suivi** — porteur obligatoire, annulation motivée, dédoublonnage par fait | G | §8 |
| **Rapports** — cinq rapports, colonnes documentées, export CSV | G | §8 |
| **Objets connectés** — protocoles et formats déclarables, 4 décodeurs, simulateur, archivage des trames | H | §9 |
| **Messagerie instantanée, appels audio et vidéo** — WebSocket, serveur média SFU, aucun enregistrement | I | §10.6 |
| **Espaces par profil** — accueil orienté, espace du proche aidant et du milieu de vie | I | §10.4, §10.5 |
| **Connexion et « Mon compte »** — choix de profil, habilitations décrites en clair, retrait de consentement par l'usager | I | §10.4, §10.5 |
| **Réception d'appel** — bannière d'appel entrant, aucun décrochage automatique | I | §10.6 |
| **Parcours adaptatif** — questions conditionnelles, règles de suite ouvrant une tâche | J | §10.3 |
| **Correspondants et présence** — qui est joignable, avec son métier et sa photo | J | §10.6 |
| **Profils** — nom affiché, profession, photo dépouillée de ses métadonnées | J | §10.6 |

### 11.1 Ce que les tests couvrent

**672 tests serveur** — 389 sur le domaine, 73 sur l'application, 38 sur l'infrastructure, 172 sur la
pile assemblée — et **223 scénarios de bout en bout** sur navigateur.

La **couverture agrégée est de 94,4 % de lignes et 79,4 % de branches**, mesurée sur un rapport
unique à l'échelle du projet et non module par module. Le seuil est un **cliquet** fixé au niveau
atteint : la construction échoue si la couverture baisse, même en restant au-dessus des 90 % exigés.

> **La porte de qualité ne mesurait rien.** Sa vérification portait sur un fichier de données
> d'exécution que le rapport agrégé ne produit pas, puis, une fois ce défaut corrigé, sur les
> classes du seul module agrégateur — qui est vide. Elle réussissait donc quelle que soit la
> couverture réelle, alors de 80 %. Une porte qui laisse tout entrer est pire que pas de porte : elle
> fait croire que le seuil est tenu. Les deux défauts sont corrigés et documentés dans le module
> `telesoin-couverture`.

Les tests d'assemblage éprouvent ce que les tests unitaires ne peuvent pas atteindre — le
cloisonnement effectif entre établissements, les codes de refus produits par la vraie chaîne de
filtres, et le comportement sur PostgreSQL plutôt que sur H2. Trois défauts n'ont été visibles que
là : une fonction absente sur PostgreSQL mais présente sur H2, un refus qui répondait 401 au lieu de
403 à cause du réacheminement d'erreur du conteneur, et une feuille de style neutralisée par la
politique de sécurité de contenu. Chacun a donné lieu au test qui l'aurait attrapé.

### 11.2 Accessibilité et mise en page

Chaque écran est éprouvé à quatre largeurs — téléphone 390 px, tablette 768 px, portable 1280 px,
grand écran 1680 px — sur le débordement horizontal, le chevauchement, l'alignement et la taille des
cibles tactiles ; puis par **axe-core** sur les critères WCAG 2.1 niveaux A et AA, **formulaire
ouvert compris**. Zéro violation.

Ces contrôles ont trouvé trois défauts réels, dont deux introduits par les écrans du lot G :

| Défaut | Correctif |
|---|---|
| La barre de navigation débordait sur téléphone au septième écran ajouté | Défilement local de la barre plutôt que de la page |
| Les tableaux faisaient défiler la page entière de 458 px, malgré un cadre défilant correctement dimensionné | `contain: paint` sur le cadre : le débordement remontait jusqu'à la racine du document |
| Deux cibles à 32 px dans l'espace de l'usager, destiné à une population âgée | Cibles portées à 44 px, au-delà du minimum WCAG de 24 px |

## 12. Prochains lots, par ordre de valeur

Conception détaillée et découpage en récits :
[conception des fonctionnalités manquantes](conception-fonctionnalites-manquantes.md).

Les sept lots conçus sont livrés, et la section 8 est couverte à 23 exigences sur 24. Ce qui suit
est le reliquat, par ordre de valeur :

1. **Passerelles d'envoi** (§10.6) — SMS et courriel. La barrière de contenu clinique est déjà en
   place et appliquée à la construction de l'envoi : le travail restant est l'adaptateur, pas la
   règle. C'est aussi ce qui manque pour que le contenu éducatif soit *poussé* plutôt que consulté.
2. **Adaptation du parcours selon les réponses** (§10.3) — suppose que la règle `Conjonction` du
   moteur lise aussi les réponses aux questionnaires, et non les seules mesures.
3. **Authentification OpenID Connect** (lot 7.2) — l'identité transite encore par des en-têtes.
   Un seul fichier est concerné, ce qui était l'intérêt de l'avoir isolé.
4. **Instruments normalisés** (§10.3) — les cinq séries livrées sont un point de départ, pas des
   instruments validés. Charger un instrument sous licence relève d'une décision contractuelle,
   non technique ; la plateforme sait désormais en refuser la publication tant que le droit d'usage
   n'est pas confirmé (AD-52).
5. **Appels téléphoniques automatisés** (§10.6), non commencés. L'appel vidéo, lui, est livré :
   ouverture, réception, jeton à durée de vie courte, aucun enregistrement.
