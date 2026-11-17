# Feuille de route — mise en œuvre de VINA TÉLÉSOIN

**Appel d'intérêt [20260459AI](appel-interet-20260459AI.md)** — Solution de soins virtuels et de
télésurveillance en soutien à domicile
Fondée sur l'[architecture de solution](architecture-solution.md) et sur le socle applicatif
[`angular-tra`](../angular-tra/). Document interne.

---

## 1. Cadre de la feuille de route

### Hypothèses

| Hypothèse | Valeur |
|---|---|
| Origine du calendrier | **T0 = attribution d'un contrat** à l'issue d'un éventuel appel d'offres |
| Calendrier indicatif | T0 supposé en **mars 2027** (avis publié le 14 août 2026, réponse au 31 août 2026, appel d'offres fin 2026 – début 2027) |
| Durée de construction | 7 à 9 mois jusqu'aux premiers usagers |
| Durée d'évaluation clinique | 12 à 14 mois après la mise en service |
| Cohorte | ~400 usagers actifs répartis sur deux établissements |
| Équipe fournisseur | 4 à 6 personnes en régime de croisière |

> Les mois sont exprimés en **relatif (M0 à M30)**. Les dates absolues ne sont qu'une projection ; seul
> le relatif engage.

### Principe directeur

**L'architecture d'abord, l'incrément ensuite.** Les décisions AD-01 à AD-10 de l'[architecture de
solution](architecture-solution.md) sont prises avant le premier écran, parce qu'aucune d'entre elles
n'est rattrapable après coup : on ne rétro-installe pas un calendrier de mesures attendues (AD-04) ni un
historique immuable (AD-03) sur des données déjà collectées. Tout le reste est livré par incréments
vérifiables.

---

## 2. Vue d'ensemble

```mermaid
gantt
    dateFormat YYYY-MM-DD
    axisFormat %m/%y
    title Feuille de route — T0 supposé mars 2027

    section Fondations
    Lot 0 · Socle et workspace        :l0, 2027-03-01, 45d
    Lot 1 · Architecture et cadrage   :l1, 2027-03-01, 60d

    section Construction
    Lot 2 · Domaine et traçabilité    :l2, after l1, 90d
    Lot 3 · Interface intervenant     :l3, 2027-06-01, 120d
    Lot 4 · Appareils et ingestion    :l4, 2027-07-01, 100d
    Lot 5 · Usager, proches, RI/RPA   :l5, 2027-08-15, 90d
    Lot 6 · Évaluation et extraction  :l6, 2027-09-01, 75d

    section Conformité
    Lot 7 · Sécurité et EFVP          :l7, 2027-05-01, 180d

    section Mise en service
    Lot 8 · Essais et essais terrain  :l8, 2027-11-01, 60d
    Lot 9 · Formation et démarrage    :l9, 2027-12-15, 45d
    Lot 10 · Montée en charge         :l10, 2028-02-01, 120d

    section Exploitation
    Exploitation et évaluation        :exp, 2028-02-01, 400d
    Lot 11 · Clôture et réversibilité :l11, 2029-03-15, 60d
```

| Jalon | Échéance relative | Critère de franchissement |
|---|---|---|
| **J1** — Socle opérationnel | M1,5 | Le workspace compile, se teste et se déploie en intégration continue |
| **J2** — Architecture validée | M2 | Décisions d'architecture consignées et approuvées ; protocoles cadrés avec les cliniciens |
| **J3** — Cœur clinique démontrable | M5 | Mesure simulée → alerte → traitement → extraction, de bout en bout |
| **J4** — Solution complète en recette | M8 | Toutes les fonctionnalités du pilote, recette réussie par l'Établissement |
| **J5** — Feu vert à la mise en service | M9 | Les 9 critères *go/no-go* satisfaits (§5) |
| **J6** — Premiers usagers | M9 | Usagers inscrits et transmettant, dans un établissement |
| **J7** — Pleine capacité | M13 | ~400 usagers actifs, deux établissements |
| **J8** — Fin de l'évaluation | M27 | Jeux de données finaux livrés et validés |
| **J9** — Clôture | M29 | Parc récupéré, données restituées, destruction attestée |

---

## 2 bis. État d'avancement au 18 août 2026

Vérifié par inventaire du code, exécution de **672 tests serveur et 223 scénarios de bout en bout**,
puis parcours des points d'entrée sur la pile en conteneurs — PostgreSQL 16, API, serveur média,
nginx. La couverture agrégée est de **94,4 % de lignes et 79,4 % de branches**, sous porte
automatisée à cliquet. Le détail
exigence par exigence figure dans la [validation des exigences](validation-exigences.md).

| Lot | Avancement | Ce qui est fait | Ce qui reste |
|---|---|---|---|
| **0** — Socle | ✅ terminé | Espace de travail Angular 21 reconstitué, chaîne de construction, images Docker | — |
| **1** — Architecture et cadrage | ✅ terminé | Dix décisions consignées, modèle de domaine, tests d'architecture exécutables | Ateliers cliniques réels (dépend de l'Établissement) |
| **2** — Domaine et traçabilité | ✅ terminé | Cycle de vie du suivi (11 états), occurrences attendues, moteur de règles, alertes, cloisonnement | — |
| **3** — Interface intervenant | ◐ 9 écrans sur 10 | Tableau de bord, dossier, cohorte, traitement d'alerte, éditeur de protocoles, parc, **questionnaires**, **tâches**, **rapports** | Inscription (3.4) |
| **4** — Objets connectés et ingestion | ✅ terminé | Ingestion, normalisation, rapprochement, retransmission différée, cycle logistique du parc, **catalogue de modèles, 4 décodeurs de protocole, simulateur** | Pile Bluetooth de passerelle (relève du matériel) |
| **5** — Usager, proches, RI/RPA | ✅ terminé | Espace usager, saisie manuelle, questionnaires, consentements, rappels, messagerie, **contenu éducatif** | Poussée du contenu par canal externe |
| **6** — Évaluation et extraction | ◐ | Journal d'usage, 4 jeux de données en CSV, dictionnaire, pseudonymisation | XLSX, PDF, API OpenAPI |
| **7** — Sécurité | ◐ | Cloisonnement à trois barrières, rôles, en-têtes, sondes, conteneurs durcis, **écran de connexion et retrait de consentement par l'usager** | **Authentification OpenID Connect** (l'identité transite encore par en-têtes ; l'écran de connexion ne vérifie aucun mot de passe, et l'annonce) |
| **8 à 11** — Essais, mise en service, exploitation | ❌ non commencé | — | Dépendent d'un contrat |

