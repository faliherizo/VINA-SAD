# 11. Analyse de l'addenda no 1 (30 novembre 2026)

> **Sources.** [`addenda/ADD 1.md`](../../addenda/ADD%201.md) (questions, réponses, amendements), et les
> trois pièces réémises : [Contrat ADD1](../../addenda/Contrat%20-%20XX977349-261102%20ADD1.md),
> [Régie ADD1](../../addenda/R%C3%A9gie%20-%20XX977349-261102%20ADD1.md) et
> [Devis ADD1](../../addenda/Devis%2C%20conformit%C3%A9%20et%20bordereau%20de%20prix%20ADD1.md).
> Ces conversions servent à la recherche; les PDF et le classeur font foi.
> Réponses question par question : [reponses_addenda_1.md](../questions/reponses_addenda_1.md).
>
> **Méthode.** Comparaison mot à mot des pièces réémises avec les originales, puis comparaison cellule
> par cellule des deux classeurs. Chaque réponse est confrontée au code de `develop` (`cf190436`),
> en lecture seule, et aux états de [10_exigences_du_devis.md](10_exigences_du_devis.md).

## 1. Ce que l'addenda change dans les pièces

**Aucune exigence de conformité ne change.** Les grilles « Conformité Fonctionnelle » et
« Conformité TI » du classeur ADD1 sont identiques, cellule par cellule, à celles du classeur
d'origine. Les 181 critères restent ceux du [document 10](10_exigences_du_devis.md).
La comparaison mot à mot du Contrat et de la Régie ne trouve que les amendements annoncés, marqués « ADD1 »
dans les pièces, plus des différences d'extraction du texte (césures, espaces).

| Pièce | Changement | Effet pour nous |
|---|---|---|
| Régie, préambule | Santé Québec Bas-Saint-Laurent agit en **mandataire**. Le contrat du lot 1 est conclu avec **Santé Québec Gaspésie**, celui du lot 2 avec **Santé Québec Bas-Saint-Laurent**. | Deux contrats, deux cocontractants, deux tenants indépendants. |
| Régie 0.01.12, 0.01.17 | « Établissement Participant » = annexe A; « ORGANISME PUBLIC » = le mandataire pour l'appel d'offres, puis **le seul établissement signataire** pour chaque contrat. | Les engagements (journaux, données, IA, sécurité) se prennent envers chaque établissement séparément. |
| Régie 1.14.02 a), 1.14.03 à 1.14.05 | Adjudication **distincte par lot** au plus bas prix conforme du lot; les deux lots peuvent aller à des soumissionnaires différents; égalité tranchée par tirage **par lot**; avis d'adjudication par lot. | Le prix et la conformité se jouent lot par lot. Une offre pour un seul lot est recevable (Q1). |
| Régie et Contrat, annexe A | Lot 1 : Santé Québec Gaspésie. Lot 2 : Santé Québec Bas-Saint-Laurent. | Inchangé dans les faits; texte clarifié. |
| Contrat 0.01.11, 0.01.17 | Mêmes définitions que la Régie, par contrat. | Idem. |
| Contrat 8.01 | **Supprimée** (gestion du regroupement, obligation et interdiction des établissements participants). Aucun autre établissement ne peut adhérer au contrat. | Le modèle « ajout d'un établissement membre en cours de contrat » n'a plus d'objet (Q3). |
| Contrat 10.26.01 | Texte corrigé : **autorisation écrite préalable** pour que le FOURNISSEUR utilise tout système, outil ou service d'IA, y compris infonuagique. | Voir § 3.1 : s'applique au produit **et à nos propres outils**. |
| Contrat 15.01, 15.02 | **Chaque contrat : 4 ans fermes + 1 option d'un an**, pour les deux lots. | Remplace « lot 2 : 3 ans + 3 options » de notre analyse. |
| Contrat 16.00 | Le contrat s'applique **exclusivement** à l'organisme identifié, au fournisseur et au lot adjugé. | Plus d'établissements membres. |
| Bordereau lot 2 | Colonnes refaites : **années fermes 1 à 4**, une année optionnelle (+ 3 %); **l'année 6 optionnelle est retirée**. | Le bordereau du lot 2 se remplit sur le classeur ADD1, **obligatoirement**. |

**Dates inchangées** : dépôt le 16 décembre 2026 à 14 h; ouverture publique au même moment.
Plainte contre l'addenda : au plus tard le 1er décembre 2026. Un **second addenda** répondra aux
questions restantes.

