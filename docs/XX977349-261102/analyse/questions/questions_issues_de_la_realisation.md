# Questions issues de la réalisation — AO XX977349-261102

> Créé le 2026-11-18. Ces questions sont nées **en réalisant** la solution. Chaque fois, un choix
> provisoire a été fait pour avancer — **prudent par défaut** — et il reste réversible : la réponse
> de l'organisme le confirme ou le remplace.
>
> **Sources.** Chaque question est rattachée aux **documents officiels de l'appel d'offres** :
> le *Contrat*, la *Régie* et le *Formulaire de soumission* (versions converties dans
> [`docs/XX977349-261102/`](../../)). Le **Devis**, qui décrit la Solution attendue (Régie 0.01.10),
> **n'a pas été transmis** : lorsque le besoin relève du Devis, la clause du Contrat qui y renvoie
> est citée et la mention *« à préciser au Devis »* l'indique. Aucune exigence n'est supposée.
>
> Elles complètent, sans les répéter, [questions.md](questions.md),
> [questions_metier_complementaires.md](questions_metier_complementaires.md) et
> [questions_metier_essentielles.md](questions_metier_essentielles.md); les recoupements sont
> signalés par leur numéro (QM-…).
>
> **Colonnes.** *Source officielle* = clause et extrait du document d'appel d'offres ·
> *Besoin du client* = ce que la réponse protège ou permet pour l'établissement · *Choix provisoire*
> = ce qui est réalisé aujourd'hui · *Prio* = **P0** avant le dépôt (une question écrite n'est plus
> considérée à 5 jours ouvrables ou moins de la clôture, Régie 1.04.01), **P1** avant la conception
> détaillée, **P2** avant la réalisation de la fonction · *Dest.* = **Client** (à poser à
> l'organisme) ou **Équipe** (décision interne).

## Synthèse

| # | Question (courte) | Source officielle | Prio | Dest. |
|---|---|---|---|---|
| QR-01 | Les règles d'alerte sont-elles communes ou propres à chaque établissement? | Contrat 0.01.11 et annexe A; Devis | P1 | Client |
| QR-02 | Les rôles livrés au départ sont-ils modifiables par l'établissement? | Contrat 10.23.03 d) i) | P1 | Client |
| QR-03 | Valider les valeurs par défaut des listes administrées | Contrat 10.23.03 d) i); Devis | P1 | Client |
| QR-04 | Confirmer les listes laissées au logiciel (non administrables) | Contrat 10.17; Devis | P2 | Client |
| QR-05 | À quoi doit servir le caractère « soignant » d'une profession? | Devis | P2 | Client |
| QR-06 | Que signifient « territoire » et « relation de soins » pour l'accès au dossier? | Contrat 10.23.03 a), c), d) i) | **P0** | Client |
| QR-07 | Qui consulte les rapports et l'utilisation de la plateforme? | Contrat 10.23.03 d) i) | P1 | Client |
| QR-08 | Que peut lire un proche consenti d'une synthèse clinique? | Contrat 10.23.03 a), d) i); 10.26.04 e) | P1 | Client |
| QR-09 | Une équipe doit-elle répondre aux questionnaires pour l'usager et voir son espace? | Contrat 10.23.03 d) i) | P2 | Client |
| QR-10 | Que montre l'application mobile quand l'espace usager n'est pas acquis? | Régie (contrat à commandes); Contrat 10.09 | P2 | Client |
| QR-11 | « Mon compte » doit-il rester disponible quels que soient les modules acquis? | Régie (contrat à commandes); Contrat 10.09 | P2 | Client |
| QR-12 | Masquer les liens vers la fiche d'un usager sans le dossier de santé? | Régie (contrat à commandes); Contrat 10.09 | P2 | Client |
| QR-13 | Quelle numérotation l'établissement doit-il paramétrer? | Devis; Régie 1.04.02 | **P0** | Client |
| QR-14 | Le jour affiché est-il celui de l'établissement ou du poste de travail? | Contrat 10.12.01, 10.06, 10.23.06 b) iv) | P2 | Client |
| QR-15 | Quelles entités ont un cycle de vie configurable, avec quelles échéances? | Contrat 10.07; Devis | P1 | Client |
| QR-16 | L'historique incomplet des tâches antérieures est-il acceptable? | Contrat 10.12.01 | P2 | Client |
| QR-17 | Des règles déterministes relèvent-elles de la clause sur l'IA? | Contrat 10.26 | **P0** | Client |
| QR-18 | Une autorisation d'IA vaut-elle pour tous les usages ou par finalité? | Contrat 10.26.02 a), 10.26.03, 10.26.04 a) | P1 | Client |
| QR-19 | Effacement cryptographique : clés, inventaire, sauvegardes | Contrat 10.23.06 b) ii), annexe 10.23.06 A, 10.23.04 | **P0** | Client |
| QR-20 | Qui signe l'attestation de destruction, et quelle case cocher? | Contrat 10.23.06 b) iv), annexe 10.23.06 C | P1 | Client |
| QR-21 | Une destruction ciblée doit-elle fermer les comptes des proches? | Contrat 10.23.06 a) | P2 | Client |
| QR-22 | Où héberger le compte de l'exploitant de la plateforme? | Contrat 10.23.04, 10.05, 10.23.06 b) | P1 | Client |
| QR-23 | Le délai de constat d'un appel manqué (≤ 1 min) convient-il? | Devis | P2 | Client |
| QR-24 | Des systèmes externes consomment-ils l'API ou les extractions? | Contrat 10.09, 10.06, 10.23.03 d) vi), 10.26.01 | P1 | Client |
| QR-25 | Une version anglaise de l'interface est-elle attendue en plus du français? | Contrat 10.03 a); Formulaire, annexe Charte de la langue française | **P0** | Client |
| QR-26 | Quelle volumétrie et quels indicateurs afficher ou transmettre? | Devis; Contrat 10.12.02 | P2 | Client |
| QE-01 à QE-09 | Décisions internes (qualité, sécurité, ergonomie) | — | — | Équipe |