### Ajouts de cette itération

| Ajout | Exigence de l'avis | Portée |
|---|---|---|
| Écran et API de cohorte — recherche, filtrage, pagination | §10.1 « recherche et filtrage des usagers » | Serveur + interface |
| Cycle de vie des épisodes — suspendre, réactiver, clore | §8, §17.4 | Serveur |
| Octroi et révocation de consentement | §10.5 | Serveur |
| Compteurs de volumétrie en temps réel | §12 | Serveur + interface |
| **Pagination de toutes les listes** | Performance | Serveur + interface |
| **Journal d'utilisation** (lot A de la conception) | §17.3, question 9 | Serveur + interface |
| **Extraction des données d'évaluation** (lot B) | §16, question 14 | Serveur + interface |
| **Éditeur de protocoles** — brouillon, règles, simulation, publication (lot C) | §8, §10.3 | Serveur + interface |
| **Rappels** dérivés des occurrences attendues (lot D) | §10.3, §10.4 | Serveur + interface |
| **Parc d'appareils** — cycle logistique et compteurs (lot E) | §9, §12 | Serveur + interface |
| **Messagerie sécurisée** interne (lot F) | §10.6 | Serveur + interface |
| **Organisation** — territoires, points de service, équipes (lot G) | §8, §10.1 | Serveur |
| **Éditeur de questionnaires** — aide, codes d'option, aperçu, séries cliniques (lot G) | §8, §10.3 | Serveur + interface |
| **Contenu éducatif** — fiches versionnées et remises tracées (lot G) | §8, §10.4 | Serveur + interface |
| **Notes d'intervention** en écriture seule (lot G) | §8, §12 | Serveur + interface |
| **Tâches de suivi** (lot G) | §8 | Serveur + interface |
| **Rapports** — cinq rapports, export CSV (lot G) | §8 | Serveur + interface |
| **Objets connectés** — protocoles et formats déclarables, décodeurs GATT, Cayenne LPP, IAS Zone et JSON, simulateur (lot H) | §9 | Serveur + interface |
| **Messagerie instantanée, appels audio et vidéo** — WebSocket STOMP, serveur média SFU, aucun enregistrement (lot I) | §10.6 | Serveur + interface |
| **Espaces par profil** — accueil orienté, espace du proche aidant et du milieu de vie (lot I) | §10.4, §10.5 | Interface |
| **Connexion et « Mon compte »** — choix de profil, habilitations décrites en clair, **retrait de consentement par l'usager** (lot I) | §10.4, §10.5 | Serveur + interface |
| **Réception d'appel** — bannière d'appel entrant, aucun décrochage automatique (lot I) | §10.6 | Interface |
| **Parcours adaptatif** — questions conditionnelles, règles de suite ouvrant une tâche (lot J) | §10.3 | Serveur + interface |
| **Correspondants, présence et profils** — qui est joignable, avec métier et photo (lot J) | §10.6 | Serveur + interface |

