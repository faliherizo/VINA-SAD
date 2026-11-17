# Dossier de santé de l'usager — analyse métier

**VINA TÉLÉSOIN** · analyse préalable à la conception
Source d'inspiration : socle applicatif existant [`angular-tra`](../../angular-tra/) (SIGCT — MSSS Québec)

---

## 1. Pourquoi ce chantier

Le télésuivi de VINA TÉLÉSOIN sait aujourd'hui répondre à la question **« que s'est-il passé cette
semaine ? »** : mesures d'objets connectés, questionnaires, alertes, adhésion, tâches, appels. Il ne
sait pas répondre à **« de quoi cette personne souffre-t-elle, et depuis quand ? »**.

Cette absence se paie à trois endroits observables :

1. **L'interprétation clinique est aveugle au contexte.** Une saturation à 88 % ne se lit pas de la
   même façon chez une personne suivie pour une MPOC sévère et chez une personne en convalescence
   post-opératoire. L'aide à l'interprétation (AD-30) reçoit aujourd'hui le *code de protocole* comme
   seul indice de la condition — un proxy grossier.
2. **L'intervenante refait le travail.** Les antécédents, la médication et les allergies sont
   redemandés à chaque appel parce que rien ne les conserve. C'est précisément ce que la fiche d'appel
   d'Info-Santé (`infosante-ng-core`) matérialise depuis des années : `antecedent`, `medication`,
   `allergieIntolerance`, et une case `consentementFichesAnterieures` pour aller relire les fiches
   précédentes.
3. **Les seuils sont posés sans le dossier.** Le pilotage clinique règle un plancher de saturation
   sans voir la liste des problèmes actifs ni le profil médicamenteux — deux éléments qui déterminent
   la valeur normale pour *cette* personne.

---

## 2. Ce que le socle `angular-tra` a déjà résolu

L'analyse du socle existant fournit un modèle métier éprouvé en production québécoise. Il est repris
là où il est juste, et écarté là où il porte des contraintes propres à Info-Santé 811.

### 2.1 Le dossier usager (`usager-ng-core`)

| Objet du socle | Contenu | Retenu ici |
|---|---|---|
| `UsagerDTO` | NAM, identité, `niveauIdent`, `statutInscriptionMedecin`, `professionnelAttitre`, RRSS | **Déjà en place** dans `domain.usager.Usager` |
| `InformationsGeneralesDTO` | `profil`, **`diagnostic`**, `conduite`, `milieuVie`, **`allergie`**, `precaution`, `commentaire` | **Éclaté** : sept champs de texte libre deviennent des objets (voir §4) |
| `MedicationDTO` | `medicament`, `actif`, `dateDebut` | **Repris et enrichi** (posologie, prescripteur, source, date de fin) |
| `TherapieDTO` | `therapie` (texte) | Repris comme *type de traitement non médicamenteux* |
| `SoinServiceDTO` | type de soin/service, `dateDebut`, `dateDesactivation`, auteurs de création/modification/désactivation | Repris — c'est le **modèle de cycle de vie** que suivent tous nos objets datés |
| `RessourceProfessionnelleSocialeDTO` | ressources autour de la personne | Hors portée immédiate (couvert par `domain.organisation`) |
| `usager-ident-histo`, `usager-comm-histo`, `usager-lieu-residence-histo` | tables d'historique par domaine | **Écarté** au profit de l'écriture seule (AD-03) : nos faits ne se réécrivent pas, donc n'ont pas besoin d'une table miroir |
| `UsagerOrganismeEnregistreurDTO` | l'organisme **enregistreur**, avec `dateDebut`, `dateFermeturePrevue`, `dateFermetureEffective`, `typeSante`/`typeSocial`, `numeroDossier` | **Central** : c'est le rattachement multi-locataire du dossier (voir §5) |
| Fusion de dossiers (`usager-fusion-*`) | rapprochement de doublons | Hors portée : notre rapprochement se fait sur le NAM à l'import |

> **La leçon la plus utile du socle est un défaut à ne pas reproduire.** `InformationsGeneralesDTO`
> range le diagnostic, les allergies et les précautions dans **sept champs de texte libre**. C'est
> commode à saisir et inexploitable ensuite : on ne peut ni filtrer une cohorte sur un problème, ni
> vérifier qu'une allergie a été relue, ni dire depuis quand un problème est actif. Le texte libre
> demeure — comme *précision* attachée à un objet, jamais comme *seul* porteur de l'information.

### 2.2 La consultation (`infosante-ng-core`)

