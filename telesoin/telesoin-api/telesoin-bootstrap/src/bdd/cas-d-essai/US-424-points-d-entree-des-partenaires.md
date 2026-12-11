# Cas d'essai — US-424 : points d'entrée des partenaires, du portail et des mandats (démarrage, PostgreSQL)

- **Exigences** : Devis 2.4, 8.1 à 8.6 — voir ADR-0047.
- **Objet essayé** : `PartenairesController`, `MandatsDesPartenairesController`, `PortailPartenaireController`,
  l'orientation vers un partenaire (`DemandesController`) et la liste des occurrences du partenaire
  (`ServicesRendusController`), sur la vraie base, chaîne de sécurité comprise.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/partenaire/points-d-entree-des-partenaires.feature`.
- **Contexte** : un établissement neuf où l'EÉSAD de la Côte a une entente sur les soins infirmiers, le compte
  de Julie y est rattaché, celui de Paul à un autre partenaire, et la demande de Louise, portée par l'équipe de
  l'intervenante, est orientée vers l'EÉSAD.
- **Repères** : `{partenaire}`, `{autre}`, `{orientation}`, `{demande}`, `{mandat}`, `{signalement}`,
  `{occurrence}`, `{rattachement}`, `{type}`, `{service}`, `{ecart}`, `{realise}`, `{inconnu}`, `{lea}`, `{hier}`.

Un scénario par adresse; chacun en éprouve les réponses : succès, 400 (corps illisible), 403 (permission),
404 (portée, partenaire, autre établissement), 422 (règle métier).

| Cas | Adresse | Réponses éprouvées |
|---|---|---|
| CE-01 | `GET /api/partenaires` | 200 (pilotage), 403 (Julie) |
| CE-02 | `POST /api/partenaires` | 201 (pilotage), 400, 403 (intervenante), 422 (sans territoire) |
| CE-03 | `GET /api/partenaires/{partenaire}` | 200 (intervenante), 404 (identifiant illisible), 404 (autre établissement) |
| CE-04 | `POST /api/partenaires/{partenaire}/versions` | 200 (suspension motivée), 400, 403 (intervenante), 404 (inconnu), 422 (suspension sans motif) |
| CE-05 | `POST /api/partenaires/{partenaire}/ententes` | 201, 400, 403, 404, 422 (sans service) |
| CE-06 | `POST /api/partenaires/{partenaire}/comptes` | 201 (administration, Léa), 400, 403 (pilotage), 404 (compte inconnu), 422 (compte sans rôle partenaire) |
| CE-07 | `POST /api/partenaires/{partenaire}/comptes/{rattachement}/retrait` | 200, 400, 403, 404, 422 (déjà retiré) |
| CE-08 | `POST /api/demandes/{demande}/orientations` (vers un partenaire) | 404 (partenaire inconnu), 422 (une orientation attend déjà), 403 (inscription), 400 |
| CE-09 | `GET /api/portail-partenaire` | 200 (Julie, avis « nouvelle demande »), 403 (intervenante), 403 (compte sans rattachement) |
| CE-10 | `POST /api/portail-partenaire/orientations/{orientation}/commentaires` | 200, 400, 403, 404 (Paul), 422 (sans texte) |
| CE-11 | `POST /api/portail-partenaire/orientations/{orientation}/reponse` | 400, 403, 404 (Paul), 422 (réponse inconnue), 200 (acceptée, un mandat) |
| CE-12 | `POST /api/portail-partenaire/mandats/{mandat}/messages` | 200, 400, 403, 404 (Paul), 422 (sans texte) |
| CE-13 | `POST /api/portail-partenaire/mandats/{mandat}/signalements` | 201, 400, 403, 404 (Paul), 422 (sans description) |
| CE-14 | `GET /api/mandats-partenaires` | 200 (intervenante, message et signalement), 403 (Julie) |
| CE-15 | `POST /api/mandats-partenaires/{mandat}/messages` | 200, 400, 403 (Julie), 404 (inconnu), 422 (sans texte) |
| CE-16 | `POST /api/mandats-partenaires/signalements/{signalement}/prise-en-charge` | 200, 400, 403 (Julie), 404 (inconnu), 422 (déjà pris en charge) |
| CE-17 | `GET /api/services-rendus/partenaire/occurrences` et `POST /api/services-rendus/occurrences/{occurrence}` (partenaire) | 200 (Julie voit la visite), 403 (intervenante), 404 (Paul), 201 (Julie confirme) |
| CE-18 | `POST /api/mandats-partenaires/{mandat}/fin` | 200, 400, 403 (Julie), 404 (inconnu), 422 (déjà terminé); Julie n'écrit plus (422) |
| CE-19 | `GET /api/administration/regles-des-types-de-partenaires` (US-534, ADR-0141) | 200 (administration, fonctions et types), 403 (pilotage), 403 (Julie) |
| CE-20 | `GET /api/administration/regles-des-types-de-partenaires/{type}/versions` | 200 (administration, version d'essai), 403 (pilotage), 404 (type inconnu) |
| CE-21 | `POST /api/administration/regles-des-types-de-partenaires/{type}/versions` | 200 (seules les orientations ouvertes : Julie ne peut plus écrire, 403), 400 (réponse obligatoire absente), 403 (pilotage), 404 (type inconnu), 422 (fonction inconnue) |
| CE-22 | `GET /api/mandats-partenaires/demandes/{demande}/historique` (US-599, addenda 2 Q21) | 200 (intervenante : proposition, commentaire de Julie, acceptation, nom du partenaire), 403 (Julie), 404 (demande inconnue), 404 (identifiant illisible) |
| CE-23 | `GET /api/portail-partenaire/orientations/{orientation}/historique` (US-599) | 200 (Julie), 403 (intervenante), 404 (Paul, autre partenaire), 404 (orientation inconnue) |
| CE-24 | `POST /api/partenaires/{partenaire}/versions` puis `GET /api/partenaires/{partenaire}` (US-620, critère 8.1) | 200 : trois responsables (nom, fonction, téléphone ou courriel) gardés dans l'ordre et relus avec la fiche; 422 : onze responsables (au plus dix) |

Les règles par type (CE-19 à CE-21) : le contexte ouvre le type EÉSAD par l'adresse d'administration — un type non
réglé n'ouvrirait rien (refus par défaut, ADR-0141); CE-21 prouve, par la vraie base, qu'une fonction que la règle du
type ferme est refusée au partenaire de ce type.