### Sur la pagination

Toutes les listes sont désormais paginées, et **le filtrage comme le tri s'exécutent en base**. Ce
point mérite d'être souligné parce qu'il est facile à manquer : paginer sans déplacer le filtrage
côté serveur produit une interface qui ment — elle filtre les vingt-cinq lignes déjà reçues, affiche
un résultat vide alors que la base contient des correspondances, et annonce dans son en-tête des
totaux calculés sur la page visible. Les indicateurs de tête proviennent donc de requêtes de comptage
distinctes, portant sur l'ensemble.

La taille de page est plafonnée à 200 par le domaine : une adresse trafiquée ne peut pas demander la
cohorte entière en une requête. Le dépassement est refusé avec un 422, vérifié en exécution.

Le chargement progressif est **commandé par un bouton**, non par le défilement : un défilement infini
prive l'utilisateur de repère — il ne sait ni où il en est ni quand il a tout vu — et rend le pied de
page inatteignable au clavier.

### Sur les lots C à F

Les quatre lots ont suivi la progression des lots A et B : domaine, application, persistance,
exposition HTTP, tests, puis parcours sur la pile réelle. Trois propriétés ont été vérifiées en
exécution plutôt que déduites du code :

- **publier un protocole ne déplace aucun usager déjà inscrit** — il reste sur la version sous
  laquelle il a été évalué, sans quoi republier réécrirait le sens des alertes passées ;
- **un appareil sorti d'un domicile ne retourne pas en réserve sans désinfection** — la transition est
  refusée par le domaine, pas par la discipline des utilisateurs ;
- **un canal externe ne peut pas porter de contenu clinique** — le refus est levé à la construction de
  l'envoi, donc il tiendra le jour où une passerelle SMS sera branchée.

### Sur le lot G

Ce lot ne vient d'aucune conception antérieure : il naît d'une relecture point par point de la
section 8 de l'avis, qui énumère dix-neuf capacités. Six manquaient encore. La leçon vaut d'être
consignée — les lots A à F répondaient aux écarts *les plus visibles*, ceux qui sautaient aux yeux
en parcourant l'application ; les six derniers ne se voyaient qu'en confrontant la liste de l'avis
au code, ligne à ligne.

L'éditeur de questionnaires reprend trois traits du **filtre d'orientation du socle existant**
(`angular-tra`), dont le modèle s'est révélé plus riche que le nôtre : un texte d'aide distinct du
libellé, des options en couple code/libellé, et une présentation une question à la fois.

### Sur le lot H — objets connectés

La section 9 de l'avis demande, pour chaque appareil proposé, vingt-trois renseignements — du statut
d'homologation aux modalités de désinfection. Les porter dans un document séparé garantirait qu'ils
divergent du comportement réel : le jour où un appareil change de protocole, le décodeur change et
la fiche ne suit pas. Ils sont donc déclarés **à côté du décodeur qu'ils décrivent**, et le
catalogue affiché est engendré depuis ce modèle.

Quatre décodeurs couvrent les formats publics du marché — profils de santé du Bluetooth SIG, Cayenne
LPP sur LoRaWAN, grappe IAS Zone de Zigbee, JSON de fabricant. Le détail figure dans
[objets connectés](objets-connectes.md).

### Sur le lot I — communication et espaces par profil

Le socle temps réel est repris du projet **BFF-COOKIE-HTTPONLY** : WebSocket avec STOMP, serveur
média SFU à jeton signé côté serveur, et garantie d'absence d'enregistrement portée à trois niveaux.
Le BFF à témoin HttpOnly, lui, a été écarté — il résout un problème que telesoin n'a pas encore, son
identité passant à OpenID Connect au lot 7.2. Le détail figure dans
[communication](communication.md).

Huit rôles cohabitent, et tous atterrissaient jusqu'ici sur le tableau de bord — écran conçu pour une
intervenante. Un proche aidant y voyait une application vide alors qu'elle refusait simplement des
accès qu'il n'avait pas. L'accueil oriente désormais chacun, et le proche aidant comme le personnel
de milieu de vie ont enfin un espace où voir de qui ils sont responsables.

### Écarts restants, par ordre de valeur

1. **Passerelles d'envoi** SMS et courriel (§10.6) — la barrière de contenu clinique existe déjà et
   s'applique à la construction de l'envoi ; il reste l'adaptateur.
2. **Authentification OpenID Connect** (lot 7.2), l'identité transitant encore par des en-têtes.
3. **Adaptation du parcours selon les réponses** (§10.3) — la règle `Conjonction` ne lit encore que
   les mesures.
