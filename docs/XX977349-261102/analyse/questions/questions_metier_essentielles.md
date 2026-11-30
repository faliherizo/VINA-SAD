# Questions métier : l'essentiel, et ce qu'il reste à demander

> **2026-11-30 — Addenda no 1 :** l'organisme a répondu à la plupart de ces questions. Les réponses et leur effet sont dans [reponses_addenda_1.md](reponses_addenda_1.md).

> 2026-11-17. Tri des 38 questions de [questions_metier_complementaires.md](questions_metier_complementaires.md)
> selon la même règle que [questions_essentielles_reformulees.md](questions_essentielles_reformulees.md) :
> une question à l'organisme doit être **introuvable dans les documents**, **changer la soumission**
> selon la réponse, et **citer ce qui la fonde**.
>
> Toutes ces questions portent sur le périmètre clinique, que seul le **Devis** décrit. Rien ne part
> avant de l'avoir lu (voir §1 du document des questions essentielles : il est très probablement
> sur SEAO, en fichier séparé).

## 1. Le tri

| Groupe | Questions | Quand | Règle |
|---|---|---|---|
| **A. À envoyer** si le Devis est muet | 4 questions regroupant QM-01, QM-05, QM-11, QM-19, QM-28 | Avant le **8 déc. 2026** | Changent le prix ou le périmètre au dépôt |
| **B. À vérifier dans le Devis** | QM-02, QM-03, QM-04, QM-06, QM-10, QM-15, QM-16, QM-21, QM-23, QM-24, QM-25, QM-27, QM-29, QM-35, QM-36 | Dès la lecture du Devis | Si le Devis répond, on applique; s'il est muet, on fait une **hypothèse écrite** dans la soumission |
| **C. Ateliers après l'adjudication** | QM-07, QM-08, QM-09, QM-12, QM-13, QM-14, QM-17, QM-18, QM-20, QM-22, QM-26, QM-30, QM-31, QM-32, QM-33, QM-34, QM-37, QM-38 | Après l'avis d'adjudication | Questions de paramétrage : la plateforme les absorbe sans développement (référentiels, rôles, formulaires, modules) |

Le groupe C est volumineux, et c'est voulu : la plateforme a été rendue paramétrable (listes,
rôles, réglages, modules activables) précisément pour que ces réponses deviennent du paramétrage
fait avec l'établissement, et non des développements à chiffrer au dépôt.

## 2. Groupe A — les quatre questions à envoyer, si le Devis ne répond pas

Chacune change ce que nous chiffrons, au point de déplacer le prix le plus bas (Régie 1.14.02).

| # | Question | Ce que la réponse change | Fonde | Regroupe |
|---|---|---|---|---|
| A1 | Quels programmes-services la solution doit-elle couvrir (SAPA, DP-DI-TSA, santé physique, soins palliatifs à domicile), et les services d'aide (chèque emploi-service, ententes avec les EÉSAD) en font-ils partie? | L'étendue des modules à livrer et à implanter, donc le prix | Objet du contrat : « informatisation des soins à domicile » (Régie 1.01) | QM-01, QM-19 |
| A2 | L'évaluation OEMC et les profils ISO-SMAF doivent-ils être réalisés dans la solution, ou celle-ci doit-elle s'interfacer avec le RSIPA? | Développer un outil d'évaluation sous licence, ou une simple interface : l'écart de coût le plus important du périmètre | Régie 1.01 · Contrat 10.24 (propriété intellectuelle des outils) | QM-05 |
| A3 | La solution doit-elle alimenter le système I-CLSC? Si oui, par transmission directe ou par fichier remis à l'archiviste, et selon quelle version du format? | Une interface normalisée à développer et à certifier, ou non | Contrat 10.27 (la TGV couvre l'interopérabilité) | QM-11 |
| A4 | La télésurveillance à domicile (mesures transmises par des objets connectés) fait-elle partie du périmètre de cet appel d'offres? | Inclure ou non un module, ses appareils et leur soutien dans le Bordereau | Régie 1.01 · Bordereau (annexe 2.00) | QM-28 |

### Message prêt à envoyer (à joindre au message des questions essentielles, ou à part)

---

Objet : Appel d'offres XX977349-261102 — précisions sur le périmètre fonctionnel

Bonjour,

