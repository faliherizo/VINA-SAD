# ADR-0055 — « Intervention à deux » contrôlée à l'assignation : attribut de catégorie de consigne, nature de conflit à gravité paramétrable, natures porteuses de leur vérification

- **Statut** : Proposé
- **Date** : 2026-11-21
- **Exigences** : Devis **3.5** (« met en évidence les consignes ou interventions requises pour une prestation
  sécuritaire » — reste : la règle de planification « intervention à deux ») — lot E7, US-402
- **S'appuie sur** : ADR-0004 (référentiels, attributs lus par le code), ADR-0026 (consignes de sécurité, catégorie
  en référentiel `categorie-de-consigne-de-securite`), ADR-0040 (contrôles d'assignation, `NatureDeConflit`,
  gravité par établissement), ADR-0044 (remplacement et transfert sous les mêmes contrôles), ADR-0045 (attribut
  booléen `exclusif` d'un référentiel), ADR-0051 (port `ConsignesEnVigueur` branché à la planification),
  ADR-0035 (scénarios BDD)

## Contexte et problème

Une consigne de sécurité de catégorie « Intervention à deux » (semence d'ADR-0026) était mise en évidence partout
où l'usager apparaît — fiche, dossiers, agenda, suivi, tournée mobile (ADR-0051, ADR-0050) — mais rien
n'empêchait de planifier un intervenant seul chez cet usager. Le critère 3.5 restait partiel sur ce point.

Trois questions : comment le code sait qu'une catégorie exige deux intervenants sans lire son code; où le contrôle
s'insère; comment l'ajouter sans retoucher les contrôles existants (OCP), alors que le contrôle d'ADR-0040
enchaînait quatre `if` et que l'agenda nommait chaque nature par un `switch`.

## Facteurs de décision

- Aucune valeur de référentiel lue par son code (ADR-0004) : l'établissement renomme, ajoute ou retire une
  catégorie sans livraison.
- Un contrôle de sécurité : il vaut pour toute personne qui assigne, même si elle ne peut pas lire les consignes.
- La gravité appartient à l'établissement, comme celle des autres conflits (ADR-0040).
- Modules indépendants : la planification ne lit ni la table des consignes ni le référentiel de la fiche.
- Domaine déterministe, 100 % lignes et branches; un nouveau contrôle s'ajoute par extension.

## Options envisagées

### A. Ce qui marque la catégorie

1. **Attribut booléen `exigeDeuxIntervenants` du référentiel `categorie-de-consigne-de-securite`, semé à vrai
   sur la seule valeur `INTERVENTION_A_DEUX`** (retenue).
2. Le code de la valeur (`INTERVENTION_A_DEUX`) comparé en dur.
3. Un nombre minimal d'intervenants par catégorie (attribut entier).

### B. Où et comment contrôler

1. **Une nature de plus, `DEUX_INTERVENANTS_REQUIS`, ajoutée en fin de `NatureDeConflit`; chaque nature porte
   sa vérification (`VerificationDeConflit`) et son libellé; la situation d'assignation reçoit l'`Effectif` de
   l'occurrence — participants après l'assignation et consignes « à deux » valant ce jour-là** (retenue).
2. Un contrôle à part, hors de `ControleDeLAssignation`, appelé par chaque cas d'utilisation.
3. Un contrôle à la planification de l'intervention (nombre d'intervenants requis par intervention).

### C. Lecture des consignes

1. **Port étroit `ConsignesExigeantDeuxIntervenants` (domaine `usager`), implanté par
   `ConsignesExigeantDeuxIntervenantsDeLaFiche` sur `DepotConsignesDeSecurite` et le référentiel; consignes non
   retirées avec leur période, jugées au jour de chaque occurrence** (retenue).
2. Réutiliser `ConsignesEnVigueur` (ADR-0051).
3. Lire `DepotConsignesDeSecurite` depuis la planification.

## Décision

**A1.** `ReferentielsDeLaFiche.ATTRIBUT_EXIGE_DEUX_INTERVENANTS = "exigeDeuxIntervenants"`, déclaré booléen (défaut
faux) sur le type; semences : vrai pour « Intervention à deux », faux pour « Risque au domicile » et « Consigne de
déplacement ». Un référentiel se semant à sa première lecture, les établissements déjà semés reçoivent l'attribut
par la migration **Liquibase 098** (vrai sur le seul code `INTERVENTION_A_DEUX`, faux sinon, sans toucher une
valeur qui le porte déjà). L'écran Référentiels montre la case comme tout attribut déclaré. Option A2 écartée :
une catégorie renommée ou ajoutée par l'établissement (« Visite accompagnée ») échapperait au contrôle. Option A3
écartée : ni le Devis ni l'organisme ne parlent d'un effectif au-delà de deux; une case suffit et reste lisible.

**B1.** `NatureDeConflit.DEUX_INTERVENANTS_REQUIS` (paramètre `conflitDeuxIntervenants`, défaut **BLOCAGE**,
libellé « Une consigne de sécurité exige deux intervenants »). `VerificationDeLEffectif` lève le conflit si une
consigne « à deux » vaut le jour de l'occurrence et que l'occurrence n'aurait qu'un participant; la preuve
(`PreuveDeConflit.consignes`) dit chaque consigne en clair (« Intervention à deux : … »), et `Conflit` la porte.
Le calcul de l'effectif est dans `ControleurDesAssignations` : participants de l'occurrence, moins celui qu'on
remplace (`Placement.enRemplacement`), plus ceux qu'on ajoute ensemble — des remplaçants proposés sont des choix,
non des renforts. Assigner deux intervenants d'un coup, ou un second à une occurrence qui en a un, passe; le
remplacement et le transfert de charge (ADR-0044) gardent l'effectif et refusent de laisser un intervenant seul;
déplacer une occurrence recontrôle ses participants, donc un intervenant seul chez un usager dont la consigne
est venue depuis. Le contrôle de la gravité, la décision (`trancher` : 422 / 409 / motif consigné) et le
paramètre de module (généré depuis l'énumération) sont ceux d'ADR-0040.

**Extension par ajout (OCP).** Chaque nature porte sa vérification et son libellé :
`ControleDeLAssignation.controler` parcourt `NatureDeConflit.values()` et `LectureDeLAgenda` lit
`nature().libelle()`. Les quatre contrôles d'ADR-0040 sont devenus `VerificationDuChevauchement`,
`VerificationDeLaDisponibilite`, `VerificationDesCompetences`, `VerificationDeLaPermission`, sans changement de
comportement (mêmes essais). La prochaine nature s'ajoute par une constante et sa classe. Option B2 écartée : un
appel oublié dans un cas d'utilisation contournerait la règle, et la décision bloquer/avertir serait dédoublée.
Option B3 écartée : la consigne appartient à l'usager et a une période; une intervention planifiée avant la
consigne y échapperait.

**C1.** Le port livre `ConsigneExigeantDeuxIntervenants(enClair, debut, fin)` et `vautLe(jour)` : une série d'un an
est jugée occurrence par occurrence. Lecture d'un contrôle, non d'un affichage : elle ne requiert pas
`usager.consignes.consulter`; à qui n'a pas ce droit, la consigne se dit par sa seule catégorie. Le texte est
ramené sur une ligne. Option C2 écartée : « en vigueur aujourd'hui » et taire les consignes à qui ne les lit pas
feraient manquer le contrôle (consigne qui commence la semaine prochaine, planificateur sans droit de lecture).
Option C3 écartée : la règle « retirée » et le référentiel seraient dédoublés hors du module `usager`.

**Tables** (Liquibase **098**, PostgreSQL et H2, aucune table nouvelle) : `avertissement_accepte` admet la nature
`DEUX_INTERVENANTS_REQUIS` (contrainte refaite) et garde les consignes en cause (`consignes text`, une par ligne,
`COMMENT ON`), pour que l'avertissement accepté dise pourquoi même après le retrait de la consigne; attribut semé.
Aucune adresse nouvelle; aucun changement d'écran : le conflit s'affiche dans le flux de l'agenda et de la
continuité comme les autres (libellé, détail). Aide de la planification, de la fiche et des référentiels mise à
jour, guide du formateur régénéré.

## Conséquences

- Positives : 3.5 couvre la règle de planification, éprouvée du domaine (100 %) à PostgreSQL
  (`PlanificationSurPostgresTest` › interventionADeux, attributSemeParLaMigration), en BDD (US-402, domaine et
  application) et à l'écran (`planification-et-agenda.spec.ts`, axe-core et mise en page aux quatre largeurs).
  Les contrôles d'assignation s'étendent désormais sans retoucher l'enchaînement ni l'agenda.
- Négatives : une consigne retirée ne change rien aux assignations déjà faites (pas de recontrôle a posteriori);
  un intervenant seul déjà assigné avant la consigne le reste jusqu'au prochain geste sur l'occurrence;
  l'écran Référentiels montre la clé brute de l'attribut (« exigeDeuxIntervenants »), comme tout attribut;
  le contrôle lit les consignes d'un usager à la fois (une interrogation par usager d'un transfert en bloc).
- La route (lot H, bloqué) reste à faire pour le critère 3.5 : il reste 🟡.

## Décisions à faire valider

1. Gravité par défaut **bloquante** (consigne de sécurité); l'établissement peut n'en faire qu'un avertissement.
2. Semence : vrai sur la seule catégorie « Intervention à deux ».
3. Le contrôle vaut pour qui ne peut pas lire les consignes; la catégorie seule lui est dite.
4. Déplacer une occurrence d'un intervenant seul chez un usager dont la consigne est venue depuis est refusé
   (même règle que l'assignation).