4. **Exports XLSX et PDF**, puis **API documentée en OpenAPI** (§16).
5. **Appels téléphoniques automatisés et assistant conversationnel** (§10.6), non commencés.
6. **Relais TURN** pour traverser les pare-feux d'établissement — non déployé : le déclarer sans
   l'éprouver donnerait l'illusion d'une couverture réseau qu'on n'a pas mesurée.

---

## 3. Lots de travail

### Lot 0 — Remise en état du socle `angular-tra` · M0 → M1,5

Préalable technique à tout développement frontal. Le dépôt ne contient que le contenu du répertoire
`projects/` d'un workspace Angular : il manque `angular.json`, `package.json` et `tsconfig.json` à la
racine (voir [architecture-solution.md §7.1](architecture-solution.md)).

| # | Tâche | Livrable |
|---|---|---|
| 0.1 | Reconstituer le workspace Angular 21 : `angular.json` (16 projets), `package.json`, `tsconfig.json` avec les chemins `projects/*` | Le dépôt compile |
| 0.2 | Vérifier les dépendances : rxjs, `@ngx-translate/core`, ngx-spinner, Angular Material, ckeditor, ngx-mask, jszip, crypto-js | Verrou de dépendances, audit de vulnérabilités |
| 0.3 | Faire passer la suite de tests existante (69 fichiers de test) ; documenter les échecs plutôt que les masquer | Rapport d'état |
| 0.4 | Mettre en place l'intégration continue : compilation, tests, couverture, analyse statique, audit des dépendances, axe-core | Chaîne verte |
| 0.5 | Cartographier les composants réutilisables de `sigct-ui-ng-lib` (125) et les services de `sigct-service-ng-lib` | Inventaire de réutilisation |
| 0.6 | Documenter le mécanisme de configuration à l'exécution (`portail-host` → `window.env`) et le décider pour le télésuivi | Note de décision |

**Définition de terminé.** La chaîne d'intégration continue est verte, reproductible sur un poste neuf,
et un développeur peut démarrer une application du workspace en moins de 15 minutes.

**Risque.** Si la reconstitution du workspace révèle des dépendances internes non publiées ou des
services serveur absents, l'effort peut doubler. À vérifier **avant** l'engagement contractuel — c'est
la première tâche à faire, y compris dès aujourd'hui à titre de préparation interne.

### Lot 1 — Architecture et cadrage clinique · M0 → M2

| # | Tâche | Livrable |
|---|---|---|
| 1.1 | Consigner les décisions d'architecture AD-01 à AD-10 au format MADR | Dossier de décisions |
| 1.2 | Modèle de domaine détaillé par contexte métier, avec invariantes | Modèle et glossaire métier |
| 1.3 | Ateliers cliniques par clientèle : paramètres, fréquences, seuils de référence, règles d'alerte, questionnaires, trajectoires d'escalade | Protocoles cadrés et signés par les pilotes |
| 1.4 | Définition conjointe du **jeu de données d'évaluation** et de la notion d'« intervenant actif » avec l'équipe de coordination | Spécification d'évaluation gelée |
| 1.5 | Choix du partenaire matériel et logistique, inventaire des appareils, fiches techniques | Contrat de partenariat, fiches |
| 1.6 | Dictionnaire de données version 0 | Document livré |
| 1.7 | Registre des risques ouvert, plan de communication, plan de formation | Plans approuvés |

**Définition de terminé.** Les protocoles de **deux clientèles prioritaires** sont écrits, validés
cliniquement et exprimables dans le schéma déclaratif d'AD-07. Les seuils sont documentés avec leur
justification clinique.

> **Recommandation reprise du [document 8](reponse-avis/08-conditions-reussite-limites.md)** : démarrer
> avec deux clientèles (MPOC et insuffisance cardiaque), non huit. Chaque protocole supplémentaire est
> un multiplicateur de configuration, de formation et d'analyse.

### Lot 2 — Domaine et traçabilité · M2 → M5

Le cœur du système. C'est ici que se jouent les réponses aux questions 5, 7, 12 et 15 de l'avis.

| # | Tâche | Exigence de l'avis |
|---|---|---|
| 2.1 | Contexte `suivi` : usager, épisode, consentement, machine à états (11 états du §17.4) | §8, §17.4, Q10, Q11 |
| 2.2 | Contexte `protocole` : protocoles, questionnaires, seuils — **schéma déclaratif et versionné** | §10.3, Q15 |
| 2.3 | Contexte `mesure` : **génération des occurrences attendues**, machine à états, rapprochement | §17.2, **Q5** |
| 2.4 | Contexte `alerte` : moteur de règles pur, seuil recopié à la génération, transitions, escalade, faux positif | §10.2, §17.1, Q15 |
| 2.5 | Contexte `acces` : `ContexteAutorisation`, rôles `ROLE_TS_*`, cloisonnement par établissement | §15, **Q13** |
| 2.6 | Persistance : régime « faits en écriture seule » + régime « paramétrage versionné », sécurité au niveau des lignes | AD-03, AD-05 |
| 2.7 | **Tests d'architecture** : règles de dépendance, discriminant d'établissement, aucune lecture sans contexte | §15, Q13 |
| 2.8 | Journal d'accès immuable et export normalisé vers SIEM | §15 |

