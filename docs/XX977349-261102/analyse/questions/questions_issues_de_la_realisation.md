# Questions issues de la réalisation — AO XX977349-261102

> Créé le 2026-11-18, **révisé le 2026-11-18 à la réception du Devis**. Ces questions sont nées
> **en réalisant** la solution. Chaque fois, un choix provisoire a été fait pour avancer — **prudent
> par défaut** — et reste réversible : la réponse de l'organisme le confirme ou le remplace.
>
> **Sources.** Chaque question est rattachée aux **documents officiels de l'appel d'offres** :
> le *Contrat*, la *Régie*, le *Formulaire de soumission* et le **Devis**
> ([`Devis, conformité et bordereau de prix.md`](../../Devis,%20conformit%C3%A9%20et%20bordereau%20de%20prix.md),
> converti du classeur qui fait foi). Les critères du Devis sont cités par leur numéro de grille :
> **1.1 à 12.2** = conformité fonctionnelle, **13.1 à 23.12** = conformité TI. Rappel du Devis
> (onglet « Instructions ») : **tous les critères de conformité sont obligatoires** — une soumission
> qui ne les rencontre pas tous est **rejetée automatiquement** — et l'implantation complète est
> attendue **au plus tard le 31 mars 2027**.
>
> **Statut de chaque question après lecture du Devis** : **Ouverte** (à poser) · **Reformulée**
> (le Devis tranche une partie, il reste une précision à demander) · **Répondue** (le Devis tranche;
> conservée pour mémoire avec la réponse) · **Interne** (devient une décision de l'équipe).
>
> Elles complètent, sans les répéter, [questions.md](questions.md),
> [questions_metier_complementaires.md](questions_metier_complementaires.md) et
> [questions_metier_essentielles.md](questions_metier_essentielles.md) (renvois par numéro QM-…).
> *Prio* : **P0** avant le dépôt (une question n'est plus considérée à 5 jours ouvrables ou moins de
> la clôture, Régie 1.04.01), **P1** avant la conception détaillée, **P2** avant la réalisation de la
> fonction.

> **2026-11-30 — Addenda no 1.** Plusieurs questions sont tranchées : voir [reponses_addenda_1.md](reponses_addenda_1.md).
>
> **2026-12-04 — Addenda no 2.** QR-19, QR-27, QR-28, QR-30 et QR-32 sont tranchées en tout ou en partie : voir
> [reponses_addenda_2.md](reponses_addenda_2.md).

## Synthèse

| # | Question (courte) | Source officielle | Statut | Prio |
|---|---|---|---|---|
| QR-01 | La télésurveillance (alertes, objets connectés) fait-elle partie du périmètre, et ses règles sont-elles communes ou propres à chaque établissement? | Devis 16.18 (seule mention des objets connectés); Contrat 0.01.11, annexe A | **Répondue (ADD1 Q14 : hors périmètre)** | **P0** |
| QR-02 | Les rôles se gèrent-ils dans la Solution ou viennent-ils du service institutionnel d'identités? | Devis 18.1, 18.8, 1.2; Contrat 10.23.03 d) i) | Reformulée | P1 |
| QR-03 | Valider les valeurs par défaut des listes administrées | Devis 1.2; Contrat 10.23.03 d) i) | Ouverte | P1 |
| QR-04 | Confirmer les listes laissées au logiciel (non administrables) | **Devis 1.2** | Ouverte | **P0** |
| QR-05 | Les catégories d'intervenants du bordereau doivent-elles structurer les professions? | Devis bordereaux (items 5 à 10), 4.1, 4.9 | Reformulée | P1 |
| QR-06 | Quels territoires et unités administratives paramétrer, et l'accès est-il limité par territoire? | Devis 1.3, 4.9, 5.9, 5.10, 12.1, mise en contexte; Contrat 10.23.03 | Reformulée | **P0** |
| QR-07 | Qui consulte les rapports et l'utilisation de la plateforme? | Devis 11.1, 11.2; Contrat 10.23.03 d) i) | Ouverte | P1 |
| QR-08 | Que peut lire un proche consenti d'une synthèse clinique? | Devis 21.8, 16.18; Contrat 10.26.04 e) | Ouverte | P1 |
| QR-09 | Une équipe doit-elle répondre aux questionnaires pour l'usager et voir son espace? | Contrat 10.23.03 d) i) | Ouverte | P2 |
| QR-10 à QR-12 | Fonctions « non acquises » (onglets mobiles, « Mon compte », liens vers la fiche) | Devis bordereaux (licences, pas de modules) | **Interne** | — |
| QR-13 | Quel est le « numéro de dossier » à rechercher, et quels identifiants sources conserver? | Devis 3.1, 3.3, 19.7, 19.9 | Reformulée | P1 |
| QR-14 | Le jour affiché est-il celui de l'établissement ou du poste de travail? | Devis mise en contexte (deux établissements au Québec) | **Répondue** | — |
| QR-15 | Délais cibles et échéances des demandes, services et plans | Devis 2.1, 2.2, 2.3, 2.5, 5.6, 5.11, 7.2, 7.3 | **Répondue en partie (ADD1 Q16, Q17 : paramétrables par établissement)** | P1 |
| QR-16 | L'historique incomplet des tâches antérieures est-il acceptable? | Devis 3.4, 4.11; Contrat 10.12.01 | Ouverte | P2 |
| QR-17 | Un mécanisme de décision par règles fixes exige-t-il l'autorisation écrite de l'IA? | **Devis 21.1**, 21.2, 21.6, 21.8; Contrat 10.26 | Reformulée | **P0** |
| QR-18 | Une autorisation d'IA vaut-elle pour tous les usages ou par finalité? | Devis 21.6, 21.7; Contrat 10.26.02 a), 10.26.03, 10.26.04 a) | Ouverte | P1 |
| QR-19 | Chiffrement au repos et clés : service de clés, séquestre, conservation des sauvegardes | **Devis 16.8, 16.10**, 17.4, 22.4; Contrat 10.23.06, annexe A | Reformulée — **preuve attendue répondue (ADD2 Q16 : chiffrement effectif au repos et en transit, SOC seul insuffisant)**; clés et séquestre toujours ouverts | **P0** |
| QR-20 | Qui signe l'attestation de destruction, et quelle case cocher? | Devis 22.4; Contrat 10.23.06 b) iv), annexe C | Ouverte | P1 |
| QR-21 | Une destruction ciblée doit-elle fermer les comptes des proches? | Contrat 10.23.06 a) | Ouverte | P2 |
| QR-22 | Où héberger le compte de l'exploitant de la plateforme? | **Devis 18.3, 18.10**; Contrat 10.23.04 | **Répondue** | — |
| QR-23 | Le délai de constat d'un appel manqué (≤ 1 min) convient-il? | Devis 5.8 | Ouverte | P2 |
| QR-24 | Spécifications et accès d'essai pour I-CLSC, l'index patient maître et le DCI/DPE | **Devis 19.1 à 19.14**, 2.6, 3.1, 5.4 | Reformulée — **en partie répondue (ADD1 Q6, Q7, Q9 : Mirth, HL7 v2.x, IPO/IPL, IPMR)**; spécifications et accès d'essai toujours attendus | **P0** |
| QR-25 | Une version anglaise de l'interface est-elle attendue? | **Devis 1.1**; Contrat 10.03 a) | **Répondue** | — |
| QR-26 | Quels rapports et indicateurs, et sous quelle forme? | Devis 11.1 à 11.4, 5.9, 2.3 | **Répondue en partie (ADD1 Q33 : cibles de Santé Québec, Répertoire des indicateurs)** | P1 |
| QR-27 | La conformité est-elle jugée au dépôt ou à l'implantation du 31 mars 2027? | Devis, onglet Instructions; Régie 1.06.19 | **Répondue en partie (ADD2 Q2, Q17 : échéancier détaillé par lot, mise en production complète au 31 mars 2027 pour les deux lots, sans report)** | **P0** |
| QR-28 | La certification TGV doit-elle être détenue au dépôt? | Devis 16.1; Contrat 10.26.01, 10.27 | **Répondue (ADD1 Q5; précisée par ADD2 Q19 : annexe 7.00 au dépôt, certification obligatoire à l'adjudication)** | **P0** |
| QR-29 | Quel service institutionnel d'identités (produit, protocole, provisionnement)? | Devis 18.1, 18.4, 18.7, 18.12 | Ouverte — **moment de la fédération répondu (ADD1 Q11 : à l'implantation)**; produit et protocole toujours attendus | **P0** |
| QR-30 | Que recouvre la cote Pb-E-M et quelle qualification d'hébergeur est exigée? | Devis 20.3, 20.4; Contrat 10.23.04 | Ouverte — **adresse d'hébergement répondue (ADD2 Q1 : région ou zone admise)** | **P0** |
| QR-31 | Une passerelle d'interface hébergée chez le fournisseur, reliée par VPN, satisfait-elle 13.4 et 13.5? | Devis 13.4, 13.5 | Ouverte | P1 |
| QR-32 | Quel préavis de maintenance s'applique : 20/30 jours ouvrables (14.8) ou 7 jours civils (17.1)? | Devis 14.8, 17.1 | Ouverte — **déploiement des versions en partie répondu (ADD2 Q26 : connaissance et validation préalables, correctifs urgents à part)** | P1 |
| QR-33 | Autres précisions relevées par les grilles (plans, signature, routes, hors ligne, partenaires, facturation, archivage, rapports…) | Voir le document des exigences du Devis | Ouverte | P1 |
| Q-13.1 à Q-23.4 | Points « à fixer » des livrables documentaires de la partie B : préavis, destinataires, canaux, licences, volumes, données sources (§ I) | Devis 13 à 23 | Ouverte | P0 / P1 |
| QE-01 à QE-12 | Décisions internes (qualité, sécurité, ergonomie) | — | Interne | — |

