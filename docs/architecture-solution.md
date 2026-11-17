# Architecture de solution et architecture logicielle — VINA TÉLÉSOIN

**Plateforme de soins virtuels et de télésurveillance en soutien à domicile**
Réponse technique à l'appel d'intérêt [20260459AI](appel-interet-20260459AI.md)
Document interne — communicable à l'Établissement sur demande

---

## 1. Objet et portée

Ce document définit **l'architecture de solution** (quels composants, où ils s'exécutent, comment ils
communiquent) et **l'architecture logicielle** (comment le code est structuré) de la plateforme
VINA TÉLÉSOIN, en réutilisant le socle applicatif existant [`angular-tra`](../angular-tra/).

Il précède délibérément la [feuille de route](roadmap-implantation.md) : on ne planifie pas ce qu'on
n'a pas conçu.

### Exigences directrices retenues

Les exigences de l'avis qui **déterminent l'architecture**, par opposition à celles qui relèvent de la
configuration :

| # | Exigence | Conséquence architecturale |
|---|---|---|
| D1 | Distinguer *mesure non prise* de *mesure non transmise* (§17.2, Q5) | Matérialisation d'un **calendrier de mesures attendues** avant l'événement |
| D2 | Historique intact après modification des paramètres (§10.2, Q15) | **Faits cliniques en écriture seule**, seuils et protocoles **versionnés** |
| D3 | Séparation des données entre établissements (§15, Q13) | Cloisonnement **au niveau du domaine et de la persistance**, testé automatiquement |
| D4 | Fonctionner sans Internet ni appareil mobile chez l'usager (§10.4) | Ingestion **multi-canal** et modes dégradés de premier ordre, pas d'exception |
| D5 | Appareils de plusieurs fabricants, substituables (§9) | **Un adaptateur par famille d'appareils**, modèle de mesure normalisé |
| D6 | Protocoles et questionnaires modifiables sans programmation (§10.3) | Moteur **déclaratif interprété**, pas de règles codées en dur |
| D7 | Traçabilité exhaustive et extraction (§16, §17) | Modèle **événementiel** + jeux de données d'évaluation dérivés |
| D8 | Français, accessibilité, faible littératie numérique (§10.4) | Internationalisation et accessibilité intégrées au socle, pas ajoutées ensuite |
| D9 | Cohorte ~400 usagers, 12–14 mois, croissance possible (§12) | Dimensionnement modeste ; **la simplicité prime sur la scalabilité** |

> **D9 mérite d'être souligné.** 400 usagers produisant quelques mesures par jour représentent un
> volume qu'une base de données relationnelle unique absorbe sans effort. Toute architecture
> distribuée, microservices ou *big data* serait une complexité gratuite. L'exigence dominante ici est
> la **justesse de la traçabilité**, pas le débit.

---

## 2. Vue de contexte

```mermaid
graph TB
    subgraph domicile["Milieu de vie de l'usager"]
        OBJ["Objets connectés<br/>(thermomètre, balance, oxymètre,<br/>glucomètre, pilulier, chute, mouvement)"]
        PASS["Passerelle cellulaire<br/>(mémoire tampon, batterie)"]
        APPU["Application mobile usager<br/>(optionnelle)"]
    end

    subgraph etab["Établissements — Abitibi-Témiscamingue · Capitale-Nationale"]
        INTV["Intervenants<br/>(web)"]
        PIL["Pilotes / super utilisateurs<br/>(configuration)"]
        RIRPA["Personnel RI / RPA<br/>(saisie assistée)"]
    end

    PROCHE["Proche aidant"]
    EVAL["Équipe d'évaluation<br/>SQ Nord-de-l'Île-de-Montréal"]

    subgraph plateforme["VINA TÉLÉSOIN — SaaS, région Québec"]
        CORE["Plateforme de télésurveillance"]
    end

    EXT1["Fournisseurs d'appareils<br/>(API fabricant)"]
    EXT2["Passerelle SMS / voix"]
    EXT3["Dossier clinique informatisé<br/>(FHIR R4 · HL7 v2) — optionnel"]
    EXT4["Fournisseur d'identité<br/>(OIDC — Entra ID / SAG)"]
    EXT5["SIEM de l'Établissement<br/>(Sentinel)"]

    OBJ --> PASS
    OBJ -.->|"Bluetooth"| APPU
    PASS -->|"LTE-M · mTLS"| CORE
    APPU -->|"HTTPS"| CORE
    EXT1 -->|"API fabricant"| CORE
    INTV --> CORE
    PIL --> CORE
    RIRPA --> CORE
    PROCHE --> CORE
    CORE --> EXT2
    CORE <-->|"optionnel"| EXT3
    CORE --> EXT4
    CORE -->|"journaux"| EXT5
    CORE -->|"jeux de données<br/>+ dictionnaire"| EVAL
```