**Définition de terminé.** Domaine couvert à **100 %** en lignes et branches ; indice de survie aux
mutations ≥ 90 % sur le domaine ; tests d'architecture verts ; test de non-régression prouvant qu'une
modification de seuil **ne modifie aucune alerte historique** (preuve exécutable de la réponse à Q15).

### Lot 3 — Interface intervenant · M3 → M7

Sur le socle `angular-tra`, projets `telesuivi-ng-core` et `telesuivi-ng-app`.

| # | Écran | Priorité |
|---|---|---|
| 3.1 | Tableau de bord **populationnel** : file d'alertes, priorisation par risque, filtres, recherche | Critique |
| 3.2 | **Traitement d'une alerte** : consultation, prise en charge, documentation, disposition, escalade | Critique |
| 3.3 | **Dossier de télésuivi** : tendances longitudinales avec superposition des seuils applicables, adhésion, historique | Critique |
| 3.4 | **Inscription au suivi** : usager, protocole, seuils personnalisés, appareils attribués, consentement | Critique |
| 3.5 | **Gestion du parc** : attribution, états, réserve, compteurs temps réel du §12 | Élevée |
| 3.6 | **Pilotage des protocoles** : éditeur sans programmation, versionnage, simulation sur historique | Élevée |
| 3.7 | Journalisation et rapports opérationnels (réutilisation des composants du socle) | Moyenne |

**Réutilisation systématique** : authentification, gardes, directives de rôles, intercepteurs HTTP,
gestion d'erreurs, internationalisation par `msgbundles`, pilotage des tables de référence, masques
NAM/téléphone/code postal, dialogues, disposition et menus.

**Définition de terminé.** Couverture d'interface ≥ 85 % ; **axe-core sans violation** ; parcours
complet navigable au clavier ; aucun libellé en dur — tout passe par les `msgbundles`.

### Lot 4 — Objets connectés et ingestion · M4 → M7,5

| # | Tâche | Exigence |
|---|---|---|
| 4.1 | Point d'entrée d'ingestion : mTLS, authentification d'appareil, idempotence par (appareil, horodatage de prise, paramètre) | AD-06 |
| 4.2 | File de messages durable, reprise et rejeu | AD-06 |
| 4.3 | Normalisation LOINC, gestion des unités, indicateurs de qualité | AD-08 |
| 4.4 | **Jeu de tests de contrat** commun à tous les adaptateurs d'appareils | §9, AD-08 |
| 4.5 | Un adaptateur par famille retenue (tension, poids, SpO₂, glycémie, température, pilulier, chute, mouvement) | §9, Q1 |
| 4.6 | Résolution d'usager **à la date de prise**, appariement historisé, **quarantaine** des mesures orphelines | §16 |
| 4.7 | Traitement de la retransmission différée : bascule non prise → prise non transmise, tracée | §17.2, **Q5** |
| 4.8 | Contexte `parc` : cycle logistique complet, listes de travail, bons de livraison et de récupération | §11, Q17 |

**Définition de terminé.** Chaque adaptateur passe le jeu de contrat commun ; un scénario de coupure de
72 h suivie d'une retransmission massive est rejoué automatiquement et produit exactement les états
attendus.

### Lot 5 — Usager, proches aidants, RI et RPA · M5,5 → M8,5

| # | Tâche | Exigence |
|---|---|---|
| 5.1 | Application mobile usager : mesures, rappels, questionnaires, contenu éducatif, mode hors connexion | §10.4 |
| 5.2 | **Voies de rechange** : saisie par un tiers, relais téléphonique, mode carnet — avec `ModeDeCollecte` porté par chaque mesure | §10.4, **Q12** |
| 5.3 | Portail proche aidant, consentement daté, révocable, à effet technique immédiat | §10.5 |
| 5.4 | Vue RI/RPA : liste des résidents suivis, saisie assistée, **confirmation d'identité du résident à chaque saisie** | §10.5 |
| 5.5 | Messagerie sécurisée, notifications, SMS et courriels **sans contenu clinique** | §10.6 |
| 5.6 | Accessibilité renforcée : gros caractères, contraste, action unique par écran, lecteur d'écran | §10.4 |