---

## A. Listes de valeurs administrées par l'établissement

Contexte commun : la Solution sert **deux établissements participants** (Contrat 0.01.11 et
annexe A : *Santé Québec Gaspésie – lot 1*, *Santé Québec Bas-St-Laurent – lot 2*), et d'autres
établissements membres peuvent **adhérer ultérieurement** au Contrat (0.01.11). Chaque établissement
adapte donc ses listes (types, motifs, catégories) **sans livraison**, tandis que le logiciel ne
décide que sur des propriétés de chaque valeur.

### QR-01 — Règles d'alerte communes ou propres à chaque établissement?

| | |
|---|---|
| **Question** | Les règles d'alerte de la télésurveillance (seuils par condition, niveaux de gravité, délais de prise en charge) sont-elles **les mêmes pour tous les établissements** — fixées par un cadre provincial ou par le fournisseur — ou **chaque établissement** les adapte-t-il? |
| **Source officielle** | Contrat 0.01.11 « Établissement Participant » et annexe A (deux établissements, adhésion ultérieure possible). Le contenu des règles cliniques est **à préciser au Devis**. Recoupe **QM-04** et **QM-28** (périmètre de la télésurveillance). |
| **Besoin du client** | Les niveaux d'alerte décident de la priorité dans la file de travail, du délai de prise en charge et de l'escalade : une règle commune garantit un même filet de sécurité partout; une règle propre permet d'adapter les seuils à la clientèle de chaque établissement. |
| **Constat** | Les règles sont aujourd'hui communes aux établissements. Rendre leurs niveaux de gravité modifiables par établissement est impossible tant qu'une règle commune ne peut désigner la valeur d'un établissement précis : une alerte pourrait ne plus se lever là où la valeur manque. |
| **Options** | (a) Règles communes, niveaux fixés par le fournisseur. (b) Chaque établissement possède ses règles, copiées d'un gabarit commun puis adaptables. (c) Règles communes adoptées explicitement par l'établissement, qui peut les compléter. |
| **Choix provisoire** | (a). |
| **Prio / Dest.** | P1 · Client |

### QR-02 — Les rôles livrés au départ sont-ils modifiables?

