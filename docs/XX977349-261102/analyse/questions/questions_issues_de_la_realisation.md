# Questions issues de la réalisation — AO XX977349-261102

> Créé le 2026-11-18. Ces questions sont nées **en réalisant** les exigences non conformes (plan :
> [04_planification_exigences_non_conformes.md](../03_roadmap_stories/04_planification_exigences_non_conformes.md);
> état : [matrice de traçabilité](../01_analyse/09_tracabilite_exigences_fonctionnelles.md)).
> Chaque fois, un choix provisoire a été fait pour avancer — **prudent par défaut** — et il est
> réversible : la réponse du client le confirme ou le remplace.
>
> Elles complètent, sans les répéter, [questions.md](questions.md),
> [questions_metier_complementaires.md](questions_metier_complementaires.md) et
> [questions_metier_essentielles.md](questions_metier_essentielles.md); les recoupements sont
> signalés par leur numéro (Q…, QM-…).
>
> **Colonnes.** *Exigence* = identifiant de la matrice et source dans l'AO · *Besoin métier* = ce que
> la réponse protège ou permet pour l'établissement · *Choix provisoire* = ce qui est livré
> aujourd'hui sur `develop` · *Prio* = **P0** avant le dépôt (questions écrites avant le
> **9 décembre 2026**, Régie 1.04.01), **P1** avant la conception détaillée, **P2** avant la story
> concernée · *Dest.* = **Client** (à poser à l'organisme) ou **Équipe** (décision interne).

## Synthèse

| # | Question (courte) | Exigence | Prio | Dest. |
|---|---|---|---|---|
| QR-01 | Les règles d'alerte sont-elles communes ou propres à chaque établissement? | FONC-T03, DYN-03 | P1 | Client |
| QR-02 | Les rôles de départ sont-ils modifiables par l'établissement? | DYN-04, FONC-T03 | P1 | Client |
| QR-03 | Valider les valeurs par défaut des listes administrées | DYN-03, FONC-T03 | P1 | Client |
| QR-04 | Confirmer les listes laissées au code (non administrables) | FONC-T03 | P2 | Client |
| QR-05 | À quoi doit servir le caractère « soignant » d'une profession? | DYN-03 | P2 | Client |
| QR-06 | Que signifient « territoire » et « relation de soins »? | FONC-T01 | **P0** | Client |
| QR-07 | Qui consulte les rapports et l'utilisation de la plateforme? | DYN-09, FONC-T01 | P1 | Client |
| QR-08 | Que peut lire un proche consenti d'une synthèse clinique? | FONC-T01, FONC-S13 | P1 | Client |
| QR-09 | Une équipe doit-elle répondre aux questionnaires pour l'usager et voir son espace? | FONC-T01 | P2 | Client |
| QR-10 | Que montre l'application mobile quand l'espace usager est désactivé? | FONC-T06 | P2 | Client |
| QR-11 | « Mon compte » doit-il rester disponible quel que soit le module actif? | FONC-T06 | P2 | Client |
| QR-12 | Masquer les liens vers la fiche d'un usager sans module « dossier de santé »? | FONC-T06 | P2 | Client |
| QR-13 | Quelle numérotation l'établissement doit-il paramétrer? | DYN-05 | **P0** | Client |
| QR-14 | Le jour affiché est-il celui de l'établissement ou du poste de travail? | DYN-05 | P2 | Client |
| QR-15 | Quelles autres entités ont un cycle de vie configurable, avec quelles échéances? | DYN-08 | P1 | Client |
| QR-16 | L'historique incomplet des tâches antérieures est-il acceptable? | DYN-08, FONC-T02 | P2 | Client |
| QR-17 | Des règles déterministes relèvent-elles de la clause sur l'IA? | FONC-S13 | **P0** | Client |
| QR-18 | Une autorisation d'IA vaut-elle pour tous les usages ou par finalité? | FONC-S13 | P1 | Client |
| QR-19 | Effacement cryptographique : clés, inventaire, sauvegardes | FONC-S07, FONC-S06 | **P0** | Client |
| QR-20 | Qui signe l'attestation de destruction, et sous quelle forme? | FONC-S07 | P1 | Client |
| QR-21 | Une destruction ciblée doit-elle fermer les sessions des proches? | FONC-S06 | P2 | Client |
| QR-22 | Où héberger le compte de l'exploitant de la plateforme? | FONC-S07, DYN-SA-02 | P1 | Client |
| QR-23 | Le délai de constat d'un appel manqué (≤ 1 min) convient-il? | FONC-P (communication) | P2 | Client |
| QR-24 | Des systèmes externes consomment-ils l'API ou l'extraction d'évaluation? | FONC-T03, DYN-03 | P1 | Client |
| QR-25 | L'interface doit-elle être bilingue (français et anglais)? | FONC-T03, Charte | **P0** | Client |
| QR-26 | Où afficher la volumétrie de la section 12? | FONC-P12 | P2 | Client |
| QE-01 à QE-09 | Décisions internes (qualité, sécurité, ergonomie) | — | — | Équipe |

---

## A. Listes de valeurs administrées par l'établissement (DYN-03, FONC-T03)

Besoin métier commun : l'établissement adapte ses listes (types, motifs, catégories) **sans
livraison**, tandis que le code ne décide que sur des **attributs** de chaque valeur
(ADR-0004). Quatorze listes sont déjà administrables; deux restent dans le code.

### QR-01 — Règles d'alerte communes ou propres à chaque établissement?

| | |
|---|---|
| **Question** | Les règles d'alerte de télésurveillance (seuils MPOC, IC, etc. et leur niveau de gravité) sont-elles **les mêmes pour tous les établissements** — fixées par la plateforme ou par un cadre provincial — ou **chaque établissement** les adapte-t-il? |
| **Exigence** | FONC-T03 « Aucune liste métier en dur »; DYN-03 référentiels du tenant (protocoles de télésurveillance). Recoupe **QM-04** (priorités fixées par le MSSS ou par l'établissement). |
| **Besoin métier** | Les niveaux d'alerte décident de la priorité dans la file, du délai de prise en charge et de l'escalade : une règle commune garantit un même filet de sécurité partout; une règle propre permet d'adapter les seuils à la clientèle. |
| **Constat** | Les règles d'alerte sont aujourd'hui **communes** à tous les établissements. Rendre les niveaux de gravité administrables par établissement est impossible tant qu'une règle commune ne peut désigner la valeur d'un établissement : une alerte pourrait ne plus se lever chez l'établissement dont la valeur manque. |
| **Options** | (a) Règles communes, niveaux fixés par la plateforme (les niveaux restent dans le code, motif consigné). (b) Chaque établissement possède ses règles, copiées d'un gabarit commun puis adaptables. (c) Règles communes adoptées explicitement par l'établissement, qui peut les compléter. |
| **Choix provisoire** | (a) — niveaux dans le code, migration suspendue (seule liste « à migrer » hors rôles). |
| **Prio / Dest.** | P1 · Client |

### QR-02 — Les rôles de départ sont-ils modifiables?

| | |
|---|---|
| **Question** | Les rôles livrés au départ (intervenant, pilotage, inscription, parc, extraction, administration, usager, proche, milieu de vie) doivent-ils pouvoir être **renommés, modifiés ou retirés** par l'établissement, ou rester des gabarits fournis auxquels s'ajoutent les rôles qu'il compose? |
| **Exigence** | DYN-04 rôles dynamiques (US-204); FONC-T03. Recoupe **QM-32** (gabarits provinciaux) et **QM-33** (qui administre). |
| **Besoin métier** | Correspondre exactement à l'organisation de chaque établissement (titres d'emploi, partage des tâches) sans perdre les garanties que portent les rôles de départ (accès minimal, séparation des fonctions). |
| **Constat** | L'établissement compose déjà ses propres rôles à partir des permissions, avec une portée « établissement » ou « équipe ». Les rôles de départ, eux, restent définis dans le code (dernière liste « à migrer »). |
| **Options** | (a) Gabarits fixes + rôles composés (situation actuelle). (b) Rôles de départ entièrement administrables, avec un garde-fou empêchant de retirer le dernier administrateur. |
| **Choix provisoire** | (a). |
| **Prio / Dest.** | P1 · Client |

### QR-03 — Valeurs par défaut des listes administrées

| | |
|---|---|
| **Question** | Valider le comportement d'une valeur **ajoutée par l'établissement sans réglage particulier**. Nous avons retenu, partout, le choix le plus prudent : |
| | • *Nature d'appel* : réservée à l'équipe (l'usager ne peut pas l'utiliser pour appeler). |
| | • *Niveau d'urgence* d'une consultation : exige une suite décidée avant la clôture. |
| | • *Criticité d'allergie* : rang le plus bas; la réaction n'est exigée que si l'établissement le précise. |
| | • *Source de la médication* : n'exige pas de prescripteur (et le refuse, pour ne pas donner l'apparence d'une ordonnance). |
| | • *Motif de fermeture d'alerte* : ne compte **pas** comme faux positif dans les indicateurs. |
| | • *Type de bénéficiaire* d'un consentement : présenté comme « proche aidant ». |
| | • *Profession* : générique seulement si l'établissement l'indique. |
| **Exigence** | DYN-03, FONC-T03; FONC-T04 (valeur désactivée lisible, non supprimée). |
| **Besoin métier** | Qu'un ajout fait sans réfléchir n'ouvre aucun accès, ne fausse aucun indicateur et ne laisse aucun constat clinique sans suite. |
| **Choix provisoire** | Valeurs ci-dessus; chaque attribut reste modifiable par l'établissement, valeur par valeur. |
| **Prio / Dest.** | P1 · Client (direction clinique, PRP pour le type de bénéficiaire) |

### QR-04 — Listes laissées au code

| | |
|---|---|
| **Question** | Confirmer que l'établissement n'a **pas** à administrer ces listes, parce que chaque valeur y est posée ou traitée par le logiciel : canal de communication (chaque canal correspond à un moyen d'envoi), titre du correspondant (calculé), origine d'une tâche et source d'une fiche d'usager (provenances enregistrées automatiquement), famille d'appareil (chaque famille a son décodeur et figure au contrat d'intégration des fabricants), séries de questions (gabarits de contenu), niveau de préoccupation (résultat de l'aide à l'interprétation). |
| **Exigence** | FONC-T03 « aucune liste métier en dur » — ces listes sont classées techniques, avec leur motif, par un test qui empêche tout ajout non justifié. |
| **Besoin métier** | Éviter qu'un établissement crée une valeur que le logiciel ne saurait pas traiter (un canal sans moyen d'envoi, un appareil sans décodeur). |
| **Prio / Dest.** | P2 · Client |

