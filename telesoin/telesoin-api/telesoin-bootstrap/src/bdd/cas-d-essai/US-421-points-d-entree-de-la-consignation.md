# Cas d'essai — US-421 (lot D2) : points d'entrée de la consignation par champ d'exercice (de bout en bout, PostgreSQL réel)

- **Exigences** : Devis 4.1, 4.6, 4.7 — documenter selon son champ d'exercice, vérifié au serveur;
  addenda, note tardive et correction des fiches sans masquer l'original; correction motivée lorsque la
  règle du type l'exige. Sécurité : refus par défaut, cloisonnement par établissement.
- **Objet essayé** (ADR-0039), application démarrée sur PostgreSQL (Testcontainers), filtres de sécurité
  compris; l'identité passe par les en-têtes du profil `test-postgres` :
  - nouvelles : `GET /api/consignation/regles`, `PUT /api/consignation/regles/{nature}/{reference}`,
    `GET /api/consignation/comptes/{compte}/champs`, `POST /api/consignation/comptes/{compte}/champs/{champ}`,
    `POST /api/consignation/comptes/{compte}/champs/{champ}/retrait`, `GET /api/interventions/types-permis`,
    `POST /api/interventions/{note}/addenda`, `POST /api/formulaires/usagers/{usager}/fiches/{fiche}/correction`;
  - modifiées : `POST /api/interventions/usagers/{usager}` (champ vérifié),
    `POST /api/interventions/{note}/rectification` (motif selon la règle),
    `GET /api/interventions/usagers/{usager}` (addenda, note tardive, motif exigé),
    `GET /api/formulaires` (formulaires permis), `POST /api/formulaires/{code}/usagers/{usager}` (champ
    vérifié), `GET /api/formulaires/usagers/{usager}/fiches` (liens de correction).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/exercice/points-d-entree-de-la-consignation.feature`.

Chaque scénario crée son établissement, un compte « inf.bdd » (champ « INFIRMIERE ») et un compte
« ts.bdd » (champ « TRAVAILLEUR_SOCIAL »), tous deux intervenants, et l'administration « admin.bdd ».

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `PUT …/regles/TYPE_DE_NOTE/{visite}` par l'administration : champ « INFIRMIERE », motif facultatif | 200; la règle relue nomme le champ | Définition d'une règle |
| CE-02 | — | `PUT …/regles/INCONNUE/{visite}` | 400 | Nature validée à la frontière |
| CE-03 | — | `PUT …/regles/TYPE_DE_NOTE/{visite}` par une intervenante | 403 | Permission d'administration |
| CE-04 | — | `PUT …/regles/TYPE_DE_NOTE/{visite}` avec un champ inconnu | 404 | Champ = valeur du référentiel « profession » |
| CE-05 | Règle définie | `GET …/regles` par l'administration | 200; la règle y figure | Lecture des règles |
| CE-06 | — | `GET …/regles` par une intervenante | 403 | Refus par défaut |
| CE-07 | — | `POST …/comptes/ts.bdd/champs/{infirmiere}` | 200; champs du compte : « INFIRMIERE » et « TRAVAILLEUR_SOCIAL » | Attribution par l'administration |
| CE-08 | — | `POST …/comptes/ts.bdd/champs/pas-un-uuid` | 400 | Identifiant validé à la frontière |
| CE-09 | — | `POST …/comptes/ts.bdd/champs/{infirmiere}` par une intervenante | 403 | Permission d'administration |
| CE-10 | — | `POST …/comptes/inconnu.bdd/champs/{infirmiere}` | 404 | Compte de l'établissement |
| CE-11 | — | `POST …/comptes/inf.bdd/champs/{infirmiere}/retrait` | 200; champs du compte : aucun | Retrait en ajout seul |
| CE-12 | — | `POST …/retrait` par une intervenante | 403 | Permission d'administration |
| CE-13 | — | `POST …/comptes/inconnu.bdd/champs/{infirmiere}/retrait` | 404 | Compte de l'établissement |
| CE-14 | — | `GET …/comptes/inf.bdd/champs` | 200; « INFIRMIERE » | Lecture des champs d'un compte |
| CE-15 | — | `GET …/comptes/inf.bdd/champs` par une intervenante | 403 | Refus par défaut |
| CE-16 | — | `GET …/comptes/inconnu.bdd/champs` | 404 | Compte de l'établissement |
| CE-17 | Visite réservée à « INFIRMIERE » | `GET /api/interventions/types-permis` par « ts.bdd » | 200; l'appel y est, la visite non | L'écran ne propose que les types permis |
| CE-18 | — | `GET /api/interventions/types-permis` par un usager | 403 | Permission de consignation |
| CE-19 | Visite réservée à « INFIRMIERE », usager suivi | `POST /api/interventions/usagers/{u}` d'une visite par « inf.bdd » | 201 | Champ autorisé |
| CE-20 | Même règle | Même requête par « ts.bdd » | 403 | Champ vérifié au serveur |
| CE-21 | Appel consigné par « inf.bdd » | `POST /api/interventions/{note}/addenda` | 201; `GET` des notes : l'appel porte l'addenda, sans être rectifié | Addenda distinct (4.6) |
| CE-22 | Appel consigné | `POST …/addenda` au texte vide | 400 | Validation à la frontière |
| CE-23 | Appel consigné | `POST …/addenda` par un usager | 403 | Permission de consignation |
| CE-24 | — | `POST …/addenda` d'une note inconnue | 404 | Note introuvable |
| CE-25 | Appel à motif facultatif, consigné | `POST …/rectification` sans motif | 201 | Règle « motif requis » par type (4.7) |
| CE-26 | Appel sans règle, consigné | `POST …/rectification` sans motif | 422 | Motif exigé par défaut |
| CE-27 | Appel réalisé il y a trois jours | `GET /api/interventions/usagers/{u}` | 200; la note est tardive, motif de correction exigé | Note tardive signalée (4.6) |
| CE-28 | Fiche « EVAL-D2 » remplie par « inf.bdd » | `POST /api/formulaires/usagers/{u}/fiches/{f}/correction` avec motif | 201; `GET …/fiches` : l'originale est corrigée par la nouvelle, qui porte le motif | Correction de fiche par ajout (4.6, 4.7) |
| CE-29 | Fiche remplie | Correction sans motif (motif exigé par défaut) | 422 | Motif exigé (4.7) |
| CE-30 | Fiche remplie | Correction sans corps | 400 | Validation à la frontière |
| CE-31 | Fiche remplie | Correction par « ts.bdd », formulaire réservé à « INFIRMIERE » | 403 | Champ vérifié à la correction |
| CE-32 | — | Correction d'une fiche inconnue | 404 | Fiche introuvable |
| CE-33 | « EVAL-D2 » réservé à « INFIRMIERE » | `GET /api/formulaires` par « ts.bdd », puis par « inf.bdd » | 200 sans le formulaire; 200 avec | Formulaires permis |
| CE-34 | Même règle | `POST /api/formulaires/EVAL-D2/usagers/{u}` par « ts.bdd » | 403 | Champ vérifié à la saisie |

Lot D3 (Devis 4.1 et 4.9, ADR-0056) — plans et mesures sous les mêmes règles, code de formulaire vérifié contre
le catalogue, ciblage des types de plan :

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-35 | Formulaire « EVAL-D2 » publié pour l'intervenant (un établissement neuf n'en a aucun) | `GET /api/consignation/references` par l'administration | 200; les quatre natures y figurent | Catalogues apportés par les modules |
| CE-36 | — | Même requête par l'infirmière | 403 | Permission `identite.exercice.administrer` |
| CE-37 | — | `PUT /api/consignation/regles/FICHE_DE_FORMULAIRE/INEXISTANT` | 422, « n'existe pas au catalogue » | Code de formulaire vérifié contre le catalogue |
| CE-38 | PTI réservé à « INFIRMIERE » | `POST /api/plans-d-intervention/usagers/{u}` (PTI) par la travailleuse sociale, puis par l'infirmière | 403 « rédiger ce type de plan d'intervention »; puis 201 | 4.1 pour les plans |
| CE-39 | Même règle | `GET /api/plans-d-intervention/usagers/{u}/types-proposes` par la travailleuse sociale | 200; PTI non proposé, motif en clair | L'écran explique |
| CE-40 | — | Même requête par un usager | 403 | Permission `dossier-sante.plans.rediger` |
| CE-41 | GLYCEMIE réservée à « INFIRMIERE » | `POST /api/espace-usager/{u}/mesures` par la travailleuse sociale, puis par l'infirmière | 403 « saisir ce paramètre pour un usager »; puis 201 | 4.1 pour les mesures |
| CE-42 | — | `PUT /api/plans-d-intervention/ciblages/{PI}` (profession INFIRMIERE) par le pilotage; `GET …/ciblages`; types proposés et ouverture d'un PI par la travailleuse sociale | 200; ciblage relu; PI non proposé (« profession hors de : INFIRMIERE »); 422 | 4.9 pour les plans |
| CE-43 | — | Ciblage sur une profession « PLOMBIER » | 422 | Codes vérifiés |
| CE-44 | — | Ciblage, puis lecture des ciblages, par l'infirmière | 403; 403 | Permission `dossier-sante.plans.configurer` |
| CE-45 | Fiche « EVAL-D2 » remplie, puis version 1 retirée (US-620) | `GET /api/formulaires/usagers/{u}/fiches/{f}/version`, puis correction | 200 : version 1 et sa question « MODALITE »; 201 : la correction garde la version d'origine | Correction d'une fiche de version retirée (4.6) |
| CE-46 | Fiche remplie | Même lecture par un usager; fiche inconnue; identifiant illisible; « ts.bdd » quand le formulaire est réservé à « INFIRMIERE » | 403; 404; 400; 403 | Refus par défaut, champ vérifié |