| | |
|---|---|
| **Question** | Les rôles livrés au départ (intervenant, pilotage clinique, inscription, parc d'appareils, extraction, administration, usager, proche, milieu de vie) doivent-ils pouvoir être **renommés, modifiés ou retirés** par l'établissement, ou rester des gabarits fournis auxquels s'ajoutent les rôles qu'il compose lui-même? |
| **Source officielle** | Contrat 10.23.03 d) i) : communiquer les renseignements « uniquement aux personnes affectées à l'exécution du Contrat ou qui doivent en prendre connaissance dans l'exercice de leurs fonctions ». Recoupe **QM-32** (gabarits provinciaux) et **QM-33** (qui administre). |
| **Besoin du client** | Faire correspondre les accès à l'organisation réelle de chaque établissement (titres d'emploi, partage des tâches), sans perdre les garanties d'accès minimal des rôles livrés. |
| **Constat** | L'établissement compose déjà ses propres rôles à partir de permissions, limités à tout l'établissement ou à ses équipes. Les rôles livrés au départ restent fixes. |
| **Options** | (a) Gabarits fixes + rôles composés (situation actuelle). (b) Rôles de départ entièrement modifiables, avec un garde-fou empêchant de retirer le dernier administrateur. |
| **Choix provisoire** | (a). |
| **Prio / Dest.** | P1 · Client |

### QR-03 — Valeurs par défaut des listes administrées

| | |
|---|---|
| **Question** | Valider le comportement d'une valeur **ajoutée par l'établissement sans réglage particulier**. Le choix le plus prudent a été retenu partout : |
| | • *Nature d'appel* : réservée à l'équipe (l'usager ne peut pas l'utiliser pour appeler). |
| | • *Niveau d'urgence* d'une consultation : exige une suite décidée avant la clôture. |
| | • *Criticité d'allergie* : rang le plus bas; la réaction n'est exigée que si l'établissement le précise. |
| | • *Source de la médication* : n'exige pas de prescripteur (et le refuse, pour ne pas donner l'apparence d'une ordonnance). |
| | • *Motif de fermeture d'alerte* : ne compte **pas** comme faux positif dans les indicateurs. |
| | • *Type de bénéficiaire* d'un consentement : présenté comme « proche aidant ». |
| | • *Profession* : générique seulement si l'établissement l'indique. |
| **Source officielle** | Contrat 10.23.03 d) i) (accès limité à l'exercice des fonctions). Le contenu clinique des listes est **à préciser au Devis**. |
| **Besoin du client** | Qu'un ajout fait sans réflexion n'ouvre aucun accès, ne fausse aucun indicateur et ne laisse aucun constat clinique sans suite. |
| **Choix provisoire** | Valeurs ci-dessus; chaque propriété reste modifiable par l'établissement, valeur par valeur. |
| **Prio / Dest.** | P1 · Client (direction clinique; personne responsable de la protection des renseignements pour le type de bénéficiaire) |

### QR-04 — Listes laissées au logiciel

| | |
|---|---|
| **Question** | Confirmer que l'établissement n'a **pas** à administrer les listes suivantes, parce que le logiciel pose ou traite lui-même chacune de leurs valeurs : canal de communication (chaque canal correspond à un moyen d'envoi), titre d'un correspondant (calculé), origine d'une tâche et source d'une fiche d'usager (enregistrées automatiquement), famille d'appareil (chaque famille a son décodeur et figure au contrat d'intégration des fabricants), séries de questions (gabarits de contenu), niveau de préoccupation (résultat de l'aide à l'interprétation). |
| **Source officielle** | Contrat 10.17 « Mise à jour et rehaussement » (exigences au Devis) : ces listes ne changent que par une mise à jour de la Solution. Paramétrage attendu **à préciser au Devis**. |
| **Besoin du client** | Éviter qu'un établissement crée une valeur que le logiciel ne saurait pas traiter (un canal sans moyen d'envoi, un appareil sans décodeur). |
| **Prio / Dest.** | P2 · Client |

### QR-05 — À quoi sert une profession « soignante »?

| | |
|---|---|
| **Question** | La propriété « soignante » d'une profession doit-elle **décider** de quelque chose — qui peut consigner au dossier, qui apparaît comme répondant clinique, statistiques par profession? Aucune règle ne l'utilise aujourd'hui. |
| **Source officielle** | **À préciser au Devis.** |
| **Besoin du client** | Ne garder que les propriétés qui servent; à défaut, la retirer. |
| **Prio / Dest.** | P2 · Client |

---

## B. Accès aux renseignements

Contexte commun : le Contrat limite l'usage des renseignements « aux fins pour lesquelles ils ont
été divulgués » et leur collecte à ceux « nécessaires » (10.23.03 a)), et leur communication aux
seules personnes qui doivent en prendre connaissance « dans l'exercice de leurs fonctions »
(10.23.03 d) i)). Les politiques de gouvernance applicables sont « décrites au Devis »
(10.23.03 c)).

