# Document 7 — Interopérabilité, données et traçabilité

**Réponse à l'appel d'intérêt n° 20260459AI — Solution de soins virtuels et de télésurveillance en
soutien à domicile**
Répondant : VINA IT Solutions inc.
*Répond aux sections 16, 17 et 18.6 de l'avis.*

---

## 7.1 Normes d'interopérabilité — ce qui est livré, et ce qui est maîtrisé

Nous distinguons deux choses que les réponses à ce genre d'avis confondent souvent : ce que
**l'équipe sait faire**, et ce que **le logiciel fait aujourd'hui**. Les deux comptent, mais pas de la
même manière pour votre planification.

| Besoin | Norme | Livré dans VINA TÉLÉSOIN | Maîtrise de l'équipe |
|---|---|---|---|
| Interfaces ouvertes | API REST décrite en **OpenAPI 3**, engendrée depuis le code | **● Oui** — 173 adresses décrites, description authentifiée et réservée aux habilitations d'intégration | — |
| Formats d'extraction | CSV, XLSX, JSON, PDF | **● Oui** — les quatre, écrits en flux, avec dictionnaire de données | — |
| Codification des paramètres | **LOINC** | **● Oui** — chaque paramètre mesurable porte son code (SpO₂ 59408-5, poids 29463-7, glycémie 2339-0…), exposé par l'interface de programmation | — |
| Identification de l'usager | Rapprochement par **NAM**, gestion des doublons | **● Oui** — validation du NAM, rapatriement depuis le dossier clinique, comparaison avant reprise | Éprouvée à l'INSPQ |
| Consultation du dossier clinique | **HL7 FHIR R4** — recherche `Patient` par NAM | **◐ Partiellement** — un adaptateur FHIR R4 interroge un serveur de dossier clinique pour retrouver une personne et convertir le `Bundle` rendu. C'est la seule ressource FHIR consommée à ce jour | Éprouvée à l'INSPQ |
| Publication des données cliniques en FHIR (`Observation`, `CarePlan`, `DetectedIssue`…) | **HL7 FHIR R4** | **○ Non livré** | Éprouvée à l'INSPQ (gestion des usagers et des vaccinations) |
| Flux d'admission, de transfert et de congé | **HL7 v2.x** (ADT, MLLP/TLS) | **○ Non livré** | Maîtrisée |
| Codification des états cliniques | **SNOMED CT** | **○ Non livré** | — |
| Sécurité des échanges | OAuth 2.0 / OpenID Connect, mTLS | **○ Non livré** — session serveur à témoin `HttpOnly` aujourd'hui (document 6) | Éprouvée au Service d'authentification gouvernemental |
| Journaux de sécurité | JSON normalisé pour ingestion SIEM | **● Oui** | — |

**Pourquoi FHIR n'est pas livré, et pourquoi nous ne le regrettons pas pour le pilote.** Publier des
ressources FHIR suppose un partenaire d'intégration, un profil convenu et des essais conjoints — non
un travail de développement isolé qu'on livrerait dans le vide. Votre section 16 demande des formats
« courants et exploitables, notamment CSV, XLSX, JSON ou une interface documentée » : les quatre
formats et la description OpenAPI répondent à cette exigence telle qu'elle est écrite. Nous préférons
livrer ce qui sert à l'évaluation et déclarer FHIR comme une extension, plutôt que l'inverse.

### Ressources FHIR — correspondance prévue

Le tableau ci-dessous décrit la correspondance retenue **si** l'intégration est activée. Seule la
première ligne est aujourd'hui implantée, en lecture.

| Objet métier | Ressource FHIR | État |
|---|---|---|
| Usager | `Patient` | ● Consommée en lecture (recherche par NAM) |
| Épisode de suivi | `EpisodeOfCare` / `CarePlan` | ○ Prévue |
| Protocole de télésurveillance | `PlanDefinition` | ○ Prévue |
| Mesure physiologique | `Observation` | ○ Prévue |
| Réponse à un questionnaire | `Questionnaire` / `QuestionnaireResponse` | ○ Prévue |
| Appareil et appariement | `Device` / `DeviceMetric` | ○ Prévue |
| Alerte clinique | `DetectedIssue` / `Flag` | ○ Prévue |
| Intervention documentée | `Task` / `Communication` | ○ Prévue |
| Établissement, équipe, point de service | `Organization` / `CareTeam` / `Location` | ○ Prévue |

## 7.2 Fonctionnement **sans** intégration au dossier clinique (§16)

