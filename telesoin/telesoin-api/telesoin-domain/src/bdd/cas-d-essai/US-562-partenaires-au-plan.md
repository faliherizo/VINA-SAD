# Cas d'essai — US-562 : PSI — accès en lecture seule des partenaires nommés au plan (domaine)

- **Exigence** : Devis 4.2 (« produire et suivre les plans requis au SAD, notamment […] PI, PII, PSI ») et 8.2
  (« accès partenaire sécurisé (portail) limité aux partenaires autorisés du réseau »), précisés par l'addenda 1 —
  Q18 : le **PSI peut inclure des partenaires externes**, documentés au plan et, au besoin, dotés d'un **accès
  sécurisé en lecture seule**, limité selon leur rôle et les règles de l'établissement.
- **Objet essayé** : `PartenaireAuPlan`, `AccesAuPlan`, `PorteeDeLaLecture`, `EtatDeLAccesAuPlan`,
  `RetraitAuPlan`, `PlansPourLesPartenaires.ElementDuContenu` (ADR-0178).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/partenaires-au-plan.feature`.
- **Situation de départ commune** : le PSI de Louise, en vigueur le 1er mars 2027, porte deux éléments : « Hygiène
  assurée » confié à l'« EÉSAD de la Côte », « Repas livrés » confié à la « Popote roulante ». Aujourd'hui : 10 mars
  2027.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'EÉSAD nommée au plan, rôle « Aide à l'hygiène » | Accès « éléments qui le concernent » jusqu'au 30 juin | L'EÉSAD lit « Hygiène assurée » seulement | Minimum nécessaire |
| CE-02 | Idem | Accès « plan complet »; le type de l'EÉSAD montre le plan complet | L'EÉSAD lit les deux éléments | Portée choisie par l'équipe, permise par le type |
| CE-03 | Idem | Accès « plan complet »; le type de l'EÉSAD ne montre pas le plan complet | L'EÉSAD lit « Hygiène assurée » seulement | Règle de l'établissement (ADR-0141) plus forte que la portée |
| CE-04 | Idem | Accès jusqu'au 9 mars | Refus : « La fin de l'accès va d'aujourd'hui au 2028-03-09 … » | Date de fin bornée (un an au plus) |
| CE-05 | Accès jusqu'au 30 juin | Le 1er juillet | Accès « ECHU », plus rien ne se lit | Fin d'accès |
| CE-06 | Accès en vigueur | Retrait de l'accès, motivé | Accès « RETIRE », plus rien ne se lit; un second retrait est refusé | Retrait une fois, motivé |
| CE-07 | Nomination à la personne-ressource « eesad.julie » | Lecture par « eesad.paul », du même partenaire | Rien ne se lit | Personne-ressource |
| CE-08 | Accès en vigueur | L'usager n'admet plus le partage avec les partenaires | Rien ne se lit | Consentement au partage (ADR-0028) |
| CE-09 | Nomination retirée | Accès accordé sur elle | Refus : « nommez-le de nouveau » | Accès sur nomination active |
| CE-10 | — | Nomination sans rôle | Refus : « Nommez le partenaire et son rôle au plan » | Rôle documenté au plan |