### QR-06 — « Territoire » et « relation de soins »

| | |
|---|---|
| **Question** | Au-delà de l'**équipe** responsable de l'usager, l'accès au dossier doit-il aussi être limité par **territoire** (RLS, CLSC, secteur d'intervention?) ou par **relation de soins** (intervenant pivot, membre de l'équipe du plan, toute personne ayant consigné au dossier?)? D'où viennent ces données : saisies dans la Solution, référentiel régional, dossier clinique de l'établissement? |
| **Source officielle** | Contrat 10.23.03 a) (usage aux seules fins, collecte du nécessaire), c) (politiques de gouvernance « décrites au Devis »), d) i) (communication dans l'exercice des fonctions). Recoupe **QM-09** (intervenant pivot) et **QM-01** (programmes). |
| **Besoin du client** | Restreindre l'accès d'un intervenant aux seuls usagers qu'il dessert. |
| **Constat** | La limitation par **équipe** est réalisée sur tout le dossier : lectures, listes, actes de soin. La Solution ne contient aucune donnée de territoire ni de relation de soins : rien ne peut être limité sur ces axes sans les définir. |
| **Prio / Dest.** | **P0** (le périmètre et le prix en dépendent) · Client |

### QR-07 — Rapports et utilisation de la plateforme

| | |
|---|---|
| **Question** | (1) Les intervenantes doivent-elles consulter les **rapports**, ou seulement le pilotage clinique et l'extraction? (2) L'écran d'**utilisation de la Solution** (volumes d'utilisation, appels, licences) doit-il rester disponible même si l'établissement n'acquiert pas le module de rapports? |
| **Source officielle** | Contrat 10.23.03 d) i). |
| **Choix provisoire** | (1) Pilotage et extraction seulement : les intervenantes n'y avaient pas accès en pratique. (2) Oui : l'écran fait partie du socle. |
| **Prio / Dest.** | P1 · Client |

### QR-08 — Ce qu'un proche consenti peut lire d'une synthèse

| | |
|---|---|
| **Question** | Un proche aidant consenti doit-il lire la **synthèse clinique complète** produite par l'aide à l'interprétation, ou seulement l'**extrait relu et validé** destiné à l'usager? Et une personne à qui un administrateur confie une permission professionnelle (p. ex. un proche à qui l'on donne un rôle) doit-elle être traitée comme une professionnelle? |
| **Source officielle** | Contrat 10.23.03 a) et d) i); 10.26.04 e) : toute sortie d'un outil d'intelligence artificielle doit être « validée par une personne compétente » avant d'être communiquée. |
| **Besoin du client** | Protéger l'usager d'une information clinique brute non relue, tout en informant le proche. |
| **Choix provisoire** | Extrait validé seulement; toute personne qui porte une permission est traitée selon cette permission. C'est déjà la règle pour la consultation du dossier. |
| **Prio / Dest.** | P1 · Client (personne responsable de la protection des renseignements; direction clinique) |

### QR-09 — Questionnaires remplis pour l'usager, espace usager vu par l'équipe

| | |
|---|---|
| **Question** | Un membre d'une équipe doit-il pouvoir **répondre à un questionnaire à la place de l'usager** (p. ex. lors d'un appel) et **voir l'espace de l'usager** tel que celui-ci le voit? |
| **Source officielle** | Contrat 10.23.03 d) i). |
| **Choix provisoire** | Fermé aux rôles limités à une équipe (refus par défaut); ouvert, comme avant, aux rôles livrés au départ. |
| **Prio / Dest.** | P2 · Client |

---

## C. Fonctions non acquises par un établissement

Contexte commun : le contrat est un **contrat à commandes, un seul fournisseur par lot** (Régie,
modalités), avec une **Licence d'Utilisation** (Contrat 0.01.15). Un établissement peut donc ne pas
acquérir certaines fonctions. Celles-ci disparaissent alors de son interface, sans que ses données
soient détruites : l'organisme reste « le seul propriétaire des données » et doit pouvoir y
« accéder librement » (Contrat 10.09).

### QR-10 — Application mobile sans l'espace usager