**La solution fonctionne de manière entièrement autonome, dès le premier jour, sans aucune intégration
au dossier clinique informatisé.** C'est le mode que nous recommandons pour le pilote.

Dans ce mode :

- l'inscription de l'usager se fait par saisie, par import d'une liste en texte délimité fournie par
  l'Établissement, ou par **rapatriement depuis le dossier clinique** lorsqu'un point de service FHIR
  est disponible ;
- l'identité est rapprochée par NAM, date de naissance et nom, avec détection des doublons — et
  lorsque le dossier clinique répond, l'écart entre ce qu'il contient et ce que porte la plateforme
  est **montré avant** d'être repris, jamais appliqué en silence ;
- les interventions sont documentées dans la plateforme, et un **document PDF** peut être produit pour
  dépôt manuel au dossier clinique ;
- les données d'évaluation sont extraites directement de la plateforme.

Ce mode est **celui qui est livré et éprouvé aujourd'hui**, y compris sur une pile en conteneurs avec
un serveur et une base réels.

L'intégration bidirectionnelle au dossier clinique reste une **option**, activable en cours de projet
ou en vue d'un déploiement élargi, sans reprise d'architecture — la lecture FHIR d'une identité est
déjà en place, et c'est le même patron d'adaptateur qui portera les autres ressources. Les inducteurs d'effort d'une telle intégration sont le nombre de flux, la disponibilité
d'un agent d'intégration côté établissement, les règles de rapprochement d'identité et les essais
conjoints — davantage que la complexité technique elle-même.

## 7.3 Import et export

| Capacité | Réponse | État |
|---|---|---|
| **Formats d'importation** | Texte délimité — CSV et exports de tableur enregistrés en texte. Le séparateur est **deviné**, les colonnes reconnues par leur intitulé, et l'écran annonce le format que le serveur applique réellement plutôt qu'un format documenté à côté | ● Livré |
| Importation `Bundle` FHIR R4 et HL7 v2 (ADT) | — | ○ Non livré (voir 7.1) |
| **Formats d'exportation** | **CSV, XLSX, JSON et PDF** — écrits en flux, ce qui permet d'extraire une période longue sans charger le jeu en mémoire | ● Livré |
| **Export PDF** | Oui — jeux de données et rapports, avec un plafond de lignes explicite au-delà duquel le PDF renvoie vers le format tabulaire plutôt que de produire un document illisible | ● Livré |
| **Export de données structurées** | Oui — jeux de données complets, documentés | ● Livré |
| **Interface de programmation** | API REST décrite en OpenAPI 3 (173 adresses), authentifiée, avec pagination et filtres par période et par établissement | ● Livré |
| **Extraction planifiée** | Dépôt récurrent automatique (quotidien, hebdomadaire, mensuel) dans un espace désigné par l'Établissement | ○ **Non livré.** L'extraction est aujourd'hui déclenchée par un utilisateur habilité ou par appel programmatique. Le dépôt planifié est un ajout court — l'ordonnanceur existe déjà — que nous proposons de cadrer avec l'équipe d'évaluation plutôt que de présumer |
| **Dictionnaire de données** | **Oui, fourni et maintenu** : chaque champ documenté (nom, type, unité, valeurs permises, obligation, signification clinique, règle de calcul) | ● Livré |
| **Restrictions d'utilisation ou d'extraction** | **Aucune.** Les données appartiennent à l'Établissement ; il n'y a ni quota d'extraction, ni frais, ni restriction d'usage secondaire par l'Établissement, ni rétention en fin de contrat | — |

## 7.4 Association des données au bon usager

Mécanisme en couches, car c'est le point de rupture le plus fréquent d'une chaîne de télésurveillance :

1. **Appariement à l'attribution** — l'appareil est associé à l'usager par son numéro de série, à une
   date donnée, par un intervenant identifié. L'association est historisée (un appareil réattribué
   conserve la trace de ses attributions successives).
2. **Résolution à la réception** — toute mesure entrante est rattachée à l'usager qui était apparié à
   cet appareil **au moment de la mesure**, et non au moment de la réception. Une mesure prise avant une
   réattribution reste rattachée à l'usager précédent.
3. **Quarantaine** — une mesure provenant d'un appareil non apparié, ou dont l'horodatage tombe dans un
   intervalle sans appariement, est mise en **quarantaine** et signalée. Elle n'est jamais rattachée par
   défaut ni silencieusement écartée.
4. **Identité usager** — rapprochement par NAM, avec détection de doublons et procédure de fusion tracée
   (capacité éprouvée sur notre socle).