### QR-05 — À quoi sert une profession « soignante »?

| | |
|---|---|
| **Question** | L'attribut « soignante » d'une profession doit-il **décider** de quelque chose (p. ex. qui peut consigner au dossier, qui apparaît comme répondant clinique, statistiques par profession)? Aucune règle ne l'utilise aujourd'hui. |
| **Exigence** | DYN-03 (profession devenue liste administrée). |
| **Besoin métier** | Ne garder que les attributs qui servent; à défaut, le retirer. |
| **Prio / Dest.** | P2 · Client |

---

## B. Autorisations et accès (FONC-T01, DYN-04, DYN-09)

Besoin métier commun : **minimisation des accès** (Contrat 10.23.03 d) i)) — chacun ne voit et ne
fait que ce que son rôle, son équipe et l'établissement lui ouvrent.

### QR-06 — « Territoire » et « relation de soins »

| | |
|---|---|
| **Question** | L'exigence prévoit une portée par **équipe, territoire et relation de soins**. Qu'entend l'organisme par *territoire* (RLS, CLSC, secteur géographique d'intervention?) et par *relation de soins* (intervenant pivot, membre de l'équipe du plan, toute personne ayant consigné au dossier?), et d'où viennent ces données (saisies dans la plateforme, référentiel régional, dossier clinique)? |
| **Exigence** | FONC-T01 « permission + tenant + module + portée (équipe, territoire, relation de soins) », source Contrat 10.23.03 d) i). Recoupe **QM-09** (intervenant pivot) et **QM-01** (programmes). |
| **Besoin métier** | Restreindre l'accès d'un intervenant aux seuls usagers qu'il dessert, au-delà de l'équipe. |
| **Constat** | La portée **équipe** est livrée sur tout le dossier (lectures, listes, actes de soin). Le modèle ne contient aucune donnée de territoire ni de relation de soins : rien ne peut être restreint sur ces axes sans les définir. |
| **Prio / Dest.** | **P0** (le périmètre et le prix en dépendent) · Client |