---

## A. Paramétrage par l'établissement (Devis 1.2, 1.3, 12.1)

Le Devis exige que « les libellés, listes de valeurs, règles, formulaires et paramètres locaux
peuvent être configurés par des administrateurs autorisés du FOURNISSEUR ou de l'ÉTABLISSEMENT
**sans développement du FOURNISSEUR** » (1.2), avec des « paramètres distincts selon les territoires
ou unités administratives » (1.3), et l'intégration progressive de « professions, catégories
d'intervenants, programmes et territoires, au moyen de paramètres configurables » (12.1).
La Solution sert deux établissements distincts — Santé Québec Gaspésie (lot 1) et Santé Québec
Bas-Saint-Laurent (lot 2) — dont les lots sont adjugés séparément (Devis, bordereaux; Contrat
annexe A).

### QR-01 — Télésurveillance : dans le périmètre? règles communes ou propres?

| | |
|---|---|
| **Question** | (1) La **télésurveillance** (mesures à domicile, objets connectés, règles d'alerte et file d'alertes) fait-elle partie du périmètre attendu? Le Devis ne la décrit pas; seul le critère 16.18 mentionne le consentement aux « objets connectés ». (2) Si oui, les règles d'alerte (seuils par condition, niveaux de gravité, délais de prise en charge) sont-elles communes aux deux établissements ou propres à chacun? |
| **Source officielle** | Devis 16.18; Devis 1.2 (règles configurables sans développement); mise en contexte (solution unique pour la région, lots distincts). Recoupe **QM-28** et **QM-04**. |
| **Besoin du client** | Savoir si cette fonction doit être offerte, chiffrée et démontrée, et à quel niveau ses règles cliniques se décident. |
| **Constat** | La Solution dispose d'une télésurveillance complète; ses règles d'alerte sont communes aux établissements, et les niveaux de gravité restent dans le code tant qu'une règle commune ne peut désigner la valeur d'un établissement. |
| **Choix provisoire** | Fonction conservée, règles communes. |
| **Statut / Prio** | Reformulée · **P0** (périmètre et prix) |

### QR-02 — Rôles : dans la Solution ou depuis le service d'identités?