### Acteurs et volumétrie de dimensionnement

| Acteur | Volume | Charge |
|---|---|---|
| Usagers suivis | ~400 actifs, ~600 recrutés sur la durée | 3 à 12 mesures/jour chacun |
| Mesures | ~2 000 à 5 000/jour, < 2 M sur le projet | Pointes matinales concentrées |
| Intervenants | 40 à 80 | Connexions en heures ouvrables |
| Alertes | 100 à 400/jour au démarrage, à réduire par calibrage | Traitement en journée |
| Établissements | 2 (+ 1 coordonnateur) | Cloisonnés |

---

## 3. Décisions d'architecture

Format abrégé (MADR). Chaque décision énonce le problème, l'option retenue, les options écartées et les
conséquences.

### AD-01 — Réutiliser le socle `angular-tra` pour l'interface des intervenants

**Problème.** Construire une interface clinique conforme au réseau (rôles, journalisation, français,
accessibilité, pilotage des tables de référence) représente plusieurs mois d'effort.

**Décision.** Réutiliser le socle Angular existant (`sigct-ui-ng-lib`, `sigct-service-ng-lib`) et
ajouter deux projets : `telesuivi-ng-app` (application) et `telesuivi-ng-core` (domaine et services),
conformément au patron `X-ng-app` / `X-ng-core` déjà en place.

**Écartées.** (a) Application Angular neuve — perd 125 composants partagés, l'authentification, les
rôles, la journalisation et les masques de saisie NAM/téléphone/code postal. (b) Autre pile frontale —
rompt la cohérence avec le réseau et l'expérience de l'équipe.

**Conséquences.** Gain estimé de 3 à 4 mois. En contrepartie : dépendance à un socle en style NgModule
(voir AD-09) et nécessité de reconstituer le workspace (voir §7.1).

### AD-02 — Architecture hexagonale et conception pilotée par le domaine côté service

**Problème.** Le cœur clinique (protocoles, seuils, alertes, cycle de vie du suivi) doit survivre à des
changements d'appareils, de canaux de communication et d'intégrations.

**Décision.** Cœur métier pur, sans dépendance technique ; ports définis par le domaine ; adaptateurs
en infrastructure. Découpage **par contexte métier**, pas par type technique.

**Conséquences.** Le domaine est testable à 100 % sans base de données ni réseau. Coût : indirection
supplémentaire, à assumer.

### AD-03 — Faits cliniques en écriture seule, paramétrage versionné

**Problème.** D2 et la validité de l'évaluation : modifier un seuil ne doit pas réécrire le passé.

**Décision.** Deux régimes de persistance distincts :

| Régime | Contenu | Comportement |
|---|---|---|
| **Faits** (écriture seule) | Mesures, alertes et leurs transitions, réponses aux questionnaires, interventions, changements d'état du suivi, appariements | Insertion uniquement. Une correction crée un événement de correction ; rien n'est écrasé |
| **Paramétrage** (versionné) | Protocoles, questionnaires, seuils, règles d'alerte, tables de référence | Chaque modification crée une nouvelle version datée et attribuée ; les versions antérieures restent lisibles |

Tout fait référence la **version de paramétrage qui lui était applicable**. Une alerte porte le seuil
appliqué, pas un lien vers le seuil courant.

**Écartées.** *Event sourcing* intégral — puissance inutile et complexité de projection pour un pilote.
Mise à jour en place avec table d'audit — n'offre pas la garantie de reconstitution exigée par Q15.

**Conséquences.** Requêtes plus riches, volume de données supérieur (sans importance à cette échelle),
et **capacité à répondre « oui » sans réserve à la question 15**.

### AD-04 — Matérialiser les mesures attendues

**Problème.** D1 : sans occurrence planifiée, une plateforme ne voit que ce qu'elle reçoit et ne peut
pas distinguer l'absence de mesure de l'absence de transmission.

**Décision.** L'activation d'un protocole engendre des **occurrences de mesure attendue** (paramètre,
échéance, fenêtre de tolérance), matérialisées à l'avance sur un horizon glissant. Machine à états :