| | |
|---|---|
| **Question** | Les onglets *Mesures*, *Questions* et *Santé* de l'application mobile dépendent à la fois de leur propre fonction et de l'**espace usager**. Si l'établissement n'acquiert pas l'espace usager, ces onglets doivent-ils disparaître (recommandé), ou l'espace usager est-il réputé acquis dès qu'une de ces fonctions l'est? |
| **Source officielle** | Régie (contrat à commandes); Contrat 10.09. Découpage des fonctions offertes **à préciser au Devis** et au Bordereau de prix (Formulaire, annexe 2.00). |
| **Constat** | Aujourd'hui, ces onglets restent visibles et échouent si l'espace usager n'est pas actif. |
| **Prio / Dest.** | P2 · Client |

### QR-11 — « Mon compte »

| | |
|---|---|
| **Question** | L'écran « Mon compte » (profil, mot de passe, second facteur, accès) doit-il rester disponible **quelles que soient** les fonctions acquises? Il dépend aujourd'hui de la gestion des usagers. |
| **Source officielle** | Régie (contrat à commandes); Contrat 10.09. |
| **Recommandation** | Le rattacher au socle, toujours actif. |
| **Prio / Dest.** | P2 · Client |

### QR-12 — Liens vers la fiche d'un usager

| | |
|---|---|
| **Question** | Si l'établissement n'acquiert pas le **dossier de santé**, auquel appartient la fiche de l'usager, faut-il masquer les liens vers cette fiche depuis le tableau de bord, la cohorte et les tâches? Ou la fiche doit-elle faire partie du socle? |
| **Source officielle** | Régie (contrat à commandes); Contrat 10.09. |
| **Prio / Dest.** | P2 · Client |

---

## D. Paramètres et dates

### QR-13 — Numérotation

| | |
|---|---|
| **Question** | Quels objets doivent porter un **numéro propre à l'établissement** : dossiers, demandes de services, épisodes, documents remis? Selon quel format : préfixe d'établissement, année, séquence, remise à zéro annuelle? Ce numéro remplace-t-il un numéro existant, comme le numéro de dossier de l'établissement ou le NAM? |
| **Source officielle** | **À préciser au Devis** : aucune clause du Contrat, de la Régie ni du Formulaire ne traite de numérotation. Régie 1.04.02 : faute de question, le soumissionnaire est « présumé satisfait des renseignements ». |
| **Constat** | Rien n'a été inventé. Les délais, seuils et fuseau horaire propres à l'établissement sont réalisés. |
| **Prio / Dest.** | **P0** · Client |

### QR-14 — Jour affiché à l'écran

| | |
|---|---|
| **Question** | Les dates proposées à l'écran (« aujourd'hui », bornes de saisie) doivent-elles suivre le **fuseau de l'établissement** ou celui du **poste de travail**? La différence ne touche qu'une personne qui travaille depuis un autre fuseau. |
| **Source officielle** | Contrat 10.12.01 : les journaux doivent « démontrer leur date »; 10.06 : extraction dans les 30 jours suivant l'expiration; 10.23.06 b) iv) : attestation dans les 60 jours suivant la fin du Contrat. |
| **Choix provisoire** | À l'écran, le poste de travail. Le serveur applique toujours le jour de l'établissement à ce qu'il valide : échéances, entrée en vigueur des fonctions, fin de contrat, attestation. |
| **Prio / Dest.** | P2 · Client |

---

## E. Étapes et suivi des dossiers

### QR-15 — Cycles de vie configurables et échéances

| | |
|---|---|
| **Question** | Les **tâches** suivent déjà des étapes que l'établissement configure : chaque passage est réservé à une permission, un motif peut être exigé et l'historique est conservé. Quelles autres entités doivent suivre des étapes configurables : épisode de services, note, demande de services, plan d'intervention? Faut-il des **échéances automatiques**, par exemple une révision du plan après N jours ou la relance d'une demande non traitée? |
| **Source officielle** | Contrat 10.07 : déploiement selon « l'échéancier prévu au Devis »; processus cliniques **à préciser au Devis**. Recoupe **QM-06** (révision des plans). |
| **Prio / Dest.** | P1 · Client (dépend du Devis) |

### QR-16 — Historique des tâches antérieures