| | |
|---|---|
| **Question** | Les droits doivent pouvoir être attribués « en fonction de rôles, groupes ou attributs appropriés au modèle de gestion des accès de l'ORGANISME PUBLIC » (18.8), l'authentification passant par son « service institutionnel de gestion des identités » (18.1). Les rôles seront-ils **attribués dans la Solution** par ses administrateurs, ou **transmis par le service d'identités** (groupes, attributs)? Dans le premier cas, les rôles livrés au départ doivent-ils être modifiables ou retirables par l'établissement? |
| **Source officielle** | Devis 18.1, 18.2 (minimisation des attributs transmis), 18.8 (moindre privilège, séparation des tâches), 1.2; Contrat 10.23.03 d) i). Recoupe **QM-32**, **QM-33** et **QM-38**. |
| **Constat** | La Solution compose déjà des rôles à partir de permissions, limités à l'établissement ou à des équipes, et attribués dans la Solution; la fédération d'identités existe. |
| **Choix provisoire** | Rôles attribués dans la Solution; rôles de départ fixes, rôles composés librement. |
| **Statut / Prio** | Reformulée · P1 |

### QR-03 — Valeurs par défaut des listes administrées

| | |
|---|---|
| **Question** | Valider le comportement d'une valeur **ajoutée par l'établissement sans réglage particulier**. Le choix le plus prudent a été retenu partout : nature d'appel réservée à l'équipe; niveau d'urgence exigeant une suite; criticité d'allergie au rang le plus bas, réaction exigée seulement si précisé; source de médication sans prescripteur; motif de fermeture d'alerte ne comptant pas comme faux positif; type de bénéficiaire présenté comme « proche aidant »; profession générique seulement si indiqué. |
| **Source officielle** | Devis 1.2 (listes de valeurs et règles configurables); Contrat 10.23.03 d) i). |
| **Besoin du client** | Qu'un ajout fait sans réflexion n'ouvre aucun accès, ne fausse aucun indicateur et ne laisse aucun constat clinique sans suite. |
| **Statut / Prio** | Ouverte · P1 (direction clinique; responsable de la protection des renseignements pour le type de bénéficiaire) |

### QR-04 — Listes laissées au logiciel : conformes au critère 1.2?

| | |
|---|---|
| **Question** | Le critère 1.2 exige que les « listes de valeurs » soient configurables **sans développement du fournisseur**. Quelques listes restent définies par le logiciel parce que chacune de leurs valeurs est **posée ou traitée par le code** : canal de communication (chaque canal correspond à un moyen d'envoi), titre d'un correspondant (calculé), origine d'une tâche et source d'une fiche (enregistrées automatiquement), famille d'appareil (chaque famille a son décodeur), séries de questions (gabarits de contenu), niveau de préoccupation (résultat de l'aide à l'interprétation). L'organisme considère-t-il ces listes **techniques** comme hors du champ de 1.2? Le libellé affiché de chacune peut-il, à défaut, être rendu configurable sans ouvrir l'ajout de valeurs? |
| **Source officielle** | **Devis 1.2** (critère obligatoire); Contrat 10.17 (mises à jour). |
| **Besoin du client** | Paramétrer tout ce qui relève de sa pratique sans attendre une livraison, sans pouvoir créer de valeur que le logiciel ne saurait traiter. |
| **Statut / Prio** | Ouverte · **P0** (risque de non-conformité au critère 1.2) |

### QR-05 — Professions et catégories d'intervenants

| | |
|---|---|
| **Question** | Les bordereaux facturent des licences par **catégorie d'utilisateurs** : soins infirmiers (inf. et inf. aux.), soins d'assistance (ASSS), social (TS, TTS, TES, ARH, autres), administrative, réadaptation (ergothérapeute, kinésiologue, physiothérapeute…), pilote et co-pilote (items 5 à 10). Les **professions** paramétrées dans la Solution doivent-elles être rattachées à ces catégories (pour le décompte des licences et pour configurer formulaires et accès « selon la profession », 4.1 et 4.9)? La propriété « soignante » actuellement prévue sur une profession devient-elle inutile? |
| **Source officielle** | Devis, bordereaux lots 1 et 2 (items 5 à 10); Devis 4.1, 4.9, 12.1. |
| **Statut / Prio** | Reformulée · P1 |

### QR-06 — Territoires, unités administratives et limitation de l'accès

| | |
|---|---|
| **Question** | Le Devis fait du **territoire** une dimension de paramétrage (1.3), de formulaires (4.9), de charge de travail (5.9) et de charges de cas (5.10). La mise en contexte décrit les **réseaux locaux de services** : Gaspésie, 4 RLS et 5 équipes SAD; Bas-Saint-Laurent, 8 RLS. (1) Les territoires à paramétrer sont-ils ces RLS, et quelles **unités administratives** s'y ajoutent (CLSC, équipes, ports d'attache)? (2) L'**accès** d'un intervenant au dossier doit-il être limité à son territoire (en plus de son équipe), ou le territoire ne sert-il qu'au paramétrage et à la planification? (3) La « relation de soins » doit-elle limiter l'accès? |
| **Source officielle** | Devis 1.3, 4.9, 5.9, 5.10, 8.1, 12.1, 18.8 (moindre privilège); mise en contexte; Contrat 10.23.03 a), c), d) i). Recoupe **QM-09** (intervenant pivot). |
| **Constat** | La limitation par **équipe** est réalisée sur tout le dossier; la Solution n'a ni territoire ni unité administrative. |
| **Statut / Prio** | Reformulée · **P0** (structure de données et de paramétrage) |

---

## B. Accès aux renseignements (Contrat 10.23.03; Devis 18.8)

### QR-07 — Rapports et utilisation de la plateforme

| | |
|---|---|
| **Question** | (1) Quels profils consultent les **rapports** et leur détail (11.2 : « les utilisateurs autorisés peuvent filtrer, trier, enregistrer des vues et accéder au détail soutenant un indicateur »)? Les intervenants y ont-ils accès, ou seulement la gestion et le pilotage? (2) L'écran d'**utilisation de la Solution** (volumes d'utilisation, appels, licences) relève-t-il des mêmes profils? |
| **Source officielle** | Devis 11.1, 11.2, 13.8 (rapport opérationnel); Contrat 10.23.03 d) i). |
| **Choix provisoire** | Rapports réservés au pilotage et à l'extraction; écran d'utilisation dans le socle. |
| **Statut / Prio** | Ouverte · P1 |

### QR-08 — Ce qu'un proche consenti peut lire d'une synthèse