```
PLANIFIÉE ──échéance dépassée, rien reçu──▶ NON_PRISE
    │                                            │
    │ mesure reçue dans la fenêtre               │ mesure reçue en retard
    ▼                                            ▼  (horodatage dans la fenêtre)
 SATISFAITE                          PRISE_NON_TRANSMISE_RÉSOLUE
    │                                            │
    └────── valeur hors seuil ──▶ ÉVALUATION_ALERTE ◀────┘
```

**Conséquences.** Un ordonnanceur produit les occurrences et les échéances. C'est ce mécanisme qui rend
calculables le taux de transmissions complètes (Q7), l'adhésion et les barrières de connectivité (Q12).

### AD-05 — Cloisonnement multi-établissements au niveau du domaine et de la persistance

**Problème.** D3 et Q13. Un filtrage d'affichage est contournable par erreur de programmation.

**Décision.** Trois barrières superposées :

1. **Domaine** — tout cas d'utilisation exige un `ContexteAutorisation` (établissement, équipe, rôles)
   en paramètre de méthode. Une signature qui ne l'exige pas rend l'oubli possible : l'invalide est
   rendu inexprimable.
2. **Persistance** — colonne d'établissement obligatoire et non modifiable, plus **sécurité au niveau
   des lignes de PostgreSQL** liée au contexte de session. Une requête sans contexte ne retourne rien.
3. **Vérification** — tests d'architecture automatisés en intégration continue : aucun dépôt n'expose
   de méthode de lecture sans contexte, aucune entité n'omet le discriminant.

**Écartées.** Une base par établissement — exploitation et agrégation d'évaluation inutilement
compliquées à cette échelle.

### AD-06 — Ingestion asynchrone découplée

**Problème.** Les mesures arrivent par pointes (matin), en rafales après une coupure réseau, et par des
canaux hétérogènes.

**Décision.** Point d'entrée d'ingestion unique → file de messages durable → traitement (normalisation,
résolution d'usager, évaluation des règles, génération d'alertes). Idempotence par clé (appareil +
horodatage de prise + paramètre) : une retransmission ne crée pas de doublon.

**Conséquences.** Absorption des pointes, reprise après incident, et surtout **aucune mesure perdue
lorsqu'un traitement échoue** — elle est rejouable.

### AD-07 — Moteur de règles déclaratif et versionné

**Problème.** D6 : un pilote clinique doit modifier un protocole sans développeur, et sans risque de
casser le système.

**Décision.** Protocoles, questionnaires et règles d'alerte sont des **données**, exprimées dans un
schéma déclaratif validé, interprété à l'exécution. Types de conditions supportés : seuil simple,
plage, variation relative sur fenêtre (par exemple « + 2 kg en 3 jours »), absence de mesure,
combinaison logique mesure ⊕ réponse à un questionnaire, tendance.

**Conséquences.** Aucun déploiement n'est requis pour ajuster un seuil ou une règle. En contrepartie,
l'éditeur doit valider la cohérence à la saisie (un domaine de valeurs invalide doit être refusé, pas
détecté en production) et chaque version doit être simulable sur des données historiques avant
activation.

### AD-08 — Un adaptateur par famille d'appareils

**Décision.** Le domaine ne connaît qu'une `Mesure` normalisée : paramètre codifié (LOINC), valeur,
unité, horodatage de prise, appareil source, mode de collecte, indicateur de qualité. Chaque famille
d'appareils est traduite vers ce modèle par un adaptateur isolé, testé par un jeu de tests de contrat
commun.

**Conséquences.** Changer de fournisseur d'appareils = écrire un adaptateur. Ni le protocole, ni les
seuils, ni l'historique, ni les rapports ne sont touchés (D5, et engagement pris au document 3 de la
réponse).

### AD-09 — Composants autonomes et signaux pour les nouveaux écrans

**Problème.** Le socle est en style NgModule (`standalone: false`, `platformBrowserDynamic`), alors
qu'Angular 21 privilégie les composants autonomes et les signaux.

**Décision.** Les **nouveaux** composants du module télésuivi sont autonomes et utilisent les signaux ;
ils consomment les composants NgModule existants par import direct. Aucune migration du socle n'est
entreprise dans le cadre du projet.

**Justification.** Angular permet la cohabitation. Migrer 1 374 fichiers TypeScript existants serait un
projet en soi, sans valeur pour l'Établissement, et contreviendrait au principe de ne pas refactoriser
le code environnant sans mandat.

