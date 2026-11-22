# Cas d'essai — US-421 et US-404 (lot D3) : plans et mesures sous les règles de consignation, ciblage des types de plan (application)

- **Exigences** : Devis 4.1 (documenter selon son rôle et son champ d'exercice — chaque catégorie
  d'information clinique) et 4.9 (plans configurables selon la profession, le rôle, le service, le programme,
  le territoire et le contexte d'intervention).
- **Objet essayé** : `AdministrerLaConsignation` (`references`, `definir` et les catalogues
  `TypesDUnReferentiel`, `FormulairesConsignables`, `ParametresConsignables`), `RedigerLesPlansDIntervention`
  (`typesProposes`, `ouvrir`, `reviser`), `TypesDePlanProposes`, `CiblerLesTypesDePlan`,
  `SaisirMesureParUsager`, sur doubles en mémoire (ADR-0056).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/exercice/consignation-des-plans-et-des-mesures.feature`.

Usagère « Rita » suivie (épisode ouvert); types de plan semés (PTI, plan de soins, PI, PII, PSI); champs
d'exercice « INFIRMIERE » et « TRAVAILLEUR_SOCIAL » attribués à l'infirmière et à la travailleuse sociale;
formulaire clinique « GRILLE-CHUTE » publié; horloge fixée au 2026-11-19 12:00 UTC. Aucune règle ni aucun
ciblage n'est semé.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CP-01 | Aucune règle pour le PTI | La travailleuse sociale ouvre un PTI | Plan ouvert | Défaut inchangé : la permission seule décide |
| CP-02 | PTI réservé au champ « INFIRMIERE » | La travailleuse sociale ouvre un PTI | Refus d'accès « rédiger ce type de plan d'intervention »; aucun plan | 4.1 : vérification au serveur |
| CP-03 | PTI ouvert, puis réservé au champ « INFIRMIERE » | La travailleuse sociale le révise; l'infirmière le révise | Refus; puis version 2 | 4.1 à chaque révision |
| CP-04 | PTI réservé au champ « INFIRMIERE » | La travailleuse sociale demande les types proposés | Le PTI n'est pas proposé, motif « réservé par l'établissement à d'autres champs d'exercice » | L'écran explique en clair |
| CP-05 | Glycémie réservée au champ « INFIRMIERE » | La travailleuse sociale saisit une glycémie pour Rita; puis l'infirmière | Refus « saisir ce paramètre pour un usager », aucune mesure; puis mesure enregistrée | 4.1 pour les mesures |
| CP-06 | — | L'administration réserve un formulaire « GRILLE-CHUT » qui n'existe pas | Refus 422 : « n'existe pas au catalogue » | Code de formulaire vérifié contre le catalogue |
| CP-07 | Le pilotage cible le PI sur la profession « INFIRMIERE » | Une travailleuse sociale demande les types proposés, puis ouvre un PI | Le PI n'est pas proposé, motif « profession hors de : INFIRMIERE »; ouverture refusée | 4.9 : ciblage des plans |
| CP-08 | — | Le pilotage cible le PTI sur une profession « PLOMBIER » inconnue | Refus : valeur inconnue de l'établissement | Codes de ciblage vérifiés |