| | |
|---|---|
| **Question** | Un proche aidant consenti doit-il lire la **synthèse clinique complète** produite par l'aide à l'interprétation, ou seulement l'**extrait relu et validé** destiné à l'usager? Et une personne à qui un administrateur confie une permission professionnelle doit-elle être traitée comme une professionnelle? |
| **Source officielle** | Devis 21.8 (l'intervention de l'IA identifiable, « supervision humaine »), 16.18 (consentements et leurs finalités); Contrat 10.26.04 e), 10.23.03 a) et d) i). |
| **Choix provisoire** | Extrait validé seulement; toute personne est traitée selon les permissions qu'elle porte. |
| **Statut / Prio** | Ouverte · P1 (responsable de la protection des renseignements; direction clinique) |

### QR-09 — Questionnaires remplis pour l'usager, espace usager vu par l'équipe

| | |
|---|---|
| **Question** | Un membre d'une équipe doit-il pouvoir **répondre à un questionnaire à la place de l'usager** (p. ex. lors d'un appel) et **voir l'espace de l'usager** tel que celui-ci le voit? |
| **Source officielle** | Devis 4.1 (documentation selon le rôle et le champ d'exercice); Contrat 10.23.03 d) i). |
| **Choix provisoire** | Fermé aux rôles limités à une équipe; ouvert aux rôles livrés au départ. |
| **Statut / Prio** | Ouverte · P2 |

### QR-10 à QR-12 — Fonctions « non acquises » → décision interne

Le Devis demande une **solution unique** couvrant tout le continuum (mise en contexte) et les
bordereaux facturent des **licences par catégorie d'utilisateurs ou par usager**, pas des modules
optionnels. La question de l'affichage d'une fonction « non acquise » par un établissement ne se pose
donc pas au client : elle devient une décision interne de cohérence (voir QE-10).

---

## C. Identifiants, délais et suivi

### QR-13 — Numéro de dossier et identifiants sources

| | |
|---|---|
| **Question** | La recherche doit couvrir le « **numéro de dossier** » et l'« identifiant source » (3.3), et le dossier usager est créé ou rapproché « à partir de l'index patient maître et des identifiants I-CLSC » (3.1, 19.9). (1) Le numéro de dossier est-il celui de l'index patient **local** de chaque établissement, celui d'I-CLSC, ou un numéro propre à la Solution? (2) Quels identifiants sources la Solution doit-elle conserver (index maître, index locaux, I-CLSC, DCI)? Aucune numérotation propre n'étant demandée, la Solution ne génère-t-elle aucun numéro? |
| **Source officielle** | Devis 3.1, 3.3, 19.7 (conserver les identifiants des systèmes sources, prévenir les doublons, fusion et annulation de fusion), 19.9. |
| **Statut / Prio** | Reformulée · P1 (la numérotation propre initialement envisagée n'est pas demandée) |

### QR-14 — Jour affiché → répondue

Les deux établissements sont au Québec (mise en contexte) : le jour de l'établissement et celui du
poste de travail coïncident en pratique. **Réponse retenue** : jour de l'établissement côté serveur,
jour du poste à l'écran, sans autre précision à demander.

### QR-15 — Délais cibles et échéances

| | |
|---|---|
| **Question** | Le Devis définit les **états** attendus : demande priorisée, assignée, réassignée, suspendue, refusée, fermée, rouverte « avec motif » (2.2); file des demandes nouvelles, urgentes, incomplètes, assignées, en attente et **échues** (2.1); services réalisés, partiellement réalisés, non réalisés, refusés, annulés, reportés, remplacés, avec justification « selon des règles configurables » (7.2, 7.3). Il reste à connaître : (1) les **délais cibles** par priorité qui rendent une demande « échue » (cadre MSSS ou établissement?); (2) les **niveaux de priorité** en vigueur; (3) les échéances de **révision des plans** (4.2, 4.11). |
| **Source officielle** | Devis 2.1, 2.2, 2.3, 2.5, 4.2, 4.11, 5.6, 5.11, 7.2, 7.3. Recoupe **QM-04** et **QM-06**. |
| **Constat** | Le moteur de cycles de vie configurables (états, transitions par permission, motif exigé, historique) existe et s'applique aux tâches; il sera appliqué aux demandes, services et plans. |
| **Statut / Prio** | Reformulée · P1 |

### QR-16 — Historique incomplet des tâches antérieures

| | |
|---|---|
| **Question** | Les tâches créées avant la conservation de l'historique n'ont que leur ligne d'ouverture; le reste n'a jamais été conservé. Est-ce acceptable avec la mention « historique partiel », puisque le Devis exige l'historique des modifications au dossier (3.4)? Un motif de passage limité à 512 caractères suffit-il? |
| **Source officielle** | Devis 3.4, 4.7, 4.11; Contrat 10.12.01. |
| **Statut / Prio** | Ouverte · P2 (ne concerne que des données de démonstration si aucune donnée réelle n'a été versée) |

---

## D. Intelligence artificielle (Devis 21; Contrat 10.26)

### QR-17 — Un mécanisme de décision par règles fixes exige-t-il l'autorisation de l'IA?

| | |
|---|---|
| **Question** | Le Devis exige de **déclarer** toute fonctionnalité utilisant « intelligence artificielle; apprentissage automatique; intelligence artificielle générative; modèle fondamental; service IA d'un tiers; **mécanisme de décision automatisée** » (21.1), avec sa finalité, ses données, ses résultats, ses limites (21.2). L'aide à l'interprétation peut rédiger par **règles fixes** (comparaison aux seuils publiés, table d'associations connues) ou par **modèle de langage**. Les deux seront déclarées. La question restante : la rédaction par règles fixes, déclarée comme mécanisme de décision automatisée, exige-t-elle aussi l'**autorisation écrite préalable** du Contrat 10.26 et la **désactivation** prévue au 21.6, comme la rédaction par modèle de langage? |
| **Source officielle** | **Devis 21.1**, 21.2, 21.6, 21.8; Contrat 10.26.02 a), 10.26.04 c) et e). Le titre de Contrat 10.26.01 (« Autorisation préalable requise ») porte un texte sur la certification TGV, à faire confirmer. Recoupe **questions.md, § 11**. |
| **Choix provisoire** | Règles fixes déclarées au registre des usages, utilisables sans autorisation; modèle de langage refusé sans autorisation écrite. Les deux restent désactivables par l'établissement. |
| **Statut / Prio** | Reformulée · **P0** |