Après lecture du Devis, quatre points de périmètre restent à préciser, car ils changent
directement le prix soumis :

1. Quels programmes-services la solution doit-elle couvrir (SAPA, DP-DI-TSA, santé physique,
   soins palliatifs à domicile)? Les services d'aide (chèque emploi-service, ententes avec les
   EÉSAD) en font-ils partie?
2. L'évaluation OEMC et les profils ISO-SMAF doivent-ils être réalisés dans la solution, ou
   celle-ci doit-elle s'interfacer avec le RSIPA?
3. La solution doit-elle alimenter le système I-CLSC? Si oui, par transmission directe ou par
   fichier, et selon quelle version du format?
4. La télésurveillance à domicile par objets connectés fait-elle partie du périmètre?

Cordialement,

---

> Retirer toute question à laquelle le Devis répond. Si le Devis répond aux quatre, ne rien
> envoyer.

## 3. Groupe B — à vérifier dans le Devis

Pour chacune, noter la réponse du Devis dans la [matrice de traçabilité](../01_analyse/09_tracabilite_exigences_fonctionnelles.md).
Si le Devis est muet, inscrire dans la soumission l'**hypothèse retenue** (colonne de droite) : une
hypothèse écrite protège mieux qu'une question restée sans réponse.

| # | Sujet | Hypothèse si le Devis est muet |
|---|---|---|
| QM-02 | Usagers en RI-RTF ou RPA | Même solution; « milieu de vie » est une valeur de référentiel; accès du personnel du milieu par l'espace existant |
| QM-03 | Parcours palliatif distinct | Un cycle de vie configurable propre, sans développement |
| QM-04 | Priorités et délais d'accès | Référentiel de l'établissement, prérempli du cadre de référence du MSSS |
| QM-06 | PI, PII, PSI | Trois gabarits de formulaire, révision par cycle de vie configurable |
| QM-10 | Aptitude, représentant légal | Champs du dossier de l'usager; accès du représentant comme celui du proche |
| QM-15, QM-16 | Signature hors ligne, niveau de signature | Authentification forte et horodatage de la saisie; signature avancée hors périmètre |
| QM-21 | Services aux proches aidants | Consignés au dossier de l'usager |
| QM-23 | Référence électronique hôpital → CLSC | Saisie manuelle de la demande; interface entrante en option |
| QM-24 | Index patient de référence | Recherche et rapprochement manuels; interface en option |
| QM-25 | Source de la médication | Saisie; DSQ en option |
| QM-27 | Indicateurs MSSS obligatoires | Indicateurs SAD usuels (attente, délais, visites réalisées); extraction CSV |
| QM-29 | Transfert entre les deux établissements | Hors périmètre : deux contrats distincts, un établissement par lot |
| QM-35 | Canaux de notification autorisés | Courriel institutionnel et notification dans l'application seulement |
| QM-36 | Messagerie avec l'usager et le proche | Entre intervenants; avec l'usager si le module est activé |

## 4. Groupe C — ateliers après l'adjudication

Ne pas poser avant le dépôt. Chaque question devient une décision de paramétrage prise avec
l'établissement pendant l'implantation.

| Thème | Questions | Se règle par |
|---|---|---|
| Partenaires et documents remis | QM-07, QM-08 | Rôles invités, gabarits de documents |
| Intervenant pivot, remplacements | QM-09 | Attribut d'affectation, règle de remplacement |
| Statistiques et codes externes | QM-12, QM-13, QM-14 | Référentiels avec codes externes |
| Cosignature par ordre professionnel | QM-17 | Attributs du référentiel des professions |
| Sécurité des intervenants à domicile | QM-18 | Champs du dossier, alertes à la planification |
| Imports d'heures, équipements, horaires RH | QM-20, QM-22, QM-26 | Imports CSV, référentiels d'équipements |
| Contrat d'un établissement ajouté, modèle commun | QM-30, QM-31, QM-32 | Registre des établissements, modèles de paramétrage |
| Administration fonctionnelle | QM-33 | Rôle d'administration, formation des administrateurs |
| Désactivation de module demandée | QM-34 | Demande tracée au journal |
| Accès de l'auditeur, identité fédérée | QM-37, QM-38 | Rôle en lecture du journal, fédération déjà livrée |
