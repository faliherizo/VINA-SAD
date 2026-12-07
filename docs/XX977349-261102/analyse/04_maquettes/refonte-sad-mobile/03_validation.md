# Refonte SAD mobile — validation : exigence → écran → point d'entrée → essai

> Révision 2026-12-07. Traçabilité des exigences du Devis servies sur le téléphone vers les écrans M01 à M16, les
> points d'entrée qu'ils appellent (vérifiés dans les contrôleurs le 2026-12-07) et les essais. Les essais actuels
> restent la base de non-régression : ils sont **repris** contre les nouveaux écrans, seuls leurs sélecteurs changent.
> La colonne « À écrire » dit ce que la story d'intégration de l'écran devra éprouver.
>
> Familles d'essais : **U** unitaires (`npm test` dans `telesoin-mobile`, 96 % de lignes par fichier);
> **R** rendu web (`npm run e2e:mobile-natif` dans `telesoin-ui` : axe-core dans chaque état, aucune superposition, en
> portrait et en paysage); **M** Maestro sur émulateur (`telesoin-mobile/.maestro`); **P** pile réelle
> (`e2e/pile-reelle`).

## 1. Traçabilité

| Exigence | Écran(s) | Points d'entrée | Essais actuels | À écrire |
|---|---|---|---|---|
| 3.2 Fiche usager (allergies…) | M04, M14 | paquet de tournée; `GET /api/espace-usager/{id}/sante` | U `tournee.test.ts`; R `exigences-fonctionnelles-mobiles` | R : allergie en tête de M04, annoncée avant tout geste |
| 3.5 Consignes mises en évidence | M01, M04 | paquet de tournée | U `tournee.test.ts` | R : consigne visible sur M01 ② et M04 ①, écrite (pas la couleur seule) |
| 3.6 Notes chronologiques | M04 | paquet de tournée | U `tournee.test.ts` | R : ordre chronologique inverse, « Toutes les notes » |
| 3.7 Documents et photos joints | M04, M05, M15 | `POST /api/profils/moi/photo` (profil); pièces de visite par `synchronisations` | U `permissions.test.ts`; M `08-photo-sans-permission` | M : joindre une photo à la visite sans permission (sur le modèle de PH-01, PH-02) |
| 4.1 Documenter | M05, M12 | `POST /api/terrain/synchronisations`; `POST /api/espace-usager/{id}/mesures` | U `saisie.test.ts`, `valeur-de-mesure.test.ts`, `file-des-mesures.test.ts`; M `02-brouillon-repris`, `03-saisie-hors-ligne` | R : M05 et M12 dans chaque état |
| 4.2 Plans (PTI…) | M04, M07, M14, M15 | `…/plans-d-intervention/usagers/{usager}/{plan}/remise`; signatures | R `exigences-fonctionnelles-mobiles`; U `fiches.test.ts` FI-01 à FI-04, R `accueil-de-la-personne` AC-06, AC-08 (US-595) | Conforme par ADR-0179 : le plan se remet en PDF depuis l'écran des plans (Q19 : un espace usager n'est pas exigé); M15 ① n'est pas construit |
| 4.3 Formulaires configurables | M05, M11, M15 | `synchronisations`; `POST …/questionnaires/{code}` | U `formulaires.test.ts`, `langage-d-expressions.test.ts` | R : champ obligatoire vide → message et focus |
| 4.4 Préremplissage | M05 | paquet de tournée | U `formulaires.test.ts` | R : « 6 champs sur 6 », relecture exigée avant envoi |
| 4.5 Brouillon et reprise | M05 | appareil (coffre) | U `brouillons-de-note.test.ts`; M `02-brouillon-repris` | — (repris) |
| 4.6 Addenda sans masquer | M05, M04 | `synchronisations` | — | U : l'addenda référence la note sans la remplacer; R : mode Addenda |
| 4.7 Auteur, date, heure | M05, M06 | `synchronisations` | U `synchronisation.test.ts` | R : « Consigné par … » après envoi; heure corrigée gardée avec l'heure relevée |
| 4.8 Signature, cosignature | M01, M07 | `GET /api/signatures/a-traiter`; `…/signature`, `…/cosignature`, `…/refus` | U `signature-hors-ligne.test.ts`, `signatures.test.ts` CE-01 à CE-05; R `documents-a-signer` SI-01 à SI-09 (US-591); P (VinaSign, branche `lot-signature-usager`) | M : signer une note sur émulateur |
| 4.9 Gabarits par profession | M05 | paquet de tournée | U `formulaires.test.ts` | R : gabarit retiré → brouillon gardé avec avis |
| 5.6 Suivi des tâches | M01, M08 | `GET /api/taches`, `…/compteurs`, `…/transitions/{transition}` | U `taches.test.ts` CE-01, CE-02, CE-04; R `taches-de-l-intervenante` TA-01 à TA-08 (US-589) | M : file et transition sur émulateur |
| 5.7 Tâche ponctuelle | M08 | `POST /api/taches` | U `taches.test.ts` CE-03, CE-06; R TA-09 (US-589) | — |
| 5.8 Visites, appels, téléconsultations | M11, M13 | `GET /api/espace-usager/{id}/prochaines-visites` (US-594); `/api/appels/usagers/{id}/ouverts` | R `parcours-a-z-mobile` (appel); I `ProchainesVisitesSurPostgresTest`; U `accueil.test.ts` CE-01 à CE-06; R `accueil-de-la-personne` AC-01 à AC-07 (US-594) | R : « Rejoindre » dix minutes avant |
| 6.3 Carte de la route | M02, M03 | tuiles PMTiles | U `carte-de-tournee.test.ts` | R : carte absente hors réseau → bascule sur la liste |
| 6.4 Horaire et renseignements | M01, M02, M04 | `GET /api/terrain/tournee` | U `tournee.test.ts`; M `01-connexion-et-tournee` | R : M01 ②; M : ouvrir la visite depuis la journée |
| 6.5 Réaffectation rapide | M01, M09 | `GET /api/terrain/tournee`; `/api/echanges` | U `journee.test.ts` CE-03, CE-04; R `journee-de-l-intervenante` JO-03 (US-590) | R : M09 (US-592) |
| 6.6 Route exécutée et écarts | M02 | `synchronisations` | U `synchronisation.test.ts` | U : motif d'écart joint à la route exécutée; R : bandeau M02 ③ |
| 6.8 Hors ligne sécurisé | M01 à M07, M10 | appareil (coffre chiffré) | U `coffre.test.ts`; M `03-saisie-hors-ligne`, US-513 | R : chaque écran M01 à M07 en état hors ligne |
| 6.9 Synchronisation au retour | M05, M06, M10, M12 | `synchronisations`, `reconciliations` | U `synchronisation.test.ts`, `envois.test.ts` CE-01 à CE-08; R `envois-et-hors-ligne` EN-01 à EN-07 (US-593); M `04-retour-du-reseau`, `05-serveur-impose`, `05-serveur-refuse` | R : M05, M06 (US-593, seconde partie) |
| 7.1 Début, fin, durée, tâches | M04, M06 | `synchronisations` | R `confirmer-avec-preuve` | R : « Je suis arrivée » relève l'heure; cases cochées → tâches réalisées |
| 7.2 Statuts du service | M06 | `synchronisations` | R `confirmer-avec-preuve` | R : cinq statuts exclusifs (rôle `radio`) |
| 7.3 Justification exigée | M06 | `synchronisations` | R `confirmer-avec-preuve` | R : sans motif → focus sur le champ, message |
| 7.6 Mécanismes de confirmation | M06 | `synchronisations` (preuve) | U `preuves.test.ts`; R `confirmer-avec-preuve` | — (repris) |
| 10.1 Communications protégées | M01, M09, M11, M13, M16 | `/api/echanges`; `/api/communication/…` | U `messagerie-offerte.test.ts`, `echanges.test.ts` CE-01 à CE-05; R `messages-de-l-equipe` ME-01 à ME-07 (US-592) | R : M13 (aucune notification d'échange n'est envoyée : rien sur l'écran verrouillé) |
| 16.11 Données sur l'appareil | M10 | appareil | U `coffre.test.ts`, `appareil-sans-webcrypto.test.ts`; R `envois-et-hors-ligne` EN-01 (M10 ④, US-593); M `06-effacement-selectif` | — |
| 16.18 Proche aidant | M16 | `GET /api/espace-usager/mes-acces`, consentements | U `accompagnement.test.ts`, `mes-consentements.test.ts` | R : bandeau « Vous consultez » sur chaque onglet; onglet non consenti absent |

Toutes les exigences de l'inventaire ([`00_refonte_sad_mobile.md`](00_refonte_sad_mobile.md) § 7) ont au moins un
écran. Les exigences servies sur le web seulement (planification, administration, rapports) restent couvertes par
la refonte web ([`../refonte-sad/03_validation.md`](../refonte-sad/03_validation.md)).

## 2. Écarts avec l'application et l'API actuelles

| Écart | Constat | Suite proposée |
|---|---|---|
| **E-M1** Prochaines visites de l'usager | Aucun point d'entrée ne donne à la personne suivie ses visites à venir : `GET /api/planification/agenda` est l'agenda de l'intervenante (`monAgenda`, `agendaDe`), `EspaceUsagerController` n'en offre pas | **Comblé** (US-594, 2026-12-07) : point d'entrée minimisé (jour, heure « vers », durée, service, mode, métier; ni adresse, ni équipe, ni nom d'intervenante), accès de la personne et du proche consenti par la portée du dossier, tests unitaires et PostgreSQL réel; accueil M11 et onglet « Fiches » (M15, section choisie en tête) sur le téléphone |
| **E-M2** Tâches, signatures et messages de l'intervenante | Points d'entrée existants (`/api/taches`, `/api/signatures/a-traiter`, `/api/echanges`) jamais appelés par l'application mobile | Tâches : **comblé** (US-589, 2026-12-07). Signatures : **comblé** (US-591, 2026-12-07; sans réseau, aucun acte : chaque acte consomme une preuve d'identité vérifiée au serveur, ADR-0041). Messages : **comblé** (US-592, 2026-12-07; réponse sans réseau gardée chiffrée et envoyée au retour; pas de fil par dossier au serveur, ADR-0182) |
| **E-M3** Journée de l'intervenante | Aucun écran d'ouverture : l'intervenante arrive sur la tournée | **Comblé** (US-590, 2026-12-07) : M01 assemblé côté application, sans nouveau point d'entrée |
| **E-M4** Visite en écran poussé | La visite est une fiche dépliée dans la liste (`MaTournee`) | **Comblé** (US-593, 2026-12-07) : M04 en écran poussé, « sur place » et interventions à cocher; M05 et M06 restent dans la visite, `FormulairesDeVisite` et `ConfirmerAvecPreuve` réutilisés |
| **E-M7** Allergies et dernière note en visite | Le paquet de tournée est minimisé (nom, adresse, consignes, plans; ADR-0050) : ni allergies ni dernière note | Story serveur à décider avec revue de la vie privée : élargir le paquet (allergies actives, dernière note signée), tests de contrat et de minimisation; rien n'est affiché d'ici là |
| **E-M8** « Appeler mon équipe » (M11 ④, M13) | Aucun numéro d'équipe n'est servi au téléphone de la personne | Story serveur : numéro de l'équipe responsable dans l'espace de l'usager (paramètre d'établissement ou d'équipe), puis le bouton d'appel par le système téléphonique; d'ici là, l'accueil rappelle 911 et 811 |
| **E-M5** Différence de deux paquets | Aucun calcul des changements de tournée (6.5) | **Comblé** (US-590) : `changementsDepuis`, repère du premier paquet du jour gardé chiffré au coffre |
| **E-M6** Statut « Annulé » | Non offert sur le terrain (M06) : l'annulation vient de la planification | Conforme à 7.2 par la planification web; affiché en M02 |

## 3. Contrôle des schémas

- `python3 -I outils/generer.py` : aucun texte hors de son cadre (16 schémas).
- `python3 -I ../refonte-sad/outils/verifier-svg.py svg/*.svg` : 16 fichiers, 0 défaut (aucun texte hors cadre ni
  recouvrement).
- Rendu relu à l'œil (`rsvg-convert`) : l'estimation de largeur du contrôle (0,56 × taille par caractère) est plus
  étroite que le rendu réel; les filtres sont donc **enchaînés par leur largeur rendue** (`filtre()` rend sa largeur)
  plutôt que placés à des abscisses fixes, et les cases à cocher sont espacées de 44 px pour que leurs zones
  touchables ne se chevauchent pas.
- `xmllint --noout svg/*.svg` : valides.