### QR-18 — Portée d'une autorisation d'IA

| | |
|---|---|
| **Question** | Une autorisation vaut-elle pour **tous** les usages de l'IA (assistant de l'usager, rédaction des lectures cliniques), ou chaque usage exige-t-il une autorisation dont la **finalité** le couvre, avec son évaluation des facteurs relatifs à la vie privée (21.7)? |
| **Source officielle** | Devis 21.6, 21.7; Contrat 10.26.02 a), 10.26.03, 10.26.04 a). |
| **Choix provisoire** | Une autorisation en vigueur couvre tous les usages qui y sont soumis. |
| **Statut / Prio** | Ouverte · P1 |

---

## E. Sécurité des données et destruction (Devis 16, 17, 22; Contrat 10.23.06)

### QR-19 — Chiffrement au repos et cycle de vie des clés

| | |
|---|---|
| **Question** | Le Devis rend **obligatoires** le chiffrement au repos « par défaut, incluant les bases de données, fichiers, sauvegardes, journaux et supports temporaires » (16.8) et un cycle de vie documenté des clés « incluant génération, stockage, accès, rotation, révocation, sauvegarde et destruction » (16.10). Nous proposons des clés **propres à chaque établissement**, dont la destruction rend aussi irrécupérables ses copies dans les sauvegardes (Contrat, annexe 10.23.06 A). Il nous faut : (1) le **service de gestion des clés** accepté (hébergé au Canada, 20.3) et la politique de **séquestre**; (2) la **durée de conservation des sauvegardes** (17.4), qui fixe le délai au-delà duquel aucune copie ne subsiste après la suppression du 22.4; (3) si le chiffrement doit être **applicatif** (champ par champ) ou si un chiffrement du stockage et des sauvegardes par l'hébergeur suffit pour 16.8. |
| **Source officielle** | **Devis 16.8, 16.10**, 17.4, 20.3, 22.4; Contrat 10.23.06 b) ii), annexe 10.23.06 A (« les clés de chiffrement et de déchiffrement associées aux données doivent être remplacées et détruites de manière sécurisée »), 10.23.04. Recoupe **questions.md** (clés, conservation et région des sauvegardes). |
| **Constat** | La destruction logique est réalisée (effacement vérifié, journal d'effacement, attestation véridique, sessions coupées). **Depuis le 2026-11-22 (lot TI 3, ADR-0060)** : clé maîtresse par établissement, chiffrement en enveloppe, rotation et effacement cryptographique réalisés contre Azure Key Vault, **éprouvés sur l'émulateur Lowkey Vault** (bac à sable); politique de gestion des clés rédigée (document 18). Il reste à confirmer le service, la région, le séquestre et la rétention pour l'essayer contre le coffre réel. |
| **Statut / Prio** | Reformulée · **P0** (critère obligatoire; coût d'infrastructure) |

### QR-20 — Signature et forme de l'attestation

| | |
|---|---|
| **Question** | Qui, chez le fournisseur, est la « personne autorisée désignée » pour signer l'attestation, et sous quelle forme? Pour des renseignements informatiques hébergés en infonuagique, la case « destruction logique et effacement physique en utilisant un logiciel de réécriture » de l'annexe C est-elle attendue, alors que la réécriture des supports physiques relève de l'hébergeur? Le Devis ajoute que la suppression suit la confirmation de récupération des données par l'organisme (22.4). |
| **Source officielle** | Devis 22.4; Contrat 10.23.06 b) iv), annexes 10.23.06 A et C. |
| **Statut / Prio** | Ouverte · P1 |

### QR-21 — Comptes des proches lors d'une destruction en cours de contrat

| | |
|---|---|
| **Question** | Lors d'une destruction ciblée d'un usager, ses proches et le personnel de son milieu de vie gardent leur compte (ils peuvent accompagner d'autres usagers); seul leur accès à cet usager disparaît avec ses données. Faut-il fermer leurs comptes s'ils n'accompagnaient que lui? |
| **Source officielle** | Contrat 10.23.06 a); Devis 18.7 (désactivation des identités). |
| **Statut / Prio** | Ouverte · P2 |

### QR-22 — Compte de l'exploitant → répondue

Le Devis limite les comptes privilégiés ou locaux « aux besoins techniques ou de continuité
expressément autorisés », protégés, journalisés et revus (18.3), et réserve des « comptes d'accès
urgent distincts » (18.10). **Réponse retenue** : le compte de l'exploitant est un compte privilégié
distinct, hors des établissements clients, avec second facteur (18.5) et revue périodique.

---

## F. Interfaces, communications et indicateurs

### QR-23 — Constat d'un appel manqué

| | |
|---|---|
| **Question** | Les appels et téléconsultations sont planifiés et suivis dans l'agenda (5.8). Un appel resté sans réponse est constaté par le serveur au plus **une minute** après l'expiration du délai de réponse. Ce délai convient-il? |
| **Source officielle** | Devis 5.8. Recoupe **QM-36**. |
| **Statut / Prio** | Ouverte · P2 |

### QR-24 — Interfaces avec I-CLSC, l'index patient maître et le DCI/DPE

