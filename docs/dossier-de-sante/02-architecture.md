# Dossier de santé — architecture de solution et architecture logicielle

**VINA TÉLÉSOIN** · complément à [l'architecture de la plateforme](../architecture-solution.md)
Analyse métier préalable : [`01-analyse-metier.md`](01-analyse-metier.md)
Décisions : [`03-adr.md`](03-adr.md)

---

## 1. Objet

Ce document décrit **où vit** le dossier de santé (architecture de solution) et **comment son code est
structuré** (architecture logicielle). Il ne réintroduit ni composant d'exécution, ni technologie, ni
mécanisme de sécurité : le dossier de santé est un **nouveau contexte métier dans le service
existant**, non un nouveau service.

Cette contrainte est délibérée et documentée en [AD-31](03-adr.md#ad-31).

---

## 2. Place dans la solution

```mermaid
graph LR
    subgraph nav["Navigateur — personnel soignant"]
        UIS["Écran « Dossier de santé »<br/>problèmes · allergies · consultations<br/>médication · chronologie"]
    end
    subgraph mob["Application mobile — usager"]
        MOBS["Ma santé<br/>(lecture seule)"]
    end
    subgraph api["telesoin-api — service unique"]
        WEB["Contrôleurs REST<br/>/api/usagers/{id}/sante/**"]
        APP["Cas d'utilisation<br/>application.sante"]
        DOM["Domaine<br/>domain.sante"]
        INFRA["Persistance JPA<br/>+ répertoire de produits"]
    end
    BD[("PostgreSQL — région Québec<br/>tables cloisonnées par établissement")]
    RX[["Répertoire des produits<br/>fichier RAMQ importé"]]

    UIS --> WEB
    MOBS --> WEB
    WEB --> APP --> DOM
    APP --> INFRA --> BD
    INFRA --> RX

    DOM -. "contexte clinique" .-> IA["Aide à l'interprétation<br/>(AD-30)"]
```

Deux flux entrants seulement, et aucun nouveau protocole :

| Flux | Origine | Nature |
|---|---|---|
| Saisie clinique | Écran soignant | HTTPS, session par témoin, jeton anti-rejeu — identique au reste de l'API |
| Répertoire des produits | Fichier de la liste des médicaments | Import **hors ligne**, périodique, sans dépendance à l'exécution |

> **Le répertoire des produits est importé, jamais interrogé en direct.** Une autocomplétion qui
> dépendrait d'un service tiers rendrait la saisie d'un médicament impossible pendant une panne de ce
> tiers — au moment précis où une infirmière consigne un traitement d'urgence. L'import périodique
> accepte un décalage de quelques semaines sur les nouveaux produits ; la saisie libre couvre ce cas
> (règle M1).

---

## 3. Découpage du domaine

Le dossier de santé forme **un contexte métier** (`domain.sante`), distinct de `domain.usager`
(identité et registre) et de `domain.suivi` (épisode de télésuivi).

```mermaid
graph TB
    subgraph sante["domain.sante — nouveau contexte"]
        PB["ProblemeDeSante<br/>(agrégat)"]
        AL["AllergieOuIntolerance<br/>(agrégat)"]
        CO["Consultation<br/>(agrégat)"]
        ME["LigneDeMedication<br/>(agrégat)"]
        SV["SignesVitaux<br/>(objet valeur)"]
        RP["ProduitDuRepertoire<br/>(objet valeur)"]
        CH["ChronologieDuDossier<br/>(vue dérivée)"]
        CO --- SV
        ME --- RP
    end

    subgraph existants["Contextes existants"]
        US["domain.usager"]
        SU["domain.suivi"]
        MS["domain.mesure"]
        AA["domain.alerte"]
        IN["domain.interpretation"]
    end

    CH -.lit.-> PB
    CH -.lit.-> CO
    CH -.lit.-> ME
    CH -.lit.-> MS
    CH -.lit.-> AA
    IN -.lit.-> PB
    IN -.lit.-> ME
    IN -.lit.-> AL
```

**Aucune flèche ne part de `domain.sante` vers un autre contexte.** Les dépendances sont inversées :
c'est la chronologie (une vue) et l'aide à l'interprétation qui lisent, et elles le font par des
**ports de lecture rendant des DTO**, jamais en atteignant les entités d'autrui — règle de
cloisonnement inter-modules du référentiel d'ingénierie.

### 3.1 Agrégats et invariants

| Agrégat | Racine | Invariants portés (voir §4 de l'analyse) |
|---|---|---|
| `ProblemeDeSante` | Le problème | P1–P5 ; le doublon P6 est arbitré par le cas d'utilisation, qui seul voit les autres problèmes |
| `AllergieOuIntolerance` | L'allergie | A1–A3 ; A4 (« aucune allergie connue ») est un **état du dossier**, porté par `StatutAllergique` |
| `Consultation` | La consultation | C1–C3, C5–C7 ; C4 (figer le contexte) est assemblé par le cas d'utilisation, qui seul lit les autres agrégats |
| `LigneDeMedication` | La ligne | M1–M4 ; M5 et M6 sont arbitrés par le cas d'utilisation |
| `ChronologieDuDossier` | — (vue) | H1–H3 |

> **La frontière est nette : ce qu'un agrégat sait de lui-même, il le vérifie ; ce qui suppose de
> connaître ses voisins revient au cas d'utilisation.** Faire porter M5 (« pas deux lignes actives
> pour le même produit ») à la ligne elle-même l'obligerait à recevoir toutes les autres lignes en
> paramètre — une signature qui ment sur ce dont l'objet a réellement besoin.

### 3.2 Ports

| Port | Opérations | Adaptateur |
|---|---|---|
| `DepotProblemes` | consigner, résoudre, marquer erronés, lire par usager | JPA |
| `DepotAllergies` | consigner, réviser, lire, lire/écrire le statut allergique | JPA |
| `DepotConsultations` | consigner, clore, rectifier, lire paginé | JPA |
| `DepotMedication` | consigner, arrêter, lire actives et historique | JPA |
| `RepertoireDesProduits` | rechercher par dénomination, lire par code | JPA sur table importée |
| `LectureDuDossierDeSante` (**port de lecture**) | résumé destiné aux autres contextes | Implémenté dans `application.sante` |

`LectureDuDossierDeSante` mérite un mot : c'est **le seul point par lequel l'aide à l'interprétation
et la chronologie atteignent le dossier de santé**. Il rend un DTO figé (`ResumeSante`), jamais les
agrégats. Sans cette contrainte, le premier besoin d'un champ supplémentaire ferait circuler
`ProblemeDeSante` dans tout le code, et le contexte cesserait d'être un contexte.

---

## 4. Modèle de persistance

Sept tables, toutes préfixées `sante_`, toutes porteuses de `etablissement`.

| Table | Clé | Colonnes marquantes |
|---|---|---|
| `sante_probleme` | uuid | `usager_id`, `etablissement`, `libelle`, `systeme_de_codage`, `code`, `constate_a`, `resolu_a`, `statut`, `precision`, `consigne_par`, `errone_motif` |
| `sante_allergie` | uuid | `substance`, `categorie`, `criticite`, `reaction`, `statut`, `revise_par`, `revise_a` |
| `sante_statut_allergique` | usager_id | `etablissement`, `statut` (`NON_DOCUMENTE`, `AUCUNE_CONNUE`, `DOCUMENTE`), `declare_a`, `declare_par` |
| `sante_consultation` | uuid | `type`, `motif`, `realisee_a`, `consignee_a`, `auteur`, `constat`, `niveau_urgence`, `suite`, `statut`, `consultation_rectifiee`, `referentiel_code`, `referentiel_version` |
| `sante_consultation_signes` | consultation_id | un signe vital par colonne, avec unité et voie |
| `sante_consultation_contexte` | consultation_id + rang | instantané figé des problèmes actifs et de la médication au moment de la consultation |
| `sante_medication` | uuid | `produit_code`, `denomination_saisie`, `posologie`, `voie`, `debut_a`, `fin_a`, `motif_arret`, `source`, `prescripteur`, `derogation_allergie` |
| `sante_produit` | code | répertoire importé : `denomination`, `nom_generique`, `forme`, `teneur`, `actif`, `importe_a` |

Trois choix méritent leur justification :

1. **`sante_consultation_signes` est une table de colonnes typées, non un sac clé-valeur.** Une
   température sans unité est ininterprétable ; une colonne nommée l'exige, une paire clé-valeur
   l'oublie sans bruit.
2. **`sante_consultation_contexte` duplique volontairement l'information.** C'est une copie datée,
   comme les colonnes de seuil recopiées dans `alerte` (AD-03) : sans elle, réviser un problème
   réécrirait rétroactivement ce que la consultation avait constaté.
3. **`sante_produit` n'a pas de clé étrangère depuis `sante_medication`.** Un produit retiré du
   répertoire ne doit pas empêcher de relire le dossier d'une personne qui le prenait (règle M1).

Tous les index sont préfixés par `etablissement`, comme partout ailleurs — c'est ce qui rend le
cloisonnement gratuit en lecture plutôt que coûteux.

---

## 5. Interface

Un écran, cinq volets, une seule adresse : `/usagers/{identifiant}/sante`.

| Volet | Contenu | État vide |
|---|---|---|
| Problèmes de santé | actifs d'abord, résolus repliés, date et auteur | « Aucun problème consigné » + bouton de saisie |
| Allergies | criticité en premier, code couleur **doublé d'un libellé** | distingue « aucune connue » de « non documentées » |
| Consultations | liste antéchronologique, motif et conclusion, dépliable | « Aucune consultation consignée » |
| Médication | actives d'abord, arrêtées repliées avec leur motif | « Profil médicamenteux non documenté » |
| Chronologie | fusion datée de tout ce qui précède + mesures, alertes, synthèses | — |

Contraintes non négociables, appliquées à ces écrans comme aux autres :

- **SGQRI 008 3.0 / WCAG 2.2 AA, zéro violation axe-core**, dans chaque état — volet replié, volet
  déplié, formulaire ouvert, message d'erreur affiché.
- **Aucun élément ne recouvre un autre**, aux quatre largeurs de référence (390, 768, 1280, 1680 px),
  vérifié par le balayage de mise en page existant.
- **La criticité d'une allergie n'est jamais portée par la seule couleur** (WCAG 1.4.1) : le libellé
  l'accompagne toujours.
- Cibles interactives ≥ 44 px : l'écran est aussi consulté par des personnes âgées depuis leur espace.

Côté mobile, un écran **« Ma santé »** en lecture seule : problèmes actifs, allergies, médication
active, dernières consultations. Aucune saisie — le téléphone de l'usager n'est pas le lieu où l'on
consigne un diagnostic.

---

## 6. Ce que le dossier de santé apporte aux fonctions existantes

| Fonction | Apport |
|---|---|
| Aide à l'interprétation (AD-30) | Les problèmes actifs, les allergies et la médication active entrent dans `DonneesAInterpreter`. Une désaturation chez une personne dont le dossier porte « MPOC sévère » et un bronchodilatateur ne se lit pas comme chez une autre. |
| Tableau de bord des alertes | La liste des problèmes actifs s'affiche à côté de l'alerte, sans changer d'écran. |
| Édition des seuils | Le pilotage voit le dossier avant de fixer un plancher. |
| Rapports | Un rapport « problèmes de santé de la cohorte » devient possible — recalculé, jamais mis en cache (AD-26). |

---

## 7. Stratégie d'essais

| Niveau | Portée | Seuil |
|---|---|---|
| Domaine | Invariants P1–P6, A1–A4, C1–C7, M1–M6, H1–H3 | 100 % lignes et branches |
| Application | Habilitations par rôle, arbitrages inter-agrégats (P6, M5, M6, C4), cloisonnement | 95 % |
| Infrastructure | Correspondance objet-relationnel, index, import du répertoire | 80 % |
| Architecture | `domain.sante` ne dépend d'aucun autre contexte ; les autres contextes n'atteignent le dossier que par `LectureDuDossierDeSante` | exécutable |
| Cloisonnement | Chaque nouvelle adresse ajoutée à `CloisonnementMultiLocataireTest` | exécutable |
| Bout en bout | Balayage des habilitations (5 profils × écrans), accessibilité, mise en page aux 4 largeurs | zéro violation |

Le seuil global demeure **> 90 % de lignes** sur le rapport agrégé, avec cliquet. S'y ajoutent
deux portes que la couverture seule ne remplace pas.

### 7.1 Mutation — ce que la couverture ne dit pas

La couverture dit quelles lignes ont été exécutées ; elle ne dit pas si un test *aurait protesté*.
Une suite sans assertion affiche exactement le même chiffre qu'une suite qui vérifie tout. PIT
modifie le code — il inverse une condition, remplace un retour, supprime un appel — et vérifie
qu'au moins un test échoue.

| Couche | MSI exigé | Atteint |
|---|---|---|
| Domaine | ≥ 90 % | **94 %** |
| Application | ≥ 80 % | **80 %** |

Le profil est séparé (`mvn -P mutation verify`) : chaque mutant rejoue la suite, ce qui n'a pas sa
place dans le cycle courant. L'infrastructure en est exclue — son moteur n'instrumente pas un
contexte Spring sans greffon commercial (AD-47, AD-50).

### 7.2 Ce qu'un double en mémoire doit imiter

Les cas d'utilisation sont éprouvés contre des dépôts en mémoire, sans base ni conteneur. Deux
propriétés y sont indispensables, et l'une comme l'autre a d'abord manqué :

- **Copier à l'écriture et à la lecture.** Un double qui rend la référence stockée voit l'agrégat
  muter en place : un cas d'utilisation qui oublie d'appeler `enregistrer` passe le test, et le
  défaut n'apparaît qu'avec une vraie base, au premier redémarrage.
- **Savoir fuir sur demande.** Chaque cas d'utilisation revérifie que l'objet chargé appartient au
  locataire de l'appelant, après un dépôt qui filtre déjà. Cette seconde barrière n'est éprouvée
  par aucun test ordinaire — les doubles, comme la vraie base, ne rendent jamais rien d'un autre
  établissement. `DefenseEnProfondeurTest` substitue des dépôts qui fuient délibérément et vérifie
  que le refus tient malgré tout.
