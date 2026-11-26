# Cas d'essai — US-493 : le plan d'intervention lié à sa demande de services (de bout en bout, PostgreSQL réel)

- **Exigence** : Devis 4.2 — produire et suivre les plans requis au SAD; le plan découle de la demande de services de
  l'usager, choisie dans une liste, nommée par son libellé, et l'on navigue de l'un à l'autre.
- **Objet essayé** (ADR-0124), application démarrée sur PostgreSQL (Testcontainers), sécurité au niveau des lignes et
  filtres de sécurité compris; l'identité passe par les en-têtes du profil `test-postgres` :
  - nouvelle : `GET /api/plans-d-intervention/usagers/{usager}/demandes-possibles`;
  - modifiées : `POST /api/plans-d-intervention/usagers/{usager}` (demande vérifiée : même usager, même
    établissement, lisible par la personne), `GET /api/plans-d-intervention/usagers/{usager}/{plan}` (demande
    nommée), `GET /api/demandes/{demande}` (plans qui en découlent).
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/plans/plan-et-demande-de-services.feature`.

Chaque scénario crée son établissement, les usagères « Louise Tremblay » et « Rita Morin », une équipe dont
l'intervenante est membre, et une demande de services reçue pour chacune (« Soins infirmiers », objet « Soins de
plaie » pour Louise, « Aide à domicile » pour Rita).

| Cas | Situation de départ | Requête | Réponse attendue | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | `GET …/usagers/{louise}/demandes-possibles` par l'intervenante | 200; une seule demande, « Soins infirmiers — Soins de plaie », état « Reçue » | Seules les demandes de l'usager, nommées |
| CE-02 | — | `POST …/usagers/{louise}` avec la demande de Louise | 201; le plan relu nomme sa demande (lisible); la demande relue nomme le plan | Lien réel, lu des deux côtés par les ports |
| CE-03 | — | `POST …/usagers/{louise}` avec la demande de Rita | 422 « concerne un autre usager »; aucun plan | Même usager |
| CE-04 | Demande reçue dans un autre établissement | `POST …/usagers/{louise}` avec cette demande | 422 « introuvable dans votre établissement »; aucun plan | Même établissement, sous RLS |
| CE-05 | — | `GET …/usagers/{louise}/demandes-possibles` par un usager | 403 | Permission de rédaction des plans |
| CE-06 | — | `GET …/usagers/{inconnu}/demandes-possibles` | 404 | Usager de l'établissement |
| CE-07 | — | `GET …/usagers/pas-un-uuid/demandes-possibles` | 400 | Identifiant validé à la frontière |
