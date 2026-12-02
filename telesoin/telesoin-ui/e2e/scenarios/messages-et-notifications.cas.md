# Cas e2e — US-580 : messages et notifications réunis (E16)

- **Exigence** : Devis 10.1 (communications protégées, limitées aux destinataires autorisés), 8.6 (avis aux
  partenaires), 6.5 et 6.7 (avis de réaffectation et anomalies); addenda 1 Q35, Q10; maquette E16; ADR-0181, note 13.
- **Écrans** : la page « Messages » — `/echanges` et `/echanges/:fil` (US-581), `/messagerie`, `/messages` (avis) —
  ouverte par l'entrée « Messages » de la barre supérieure; comptes « intervenant », « pilote », « usager »,
  « partenaire ». Aucun point d'entrée nouveau.
- **Données** : `e2e/donnees/messages-et-notifications.json` — les non-lus des échanges (3) et de la messagerie (2, de la
  doublure commune), un avis d'affectation, un compte de tâches en retard, un changement de situation à trancher, tels
  que `GET /api/echanges`, `GET /api/planification/mes-avis-d-affectation`, `GET /api/taches/compteurs` et
  `GET /api/interfaces/changements-de-situation` les rendent. Données fictives.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; la vue active est dite par `aria-current`, la
  graisse et le trait; les non-lus et les avis sont écrits dans le nom accessible; les nouveautés sont annoncées par une
  région polie, sans déplacer le focus.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-580-01 | intervenant, `/tableau-bord` | — | l'entrée de la barre se nomme « Messages : 5 non lus. » (2 de la messagerie, 3 des échanges), sa pastille écrit « 5 »; la région polie dit la même phrase |
| CE-580-02 | idem | « Messages » dans la barre | adresse `/echanges` (première vue qui a du non-lu); navigation « Vues de la page Messages » : « Échanges entre intervenants », « Messagerie avec les usagers », « Avis », chacun avec son nombre dans le nom (« …, 3 non lu(s) »); « Échanges entre intervenants » porte `aria-current="page"`; un seul `h1`; aucune entrée du rail n'est active, l'entrée « Messages » de la barre l'est |
| CE-580-03 | page Messages | lien « Avis » | adresse `/messages`; `h1` « Avis à traiter »; rappel « Courriel et texto n’envoient qu’une invitation neutre… »; région polie « 2 avis, dont 2 demandant un geste. »; chaque avis est un `article` titré (« Affectation changée », « Tâches en retard ») qui dit « Action requise » en mots |
| CE-580-04 | avis d'affectation | « J’en prends connaissance : Affectation changée, Intervention confiée, le 2026-12-03 à 09 h 30 » | l'avis disparaît; la région polie dit « Avis pris en connaissance : … »; le focus est sur le titre « Avis » de la liste |
| CE-580-05 | avis de tâches | « Ouvrir les tâches : Tâches en retard, 1 tâche(s) en retard dans votre file. » | adresse `/taches` |
| CE-580-06 | pilote, `/messages` | « Trancher : Changement de situation à trancher, Hospitalisation — Tremblay, Louise » | adresse `/changements-de-situation` |
| CE-580-07 | usager, `/tableau-bord` ou `/mon-suivi` | « Messages » dans la barre | adresse `/messagerie`; aucune navigation de vues (une seule offerte); `/messages` renvoie à `/messagerie` |
| CE-580-08 | partenaire, `/portail-partenaire` | lien « Échanges » de « Sections du portail » | adresse `/echanges` (lien du portail, US-578, inchangé); la page Messages s'affiche |