### AD-10 — Hébergement souverain, région Québec

Production, hors production et sauvegardes exclusivement dans une région infonuagique située au
Québec ; chiffrement au repos sous clés gérées ; aucun sous-traitant avec accès aux données en clair.
Détail au [document 6 de la réponse](reponse-avis/06-securite-renseignements.md).

---

## 4. Architecture de solution

### 4.1 Vue des composants

```mermaid
graph TB
    subgraph front["Couche présentation"]
        WEB["telesuivi-ng-app<br/>Angular 21 — intervenants, pilotes, RI/RPA"]
        MOB["Application mobile usager<br/>Android · iOS"]
        PROCHE["Portail proche aidant<br/>(web léger)"]
    end

    subgraph bff["Frontal"]
        GW["Passerelle / BFF<br/>OIDC · témoin HttpOnly · limitation de débit"]
    end

    subgraph svc["Services applicatifs — Java 21 / Spring Boot"]
        SUIVI["Suivi<br/>usagers · épisodes · consentements"]
        PROTO["Protocoles<br/>protocoles · questionnaires · seuils"]
        MESURE["Mesures<br/>attendues · reçues · normalisation"]
        ALERTE["Alertes<br/>règles · états · escalade"]
        COMM["Communication<br/>messagerie · rappels · notifications"]
        PARC["Parc<br/>appareils · appariement · logistique"]
        DATA["Données<br/>extraction · rapports · dictionnaire"]
    end

    subgraph ing["Ingestion"]
        INGEST["Point d'entrée d'ingestion<br/>mTLS · idempotence"]
        MQ["File de messages durable"]
    end

    subgraph pers["Persistance"]
        PG[("PostgreSQL<br/>faits en écriture seule<br/>paramétrage versionné<br/>RLS par établissement")]
        OBJ2[("Stockage objet chiffré<br/>documents · exports")]
    end

    WEB --> GW
    MOB --> GW
    PROCHE --> GW
    GW --> SUIVI & PROTO & MESURE & ALERTE & COMM & PARC & DATA
    INGEST --> MQ --> MESURE
    MESURE --> ALERTE
    PROTO --> MESURE
    ALERTE --> COMM
    SUIVI & PROTO & MESURE & ALERTE & COMM & PARC & DATA --> PG
    DATA --> OBJ2
```

Les sept services applicatifs sont des **modules d'un même déploiement** (monolithe modulaire), pas des
microservices : les frontières sont logiques et vérifiées par les tests d'architecture, le déploiement
est unique. À 400 usagers, la découpe en services déployés séparément coûterait plus qu'elle
n'apporterait. Les frontières étant explicites, l'extraction ultérieure d'un module reste possible.

### 4.2 Chaîne d'ingestion d'une mesure

```mermaid
sequenceDiagram
    participant A as Appareil
    participant P as Passerelle
    participant I as Ingestion
    participant Q as File
    participant M as Service Mesures
    participant R as Moteur d'alertes
    participant T as Tableau de bord

    A->>P: mesure (BLE) + horodatage de prise
    Note over P: hors connexion →<br/>tampon chiffré, conservation
    P->>I: lot chiffré (mTLS), horodatages de prise conservés
    I->>I: authentification appareil · idempotence
    I->>Q: événement MesureReçue
    Q->>M: consommation
    M->>M: normalisation (LOINC, unité)
    M->>M: résolution usager via appariement à la date de prise
    alt appareil non apparié à cette date
        M-->>T: quarantaine + signalement (jamais rattachée par défaut)
    else apparié
        M->>M: rapprochement avec l'occurrence attendue
        M->>R: évaluation des règles avec le seuil en vigueur à la date de prise
        R-->>T: alerte horodatée, priorisée, attribuée
    end
```

Le point critique est la **résolution à la date de prise** et non à la date de réception : une mesure
retransmise après une coupure de trois jours doit être rattachée à l'usager, au seuil et à l'occurrence
qui étaient en vigueur au moment où elle a été prise.

### 4.3 Environnements

| Environnement | Usage | Données |
|---|---|---|
| Production | Usage clinique | Réelles, région Québec |
| Formation | Formation continue des 8 publics (§14) | Fictives, jeu de démonstration réinitialisable |
| Recette | Validation par l'Établissement | Fictives |
| Développement et intégration continue | Équipe fournisseur | Synthétiques |