La fiche d'appel d'Info-Santé est le modèle le plus complet d'une **consultation** dans le socle :

- **Motif** : `demandeInitiale`, `referenceRaisonTypeFicheCode`, `typeConsultation`
- **Antécédents et médication** rappelés au moment de l'appel (`ConsultationAntecedentDTO`,
  `ConsultationMedicationDTO` : `presence`, `details`, `saisieManuelle`)
- **Allergies et intolérances** : `allergieIntolerance` + `detailsAllergieIntolerance`
- **Signes vitaux** (`ConsultationManifestationSigneDemarcheAnterieureDTO`) : glycémie, température
  (valeur, unité, voie, valeur convertie), tension min/max, fréquences cardiaque et respiratoire,
  saturation (taux et précision), Glasgow, poids
- **Manifestations** : présence, détails, saisie manuelle
- **Démarches antérieures** : autosoins et traitements déjà tentés, avec leur résultat
- **Protocole appliqué** : `ProtocoleDTO` avec `refDocumentDrupal`, `versionDoc`, `titre` — le
  référentiel clinique **versionné** au moment de l'application
- **Conclusion** : `constatEvaluation`, `niveauUrgence`, `intervention`, plan d'action, orientations,
  références, `delaiAmelioration`
- **Consentements** : transmission, enregistrement, transfert de rendez-vous

Trois éléments de ce modèle sont **structurants** et repris tels quels :

1. **La consultation cite le référentiel qu'elle a appliqué, avec sa version.** Un protocole révisé
   ne réécrit pas les consultations passées.
2. **La consultation conserve les antécédents et la médication *tels qu'ils étaient déclarés à ce
   moment-là***, distincts du dossier courant. C'est ce qui permet de dire « au 3 août, elle
   déclarait ne prendre aucun anticoagulant » — même si le dossier en porte un aujourd'hui.
3. **Les signes vitaux portent leur unité et leur voie de mesure.** Une température de 38,2 n'a pas
   le même sens par voie axillaire ou rectale ; le socle le sait, et l'oublier produirait des
   comparaisons fausses.

### 2.3 Le répertoire des médicaments (`rx-ng-core`)

`MedicamentDto { produitTeneurFormeFr, nomGeneriqueFr, actif }`, alimenté par un traitement de
fichiers ZIP (`TraitementRx`, `FichierRx`, `ErreurRx`) et exposé par autocomplétion.

C'est le bon découpage : **un répertoire de référence, distinct du profil médicamenteux d'une
personne**. Nous le reprenons, en conservant le principe que la ligne de médication cite le produit
du répertoire *et* conserve la dénomination telle qu'elle a été saisie — un produit retiré du
répertoire ne doit pas faire disparaître le médicament du dossier d'une personne qui le prend
encore.

### 2.4 Le cloisonnement (`SigctOrganismeDTO` / `SigctSiteDTO`)

Le socle sépare **organisme** et **site**, l'utilisateur appartenant à un organisme, et le dossier de
l'usager étant *enregistré* à un organisme avec une date d'ouverture et de fermeture.

VINA TÉLÉSOIN porte déjà cette distinction : `IdentifiantEtablissement` (locataire) et
`domain.organisation` (territoires, points de service, équipes). Le dossier de santé s'y insère sans
nouveau concept.

---

## 3. Ce que demande l'utilisateur, traduit en objets métier

| Demande | Objet métier | Question à laquelle il répond |
|---|---|---|
| « la fiche maladie d'un patient » | **Problème de santé** (liste de problèmes actifs et résolus) | De quoi cette personne souffre-t-elle, depuis quand, et qui l'a consigné ? |
| | **Allergie ou intolérance** | Que ne faut-il jamais lui administrer ? |
| « ses listes de consultations maladie » | **Consultation** | Qui l'a vue, pourquoi, qu'a-t-on constaté, qu'a-t-on décidé ? |
| « les médicaments prescrits » | **Ligne de médication** + **répertoire des produits** | Que prend-elle aujourd'hui, à quelle dose, prescrit par qui, depuis quand ? |
| « historiques du santé » | **Chronologie du dossier** (vue dérivée) | Que s'est-il passé, dans l'ordre, tous types confondus ? |

---

## 4. Règles métier retenues

Chaque règle est écrite pour être **exécutable** : elle deviendra un invariant du domaine et un essai,
non une phrase de spécification.

### 4.1 Problème de santé