| | |
|---|---|
| **Question** | Les tâches créées avant la conservation de l'historique n'ont que leur ligne d'ouverture : le reste n'a jamais été conservé. Est-ce acceptable avec la mention « historique partiel »? Un **motif** de passage limité à 512 caractères suffit-il? |
| **Source officielle** | Contrat 10.12.01 : les journaux « doivent consigner les opérations, événements ou autres faits relatifs aux données et permettre notamment de démontrer leur date et d'identifier leurs auteurs », conservés au moins 12 mois. |
| **Prio / Dest.** | P2 · Client |

---

## F. Intelligence artificielle (Contrat 10.26)

### QR-17 — Des règles déterministes sont-elles de l'IA?

| | |
|---|---|
| **Question** | L'aide à l'interprétation peut rédiger ses lectures de deux façons. La première applique des **règles fixes** : comparaison aux seuils publiés du protocole et table d'associations connues, si bien que les mêmes données donnent le même texte. La seconde passe par un **modèle de langage**. L'organisme considère-t-il les règles fixes comme une « utilisation de l'intelligence artificielle » soumise à son autorisation? |
| **Source officielle** | Contrat 10.26.02 a) : demande d'autorisation sur « la nature et les finalités de l'utilisation envisagée de l'intelligence artificielle »; 10.26.04 c) : « documenter et tenir à jour la description des systèmes d'intelligence artificielle utilisés »; 10.26.04 e) : validation « par une personne compétente ». Le Contrat ne définit pas ce qu'est un système d'IA. Par ailleurs, le texte de 10.26.01 (« Autorisation préalable requise ») porte sur la certification TGV, ce qui semble une erreur de rédaction à faire confirmer. Recoupe **questions.md, § 11**. |
| **Besoin du client** | Savoir quelles fonctions exigent son autorisation écrite avant usage. |
| **Choix provisoire** | Règles fixes : pas de l'IA, donc utilisables sans autorisation, mais déclarées par transparence dans la description des systèmes. Modèle de langage : refusé sans autorisation écrite en vigueur de l'établissement. |
| **Prio / Dest.** | **P0** · Client |

### QR-18 — Portée d'une autorisation d'IA

| | |
|---|---|
| **Question** | Une autorisation d'utiliser l'IA vaut-elle pour **tous** les usages (assistant de l'usager, rédaction des lectures cliniques), ou chaque usage exige-t-il une autorisation dont la **finalité** le couvre? Les établissements qui utilisaient déjà l'assistant avant la tenue du registre des autorisations doivent-ils fournir une autorisation écrite pour continuer? |
| **Source officielle** | Contrat 10.26.02 a) (« nature et finalités »); 10.26.03 (droit de « refuser, retirer son autorisation, restreindre ou émettre des conditions »); 10.26.04 a) (« conformément à l'usage permis et selon les modalités approuvées »). |
| **Choix provisoire** | Une autorisation en vigueur couvre tous les usages qui y sont soumis. Les établissements déjà actifs sont maintenus et signalés « actif sans autorisation enregistrée ». Si la Solution passe à la rédaction par modèle de langage, un établissement sans autorisation perd cette rédaction : à annoncer avant toute bascule. |
| **Prio / Dest.** | P1 · Client |

---

## G. Destruction des renseignements (Contrat 10.23.06)

### QR-19 — Effacement cryptographique

| | |
|---|---|
| **Question** | Pour rendre la destruction **irréversible jusque dans les sauvegardes**, nous proposons de chiffrer les renseignements avec une clé propre à chaque établissement, puis de détruire cette clé au terme du Contrat. Il nous faut trois choses : (1) l'**inventaire** des renseignements à chiffrer, validé par la personne responsable de la protection des renseignements ; (2) le **service de gestion des clés** accepté, hébergé au Canada, et la politique de **séquestre** des clés ; (3) la **durée de conservation des sauvegardes**, qui fixe le délai au-delà duquel aucune copie en clair ne subsiste. |
| **Source officielle** | Contrat 10.23.06 b) ii) : destruction selon l'annexe 10.23.06 A, « irréversible afin d'empêcher la reconstitution du renseignement ». Annexe 10.23.06 A : effacement « conformes aux standards définis par le NIST 800-88 »; portée incluant « copies, répliques et sauvegardes »; « les clés de chiffrement et de déchiffrement associées aux données doivent être remplacées et détruites de manière sécurisée »; supports, caches et préproduction compris; journaux d'effacement conservés 3 ans et transmis en 10 jours ouvrables. Contrat 10.23.04 : hébergement au Canada, y compris « sites de relève et de sauvegarde »; Formulaire, annexe « Infrastructures informatiques pour l'hébergement ». Recoupe **questions.md** (clés, conservation et région des sauvegardes, destruction chez les sous-traitants). |
| **Constat** | La destruction logique est réalisée. L'effacement est vérifié table par table et consigné dans un journal en ajout seul, les sessions sont coupées, et l'attestation dit ce qui est fait **et ce qui ne l'est pas**. L'effacement cryptographique n'est **pas** réalisé : l'attestation le déclare « non effectué ». |
| **Prio / Dest.** | **P0** (coût d'infrastructure et de mise en œuvre) · Client |

### QR-20 — Signature et forme de l'attestation

| | |
|---|---|
| **Question** | Qui, chez le fournisseur, est la « personne autorisée désignée » pour signer l'attestation? Sous quelle forme : signature manuscrite numérisée ou signature électronique? Pour des renseignements informatiques, la case visée est-elle « destruction logique et effacement physique en utilisant un logiciel de réécriture », alors qu'en infonuagique la réécriture des supports physiques relève de l'hébergeur? |
| **Source officielle** | Contrat 10.23.06 b) iv) : l'attestation, « jointe à l'annexe 10.23.06 C, signée par une personne autorisée désignée à cette fin », est transmise dans les 60 jours suivant la fin du Contrat avec les engagements de confidentialité. Annexe 10.23.06 C (cases à cocher). Annexe 10.23.06 A : « un rapport de destruction physique pourrait être demandé ». |
| **Choix provisoire** | Attestation générée en PDF avec les champs du signataire à remplir. Elle indique « non effectué » pour la réécriture des supports. Un accusé de réception de l'organisme est possible sur preuve de l'empreinte du document. |
| **Prio / Dest.** | P1 · Client |

