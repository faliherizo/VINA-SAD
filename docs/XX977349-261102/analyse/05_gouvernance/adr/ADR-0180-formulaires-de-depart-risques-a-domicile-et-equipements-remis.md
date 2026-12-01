# ADR-0180 — Formulaires de départ « Risques à domicile » et « Équipements remis »

- **Statut** : Accepté, réalisé (2026-12-01).
- **Date** : 2026-12-01
- **Exigences** : devis 3.5 et 4.9, précisés par l'addenda 1 (Q26, Q29); story US-566
- **S'appuie sur** : ADR-0026 (consignes de sécurité de la fiche), ADR-0032 (formulaires enrichis, destination
  intervenant), catalogue des séries de questions (`SerieDeQuestions`, point de départ du pilotage)

## Contexte et problème

L'addenda 1 répond que la sécurité des intervenants — risques, visite à deux, animaux, consignes d'accès — se documente
aujourd'hui au formulaire **« Risques à domicile »** du dossier (Q26), et que les équipements, aides techniques et
fournitures remis sont **consignables**, sans module de gestion ni d'inventaire — le prêt d'équipement reste à I-CLSC
(Q29). Les consignes de sécurité (3.5) et les formulaires configurables (4.9) existaient, mais aucun point de départ ne
reproduisait ces deux formulaires : le pilotage devait les recréer à partir d'une page blanche.

## Options envisagées

1. **Migration qui crée les deux formulaires dans chaque établissement.** Écartée : un formulaire publié d'office
   s'imposerait à des établissements qui ont le leur, et l'organisme n'a pas transmis son gabarit exact.
2. **Écran ou module dédié** (« Risques », « Équipements »). Écartée : Q29 exclut un module de gestion ou d'inventaire,
   et les formulaires configurables couvrent déjà la saisie, les versions, la destination et l'applicabilité.
3. **Remplir les consignes de sécurité à partir des réponses** (une réponse « visite à deux » qui crée la consigne).
   Écartée pour l'instant : la consigne est datée, motivée à son retrait et mise en évidence en tête du dossier; la
   déduire d'un formulaire en ferait deux sources du même fait. Le formulaire le rappelle dans son intention.
4. **Deux séries au catalogue des points de départ** (retenue) : le pilotage les insère dans un brouillon depuis
   « Partir d'une série clinique », les ajuste au formulaire de l'organisme, destine le formulaire à l'intervenant et le
   publie.

## Décision

1. `SerieDeQuestions` gagne `RISQUES_A_DOMICILE` (code `RISQUES-DOMICILE`) — date de l'évaluation, risques présents
   (choix multiple), visite à deux, animaux, consignes d'accès, autres précautions — et `EQUIPEMENTS_REMIS` (code
   `EQUIPEMENTS-REMIS`) — nature (équipement, aide technique, fourniture), ce qui est remis, quantité, date de la remise,
   modalité (prêté ou remis sans retour), retour prévu, consignes d'utilisation expliquées.
2. Les codes des questions n'ont que lettres et soulignés : les expressions d'affichage et de calcul (ADR-0140) les lisent
   comme des noms.
3. Ce sont des formulaires de l'intervenante : ils portent une date et un choix multiple, que l'application de l'usager
   ne rend pas; publiés pour l'usager, ils sont refusés (règle existante de `VersionQuestionnaire`). Leur intention le
   dit.
4. L'aide des consignes d'accès demande de n'inscrire ni code de porte ni emplacement de clé : ils circuleraient avec le
   dossier.

## Conséquences

- Aucune migration, aucun nouveau point d'entrée : `GET /api/questionnaires/series` et
  `POST /api/questionnaires/{code}/series/{codeSerie}` les servent déjà.
- Comme les autres séries, leurs textes sont en français; le pilotage les ajuste et les traduit dans son formulaire.
- ⛔ À confirmer par l'organisme : que ces séries reproduisent son formulaire « Risques à domicile » et ce qu'il consigne
  des équipements remis; il ajuste le brouillon sans développement.

## Preuves

- Domaine : `SerieDeQuestionsTest` (contenu des deux séries, codes, formulaires de l'intervenante); BDD
  `formulaires-de-depart-du-sad.feature` (CE-01 à CE-04).
- Application : `RedigerQuestionnaireTest.seriesDeLIntervenante` (insertion, refus pour l'usager, publication pour
  l'intervenant).
- e2e : `scenarios/formulaires-de-depart-du-sad.spec.ts` (CE-F1, CE-F2, axe-core, aucun recouvrement, quatre largeurs).