| | |
|---|---|
| **Question** | Le Devis exige des interfaces documentées « fondées sur les standards requis, notamment **HL7 v2.3** ou supérieur et transfert sécurisé de fichiers » (19.3), avec **I-CLSC** maintenu comme système source des redditions (19.8, 2.6), l'**index patient maître** et les index locaux (19.9, 3.1) et le **DCI/DPE** (19.10), ainsi que la réception des changements de situation (hospitalisation, admission, décès, retour à domicile — 5.4). Pour chacun des deux établissements, il nous faut : (1) le **produit et la version** de chaque système (I-CLSC, index patient, DCI/DPE, moteur d'interface); (2) les **spécifications** (segments HL7, événements, tables de correspondance) et un **environnement d'essai**; (3) qui réalise la **partie établissement** des interfaces et à quel coût récurrent (19.11); (4) le calendrier compatible avec l'implantation complète au 31 mars 2027. |
| **Source officielle** | **Devis 19.1 à 19.14**, 2.6, 3.1, 5.4, 13.5 (composante locale d'interconnexion autorisée). Recoupe **questions.md** (interopérabilité). |
| **Constat** | Aucune interface HL7, I-CLSC, index patient ni DCI n'existe encore. Les données de la Solution désignent déjà chaque valeur de liste par un identifiant stable et un code externe. |
| **Statut / Prio** | Reformulée · **P0** (charge et calendrier d'intégration) |

### QR-25 — Version anglaise → répondue

Le Devis exige que « la SOLUTION et toute la documentation destinée aux utilisateurs sont offertes en
**français** » (1.1), comme le Contrat 10.03 a). Aucune version anglaise n'est demandée. **Réponse
retenue** : interface en français; les libellés anglais facultatifs des listes restent permis.

### QR-26 — Rapports et indicateurs

| | |
|---|---|
| **Question** | Le Devis demande l'extraction de rapports (11.1), des vues enregistrables avec accès au détail (11.2), un dictionnaire de données permettant à l'établissement de créer **lui-même** ses rapports et tableaux de bord (11.3), un dictionnaire configurable des interventions et services harmonisé avec ses nomenclatures (11.4), la charge de travail par période, territoire, type d'activité et heures directes (5.9) et les délais de la demande à la prise en charge (2.3). (1) Quels **indicateurs** sont attendus à la livraison (liste, définitions)? (2) Quel **outil** l'établissement utilise-t-il pour son exploitation autonome des données (Power BI, entrepôt, extraction CSV)? (3) Quelles **nomenclatures** d'interventions (I-CLSC, MSSS) servent de référence au dictionnaire? |
| **Source officielle** | Devis 2.3, 5.9, 11.1 à 11.4. Recoupe **QM-27**. |
| **Statut / Prio** | Reformulée · P1 |

---

## G. Questions soulevées par l'évaluation des grilles du Devis

L'évaluation critère par critère des 181 exigences
([10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md)) a relevé des ambiguïtés du texte.
Les plus déterminantes sont détaillées ci-dessous; les autres sont listées, avec leur critère et leur
impact, dans les sections « Points ambigus » des parties A et B de ce document (QR-33).

### QR-27 — Conformité jugée au dépôt ou à l'implantation?

| | |
|---|---|
| **Question** | La grille demande « oui ou non » par critère, avec preuve et souvent une **démonstration**. La réponse « oui » doit-elle décrire une fonction **existante et démontrable au dépôt**, ou un **engagement de réalisation** compris dans le plan d'implantation, livré au plus tard le 31 mars 2027 (et démontrable aux essais de conformité prévus à la Régie 1.13.03 b))? |
| **Source officielle** | Devis, onglet « Instructions » (critères obligatoires, rejet automatique, implantation complète au 31 mars 2027, plan de réalisation engageant); Régie 1.06.19 (grille des exigences de conformité), 1.13.03 b) et c) (essais et démonstration); Devis 2.6 (seul critère qui accepte explicitement un « engagement d'intégration documenté »). |
| **Besoin du client** | Recevoir des soumissions comparables et une solution complète au 31 mars 2027. |
| **Constat** | Sur 181 critères, 8 sont démontrables aujourd'hui; une grande partie du cœur SAD et des exigences TI est à réaliser. |
| **Statut / Prio** | Ouverte · **P0** — à poser avant tout chiffrage : elle décide de la recevabilité de la soumission. |

### QR-28 — Certification TGV au dépôt?

| | |
|---|---|
| **Question** | « Le SOUMISSIONNAIRE doit détenir la certification TGV applicable » (16.1). Doit-elle être détenue **au dépôt**, ou obtenue avant la mise en service et maintenue pendant le contrat (Contrat 10.27 et texte de 10.26.01, « pour toute la durée du contrat »)? Un engagement assorti d'un échéancier (Formulaire, annexe « Certification des produits et services technologiques », seconde case) est-il recevable? |
| **Source officielle** | Devis 16.1; Contrat 10.26.01, 10.27; Régie 1.06.21; Formulaire, annexe « Certification des produits et services technologiques ». |
| **Statut / Prio** | Ouverte · **P0** |

### QR-29 — Service institutionnel d'identités

| | |
|---|---|
| **Question** | Quel service d'identités chaque établissement utilise-t-il (p. ex. Entra ID de Santé Québec ou autre), par quel protocole (OIDC ou SAML 2.0), avec quel provisionnement (SCIM?) et quelle authentification multifacteur (réalisée par le service d'identités ou aussi par la Solution)? Les rôles ou groupes peuvent-ils être transmis comme attributs (voir QR-02)? |
| **Source officielle** | Devis 18.1, 18.2, 18.4, 18.5, 18.7, 18.12. Recoupe **QM-38**. |
| **Constat** | La fédération existe mais n'a jamais été éprouvée contre un fournisseur réel et la connexion par mot de passe local reste le mode normal; le Devis fait de la connexion institutionnelle le mode normal et limite les comptes locaux. |
| **Statut / Prio** | Ouverte · **P0** |

### QR-30 — Classification Pb-E-M et hébergeur

| | |
|---|---|
| **Question** | Que recouvre la classification « **Pb-E-M** » (protégé B, intégrité élevée, disponibilité moyenne?), quelle grille de correspondance est attendue et quelle **qualification d'hébergeur** est exigée (fournisseur infonuagique qualifié par le gouvernement du Québec?)? |
| **Source officielle** | Devis 20.3, 20.4; Contrat 10.23.04; Formulaire, annexe « Infrastructures informatiques pour l'hébergement ». |
| **Statut / Prio** | Ouverte · **P0** — le soumissionnaire a retenu Microsoft Azure, régions canadiennes, le 2026-11-26 (ADR-0133); reste à confirmer que ce choix satisfait la cote Pb-E-M et quelle attestation joindre |

### QR-31 — Passerelle d'interface hébergée par le fournisseur