## 2. Ce que les réponses confirment (aucun travail)

| Réponse | Critères | Ce qui existe déjà |
|---|---|---|
| Q4 — désactiver un module à la demande de l'établissement n'est pas un retrait de fonctionnalité | Contrat 13.03 d) | Activation et désactivation par établissement, tracées (US-104). |
| Q8 — authentification forte suffisante pour signer | 4.8 | Signature après preuve d'identité par acte, contenu figé par empreinte SHA-256, horodatée, journalisée (ADR-0041). **Le point ambigu « niveau de signature » de 4.8 est levé.** |
| Q9 — tous les identifiants de tous les index dans les messages HL7 du Mirth | 3.1, 5.4, 19.9 | PID-3 répété lu identifiant par identifiant, chacun avec son autorité (CX-4) (`ReglesDesSituations`, `IdentiteRecue`, ADR-0065). IPO, IPL et IPMR se déclarent comme **autorités** par établissement. |
| Q10 — courriel institutionnel privilégié | 10.1 | Canal courriel par relais SMTP de l'établissement (`PasserelleCourrielSmtp`). |
| Q11 — fédération à l'implantation | 18.1, 18.12 | Comptes locaux et fédération OIDC configurable par tenant (ADR sur Entra ID, doc. 16). |
| Q16, Q17 — priorités, délais et garde paramétrables | 2.1 à 2.5 | Priorités au référentiel, délais cibles par établissement (`DelaiCible`, ADR-0029). |
| Q20 — intervenant pivot | 2.7, 5.12 | Rôle d'affectation « Intervenant pivot » exclusif au référentiel; transferts et remplacements sans perte (ADR-0044). |
| Q21 — consentement et représentant légal, sans champs dédiés | 3.2 | Notes au dossier, personnes-ressources. |
| Q28 — répit au dossier, dossier distinct possible pour le proche | 3.2 | Tout proche peut être inscrit comme usager. |
| Q30, Q31 — pas de réception DSIE, médication saisie | 3.1, 3.2 | Profil médicamenteux saisi (`TenirLeProfilMedicamenteux`); rien à recevoir. |
| Q32 — horaires gérés dans la solution | 5.1 | Lot E1 (ADR-0033). |
| Q35 — pas de messagerie avec l'usager; Teams non imposé | 8.4, 10.1 | Échanges avec les partenaires (ADR-0047, ADR-0089). La messagerie usager existante reste un module facultatif. |
| Q36 — journaux exportables, sans compte d'auditeur | 16.16 | Export du journal (`ExporterLeJournal`). |
| Q38, Q39 — ni transfert entre établissements ni paramétrage commun | 1.2, 1.3 | Un tenant par établissement, sans paramétrage partagé : c'est déjà le modèle. |

## 3. Ce que les réponses changent

### 3.1 Contractuel et soumission (documentation)

1. **IA — Contrat 10.26.01 (Q2).** L'autorisation écrite vaut pour l'IA **dans le produit** (déjà
   bloquée sans autorisation : module `ia-assistance` inactif par défaut, ADR-0016, ADR-0027) **et
   pour les outils du fournisseur** : assistants de programmation, transcription, outils infonuagiques
   à fonctions d'IA employés pour exécuter le contrat. À faire : déclarer ces outils dans la
   soumission (critère 21.1, inventaire) et prévoir, dès le début du contrat, une **demande
   d'autorisation écrite** de leur usage. D'ici là, aucun renseignement de l'organisme ne doit passer
   par un tel outil.
2. **TGV (Q5).** Si la solution n'est pas certifiée au dépôt, remplir l'**annexe 7.00** du
   Formulaire de soumission (mesures, échéancier, date prévue). Preuve de certification à remettre
   **au début du contrat**, et maintenue pendant tout le contrat.
3. **Durée et prix.** Lots 1 et 2 : 4 ans fermes + 1 option d'un an (+ 3 %). Bordereau du lot 2 :
   **classeur ADD1 obligatoire**.
4. **Formation des administrateurs fonctionnels (Q34).** À chiffrer et à décrire : pilotes et
   copilotes de chaque établissement, autonomie sur les listes, rôles, formulaires et cycles de vie.