### QR-21 — Comptes des proches lors d'une destruction en cours de contrat

| | |
|---|---|
| **Question** | Quand l'organisme fait détruire les renseignements d'un usager en cours de contrat, ses proches et le personnel de son milieu de vie gardent leur compte, puisqu'ils peuvent accompagner d'autres usagers : seul leur accès à cet usager disparaît avec ses données. Est-ce satisfaisant, ou faut-il fermer leurs comptes s'ils n'accompagnaient que lui? |
| **Source officielle** | Contrat 10.23.06 a) : destruction « dans un délai raisonnable » selon « les instructions de l'ORGANISME PUBLIC », avec reddition de comptes « lorsqu'exigé ». |
| **Prio / Dest.** | P2 · Client |

### QR-22 — Compte de l'exploitant de la plateforme

| | |
|---|---|
| **Question** | Le compte qui conduit la fin de contrat d'un établissement (extraction, destruction) doit-il être hébergé dans un **espace propre au fournisseur**, distinct des établissements participants? |
| **Source officielle** | Contrat 10.23.06 b) (destruction au terme du Contrat); 10.05 « Stratégie à la sortie » (exigences au Devis); 10.23.04 (lieu d'hébergement). |
| **Constat** | En démonstration, ce compte est rattaché à un établissement. Clôturer cet établissement couperait donc la session de l'exploitant lui-même, puisque le refus par défaut s'applique sans exception. |
| **Prio / Dest.** | P1 · Client (et équipe d'exploitation) |

---

## H. Communication, indicateurs et échanges de données

### QR-23 — Constat d'un appel manqué

| | |
|---|---|
| **Question** | Un appel vidéo ou audio resté sans réponse est constaté par le serveur au plus **une minute** après l'expiration du délai de réponse, puis inscrit comme « manqué » à l'historique. Ce délai convient-il? |
| **Source officielle** | **À préciser au Devis.** Recoupe **QM-36** (portée de la messagerie et des communications). |
| **Prio / Dest.** | P2 · Client |

### QR-24 — Systèmes externes qui lisent les données

| | |
|---|---|
| **Question** | Des systèmes de l'établissement ou du réseau consommeront-ils directement l'**interface de programmation** de la Solution ou ses **extractions**? Si oui, lesquels? Plusieurs champs désignent désormais une valeur de liste par son **identifiant** plutôt que par un code fixe : nature d'appel, source de médication, catégorie et criticité d'allergie, niveau d'urgence, profession, type de bénéficiaire, motif de fermeture d'alerte. L'extraction d'évaluation comporte aussi une colonne « faux positif ». |
| **Source officielle** | Contrat 10.09 : accès aux données « dans un format lisible et exploitable »; 10.06 : format « lisible, exploitable et couramment utilisé dans l'industrie »; 10.23.03 d) vi) : remise « dans un format technologique structuré et couramment utilisé »; 10.26.01 : certification TGV attestant notamment l'« interopérabilité ». |
| **Besoin du client** | Prévenir toute rupture d'intégration et publier un contrat d'échange stable. Chaque valeur porte déjà un code externe. |
| **Prio / Dest.** | P1 · Client |

### QR-25 — Version anglaise de l'interface

| | |
|---|---|
| **Question** | Le français est obligatoire pour la Solution et ses interfaces. Une **version anglaise** est-elle **aussi** attendue, par exemple pour les usagers anglophones ou dans des installations désignées? Ou la Solution doit-elle être offerte en français seulement? |
| **Source officielle** | Contrat 10.03 a) : respect de la Charte de la langue française, « notamment en ce qui concerne l'utilisation du français pour : a) la Solution et ses interfaces »; b) et c) : documentation et formation en français. Formulaire de soumission, annexe « Charte de la langue française ». |
| **Constat** | Les libellés des listes se saisissent en français (obligatoire) et en anglais (facultatif). Les textes des écrans ne sont qu'en français. |
| **Prio / Dest.** | **P0** (charge de traduction et de mise en œuvre) · Client |

### QR-26 — Volumétrie et indicateurs

| | |
|---|---|
| **Question** | La Solution affiche la volumétrie de l'établissement : usagers recrutés et suivis, appareils actifs, en réserve, réattribués ou indisponibles. Faut-il y ajouter les alertes et les suivis suspendus, terminés ou interrompus? Ces indicateurs doivent-ils aussi être **transmis** à l'organisme, et sous quelle forme? |
| **Source officielle** | **À préciser au Devis.** Contrat 10.12.02 : accès « sur demande » aux journaux et registres. Recoupe **QM-27** (indicateurs MSSS). |
| **Prio / Dest.** | P2 · Client |

---

## I. Décisions internes (équipe)

Ces points ne sont pas à transmettre au client. Ils relèvent de la qualité et de la sécurité de la
réalisation ; la clause officielle concernée est citée quand il y en a une.

| # | Décision à prendre | Clause liée | Recommandation |
|---|---|---|---|
| QE-01 | La porte de couverture des tests de l'interface compte les écrans importés par un test : tester un écran fait **baisser** le chiffre. | — | Mesurer tous les fichiers, écrans compris, avec un seuil propre aux écrans, plutôt que de décourager leurs tests. |
| QE-02 | Les textes d'écran sont écrits directement dans le code. | Contrat 10.03 a); voir QR-25 | Extraire les textes vers des fichiers de traduction, quelle que soit la réponse à QR-25. |
| QE-03 | L'interface web envoie encore en production les en-têtes d'identité de développement, que le serveur ignore. | Contrat 10.23.02 b) | Les limiter au développement. |
| QE-04 | La clôture d'une consultation passe par des fenêtres de saisie successives du navigateur. | — | Formulaire accessible (WCAG 2.2 AA). |
| QE-05 | La création d'une tâche accepte une origine fournie par l'appelant, ce qui pourrait fausser le décompte des tâches. | Contrat 10.12.01 | N'accepter que l'origine « manuelle » depuis l'interface de programmation. |
| QE-06 | L'écran d'administration des listes affiche les propriétés par leur nom technique (« estGenerique »). | — | Libellés compréhensibles des propriétés. |
| QE-07 | Les tâches n'ont pas de verrou contre les modifications concurrentes : deux modifications simultanées ajoutent un passage. | Contrat 10.12.01 | Ajouter une version à la tâche. |
| QE-08 | L'attestation déclare les connexions en temps réel « non révoquées », même pour les destructions récentes, qui les ferment pourtant. | Annexe 10.23.06 A (journaux d'effacement) | Consigner dans le journal d'effacement le sort des connexions en temps réel. |
| QE-09 | Chaque diffusion en temps réel est revérifiée, ce qui a un coût. | Contrat 10.08 (disponibilité, exigences au Devis) | Mesurer au pilote ; mettre en cache si un sujet compte beaucoup d'abonnés. |
