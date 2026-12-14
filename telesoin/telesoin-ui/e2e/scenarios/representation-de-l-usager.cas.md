# Cas e2e — Représentation, inaptitude et mineur (US-646)

- **Exigence** : critères 18.6 et 16.18 du devis; ADR-0263 (avenant ADR-0244) — le représentant agit par son propre
  compte, dans la portée d'un consentement de représentation, avec sa qualité, sa pièce justificative et son échéance
  de revue; l'inaptitude consignée à la fiche suspend le compte de l'usager et bloque son invitation; seuil d'âge
  paramétrable (14 ans), avis à l'équipe à l'anniversaire.
- **Écran** : la carte « Représentation et inaptitude » de la fiche (`/usagers/{id}/fiche`, intervenante), sous
  « Accès au portail ».
- **Données** : `e2e/donnees/representation-de-l-usager.json` — trois qualités du référentiel
  `qualite-du-representant` (tuteur, autorité parentale, proche aidant; attributs `exigeUnePieceJustificative` et
  `lieeALaMinorite`), les règles DYN-05 par défaut, un usager majeur (82 ans) et un mineur (12 ans), une inaptitude,
  un tuteur à revoir, un proche déjà inscrit, une invitation et son code, le refus « pièce exigée ». Côté serveur, la
  suspension du compte, le consentement de portée « représentation », la révocation à la fin, les avis à l'équipe et
  le journal sont éprouvés par les essais unitaires, les scénarios BDD `US-646` CE-01 à CE-09 et les contrats
  PostgreSQL et SQL Server.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence (320 à 1680 px, dont 360, 390, 768,
  1280 et 1680), aucun débordement ni recouvrement; cibles d'au moins 24 px (écran du personnel; la carte les porte à
  44 px).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| RE-1 | Usager majeur, ni inaptitude ni représentant | Ouvrir la fiche | Carte « Représentation et inaptitude » : âge, seuil « 14 ans », phrase des règles retenues, « Aucune inaptitude… », « Aucun représentant… »; gestes « Consigner une inaptitude », « Désigner un proche déjà inscrit », « Inviter un nouveau représentant » |
| RE-2 | Même usager | « Consigner une inaptitude », envoyer vide, puis remplir | D'abord « Inscrivez le jour du constat et sa précision. » en alerte, rien n'est envoyé; puis `POST …/representation/inaptitude` `{constateeLe, precision}` (précision rognée); annonce « Inaptitude consignée… »; la carte montre l'inaptitude et « Lever l'inaptitude » |
| RE-3 | Inaptitude en vigueur | « Lever l'inaptitude », « Oui, lever » | La question dit l'effet; `POST …/inaptitude/levee`; annonce « Inaptitude levée. »; l'inaptitude passe sous « Inaptitudes levées » |
| RE-4 | Usager inapte | « Désigner un proche déjà inscrit », trois lettres, choisir, qualité « Tuteur », pièce, « Désigner ce représentant » | Proches proposés par `GET /api/registre-usagers/proches-connus?saisie=Hél`; `POST …/representants` `{compte: "helene.cote", titre: {qualite, natureDeLaPiece, referenceDeLaPiece, echeanceDeRevue: null}}`; annonce « Hélène Côté représente l'usager. » |
| RE-5 | Mineur de 12 ans | Ouvrir la fiche; « Inviter un nouveau représentant », « Titulaire de l'autorité parentale », sans pièce, puis avec | Avertissement « L'usager n'a pas encore 14 ans… »; d'abord le refus du serveur « Une pièce justificative est exigée… » dans la région « Messages » (422), le formulaire gardé rempli; puis `POST …/representants/invitations` avec la remise en main propre; code `K7MQ 3PXW` montré une fois; annonce « Invitation émise… » |
| RE-6 | Tuteur « À revoir bientôt » | « Revoir Hélène Côté », nouvelle échéance, « Enregistrer la revue »; puis « Mettre fin… », « Oui, mettre fin » | Le formulaire reprend la qualité et la pièce; `POST …/representants/{r}/revue`; annonce « Revue enregistrée. »; la question de fin dit la révocation du consentement; `POST …/representants/{r}/fin`; annonce « La représentation de Hélène Côté a pris fin. » |
