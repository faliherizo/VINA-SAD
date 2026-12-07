# Cas d'essai — accueil de la personne suivie et onglet « Fiches » (US-594, US-595)

- **Exigences** : Devis 5.8 (visites à venir), 4.3 (ce qui est attendu de la personne), 10.1 (messages), 4.2 (fiches
  remises).
- **Décision** : ADR-0193; maquettes M11 et M15 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`);
  écart E-M1 comblé par `GET /api/espace-usager/{id}/prochaines-visites`.
- **Objets essayés** :
  - serveur : `ConsulterMesProchainesVisites` (unitaires, `PlanificationApplicationTest`, imbriqué « Prochaines visites
    de la personne suivie »), et de bout en bout sur PostgreSQL (`ProchainesVisitesSurPostgresTest`);
  - téléphone : `src/local/accueil.ts` (unitaires, `accueil.test.ts`, CE-01 à CE-06); écrans `src/ecrans/Accueil.tsx`
    et `src/ecrans/MesDocuments.tsx` par leur rendu web (`telesoin-ui/e2e/mobile-natif/accueil-de-la-personne.spec.ts`,
    AC-01 à AC-08, données `donnees/accueil-de-la-personne.json`); filtres des fiches `src/local/fiches.ts`
    (unitaires, `fiches.test.ts`, FI-01 à FI-04).
- **Écarts avec la maquette** :
  - ni nom ni prénom de l'intervenante, seulement son métier : le profil ne tient qu'un nom affiché d'un seul tenant;
  - pas de bouton « Appeler mon équipe » : aucun numéro d'équipe n'est servi au téléphone (écart E-M8);
  - hors ligne, les visites ne sont pas gardées sur l'appareil : l'application de la personne n'a pas de coffre
    chiffré, et une visite est une donnée de santé. L'écran le dit;
  - l'onglet s'intitule « Fiches » sur la barre, « Mes fiches et questionnaires » à l'oreille et en titre, parce que
    « Documents » ne tient pas en six onglets sur 320 px;
  - M15 ① (plan de soins remis dans l'application de la personne) n'est pas construit : ADR-0179 a écarté la remise
    par l'espace usager (addenda 1, Q19 : « un espace usager n'est pas exigé »); le plan se remet en PDF/A-2b depuis
    l'écran des plans de l'intervenante;
  - « Toutes » plutôt que « Tous » : le filtre porte sur des fiches.

## Serveur

| Cas | Situation | Résultat attendu |
|---|---|---|
| SV-01 | Trois visites, dont une passée; l'une assignée à une infirmière | Les deux à venir, par début; « vers » la demi-heure; service, mode, durée, métier; ni nom, ni adresse, ni identifiant d'intervenante |
| SV-02 | Une visite en cours, une annulée | La visite en cours reste à venir; l'annulée est dite, signalée |
| SV-03 | Visite déplacée, intervenante sans métier déclaré | « déplacée »; heure nouvelle; métier absent |
| SV-04 | Série quotidienne de quatorze jours | Dix visites au plus |
| SV-05 | Rien à venir | Liste vide |
| SV-06 | Sans titre d'accès au dossier | Refus; la lecture est journalisée, refus compris (PostgreSQL) |

## Unitaires (CE)

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | Annulée, maintenue, annulée, maintenue | Prochaine : la première maintenue; annulées avant elle dites; suivantes maintenues seulement |
| CE-02 | Jours et heures | « aujourd'hui », « demain » (même au changement d'année), « mercredi 25 novembre »; « 9 h », « 13 h 30 » |
| CE-03 | Quand, quoi, qui | « Demain, vers 9 h »; « Soins infirmiers · Visite à domicile · 45 min »; métier ou « Intervenante à confirmer » |
| CE-04 | Visite annulée | « La visite de demain, vers 9 h, est annulée. » |
| CE-05 | Mesures attendues | « Tension — en retard », « Poids » |
| CE-06 | Messages non lus | Aucun, singulier, pluriel |
| FI-01 | Fiches lues et non lues (`fiches.test.ts`) | À lire : sans date de lecture, champ omis ou nul |
| FI-02 | Filtre à l'ouverture | « À lire » s'il en reste, sinon « Toutes »; un choix fait demeure |
| FI-03 | Filtrer | « À lire » garde l'ordre et retire les lues; « Toutes » rend tout |
| FI-04 | Libellés | « À lire (2) », « Toutes (3) » |

## Rendu (AC) — téléphone 390 × 844, horloge fixée au lundi 23 novembre 2026, axe-core, mise en page, cibles de 44 px

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| AC-01 | Deux visites, la première assignée | Se connecter | L'accueil s'ouvre d'abord : « Demain, vers 9 h », le métier, le service; l'heure dite approximative; deux mesures attendues, l'une en retard; « 2 nouveaux messages »; le rappel 911 / 811 |
| AC-02 | La première visite annulée, la suivante déplacée et sans intervenante | Se connecter | « La visite de demain, vers 9 h, est annulée. »; la suivante « L'heure a changé », « Intervenante à confirmer » |
| AC-03 | Trois visites maintenues | « Toutes mes visites (3) », puis « Masquer mes visites » | Les suivantes paraissent, puis disparaissent |
| AC-04 | Aucune visite, rien d'attendu | Se connecter; « Lire et répondre » | « Aucune visite prévue… Votre équipe vous appellera. »; « Rien n'est attendu… »; l'onglet Messages s'ouvre |
| AC-05 | Le serveur ne rend pas les visites (503) | Se connecter; « Envoyer une mesure » | « Vos visites n'ont pas pu être lues… » annoncé; le reste de l'accueil demeure; l'onglet Mesures s'ouvre |
| AC-06 | Questionnaires et fiches ouverts, une fiche non lue | Onglet « Fiches »; choisir « Fiches d'information (1 à lire) » | Questionnaires d'abord; le choix est un groupe de boutons radio, coché annoncé; la fiche paraît |
| AC-08 | Deux fiches, l'une déjà lue (US-595) | Section « Fiches d'information »; « Toutes (2) » | « À lire (1) » coché d'abord, la lue absente; puis les deux, « Déjà lue » écrit |
| AC-07 | Téléphone couché (844 × 390) | Se connecter | L'accueil lisible, sans débordement ni recouvrement |