**Définition de terminé.** Un usager sans téléphone intelligent, sans Internet et sans proche aidant est
suivi de bout en bout dans un scénario de test complet. C'est le critère qui valide l'exigence D4 de
l'architecture, et la crédibilité de la solution en Abitibi-Témiscamingue.

### Lot 6 — Évaluation et extraction · M6 → M8,5

| # | Tâche | Exigence |
|---|---|---|
| 6.1 | Les 9 jeux de données d'évaluation en vues matérialisées | §16, §17 |
| 6.2 | Exports CSV, XLSX, JSON, PDF ; extraction planifiée vers un espace sécurisé | §16, **Q14** |
| 6.3 | API REST documentée en OpenAPI 3, filtrable | §16, §18.6 |
| 6.4 | **Dictionnaire de données** complet et versionné | §16 |
| 6.5 | Indicateurs : taux de transmissions complètes par type d'objet, taux de faux positifs par règle, délais de prise en charge, intervenants actifs, motifs d'interruption | Q7, Q8, Q9, Q11 |
| 6.6 | Compteurs temps réel de cohorte et de parc | §12 |
| 6.7 | Pseudonymisation par défaut, table de correspondance sous contrôle de l'Établissement | §15 |

**Définition de terminé.** L'équipe d'évaluation exécute son analyse sur un jeu de données simulé et
confirme que **rien ne manque**. Il est bien moins coûteux de le découvrir à M8 qu'à M27.

### Lot 7 — Sécurité et protection des renseignements · M2 → M8 (transverse)

| # | Tâche | Échéance |
|---|---|---|
| 7.1 | Hébergement souverain au Québec, environnements séparés, chiffrement au repos et en transit | M4 |
| 7.2 | OIDC avec MFA, fédération avec le fournisseur d'identité de l'Établissement, patron BFF à témoin HttpOnly | M5 |
| 7.3 | **EFVP conjointe** avec le responsable de la protection des renseignements | M6 |
| 7.4 | Dossier de sécurité, alignement sur les exigences du réseau et du centre opérationnel de cyberdéfense | M6 |
| 7.5 | Chaîne DevSecOps : SAST, SCA, DAST à chaque livraison | M3 |
| 7.6 | **Test d'intrusion** et correction des constats | M8 |
| 7.7 | Plan de reprise après sinistre, **exercice de reprise réel** | M8 |
| 7.8 | Procédure d'incident de confidentialité, notification sous 24 h, registre | M6 |

**Démarré à M2, pas à M8.** L'EFVP et l'homologation sont, dans la majorité des projets du réseau, le
chemin critique découvert trop tard.

### Lot 8 — Essais et essais terrain · M8 → M9,5

| # | Tâche |
|---|---|
| 8.1 | Essais techniques de bout en bout, par famille d'appareils, incluant coupure et retransmission |
| 8.2 | **Essais terrain de connectivité en Abitibi-Témiscamingue**, sur un échantillon représentatif de domiciles |
| 8.3 | Essais cliniques à blanc avec quelques usagers volontaires |
| 8.4 | Test de charge : cohorte cible avec marge ×5 |
| 8.5 | Test de reprise après sinistre |
| 8.6 | Recette formelle par l'Établissement |

> Le résultat de 8.2 devrait **conditionner les critères d'inclusion** des usagers, comme recommandé à
> l'Établissement. Un domicile sans couverture ni voie de rechange viable ne doit pas être recruté « pour
> voir » : cela produit des données manquantes, pas un résultat.

### Lot 9 — Formation et mise en service · M9 → M10,5

| # | Tâche |
|---|---|
| 9.1 | Formation des pilotes (2 j) et des super utilisateurs (1 j) — modèle de formation de formateurs |
| 9.2 | Formation des intervenants, du personnel administratif et technique |
| 9.3 | Environnement de formation à données fictives, disponible pour toute la durée du projet |
| 9.4 | Matériel en français : guides par rôle, aide-mémoire d'une page, capsules vidéo, guide illustré usager |
| 9.5 | **Décision de démarrage** sur les 9 critères *go/no-go* |
| 9.6 | Démarrage en Capitale-Nationale, puis Abitibi-Témiscamingue 4 à 6 semaines plus tard |
| 9.7 | Accompagnement rapproché des 4 premières semaines |

### Lot 10 — Montée en charge · M10,5 → M14

| # | Tâche |
|---|---|
| 10.1 | Vagues d'inscription successives jusqu'à la cohorte cible |
| 10.2 | **Révisions formelles des seuils à 4, 8 et 12 semaines**, sur le taux de faux positifs mesuré par règle |
| 10.3 | Ajustement des protocoles selon les données réelles, avec versionnage et simulation préalable |
| 10.4 | Élargissement progressif aux clientèles supplémentaires |
| 10.5 | Suivi hebdomadaire des indicateurs d'adhésion, de transmission et d'usage |
| 10.6 | Première extraction complète validée par l'équipe d'évaluation |