### QR-07 — Rapports et utilisation de la plateforme

| | |
|---|---|
| **Question** | (1) L'intervenante doit-elle consulter les **rapports** (catalogue), ou seulement le pilotage et l'extraction? (2) L'écran d'**utilisation de la plateforme** (indicateur d'utilisation de la solution) doit-il rester disponible même si l'établissement n'active pas le module de rapports? |
| **Exigence** | DYN-09 navigation par permission (US-105); FONC-T01. |
| **Choix provisoire** | (1) Pilotage et extraction seulement (l'intervenante n'avait pas accès en pratique). (2) Oui : l'écran relève du socle de la plateforme. |
| **Prio / Dest.** | P1 · Client |

### QR-08 — Ce qu'un proche consenti peut lire d'une synthèse

| | |
|---|---|
| **Question** | Un proche aidant consenti doit-il lire la **synthèse clinique complète** produite par l'aide à l'interprétation, ou seulement l'**extrait validé** destiné à l'usager? Et un compte qui reçoit d'un administrateur une permission professionnelle (p. ex. un proche à qui l'on confie un rôle) doit-il être traité comme un professionnel? |
| **Exigence** | FONC-T01; FONC-S13 (validation humaine des sorties d'IA, Contrat 10.26.04 e). |
| **Besoin métier** | Protéger l'usager d'une information clinique brute non relue, tout en informant le proche. |
| **Choix provisoire** | Extrait validé seulement; toute personne qui porte la permission est traitée selon cette permission (règle déjà en vigueur pour la consultation du dossier). |
| **Prio / Dest.** | P1 · Client (PRP, direction clinique) |

### QR-09 — Réponses aux questionnaires et espace usager vus par l'équipe

| | |
|---|---|
| **Question** | Un membre d'équipe doit-il pouvoir **répondre à un questionnaire à la place de l'usager** (p. ex. lors d'un appel) et **voir l'espace de l'usager** tel que celui-ci le voit? |
| **Exigence** | FONC-T01. |
| **Choix provisoire** | Fermés aux rôles limités à l'équipe (refus par défaut), ouverts aux rôles de départ comme avant. |
| **Prio / Dest.** | P2 · Client |

---

## C. Modules désactivés (FONC-T06)

Besoin métier commun : un module désactivé disparaît de l'interface et refuse ses accès **sans
détruire ses données** (réactivation et export toujours possibles — propriété des données 10.09).

### QR-10 — Application mobile sans l'espace usager

| | |
|---|---|
| **Question** | Les onglets *Mesures*, *Questions* et *Santé* de l'application mobile s'appuient à la fois sur leur module et sur l'**espace usager**. Si l'établissement désactive l'espace usager, ces onglets doivent-ils disparaître (notre recommandation), ou l'espace usager est-il considéré comme toujours actif dès qu'un de ces modules l'est? |
| **Exigence** | FONC-T06 (US-105). |
| **Constat** | Aujourd'hui ces onglets restent visibles et échouent si l'espace usager est désactivé. |
| **Prio / Dest.** | P2 · Client |

### QR-11 — « Mon compte »

| | |
|---|---|
| **Question** | L'écran « Mon compte » (profil, mot de passe, second facteur, accès) doit-il rester disponible **quel que soit** le module actif? Il dépend aujourd'hui du module de gestion des usagers. |
| **Exigence** | FONC-T06. |
| **Recommandation** | Le rattacher au socle de la plateforme (toujours actif). |
| **Prio / Dest.** | P2 · Client |

### QR-12 — Liens vers la fiche d'un usager

| | |
|---|---|
| **Question** | Si l'établissement n'active pas le module **dossier de santé** (auquel la fiche de l'usager appartient), les liens vers cette fiche depuis le tableau de bord, la cohorte et les tâches doivent-ils être masqués, ou la fiche doit-elle relever d'un module toujours actif? |
| **Exigence** | FONC-T06. |
| **Prio / Dest.** | P2 · Client |

---

## D. Paramètres de l'établissement (DYN-05)

### QR-13 — Numérotation

| | |
|---|---|
| **Question** | L'exigence cite la **numérotation** parmi les paramètres propres à chaque établissement. Quels objets doivent être numérotés (dossiers, demandes de services, épisodes, documents remis?), selon quel format (préfixe d'établissement, année, séquence, remise à zéro annuelle?) et ce numéro remplace-t-il un numéro existant (numéro de dossier de l'établissement, NAM)? |
| **Exigence** | DYN-05 « paramètres typés par tenant (délais, seuils, fuseau, numérotation) », US-205. |
| **Constat** | Aucune source de l'AO ne définit cette numérotation; rien n'a été inventé. Délais, seuils et fuseau sont livrés. |
| **Prio / Dest.** | **P0** · Client |

### QR-14 — Jour affiché à l'écran

| | |
|---|---|
| **Question** | Les dates proposées à l'écran (« aujourd'hui », bornes de saisie) doivent-elles suivre le **fuseau de l'établissement** ou celui du **poste de travail**? La différence n'apparaît que pour une personne qui travaille depuis un autre fuseau. |
| **Exigence** | DYN-05 (fuseau de l'établissement). |
| **Choix provisoire** | Poste de travail à l'écran; le serveur applique toujours le jour de l'établissement à ce qu'il valide (échéances, activation des modules, fin de contrat, attestation). |
| **Prio / Dest.** | P2 · Client |

---

## E. Cycles de vie configurables (DYN-08)

### QR-15 — Autres entités et échéances

| | |
|---|---|
| **Question** | Au-delà des **tâches** (livré : états, transitions par permission, motif, historique), quelles entités doivent avoir un cycle de vie configurable par l'établissement — épisode de services, note, demande de services SAD, plan d'intervention? Faut-il des **échéances automatiques** (p. ex. révision du plan après N jours, relance d'une demande non traitée)? |
| **Exigence** | DYN-08 « workflows configurables versionnés » (US-208). Recoupe **QM-06** (révision des plans) et le lot SAD qui attend le Devis. |
| **Prio / Dest.** | P1 · Client (dépend du Devis) |

### QR-16 — Historique des tâches antérieures

| | |
|---|---|
| **Question** | Les tâches créées avant la conservation de l'historique n'ont que leur ligne d'ouverture (le reste n'a jamais été conservé). Est-ce acceptable, avec la mention « historique partiel »? Et un **motif** de transition limité à 512 caractères suffit-il? |
| **Exigence** | DYN-08; FONC-T02 (historique non destructif). |
| **Prio / Dest.** | P2 · Client |

---

## F. Intelligence artificielle (FONC-S13, Contrat 10.26)

### QR-17 — Des règles déterministes sont-elles de l'IA?

| | |
|---|---|
| **Question** | L'aide à l'interprétation peut rédiger ses lectures de deux façons : par des **règles fixes** (comparaison aux seuils publiés du protocole, table d'associations connues — mêmes données, même texte) ou par un **modèle de langage**. L'organisme considère-t-il les règles fixes comme une utilisation de l'intelligence artificielle au sens de la clause 10.26? |
| **Exigence** | FONC-S13 gouvernance de l'IA, Contrat 10.26.02 a) (autorisation écrite), 10.26.04 c) (registre des usages), 10.26.04 e) (validation humaine). Le contrat ne définit pas « système d'IA ». Recoupe **Q (questions.md §11)** sur l'usage de l'IA. |
| **Besoin métier** | Savoir quelles fonctions exigent l'autorisation écrite de l'établissement avant usage. |
| **Choix provisoire** | Règles fixes : pas de l'IA, libres, mais déclarées au registre des usages par transparence. Modèle de langage : refusé sans autorisation écrite en vigueur (ADR-0020). |
| **Prio / Dest.** | **P0** · Client |

### QR-18 — Portée d'une autorisation d'IA

| | |
|---|---|
| **Question** | Une autorisation écrite d'utiliser l'IA vaut-elle pour **tous** les usages de la plateforme (assistant de l'usager, rédaction des lectures cliniques), ou chaque usage exige-t-il une autorisation dont la **finalité** le couvre? Les établissements qui utilisaient déjà l'assistant avant l'ouverture du registre doivent-ils fournir une autorisation écrite pour continuer? |
| **Exigence** | FONC-S13, Contrat 10.26.02, 10.26.03 (restriction, retrait). |
| **Choix provisoire** | Une autorisation en vigueur couvre tous les usages soumis; les établissements déjà actifs sont maintenus et signalés « actif sans autorisation enregistrée ». Si la plateforme passe à la rédaction par modèle de langage, un établissement sans autorisation perd cette rédaction : à annoncer avant toute bascule. |
| **Prio / Dest.** | P1 · Client |

---

## G. Destruction des données (FONC-S06, FONC-S07, Contrat 10.23.06)

### QR-19 — Effacement cryptographique

| | |
|---|---|
| **Question** | Pour rendre les données irrécupérables **y compris dans les sauvegardes**, nous proposons de chiffrer les renseignements par établissement et de détruire la clé en fin de contrat (ADR-0015). Il nous faut : (1) l'**inventaire** des colonnes à chiffrer, validé par la personne responsable de la protection des renseignements personnels; (2) le **service de gestion des clés** accepté (hébergé au Canada) et la politique de **séquestre**; (3) la **durée de conservation des sauvegardes**, qui fixe le délai au-delà duquel aucune copie en clair ne subsiste. |
| **Exigence** | FONC-S07 « destruction de fin de contrat et attestation » (NIST 800-88, portée exhaustive, attestation ≤ 60 jours, journaux 3 ans), Contrat 10.23.06 b), annexes A et C; FONC-S06 (10.23.06 a). Recoupe **questions.md** (clés de chiffrement, rétention et région des sauvegardes, suppression dans les sauvegardes et chez les sous-traitants). |
| **Constat** | La destruction logique est livrée (effacement vérifié par table, journal en ajout seul, attestation qui dit ce qui est fait **et ce qui ne l'est pas**, sessions coupées). L'effacement cryptographique n'est **pas** réalisé : l'attestation le déclare « non effectué ». |
| **Prio / Dest.** | **P0** (coût d'infrastructure et de mise en œuvre) · Client |

### QR-20 — Signature de l'attestation

| | |
|---|---|
| **Question** | Qui, chez le fournisseur, signe l'attestation de destruction, sous quelle forme (signature manuscrite numérisée, signature électronique qualifiée?), et l'organisme exige-t-il un accusé de réception signé? |
| **Exigence** | FONC-S07, annexe C du contrat. |
| **Choix provisoire** | Attestation PDF générée, champs du signataire à remplir; accusé de réception de l'organisme possible sans compte, sur preuve de l'empreinte du document. |
| **Prio / Dest.** | P1 · Client |

### QR-21 — Sessions des proches lors d'une destruction ciblée

| | |
|---|---|
| **Question** | Quand les données d'un usager sont détruites sur instruction, ses proches et le personnel de son milieu de vie gardent leur compte (ils peuvent accompagner d'autres usagers) : seul leur accès à cet usager disparaît avec ses données. Convient-il, ou leurs comptes doivent-ils être fermés s'ils n'accompagnaient que lui? |
| **Exigence** | FONC-S06, Contrat 10.23.06 a). |
| **Prio / Dest.** | P2 · Client |

### QR-22 — Compte de l'exploitant de la plateforme

| | |
|---|---|
| **Question** | Le compte qui conduit la fin de contrat d'un établissement (exploitant de la plateforme) doit-il être hébergé dans un **espace propre au fournisseur**, distinct des établissements clients? |
| **Exigence** | FONC-S07; DYN-SA-02 cycle de vie de l'établissement (« suspendu / en clôture : aucune session »). |
| **Constat** | En démonstration, ce compte est rattaché à un établissement : clôturer cet établissement couperait sa propre session (refus par défaut appliqué sans exception). |
| **Prio / Dest.** | P1 · Client (et équipe d'exploitation) |

---

## H. Communication, indicateurs et échanges de données

### QR-23 — Constat d'un appel manqué

| | |
|---|---|
| **Question** | Un appel vidéo ou audio resté sans réponse est constaté par le serveur, au plus **une minute** après l'expiration du délai de réponse, puis inscrit comme « manqué » à l'historique. Ce délai convient-il? |
| **Exigence** | Communication avec l'usager (lot FONC-P, module communication); ADR-0021. Recoupe **QM-36**. |
| **Prio / Dest.** | P2 · Client |

### QR-24 — Systèmes externes qui lisent nos données

| | |
|---|---|
| **Question** | Des systèmes de l'établissement ou du réseau consommeront-ils directement l'**API** de la plateforme ou l'**extraction des jeux d'évaluation**? Si oui, lesquels? Plusieurs champs désignent désormais une valeur de liste par son **identifiant** plutôt que par un code fixe (nature d'appel, source de médication, catégorie et criticité d'allergie, niveau d'urgence, profession, type de bénéficiaire, motif de fermeture d'alerte), et l'extraction comporte une colonne « faux positif ». |
| **Exigence** | DYN-03, FONC-T03 (conséquence des listes administrées); FONC-S12 (mises à jour sans retrait de fonction). |
| **Besoin métier** | Prévenir toute rupture d'intégration et publier un contrat d'échange stable (codes externes de chaque valeur, déjà disponibles). |
| **Prio / Dest.** | P1 · Client |

### QR-25 — Interface bilingue

| | |
|---|---|
| **Question** | L'interface doit-elle être offerte en **français et en anglais** (usagers anglophones, établissements désignés), ou en français seulement (Charte de la langue française)? |
| **Exigence** | FONC-T03 (libellés des listes déjà saisis en français et, facultativement, en anglais); règles de qualité du projet (aucune chaîne d'interface en dur). |
| **Constat** | Les libellés des listes sont bilingues; les textes des écrans sont encore écrits en français directement dans le code. |
| **Prio / Dest.** | **P0** (charge de traduction et de mise en œuvre) · Client |

### QR-26 — Volumétrie de l'établissement

| | |
|---|---|
| **Question** | Les compteurs de volumétrie (usagers recrutés et suivis, appareils actifs, en réserve, réattribués, indisponibles) sont affichés sur l'écran d'utilisation. Faut-il y ajouter les alertes et les suivis suspendus, terminés ou interrompus, et ce tableau doit-il aussi être transmis à l'organisme? |
| **Exigence** | FONC-P12 tableaux de bord (indicateurs SAD encore à préciser par le Devis). Recoupe **QM-27** (indicateurs MSSS). |
| **Prio / Dest.** | P2 · Client |

---

## I. Décisions internes (équipe)

Ces points ne sont pas à transmettre au client : ils relèvent de la qualité et de la sécurité de
la réalisation.

| # | Décision à prendre | Lien | Recommandation |
|---|---|---|---|
| QE-01 | La porte de couverture de l'interface compte les écrans importés par un test : tester un écran fait **baisser** le chiffre. | Règles qualité (≥ 96 %) | Mesurer tous les fichiers (écrans compris) avec un seuil propre aux écrans, plutôt que de décourager leurs tests. |
| QE-02 | Textes d'écran écrits en dur dans le code. | QR-25; règles qualité | Extraire les textes vers des fichiers de traduction, quelle que soit la réponse à QR-25. |
| QE-03 | L'interface web envoie encore les en-têtes d'identité de développement en production (ignorés par le serveur). | Sécurité (ADR-0022) | Les limiter au développement. |
| QE-04 | La clôture d'une consultation passe par des fenêtres `prompt` successives. | Accessibilité WCAG 2.2 AA | Formulaire accessible. |
| QE-05 | La création d'une tâche accepte une origine fournie par le client, qui pourrait fausser le décompte des tâches. | Intégrité des indicateurs | N'accepter que l'origine « manuelle » depuis l'API. |
| QE-06 | L'écran d'administration des listes affiche les attributs par leur clé technique (« estGenerique »). | Accessibilité, clarté | Libellés traduits des attributs. |
| QE-07 | Pas de verrou optimiste sur les tâches (deux modifications concurrentes ajoutent un pas). | DYN-08 | Ajouter une version à la tâche. |
| QE-08 | L'attestation déclare les connexions temps réel « non révoquées » même pour les destructions récentes (qui les ferment). | FONC-S07 | Consigner au journal d'effacement le sort des connexions temps réel. |
| QE-09 | Coût de la revalidation de chaque diffusion temps réel. | ADR-0022 | Mesurer au pilote; mettre en cache si un sujet a beaucoup d'abonnés. |