Aucune donnée de production hors de la production. Aucune exception, y compris pour le diagnostic —
un incident se reproduit avec des données synthétiques ou s'analyse dans les journaux.

---

## 5. Architecture logicielle des services

### 5.1 Contextes métier

```
telesoin/
├── suivi/            Usager, ÉpisodeDeSuivi, Consentement, ÉtatDeSuivi
├── protocole/        Protocole, Questionnaire, RègleAlerte, JeuDeSeuils  (versionnés)
├── mesure/           MesureAttendue, Mesure, Transmission, ModeDeCollecte
├── alerte/           Alerte, TransitionAlerte, Escalade, Disposition
├── parc/             Appareil, Appariement, ÉtatAppareil, CycleLogistique
├── communication/    Message, Rappel, Notification, CanalAutorisé
├── acces/            Utilisateur, Rôle, Équipe, ContexteAutorisation
└── evaluation/       JeuDeDonnées, Indicateur, Extraction, DictionnaireDeDonnées
```

Chaque contexte suit la même structure interne :

```
<contexte>/
├── domain/           entités, objets valeur, invariantes, événements, PORTS (interfaces)
├── application/      cas d'utilisation (une classe invocable par cas), orchestration
└── infrastructure/   ADAPTATEURS : persistance, HTTP, messagerie, appareils, horloge
```

**Règle de dépendance** : `infrastructure → application → domain`. Le domaine ne dépend de rien —
ni framework, ni ORM, ni HTTP. Vérifié en intégration continue (ArchUnit), pas en revue de code.

**Aucun accès inter-contextes direct** : un contexte n'atteint jamais les entités ni les tables d'un
autre. Il passe par un port de lecture retournant un DTO, ou réagit à un événement de domaine.

### 5.2 Objets valeur — l'invalide doit être inexprimable

| Objet valeur | Invariante portée |
|---|---|
| `NumeroAssuranceMaladie` | Format et clé de contrôle validés à la construction |
| `ValeurMesure` | Valeur + unité + paramètre codifié ; comparaison impossible entre unités incompatibles |
| `Seuil` | Bornes cohérentes ; refus d'un seuil dont la borne inférieure excède la supérieure |
| `FenetreTemporelle` | Début ≤ fin ; fuseau explicite |
| `IdentifiantEtablissement` | Jamais une simple chaîne de caractères |
| `ContexteAutorisation` | Exigé en paramètre de tout cas d'utilisation touchant des données d'usager |
| `PeriodeDeSuivi` | Ne peut chevaucher un autre épisode actif du même usager |

**Horloge, aléatoire et identifiants sont injectés** — jamais appelés directement dans le domaine.
C'est la condition d'un test déterministe des règles temporelles (fenêtres, échéances, escalades), qui
constituent l'essentiel de la logique de ce système.

### 5.3 Exemple — évaluation d'une mesure

```
EvaluerMesureRecue (cas d'utilisation, application)
  ├─▶ port SourceDeProtocole      : version du protocole applicable à la date de prise
  ├─▶ port RepertoireDeSeuils     : jeu de seuils en vigueur pour cet usager à cette date
  ├─▶ port RepertoireAppariement  : usager apparié à cet appareil à cette date
  ├─  domaine : MoteurDeRegles.evaluer(mesure, seuils, protocole, historique)
  │             → aucun effet de bord, aucune E/S, testable à 100 %
  ├─▶ port JournalDeFaits         : enregistre MesureEnregistrée (+ AlerteGénérée)
  └─▶ port BusEvenements          : publie pour la communication et le tableau de bord
```

Le moteur de règles est une fonction pure : mêmes entrées, même résultat. C'est ce qui permet de
**rejouer les règles d'une nouvelle version de protocole sur l'historique** avant de l'activer — outil
décisif pour calibrer les seuils sans exposer les usagers à une fatigue d'alerte.

### 5.4 Modèle de persistance