| # | Règle | Pourquoi |
|---|---|---|
| P1 | Un problème porte un **libellé**, une **date de constatation** et un **auteur**. | Un problème sans date ne se situe pas dans l'histoire de la personne ; sans auteur, il n'est imputable à personne. |
| P2 | Le codage (CIM-10 / SNOMED CT) est **facultatif mais conservé** quand il existe. | Exiger un code ferait saisir un code approximatif ; ne pas le prévoir interdirait toute analyse de cohorte. |
| P3 | Un problème est **actif** ou **résolu**. Le résoudre exige une date de résolution ≥ date de constatation. | « Résolu sans date » ne permet pas de dire si l'épisode couvre la période analysée. |
| P4 | Un problème ne s'efface pas ; une saisie erronée se **marque comme telle**, avec un motif. | Écriture seule (AD-03). Un diagnostic effacé rend incompréhensible la décision qui s'y appuyait. |
| P5 | La date de constatation ne peut pas être postérieure à maintenant. | Un problème constaté « demain » se range au mauvais endroit dans la chronologie, et personne ne le voit. |
| P6 | Deux problèmes actifs de **même code** chez la même personne sont refusés. | Le doublon fait compter deux fois la même personne dans une cohorte. Sans code, le doublon est possible : le libellé libre n'est pas une identité. |

### 4.2 Allergie et intolérance

| # | Règle | Pourquoi |
|---|---|---|
| A1 | Une allergie porte une **substance**, une **catégorie** (médicament, aliment, environnement, autre) et une **criticité** (légère, modérée, sévère, potentiellement fatale). | La criticité change la conduite ; la ranger dans un texte libre la rend invisible à toute alerte. |
| A2 | Une allergie **potentiellement fatale** ne peut pas être consignée sans description de la réaction observée. | C'est l'information qui permet à un soignant de juger ; « allergie sévère » seul n'aide personne. |
| A3 | Une allergie se **révise** (infirmée, requalifiée), elle ne s'efface pas. | Une allergie infirmée par un allergologue reste un fait du dossier. |
| A4 | Le dossier distingue **« aucune allergie connue »** de **« allergies non documentées »**. | Ce sont deux situations cliniques opposées, et l'absence de ligne les confond aujourd'hui. |

### 4.3 Consultation