**La révision des seuils (10.2) est le point de bascule du projet.** Un projet de télésurveillance
meurt de la fatigue d'alerte dans ses six premières semaines, ou il tient.

### Lot 11 — Exploitation, clôture et réversibilité · M14 → M29

| # | Tâche |
|---|---|
| 11.1 | Exploitation, soutien, maintenance corrective et mises à jour pendant 12 à 14 mois |
| 11.2 | Extractions récurrentes vers l'équipe d'évaluation |
| 11.3 | Rapports trimestriels d'usage et de performance |
| 11.4 | Extraction finale et restitution intégrale en formats ouverts, dictionnaire compris |
| 11.5 | Arrêt progressif des protocoles, communication aux usagers |
| 11.6 | Récupération du parc, désinfection, effacement des données résidentes, attestation |
| 11.7 | Destruction sécurisée attestée des données, après confirmation écrite |
| 11.8 | Bilan technique et clinique, recommandations pour un éventuel déploiement élargi |

---

## 4. Chemin critique et dépendances

```mermaid
graph LR
    L0["Lot 0<br/>Socle"] --> L1["Lot 1<br/>Architecture<br/>+ protocoles"]
    L1 --> L2["Lot 2<br/>Domaine<br/>+ traçabilité"]
    L2 --> L3["Lot 3<br/>Interface"]
    L2 --> L4["Lot 4<br/>Appareils"]
    L2 --> L6["Lot 6<br/>Évaluation"]
    L3 --> L5["Lot 5<br/>Usager<br/>RI/RPA"]
    L4 --> L8["Lot 8<br/>Essais"]
    L5 --> L8
    L6 --> L8
    L7["Lot 7 · Sécurité et EFVP<br/>transverse M2 → M8"] --> L8
    PART["Partenaire matériel<br/>confirmé"] --> L4
    L8 --> L9["Lot 9<br/>Mise en service"]
    L9 --> L10["Lot 10<br/>Montée en charge"]
    L10 --> L11["Lot 11<br/>Exploitation<br/>+ clôture"]

    style L2 fill:#0b4f6c,color:#fff
    style L4 fill:#0b4f6c,color:#fff
    style PART fill:#a33,color:#fff
    style L8 fill:#0b4f6c,color:#fff
```

**Chemin critique** : Lot 0 → Lot 1 → Lot 2 → Lot 4 → Lot 8 → Lot 9.

**Trois dépendances externes** qui ne dépendent pas de l'équipe de développement :

| Dépendance | Détenteur | Échéance | Effet si manquée |
|---|---|---|---|
| Confirmation du partenaire matériel et logistique | Fournisseur | **avant M1** | Bloque le lot 4 — décalage direct du démarrage |
| Protocoles cliniques validés et signés | Établissements (pilotes cliniques) | M2 | Bloque le lot 2 |
| EFVP et homologation de sécurité | Établissement + fournisseur | M8 | Bloque la mise en service |

---

## 5. Critères de démarrage (*go/no-go*)

Repris du [document 5 de la réponse](reponse-avis/05-implantation-formation-soutien.md) — vérifiés à J5 :

1. Protocoles configurés, validés cliniquement, signés par le pilote de chaque établissement.
2. Essais de bout en bout réussis pour chaque famille d'appareils, retransmission après coupure incluse.
3. Essais terrain de connectivité réalisés en Abitibi-Témiscamingue sur un échantillon représentatif.
4. Rôles, équipes et droits configurés ; intervenants formés.
5. Trajectoire d'escalade clinique documentée et validée, conduite hors plage de service comprise.
6. Parc initial livré, appareils préconfigurés, réserve constituée (10 à 15 % du parc actif).
7. Extraction des données d'évaluation testée et **validée par l'équipe d'évaluation**.
8. EFVP et évaluation de sécurité complétées, mesures correctrices appliquées.
9. Procédure de repli documentée et communiquée en cas d'indisponibilité de la plateforme.

Aucun de ces critères n'est négociable contre une date. Un pilote démarré sans le critère 7 produit
14 mois de données inexploitables.

---

## 6. Équipe

| Rôle | M0–M2 | M2–M9 | M9–M14 | M14–M29 |
|---|:-:|:-:|:-:|:-:|
| Architecte de solution et logiciel | 1 | 0,5 | 0,3 | 0,2 |
| Développeur serveur (domaine, ingestion, API) | 1 | 2 | 1 | 0,5 |
| Développeur frontal Angular | — | 2 | 1 | 0,5 |
| Développeur mobile | — | 1 | 0,3 | 0,2 |
| Analyste fonctionnel et configuration | 1 | 1 | 1 | 0,5 |
| Sécurité et protection des renseignements | 0,3 | 0,5 | 0,2 | 0,2 |
| Formation et soutien | — | 0,3 | 1 | 0,8 |
| Direction de projet | 0,5 | 0,5 | 0,5 | 0,3 |