5. **Périmètre retiré.** Télésurveillance et objets connectés (Q14), transfert entre établissements
   (Q38), paramétrage commun (Q39), adhésion d'établissements (Q3, Contrat 8.01 supprimée), réception
   automatique des références hospitalières (Q30), alimentation par le DSQ (Q31), messagerie avec
   l'usager (Q35, non exigée). **Ces fonctions ne sont ni chiffrées ni présentées comme réponse à un
   critère.** Elles restent dans le produit, désactivables par établissement, sans être offertes.

### 3.2 Écarts fonctionnels → stories

Chaque story suit la démarche du projet : fiche d'analyse et cas BDD d'abord, essais (unitaires,
intégration sur PostgreSQL réel, e2e avec données JSON), ADR si une décision structure, puis
vérification complète avant la poussée sur `develop`. Numéros réservés : **US-554 à US-566**,
**ADR-0166 et suivants**, **Liquibase 204 et suivants**.

| Story | Réponse | Critères | Écart constaté au code (`cf190436`) | Prio |
|---|---|---|---|---|
| **US-565** Prise en charge SAD indépendante de la télésurveillance (ADR-0166) | Q14 | 2.7, 4.2, 4.8, 5.6, 5.12, 19.13 | **Couplage structurel**. Le dossier de santé, les plans, les signatures, la tournée et la communication exigent le module `telesurveillance`, et les rapports exigent `objets-connectes`. La portée d'équipe du dossier vient de l'épisode de suivi, qui **exige un protocole de télésurveillance**. Désactiver ce qui est hors périmètre couperait le SAD. Décision : protocole facultatif, module `prise-en-charge` séparé, dépendances corrigées, migration des permissions. | P0 |
| **US-564** Programmes-services et prestataires du cadre normatif | Q12, Q37 | 1.2, 8.3, 12.1 | Référentiel `programme` semé de 3 valeurs (SAPA, DP-DI-TSA, santé physique). Il manque DP et DI-TSA **séparés**, **soins palliatifs**, **santé mentale** et **services généraux**. Types de prestataires : EÉSAD, RPA, RI, RTF, autre fournisseur. Il manque **ASSS** (aide interne) et **AAD** (ex-CES). | P0 |
| **US-554** Statistiques à I-CLSC en HL7 v2.x vers Mirth, repli par fichier | Q6, Q7, Q22, Q23 | 2.6, 19.x | Lot J2 (ADR-0064) : lots **TSI1 par SFTP**, format d'hypothèse. Il manque la **transmission directe en HL7 v2.x** par MLLP vers l'engin Mirth, avec **repli par fichier**. Il faut aussi limiter les statistiques aux **interventions directes ou indirectes SAD** des intervenants assignés : une demande créée n'en produit pas. | P0 |
| **US-555** Note signée hors ligne (ADR-0171) | Q24 | 6.8, 6.9, 4.8 | L'application mobile documente et met en file les notes hors ligne (Lot F, ADR-0050, ADR-0078), mais **ne les signe pas** : aucune empreinte ni attestation de signataire n'est faite sur l'appareil. | P0 |
| **US-556** Circuit de signatures par groupes ordonnés, selon le type de plan | Q18, Q25 | 4.8, 4.2 | Une règle par type de document : signature de l'auteur, **une** cosignature, **une** approbation. Il manque **N étapes ordonnées par groupe** (matrice de l'établissement), et des règles **par type de plan** (PI, PSI, PTI) plutôt que pour « version de plan » en général. | P1 |
| **US-558** Milieu de vie au dossier, lieu d'intervention par défaut | Q15 | 3.2, 5.2, 8.3 | « Milieu de vie » n'existe que comme titre de **consentement**. Le dossier ne dit pas où vit l'usager (domicile, RPA, RI, RTF…), et la planification n'en tire pas le lieu. | P1 |
| **US-559** Heures autorisées CES/AAD | Q27, Q37 | 7.4, 8.3 | Les services autorisés et leur rapprochement existent (ADR-0043), et l'EÉSAD confirme au portail (ADR-0047). Mais **aucune allocation d'heures AAD** n'est représentée au dossier. Les heures effectuées restent hors solution, par décision de l'organisme. | P1 |
| **US-560** Cibles de Santé Québec : attente d'un premier service | Q33 | 2.5, 2.3, 11.2 | Le rapport `delais_des_demandes` mesure les délais des demandes **qui ont atteint un jalon**. Aucun indicateur ne compte les **usagers en attente d'un premier service**, ni la durée de cette attente, à une date donnée. | P1 |
| **US-561** Médication en SAD : administration, adhésion, effets observés | Q40 | 4.1, 3.2 | Profil médicamenteux et allergies présents. Il manque la **consignation d'une administration** (dont un acte délégué) et le **suivi infirmier** : adhésion à la prise, effets secondaires, réaction observée et suite donnée. | P1 |
| **US-557** Informations du RSIPA par fichier CSV | Q13 | 4.4, 3.2 | Aucun import RSIPA. L'OEMC et l'ISO-SMAF restent au RSIPA. La solution doit **lire un CSV** et rattacher au dossier les informations utiles (profil ISO-SMAF, date d'évaluation…), avec leur **provenance** (comme 4.4). | P1 |
| **US-562** PSI : partenaires en lecture seule | Q18 | 4.2, 8.2 | Un partenaire n'est au PSI qu'un **nom en texte libre**. Il n'a aucun accès en lecture au plan, même limité. | P2 |
| **US-563** Plan remis à l'usager : électronique ou imprimable | Q19 | 4.2 | L'écran des plans n'offre ni impression ni **PDF** d'une version de plan. | P2 |
| **US-566** Gabarits de départ « Risques à domicile » et « Équipements remis » | Q26, Q29 | 3.5, 4.9 | Les consignes de sécurité existent (3.5) et les formulaires sont configurables (A3). Mais aucun **gabarit de départ** ne reproduit le formulaire « Risques à domicile » de l'organisme, ni la consignation des équipements, aides techniques et fournitures remis. | P2 |
| **US-567** Fonctionnalités désactivables par établissement depuis l'espace super-administrateur | Q14, Q35 | 1.2, Contrat 13.03 d) | L'exploitation active ou désactive des **modules entiers** par établissement (US-104). Elle ne peut pas retirer une fonctionnalité isolée d'un module (un type de rapport, la messagerie avec l'usager, un onglet du domicile), alors que l'addenda en retire plusieurs du périmètre. | P0 |