| # | Règle | Pourquoi |
|---|---|---|
| C1 | Une consultation porte une **date de réalisation**, un **type** (téléconsultation, visite à domicile, appel de suivi, consultation en établissement, appel d'urgence), un **motif** et un **auteur**. | Ce sont les quatre colonnes de toute liste de consultations. |
| C2 | Une consultation **conserve les signes vitaux relevés**, avec leur unité et, pour la température, la **voie de mesure**. | Repris d'Info-Santé : 38,2 axillaire ≠ 38,2 rectal. |
| C3 | Une consultation cite le **référentiel appliqué avec sa version**, quand un référentiel a été appliqué. | Repris d'Info-Santé (`ProtocoleDTO.versionDoc`). Un référentiel révisé ne réécrit pas les consultations passées. |
| C4 | Une consultation **fige** les problèmes actifs et le profil médicamenteux **au moment où elle a lieu**. | C'est la seule façon de dire ce qui était su au moment de la décision. |
| C5 | Une consultation conclut : **constat**, **niveau d'urgence retenu**, **suite décidée**. Une consultation sans conclusion demeure *en cours*. | Une liste de consultations sans conclusion est un journal d'appels, pas un dossier. |
| C6 | Une consultation ne se modifie pas après clôture ; une correction produit une **consultation rectificative** qui désigne la précédente. | Même règle que `NoteIntervention` (AD-24). |
| C7 | La date de réalisation ne peut pas être dans le futur, ni antérieure de plus de 90 jours à la saisie. | La saisie différée existe (le socle la prévoit : `saisieDifferee`, `dateFinSaisieDifferee`) ; au-delà, c'est une erreur de frappe d'année. |

### 4.4 Médication

| # | Règle | Pourquoi |
|---|---|---|
| M1 | Une ligne cite un **produit du répertoire** *et* conserve la **dénomination saisie**. | Un produit retiré du répertoire ne doit pas faire disparaître un médicament que la personne prend encore. |
| M2 | Une ligne porte **posologie**, **voie**, **date de début**, **source** (prescription, déclaration de l'usager, relevé pharmacie) et **prescripteur** si la source est une prescription. | La source change le degré de confiance ; les confondre ferait tenir pour prescrit ce que la personne a déclaré. |
| M3 | Une ligne **active** n'a pas de date de fin ; l'arrêter exige une date de fin et un **motif d'arrêt**. | « Pourquoi a-t-elle cessé son diurétique ? » est la question qui suit toute décompensation. |
| M4 | La date de fin ne peut pas précéder la date de début. | Invariant élémentaire ; sans lui, la durée de traitement devient négative dans les extractions. |
| M5 | Deux lignes **actives** pour le même produit sont refusées. | Duplication de dose : le défaut le plus dangereux de tout profil médicamenteux. |
| M6 | Une ligne dont le produit figure parmi les **allergies** de la personne est refusée, sauf **dérogation motivée** consignée. | Refuser sèchement serait faux — la désensibilisation existe — mais laisser passer en silence serait pire. |

### 4.5 Chronologie

| # | Règle | Pourquoi |
|---|---|---|
| H1 | La chronologie est une **vue dérivée**, jamais une table tenue à jour en parallèle. | Même raison qu'AD-26 pour les rapports : une chronologie qui contredirait le dossier ferait douter des deux. |
| H2 | Elle rassemble problèmes, allergies, consultations, médication, mesures, alertes et synthèses d'aide à l'interprétation, dans l'ordre de leur **survenue clinique**, non de leur saisie. | La saisie différée existe ; ordonner sur la saisie produirait une histoire fausse. |
| H3 | Chaque entrée porte l'**auteur** et la **date de saisie**, en plus de la date clinique. | C'est ce qui distingue « l'événement a eu lieu le 3 » de « on l'a su le 9 ». |

---

## 5. Cloisonnement multi-locataire

Le dossier de santé **n'introduit aucun mécanisme nouveau** : il applique les trois barrières
existantes (AD-05).

| Barrière | Application au dossier de santé |
|---|---|
| Signature des cas d'utilisation | Tout cas d'utilisation reçoit un `ContexteAutorisation` ; l'établissement n'est jamais lu d'une requête. |
| Persistance | Chaque table porte `etablissement` ; chaque lecture filtre dessus, chaque index le préfixe. |
| Tests d'architecture | `CloisonnementMultiLocataireTest` est étendu aux nouvelles adresses : lecture croisée, écriture croisée, lecture par identifiant connu. |

Deux règles propres au dossier de santé s'y ajoutent :

- **T1 — le dossier de santé appartient au locataire, pas à la personne.** Une même personne suivie
  dans deux établissements a deux dossiers. C'est le modèle du socle (`UsagerOrganismeEnregistreur`),
  et il est juste : le dossier reflète ce que *cet* établissement a constaté et consigné.
- **T2 — aucun agrégat inter-locataires n'existe.** Les rapports et extractions demeurent bornés à
  l'établissement du contexte, y compris pour les nouveaux objets.

---

## 6. Qui fait quoi

| Rôle | Problèmes | Allergies | Consultations | Médication | Chronologie |
|---|---|---|---|---|---|
| `ROLE_TS_INTERVENANT` | consigne, résout, corrige | consigne, révise | consigne, conclut, rectifie | consigne, arrête | consulte |
| `ROLE_TS_PILOTAGE` | consulte | consulte | consulte | consulte | consulte |
| `ROLE_TS_INSCRIPTION` | consulte | consigne à l'inscription | — | — | consulte |
| `ROLE_TS_USAGER` (son dossier) | consulte | consulte | consulte | consulte | consulte |
| `ROLE_TS_PROCHE` / `ROLE_TS_MILIEU_VIE` | consulte **si consentement de consultation** | idem | idem | idem | idem |
| `ROLE_TS_PARC`, `ROLE_TS_EXTRACTION`, `ROLE_TS_ADMINISTRATION` | aucun accès | aucun accès | aucun accès | aucun accès | aucun accès |

> **Le pilotage clinique lit et ne consigne pas** — même distinction qu'ailleurs dans la plateforme :
> régler des protocoles n'est pas soigner.

---

## 7. Ce qui reste hors portée

Nommé pour éviter que l'absence passe pour un oubli :

- **Prescription électronique** (transmission à une pharmacie, signature, DSQ-Rx). Le dossier
  *consigne* ce que la personne prend ; il ne prescrit pas.
- **Interactions médicamenteuses.** Elles supposent une base de connaissances tenue à jour et
  certifiée. La règle M6 couvre le seul cas que le dossier peut trancher seul : le produit figure
  parmi les allergies déclarées.
- **Fusion de dossiers en doublon.** Le rapprochement se fait sur le NAM à l'import.
- **Codification obligatoire.** Le codage reste facultatif tant qu'aucun terminologie serveur n'est
  disponible.