| Table | Régime | Points clés |
|---|---|---|
| `mesure_attendue` | Faits | occurrence, protocole+version, fenêtre, statut final, date de résolution |
| `mesure` | Faits | horodatage de prise **et** de réception, appareil, mode de collecte, valeur, unité |
| `alerte` | Faits | **seuil appliqué recopié**, règle+version, priorité, usager, équipe |
| `alerte_transition` | Faits | état, horodatage, auteur, motif — une ligne par transition |
| `intervention` | Faits | action, auteur, rôle, horodatage, disposition |
| `episode_suivi_etat` | Faits | état, motif codifié, auteur, horodatage |
| `appariement_appareil` | Faits | appareil, usager, période de validité |
| `protocole` / `protocole_version` | Versionné | contenu déclaratif, statut, auteur, date d'activation |
| `seuil_usager` / `seuil_usager_version` | Versionné | valeurs, auteur, motif de modification |
| `questionnaire` / `questionnaire_version` | Versionné | items, règles conditionnelles |
| `journal_acces` | Faits, immuable | auteur, rôle, établissement, action, objet, horodatage, origine |

Toutes les tables portent `etablissement_id`, soumis à la sécurité au niveau des lignes. Les jeux de
données d'évaluation sont des **vues matérialisées** rafraîchies à fréquence convenue, jamais des
extractions ad hoc réécrites à chaque demande.

---

## 6. Interopérabilité

| Flux | Norme | Sens | Statut au pilote |
|---|---|---|---|
| Import des usagers | FHIR R4 `Patient` / `Bundle`, ou CSV/XLSX | entrant | Requis |
| Admission, transfert, congé | HL7 v2 ADT (A01, A02, A03, A08) | entrant | Optionnel |
| Mesures vers le dossier clinique | FHIR R4 `Observation` | sortant | Optionnel |
| Résumé d'épisode | PDF | sortant | Requis |
| Jeux de données d'évaluation | CSV, XLSX, JSON + dictionnaire | sortant | **Requis** |
| Accès programmatique | REST / OpenAPI 3, OAuth 2.0 | bidirectionnel | Requis |
| Journaux de sécurité | JSON normalisé → SIEM | sortant | Requis |