**Ordre de traitement**, une story à la fois, chacune poussée avant la suivante : US-565 → US-567 →
US-564 → US-554 → US-555 → US-556 → US-558 → US-559 → US-560 → US-561 → US-557 → US-562 → US-563
→ US-566. Les deux premières sont courtes et retirent un risque de non-conformité visible. Les
deux suivantes portent les réponses les plus fermes de l'organisme : HL7 v2.x vers Mirth, note
signée hors ligne.

## 4. Questions issues de la réalisation tranchées

| QR | État après l'addenda |
|---|---|
| QR-01 Télésurveillance | **Répondue** : hors périmètre (Q14). |
| QR-15 Délais cibles | **Répondue en partie** : paramétrables par établissement selon les orientations du MSSS (Q16, Q17). |
| QR-24 I-CLSC, index patient | **En partie répondue** : Mirth, HL7 v2.x, repli par fichier, IPO/IPL (lot 1), IPMR (lot 2). Spécifications des messages et accès d'essai toujours attendus. |
| QR-26 Rapports et indicateurs | **Répondue en partie** : Répertoire des indicateurs de gestion du MSSS; cibles de Santé Québec (Q33). |
| QR-28 TGV au dépôt | **Répondue** : annexe 7.00 au dépôt, preuve au début du contrat (Q5). |
| QR-29 Service d'identités | **Moment répondu** : à l'implantation (Q11). Produit et protocole toujours attendus. |

## 5. Hypothèses du dossier mises à jour

| Hypothèse | Avant | Après l'addenda |
|---|---|---|
| H-08 « 10.26.01 est une erreur de copie » | Règle d'autorisation de l'IA implicite | **Confirmée et corrigée** : autorisation écrite préalable (Q2). |
| Licence multi-établissement (Contrat 1.01, 9.02, 16.00) | Ajout possible d'établissements membres | **Un contrat par lot et par établissement**, sans adhésion (8.01 supprimée, 16.00 remplacée). |
| Durée lot 2 | 3 ans + 3 options | **4 ans + 1 option** (15.01, 15.02, bordereau ADD1). |
| Télésurveillance | Module existant, peut-être dans le périmètre | **Hors périmètre** (Q14). |
| Signature 4.8 | Niveau LCCJTI à décider | **Authentification forte suffisante** (Q8). |