| | |
|---|---|
| **Question** | Une passerelle d'interface (HL7 sur MLLP, transfert sécurisé de fichiers) hébergée chez le fournisseur et reliée au réseau de l'établissement par VPN satisfait-elle 13.4 (aucune infrastructure dans les locaux de l'organisme), ou faut-il la « composante technologique locale » prévue au 13.5? |
| **Source officielle** | Devis 13.4, 13.5, 19.3. |
| **Statut / Prio** | Ouverte · P1 |

### QR-32 — Préavis de maintenance

| | |
|---|---|
| **Question** | Le Devis prévoit un préavis de 20 jours ouvrables (test/formation) et 30 jours ouvrables (production) pour un travail planifié (14.8), et un préavis de 7 jours civils pour une maintenance exclue du calcul de disponibilité (17.1). Lequel s'applique à une maintenance de production? Les correctifs de sécurité urgents (16.5 : au plus trois semaines) en sont-ils exemptés? |
| **Source officielle** | Devis 14.8, 17.1, 16.5. |
| **Statut / Prio** | Ouverte · P1 |

### QR-33 — Autres précisions relevées par les grilles

Les sections « Points ambigus » de [10_exigences_du_devis.md](../01_analyse/10_exigences_du_devis.md)
listent, critère par critère, les autres précisions à obtenir : configuration par le fournisseur ou
par l'établissement (1.2), hiérarchie des territoires (1.3, 12.1, voir QR-06), index patient maître
et gestion des doublons (3.1), formats d'archivage d'un dossier (3.8), formats normés des plans PTI,
PI, PII, PSI (4.2), niveau de signature électronique (4.8), interface des changements de situation
(5.4), critères et volume de démonstration de l'optimisation des routes (6.1), appareils et durée hors
ligne (6.8), sources de facturation (7.4, 9.1), mécanismes de confirmation des services (7.6), comptes
des partenaires et licences (8.2, 8.3), exploitation autonome des données (11.3), environnements
(13.14, 15.5), exportation du journal par le pilote (16.16), finalités des consentements (16.18),
calendriers de conservation (16.19), versions HL7, I-CLSC, index patient et DCI (19.3, 19.8 à 19.10,
voir QR-24), fonctionnalités essentielles pour la disponibilité (17.1), RPO en cas de rançongiciel
(17.2, 17.4), qualification de l'IA « non essentielle » (21.6, voir QR-17) et gestion des appareils
mobiles (23.8).

**Statut / Prio** : Ouverte · P1 — à regrouper par thème avec QR-01 à QR-32 lors de l'envoi.

---

## H. Décisions internes (équipe)

Ces points ne sont pas à transmettre au client. Ils relèvent de la qualité, de la sécurité et de la
cohérence de la réalisation; la clause ou le critère concerné est cité quand il y en a un.

| # | Décision à prendre | Critère ou clause | Recommandation |
|---|---|---|---|
| QE-01 | La porte de couverture des tests de l'interface compte les écrans importés par un test : tester un écran fait **baisser** le chiffre. | — | Mesurer tous les fichiers, écrans compris, avec un seuil propre aux écrans. |
| QE-02 | Textes d'écran écrits directement dans le code. | Devis 1.1; Contrat 10.03 a) | Extraire vers des fichiers de libellés (français), pour la cohérence et la relecture. |
| QE-03 | L'interface web envoie encore en production les en-têtes d'identité de développement, que le serveur ignore. | Devis 18.1; Contrat 10.23.02 b) | Les limiter au développement. |
| QE-04 | La clôture d'une consultation passe par des fenêtres de saisie successives du navigateur. | Devis 4.5 (saisie progressive, brouillon) | Formulaire accessible avec brouillon. |
| QE-05 | La création d'une tâche accepte une origine fournie par l'appelant. | Devis 16.17 (intégrité, provenance) | N'accepter que l'origine « manuelle » depuis l'interface de programmation. |
| QE-06 | L'administration des listes affiche les propriétés par leur nom technique. | Devis 1.2 | Libellés compréhensibles des propriétés. |
| QE-07 | Pas de verrou contre les modifications concurrentes des tâches. | Devis 6.9 (conflits gérés sans perte), 16.17 | Version sur la tâche, et plus largement sur tout objet synchronisé hors ligne. |
| QE-08 | L'attestation déclare les connexions en temps réel « non révoquées » même quand elles ont été fermées. | Contrat, annexe 10.23.06 A | Consigner le sort des connexions dans le journal d'effacement. |
| QE-09 | Coût de la revalidation de chaque diffusion en temps réel. | Devis 17.1 (disponibilité 99,9 %) | Mesurer au pilote; mettre en cache au besoin. |
| QE-10 | Onglets mobiles, « Mon compte » et liens vers la fiche selon les fonctions actives (ex-QR-10 à QR-12). | Devis bordereaux (licences, solution unique) | Traiter comme cohérence interne : onglet exigeant ses deux fonctions, « Mon compte » au socle, liens masqués si la fiche est inactive. |
| QE-11 | Le Devis exige deux environnements isolés (test/formation avec données fictives, production). | Devis 13.14, 16.12 | Profils et données de démonstration déjà fictifs; documenter la séparation. |
| QE-12 | Session : inactivité, verrouillage et réauthentification configurables. | Devis 18.14 | Vérifier et compléter le paramétrage par établissement. |

---

## I. Points à fixer issus des livrables documentaires de la partie B (2026-11-20)

Les livrables `05_gouvernance/10` à `17` (critères 📄 de la grille technologique) ont été rédigés sur
la seule base du dépôt : tout engagement chiffré, choix d'outil, destinataire ou canal qui n'y figure
pas a été laissé « à fixer ». Les points ci-dessous en sont la liste. Numérotation par critère
(`Q-<critère>`), comme Q-15.3, Q-16.5, Q-22.2 et Q-14.7 des lots TI 14 et 16. La colonne « À
transmettre » distingue ce qui se pose à l'organisme de ce que le soumissionnaire doit décider seul.