**Le pilote fonctionne sans aucune intégration au dossier clinique** (§16 de l'avis). Les adaptateurs
FHIR et HL7 v2 sont prévus dès la conception mais ne sont pas sur le chemin critique — ils ne
conditionnent ni la mise en service, ni l'évaluation.

---

## 7. Architecture frontale — réutilisation de `angular-tra`

### 7.1 État des lieux du socle

Analyse du dépôt [`angular-tra/`](../angular-tra/) — 16 projets, 1 374 fichiers TypeScript.

| Constat | Détail |
|---|---|
| **Organisation** | Paires `X-ng-app` (application déployable) + `X-ng-core` (domaine, modèles, services, composants métier), plus deux bibliothèques transverses |
| **Modules métier** | `usager` (dossier usager, fusion, alertes, enregistrements), `infosante`, `infosocial` (fiches d'appel), `demande-service`, `lamaa`, `rx` (référentiel médicaments), `isiswhisto` (consultation d'historique) |
| **Bibliothèques transverses** | [`sigct-ui-ng-lib`](../angular-tra/sigct-ui-ng-lib/) — **125 composants**, directives de masque (NAM, téléphone, code postal, date, décimal), pipes, dialogues ; [`sigct-service-ng-lib`](../angular-tra/sigct-service-ng-lib/) — authentification, gardes, intercepteurs HTTP, gestion d'erreurs, journalisation, magasins d'état |
| **Version Angular** | 21.2.x, style **NgModule** (`standalone: false`, `platformBrowserDynamic`) |
| **Dépendances externes** | rxjs, `@ngx-translate/core` (278 occurrences), ngx-spinner, Angular Material, ckeditor, ngx-mask, jszip — pile légère et maîtrisée |
| **Configuration à l'exécution** | [`main.ts`](../angular-tra/usager-ng-app/src/main.ts) récupère l'hôte du portail puis `variables-environnement-angular?appName=...` et injecte `window.env` — **aucune URL n'est compilée dans le paquet** |
| **Internationalisation** | ngx-translate + `MultiTranslateHttpLoader` chargeant les `msgbundles_<langue>.js` de chaque module depuis le serveur — les libellés sont pilotés côté serveur, pas figés dans le code |
| **Authentification et rôles** | `AuthenticationService` (`urlUserMe`), `AuthGuardService` avec `data.requiredRoles` par route, directives `hasAnyRoles` / `hasAllRoles` pour l'affichage conditionnel |
| **État** | `Store<T>` maison sur `BehaviorSubject` ([abstract-store.ts](../angular-tra/sigct-service-ng-lib/src/lib/store/abstract-store.ts)) — pas de NgRx, simplicité assumée |
| **Journalisation** | `JournalisationApiService` + composants `consultation-journal`, `journalisations` — traçabilité déjà outillée côté interface |
| **Pilotage** | Composants génériques `piloter-tables-references`, `piloter-parametres-systeme` — directement réutilisables pour le paramétrage du télésuivi |

**Deux réserves à traiter en début de projet :**

1. **Le workspace est incomplet.** Il manque `angular.json`, `package.json` et `tsconfig.json` à la
   racine ; les imports absolus en `projects/...` confirment que le dépôt ne contient que le contenu du
   répertoire `projects/` d'un workspace Angular. **Le workspace doit être reconstitué** avant tout
   développement (lot 0 de la feuille de route).
2. **La couverture de tests est faible** : 69 fichiers de test pour 1 374 fichiers TypeScript, soit
   environ 5 %. Conséquence assumée : le code **nouveau** respecte les seuils de qualité (domaine
   100 %, application 95 %, interface 85 %) ; le code existant n'est pas refactorisé sans mandat, mais
   tout composant partagé **modifié** pour les besoins du projet est mis sous test à cette occasion.

### 7.2 Projets ajoutés

```
angular-tra/
├── sigct-ui-ng-lib/         (existant, réutilisé — 125 composants)
├── sigct-service-ng-lib/    (existant, réutilisé — auth, rôles, HTTP, journalisation)
├── usager-ng-core/          (existant, réutilisé — modèles usager, NAM, fusion)
├── telesuivi-ng-core/       ▸ NOUVEAU — domaine télésurveillance
│   └── src/lib/
│       ├── models/          épisode, protocole, mesure, alerte, appareil, seuil
│       ├── services/        api : suivi, protocoles, mesures, alertes, parc, extraction
│       ├── stores/          état des tableaux de bord (Store<T> du socle)
│       ├── guards/          accès au dossier de télésuivi
│       └── components/      graphique de tendance, jauge de seuil, chronologie d'alerte
└── telesuivi-ng-app/        ▸ NOUVEAU — application intervenant
    └── src/app/components/pages/
        ├── tableau-bord-populationnel/    file d'alertes, priorisation, filtres
        ├── dossier-telesuivi-usager/      tendances, mesures, adhésion, historique
        ├── traitement-alerte/             prise en charge, documentation, escalade
        ├── inscription-suivi/             inscription, protocole, seuils, appareils
        ├── gestion-parc/                  attribution, états, réserve, compteurs
        ├── pilotage-protocoles/           éditeur de protocoles et questionnaires
        └── extraction-evaluation/         jeux de données, dictionnaire, exports
```

**Ce qui est réutilisé tel quel** : authentification et gardes, rôles et directives d'affichage,
intercepteurs et gestion d'erreurs HTTP, journalisation, internationalisation, pilotage des tables de
référence et des paramètres système, masques NAM/téléphone/code postal, gestionnaire de fichiers,
dialogues de confirmation, disposition et menus, page de déconnexion.

**Ce qui est propre au télésuivi** : les sept pages ci-dessus, les composants de visualisation
(tendance longitudinale avec superposition des seuils applicables, chronologie d'alerte) et l'éditeur
de protocoles.

### 7.3 Rôles applicatifs

Nommage aligné sur la convention observée (`ROLE_US_PILOTAGE`) :

| Rôle | Portée |
|---|---|
| `ROLE_TS_INTERVENANT` | Tableau de bord, dossiers de ses usagers, traitement des alertes, documentation |
| `ROLE_TS_INSCRIPTION` | Inscription, activation, suspension, fermeture d'un suivi |
| `ROLE_TS_PILOTAGE` | Protocoles, questionnaires, seuils de référence, règles d'alerte, tables |
| `ROLE_TS_PARC` | Attribution, états et logistique des appareils |
| `ROLE_TS_EXTRACTION` | Jeux de données d'évaluation |
| `ROLE_TS_MILIEU_VIE` | Personnel de RI/RPA — saisie assistée, liste des résidents suivis |
| `ROLE_TS_PROCHE` | Proche aidant — portée définie par consentement |

Refus par défaut : l'absence de rôle ne donne aucun accès. Chaque rôle est porté **par établissement**.

### 7.4 Accessibilité et français

- Cible : **WCAG 2.2 niveau AA** et standard **SGQRI 008 3.0**, vérifiés automatiquement (axe-core en
  intégration continue) et manuellement (navigation clavier, lecteur d'écran).
- Interface usager : écrans à action unique, gros caractères, contraste renforcé, vocabulaire non
  technique, aucune navigation profonde.
- Libellés en français chargés depuis les `msgbundles` du serveur, conformément au mécanisme du socle —
  **aucune chaîne de traduction en dur**.

Deux règles de style tirées de défauts réels, tous deux invisibles à la relecture et trouvés par le
contrôle automatisé :

- **le contraste se vérifie dans chaque état, survol compris.** Le bouton d'action destructrice
  reprenait au survol le fond gris clair commun, sous son texte blanc : 1,19:1. Le libellé
  disparaissait au moment précis où le pointeur se posait dessus, c'est-à-dire juste avant le clic ;
- **aucune mise en retrait par `opacity`.** L'opacité rapproche le texte de son fond et fait tomber
  le contraste sous 4,5:1 sans qu'aucune couleur n'ait été changée. Une ligne « retirée » se marque
  par son fond et une barre latérale, jamais en la rendant translucide — c'est justement cette
  ligne-là que l'usager vient relire.

---

## 8. Exigences non fonctionnelles

| Domaine | Objectif | Vérification |
|---|---|---|
| Disponibilité | 99,5 % en heures de suivi clinique | Supervision, rapport mensuel |
| Temps d'affichage | Tableau de bord populationnel < 2 s ; dossier usager < 1,5 s | Test de performance en intégration continue |
| Latence d'alerte | Mesure reçue → alerte visible < 60 s | Test de bout en bout |
| Perte de données (RPO) | ≤ 15 min pour les mesures et alertes ; ≤ 24 h global | Essai de restauration |
| Reprise (RTO) | ≤ 4 h | Exercice de reprise avant la mise en service |
| Rétention des journaux | ≥ 180 jours en ligne | Configuration vérifiée |
| Capacité | 400 usagers actifs, marge ×5 sans changement d'architecture | Test de charge |
| Résilience hors connexion | 72 h de mémoire tampon en passerelle | Essai terrain |
| Accessibilité | WCAG 2.2 AA | axe-core + revue manuelle |

### Stratégie de tests

| Niveau | Portée | Seuil bloquant |
|---|---|---|
| Unitaires | Domaine — moteur de règles, machine à états, calcul des attendus | **100 %** lignes et branches |
| Unitaires | Application — cas d'utilisation | 95 % |
| Intégration | Persistance sur **PostgreSQL réel** (Testcontainers), jamais un substitut en mémoire | 80 % |
| Contrat | Un jeu commun exécuté contre **chaque adaptateur d'appareil** — garantit la substituabilité (AD-08) | 100 % des adaptateurs |
| Architecture | Règles de dépendance, présence du discriminant d'établissement, absence de lecture sans contexte | Zéro violation |
| Interface | Composants et parcours Angular | 85 % |
| Bout en bout | Parcours : inscription → mesure → alerte → traitement → extraction | Parcours critiques |
| Mutation | Indice de survie ≥ 80 % global, ≥ 90 % sur le domaine | Bloquant |

Les tests d'architecture et les tests de contrat ne sont pas des raffinements : ce sont les mécanismes
qui rendent **vérifiables** les engagements pris aux documents 3, 6 et 7 de la réponse (substituabilité
des appareils, cloisonnement des établissements, intégrité de l'historique).

---

## 9. Conformité de l'architecture aux exigences de l'avis

| Exigence de l'avis | Élément d'architecture |
|---|---|
| §17.2 — mesure non prise / non transmise (Q5) | AD-04, machine à états des mesures attendues |
| §10.2, Q15 — historique après modification des paramètres | AD-03, faits en écriture seule + paramétrage versionné |
| §15, Q13 — séparation des données | AD-05, trois barrières + tests d'architecture |
| §9 — appareils multi-fabricants substituables | AD-08, adaptateurs + tests de contrat |
| §10.3 — protocoles sans programmation | AD-07, moteur déclaratif versionné |
| §10.4 — sans Internet ni appareil mobile | Ingestion multi-canal, mode de collecte porté par chaque mesure |
| §16, §17 — extraction et traçabilité | Contexte `evaluation`, vues matérialisées, dictionnaire de données |
| §12 — compteurs en temps réel | Contexte `parc` + vues d'agrégation |
| §8 — français, accessibilité | Socle `angular-tra` (msgbundles serveur), cible WCAG 2.2 AA |
| §15 — journalisation, SIEM, réversibilité | `journal_acces` immuable, export normalisé, formats ouverts |