5. **Saisie manuelle** — l'auteur de la saisie (usager, proche, personnel de RI/RPA, intervenant) est
   enregistré, ce qui permet de distinguer les mesures autodéclarées des mesures instrumentales dans
   l'analyse.

## 7.5 Traçabilité — section 17 de l'avis, champ par champ

Tous les champs ci-dessous sont **conservés et extractibles** (CSV, XLSX, JSON, PDF et API), et
l'ont été vérifiés sur une base PostgreSQL réelle, non sur une base de substitution.

### 7.5.1 Alertes (§17.1)

| Champ | Conservé | Précision |
|---|:-:|---|
| Date et heure de génération | ● | Horodatage en fuseau local avec décalage explicite |
| Objet ou questionnaire à l'origine | ● | Appareil et numéro de série, ou questionnaire et version |
| Valeur ou événement déclencheur | ● | Valeur exacte et unité |
| **Seuil applicable** | ● | Le seuil **en vigueur au moment de la génération**, conservé de façon immuable |
| Niveau de priorité | ● | Selon la configuration du programme |
| Usager concerné | ● | |
| Équipe ou intervenant responsable | ● | Attribution initiale et réattributions successives |
| Date et heure de **consultation** | ● | Première consultation par un intervenant autorisé |
| Date et heure de **prise en charge** | ● | Distincte de la consultation |
| Action documentée | ● | Type d'action codifié + note libre |
| Résultat ou disposition | ● | Liste configurable |
| Date et heure de fermeture | ● | Avec l'auteur de la fermeture |
| Classification comme **faux positif** | ● | Disposition dédiée + motif codifié |
| Modification ou **escalade** | ● | Chaque changement d'état, de niveau ou d'attribution est un événement horodaté et attribué |

**Indicateurs dérivés fournis** : délai génération → consultation, consultation → prise en charge,
prise en charge → fermeture ; volume d'alertes par usager, par protocole, par paramètre ; **taux de
faux positifs par règle** — indicateur essentiel pour ajuster les seuils en cours de pilote et éviter
la fatigue d'alerte.

### 7.5.2 Mesures et transmissions (§17.2)

Le modèle repose sur une distinction structurante : la plateforme matérialise une **mesure attendue**
(occurrence planifiée issue du protocole, avec sa fenêtre de tolérance) **avant** que la mesure ne
survienne. C'est ce qui permet de distinguer une mesure non prise d'une mesure non transmise.

| Champ / état | Conservé | Précision |
|---|:-:|---|
| Date et heure **prévues** de la mesure | ● | Générée par le protocole, avec fenêtre |
| Date et heure de **prise** de mesure | ● | Horodatage de l'appareil ou déclaré à la saisie |
| Date et heure de **transmission** (réception) | ● | Distincte de l'heure de prise |
| Objet utilisé | ● | Modèle et numéro de série |
| Résultat | ● | Valeur, unité, indicateur de qualité si fourni par l'appareil |
| **Transmission réussie** | ● | |
| **Transmission partielle** | ● | Une partie des paramètres d'une même prise est arrivée |
| **Transmission échouée** | ● | Rejet, erreur de format, quarantaine |
| **Mesure non prise** | ● | Occurrence attendue échue sans donnée d'appareil ni saisie |
| **Mesure prise mais non transmise** | ● | Détectée par un compteur d'appareil, par une saisie ultérieure ou par la retransmission différée qui révèle l'écart |
| **Valeur hors seuil** | ● | Avec le seuil applicable au moment de la mesure |
| **Reprise ultérieure** de la transmission | ● | Mesure reçue après coup, avec son heure de prise réelle et le délai de retransmission |
| **Mode de collecte** | ● | Automatique · saisie usager · saisie proche · saisie RI/RPA · saisie intervenant · relais téléphonique · carnet |

**Réponse directe à votre question 5** — *comment distinguez-vous une mesure non prise d'une mesure non
transmise ?* Une occurrence attendue échue sans donnée devient **non prise**. Elle bascule
rétroactivement en **prise mais non transmise** si une donnée portant un horodatage à l'intérieur de la
fenêtre arrive plus tard (retransmission différée), ou si un compteur d'appareil, une saisie a
posteriori ou un contact avec l'usager l'établit. La correction rétroactive est elle-même tracée, de
sorte que l'analyse peut distinguer un défaut d'adhésion d'un défaut de connectivité — ce qui est
précisément l'objet de votre question 12.