**Attendu des établissements** : un **pilote clinique nommé et libéré par établissement** — la
ressource dont l'absence fait échouer le projet —, des champions cliniques pour le recrutement, une
contrepartie de direction de projet, le responsable de la protection des renseignements pour l'EFVP, et
l'équipe d'évaluation coordonnée par SQ Nord-de-l'Île-de-Montréal.

---

## 7. Indicateurs de pilotage

| Indicateur | Cible | Fréquence |
|---|---|---|
| Couverture de tests du domaine | 100 % lignes et branches | À chaque livraison |
| Indice de survie aux mutations (domaine) | ≥ 90 % | Hebdomadaire |
| Violations des tests d'architecture | 0 | À chaque livraison |
| Violations d'accessibilité (axe-core) | 0 | À chaque livraison |
| Vulnérabilités critiques ouvertes | 0 | Quotidienne |
| **Taux de transmissions complètes** | ≥ 80 % à M12, par famille d'appareils | Hebdomadaire (exploitation) |
| **Taux de faux positifs par règle** | ≤ 30 % après calibrage | Hebdomadaire (exploitation) |
| Délai médian de prise en charge d'une alerte | < 4 h en plage de service | Hebdomadaire |
| Intervenants actifs / intervenants formés | ≥ 70 % | Mensuelle |
| Usagers ayant maintenu leur suivi à 6 mois | ≥ 70 % | Mensuelle |

Les cinq derniers sont autant des **résultats d'évaluation** que des indicateurs de projet : ils
alimentent directement l'analyse conduite par l'Établissement.

---

## 8. Risques propres à la mise en œuvre

| Risque | Effet | Atténuation | Détection |
|---|---|---|---|
| Le socle `angular-tra` s'avère plus lourd à remettre en état que prévu (workspace incomplet, dépendances internes absentes) | +1 à 2 mois | Lot 0 exécuté **en préparation interne**, avant l'engagement contractuel | M0,5 |
| Partenaire matériel non confirmé à M1 | Bloque le lot 4 | Deux partenaires pressentis ; conception indépendante du fabricant (AD-08) | M1 |
| Protocoles cliniques non tranchés à M2 | Bloque le lot 2 | Démarrer sur deux clientèles ; escalade au comité de projet | M2 |
| Le moteur de règles déclaratif se révèle insuffisamment expressif | Retour à des règles codées, perte de D6 | Valider les 10 règles les plus complexes contre le schéma **dès le lot 1** | M2 |
| EFVP et homologation tardives | Reporte la mise en service | Lot 7 démarré à M2 | M6 |
| Fatigue d'alerte au démarrage | Abandon par les intervenants | Seuils prudents, mesure du taux de faux positifs, révisions à 4, 8 et 12 semaines | M11 |
| Recrutement lent | Cohorte insuffisante | Compteurs temps réel dès J6 ; alerte au comité si l'écart dépasse 20 % du plan | M11 |
| Couverture cellulaire insuffisante en Abitibi-Témiscamingue | Mesures perdues | Essais terrain préalables conditionnant les critères d'inclusion | M9 |

---

## 9. Ce qui peut être entrepris dès maintenant

Sans attendre l'issue de l'appel d'intérêt, et à faible coût :

| # | Action | Valeur |
|---|---|---|
| 1 | **Exécuter le lot 0** — remettre le workspace `angular-tra` en état de compiler et de se tester | Lève le principal inconnu technique et fiabilise l'estimation |
| 2 | **Confirmer le partenaire matériel et logistique** | Débloque les sections 3 et 9 du dossier de réponse ; dépendance externe la plus contraignante |
| 3 | **Prototyper le schéma déclaratif de protocole** (AD-07) et le valider contre 10 règles cliniques réelles | Vérifie la décision d'architecture la plus risquée avant tout engagement |
| 4 | **Prototyper le calendrier de mesures attendues** (AD-04) | Démontre concrètement la réponse à la question 5 lors d'une éventuelle rencontre |
| 5 | **Nommer le fournisseur infonuagique** et rassembler ses certifications | Complète le document 6 de la réponse |
| 6 | Préparer une **démonstration de 20 minutes** — tableau de bord, alerte, traçabilité | L'Établissement peut solliciter une démonstration (§23 de l'avis) ; c'est le gain à court terme le plus probable de cette démarche |