| # | Question ou point à fixer | Critère | Livrable | À transmettre | Prio |
|---|---|---|---|---|---|
| Q-13.1 | Liste des références réglementaires à déclarer (l'organisme souhaite-t-il la compléter?) et fréquence de la veille | 13.1 | 10 § 1 | Oui (liste) / interne (veille, validation juridique) | P0 |
| Q-13.3 | ~~Hébergeur retenu~~ — **tranché le 2026-11-26 : Microsoft Azure, Canada Central et Canada East** (ADR-0133). Reste : confirmation de ses lignes de la matrice par les conditions de l'abonnement; signature (dossier prêt, `05_gouvernance/24_dossier_a_signer.md`, S-03) | 13.2, 13.3 | 10 § 2 | Interne | P0 |
| Q-13.6 | ~~Billetterie, CDN/WAF, coffre de secrets, supervision~~ — billetterie réalisée (ADR-0105); WAF, coffre et supervision retenus sur Azure (ADR-0133). Reste : la téléphonie sans frais | 13.6, 14.1 | 10 § 3 | Interne | P0 |
| Q-13.10 | Dates de fin de soutien des composantes à la date du dépôt; migration Spring Boot 4.x | 13.10 | 10 § 5 | Interne | P0 |
| Q-13.12a | Recalage des dates et des efforts sur le 31 mars 2027 (la feuille de route interne va à mars 2028) | 13.12 | 11 § 1 | Interne (dépend de QR-27) | P0 |
| Q-13.12b | Ordre de mise en service des deux lots et disponibilité des équipes pilotes | 13.12 | 11 § 2 | Oui | P1 |
| Q-13.13 | Inventaire des données à reprendre (systèmes sources, volumes, formats) et durée du soutien renforcé au démarrage | 13.13, 19.13 | 11 § 6 | Oui | P1 |
| Q-14.1 | Numéro sans frais, adresse et portail de soutien | 14.1 | 12 § 1 | Interne | P0 |
| Q-14.2 | Heures de soutien technique applicables au Contrat (les mêmes que 14.1?) | 14.2 | 12 § 1 | Oui | P1 |
| Q-14.3 | Interlocuteurs de l'organisme à chaque palier d'escalade | 14.3 | 12 § 3 | Oui | P1 |
| Q-14.5a | Point de contact de sécurité 24/7 du soumissionnaire et suppléant | 14.5 | 12 § 4 | Interne | P0 |
| Q-14.5b | Destinataire, canal sécurisé et modalités de notification convenues d'un événement de sécurité chez l'organisme | 14.5 | 12 § 4 | Oui | P0 |
| Q-14.8 | Corriger le préavis de 10 jours de `08 §8.5` (voir aussi QR-32) | 14.8 | 12 § 6 | Interne | P1 |
| Q-15.1 | Licence d'enregistrement et de réutilisation du matériel de formation; plateforme Teams de l'organisme ou du soumissionnaire | 15.1 | 14 § 2 | Oui | P1 |
| Q-15.4 | Personnes désignées pour le transfert de connaissances, durées, critères d'achèvement | 15.4 | 14 § 4 | Oui | P1 |
| Q-15.5 | Processus SAD à représenter dans les scénarios de formation | 15.5 | 14 § 5 | Oui | P1 |
| Q-15.6 | Effectifs par clientèle, durée et calendrier des sessions | 15.6 | 14 § 2 | Oui | P1 |
| Q-16.2 | Essai d'intrusion par un organisme qualifié, ou acceptation des essais de l'organisme | 16.2 | 13 § 4 | Oui (l'organisme prévoit-il ses propres essais?) | P0 |
| Q-16.6 | Destinataire et canal des avis de vulnérabilité importante | 16.6 | 13 § 3 | Oui | P1 |
| Q-18.10a | L'organisme veut-il être la seconde approbation de l'usage d'un compte racine ou d'urgence? | 18.10 | 13 § 1 | Oui | P1 |
| Q-18.10b | Ouverture d'un accès d'urgence avec approbation a posteriori en cas de niveau 1 : acceptée? | 18.10 | 13 § 1 | Oui | P1 |
| Q-18.10c | Fréquence de revue des comptes privilégiés | 18.10 | 13 § 1 | Oui (pour les administrateurs de l'organisme) | P1 |
| Q-18.11a | ~~Procédure d'amorçage du premier compte d'exploitation en production~~ — **réglée** : ADR-0053 (2026-11-20) | 18.11 | 13 § 2 | Interne | P1 |
| Q-18.11b | Séparer le compte propriétaire du schéma du compte d'exécution de l'application | 18.11 | 13 § 2 | Interne | P1 |
| Q-19.11 | Niveaux de service et coûts récurrents attendus par interface | 19.11 | 10 § 6 | Oui | P1 |
| Q-20.5 | Délai de préavis et canal d'un changement de localisation ou de chaîne de service | 20.5 | 16 § 2 | Oui | P1 |
| Q-20.6 | Fréquence de l'évaluation des tiers et forme du compte rendu | 20.6 | 16 § 3 | Oui | P1 |
| Q-21.3 | Clauses « sans entraînement » et de conservation des fournisseurs de modèles | 21.3 | 15 § 3 | Interne | P1 |
| Q-21.4 | Retenir ou non un fournisseur de modèle pour la soumission, avec preuve du lieu au Canada | 21.4 | 15 § 4 | Interne | P1 |
| Q-21.7 | Gabarit d'EFVP de l'organisme et relecture des fiches de l'IA | 21.2, 21.7 | 15 § 5 | Oui | P1 |
| Q-22.3a | Nature et durée de l'assistance à la sortie incluse au Devis | 22.3 | 16 § 4 | Oui | P1 |
| Q-22.3b | Ligne de prix de la sortie au bordereau | 22.3 | 16 § 4 | Interne | P0 |
| Q-22.3c | Volumes prévisionnels de données par établissement | 22.3 | 16 § 4 | Oui | P1 |
| Q-22.3d | Canal sécurisé de remise du paquet de fin de contrat | 22.3 | 16 § 4 | Oui | P1 |
| Q-23.2 | Parc d'appareils mobiles de l'organisme; versions minimales iOS et Android à déclarer | 23.2 | 17 § 1 | Oui (parc) / interne (versions) | P1 |
| Q-23.3 | Version de Microsoft 365 déployée | 23.3 | 17 § 2 | Oui | P1 |
| Q-23.4 | Délais de qualification d'une nouvelle version de Windows ou d'Edge; canal `msedge` aux essais | 23.4 | 17 § 3 | Interne | P1 |

Les questions déjà ouvertes QR-17 (alertes et IA), QR-24 (interfaces), QR-27 (dépôt ou
implantation), QR-28 (TGV), QR-30 (hébergeur), QR-31 (passerelle locale) et QR-32 (préavis) restent
déterminantes pour plusieurs de ces livrables et ne sont pas répétées.