**Réponse directe à votre question 7** — *taux de transmissions complètes par type d'objet* : oui,
calculé comme le rapport des mesures reçues aux mesures attendues, par famille d'appareils, par
établissement, par territoire, par protocole et par période. Décomposable par cause : non prise,
transmise en retard, échouée, partielle.

### 7.5.3 Utilisation de la plateforme (§17.3)

| Élément | Conservé |
|---|:-:|
| Connexions des utilisateurs (date, heure, rôle, établissement) | ● |
| Fréquence d'utilisation | ● |
| Usagers consultés | ● |
| Alertes consultées ou traitées | ● |
| Tâches réalisées | ● |
| Interventions documentées | ● |
| Protocoles ou questionnaires configurés (avec auteur et version) | ● |
| Durée ou période d'activité | ● (durée de session, avec expiration par inactivité) |

**Définition proposée d'un « utilisateur actif » (question 9).** Nous proposons une définition
explicite, mesurable et convenue avec l'équipe d'évaluation avant le démarrage, plutôt qu'un compteur
de connexions :

> Un **intervenant actif** est un utilisateur qui, au cours d'une **période de référence de 7 jours
> glissants**, a réalisé au moins **une action clinique traçable** : consultation d'un dossier
> d'usager suivi, consultation ou traitement d'une alerte, documentation d'une intervention, envoi
> d'un message à un usager, ou modification d'un protocole ou d'un seuil.

Une simple ouverture de session ne suffit pas — c'est ce qui distingue l'usage réel de l'usage
apparent. Nous fournissons également les mesures complémentaires : intervenants distincts actifs par
semaine et par mois, actions par intervenant, répartition des actions par type, part des alertes
traitées par les 20 % d'intervenants les plus actifs (indicateur de concentration de la charge). La
définition est paramétrable : si l'équipe d'évaluation retient un autre seuil, les indicateurs sont
recalculés rétroactivement sur les mêmes données brutes.

### 7.5.4 État du suivi des usagers (§17.4)

États distincts gérés, avec date, auteur et motif :

| État | |
|---|---|
| Suivi actif | Suivi terminé comme prévu |
| Retrait volontaire | Retrait pour motif clinique |
| Hospitalisation | Changement de milieu de vie |
| Problème d'adhésion | Problème technologique |
| Problème de connectivité | Perte ou bris de l'équipement |
| Décès | *(+ suspension temporaire, réactivation)* |

Chaque changement d'état est horodaté, attribué et motivé ; la séquence complète des états d'un usager
est reconstituable. **Questions 10 et 11** : la plateforme identifie donc les usagers ayant maintenu ou
interrompu leur suivi, avec le motif codifié et la durée effective du suivi.

**Question 12 — barrières de connectivité et d'infrastructure numérique.** Documentées de trois façons
convergentes : (1) profil déclaré à l'inscription (appareil mobile possédé, Internet au domicile,
qualité du signal cellulaire, littératie numérique) ; (2) mesures observées (délais de retransmission,
taux de transmission par domicile, épisodes hors connexion, durée des coupures) ; (3) motifs
d'interruption codifiés. Ces trois sources permettent à l'équipe d'évaluation de corréler les résultats
cliniques avec les conditions d'infrastructure du territoire — ce qui est l'un des objectifs déclarés de
votre projet.

## 7.6 Données mises à la disposition de l'évaluation

Nous proposons de convenir, dès la phase de cadrage, d'un **jeu de données d'évaluation** stable et
documenté, extrait automatiquement à fréquence convenue :

| Jeu de données | Contenu |
|---|---|
| `usagers` | Identifiant pseudonymisé, établissement, territoire, clientèle, protocole, dates d'entrée et de sortie, état final, motif |
| `mesures_attendues` | Occurrence planifiée, protocole, paramètre, fenêtre, statut final |
| `mesures` | Mesure reçue, appareil, mode de collecte, horodatages de prise et de réception, valeur, unité, seuil applicable |
| `alertes` | Les 14 champs de la section 17.1, plus les délais dérivés |
| `interventions` | Action, auteur (rôle pseudonymisé), horodatage, durée, disposition |
| `utilisation` | Sessions, actions par intervenant, indicateurs d'activité |
| `parc` | Appareils, états, attributions, réattributions, bris, pertes, délais de remplacement |
| `connectivite` | Épisodes hors connexion, délais de retransmission, profil d'infrastructure du domicile |
| `consentements` | Consentements et révocations, datés, sans contenu identifiant |

Chaque jeu est livré avec son **dictionnaire de données**. La pseudonymisation est appliquée par
défaut, la table de correspondance demeurant sous le contrôle de l'Établissement.
