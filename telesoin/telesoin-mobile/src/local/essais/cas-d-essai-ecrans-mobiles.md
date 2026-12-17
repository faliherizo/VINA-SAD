# Cas d'essai — US-551 à US-553 : écrans mobiles complets, états gérés, proche aidant

- **Exigences** : Devis 6.8, 6.9 (tournée hors ligne), 10.1 (messagerie), 16.18 (consentement qui ouvre un
  dossier), 23.6, 23.7, 23.12; SGQRI 008 3.0 / WCAG 2.2 AA 2.4.6, 3.3.1, 3.3.3, 4.1.3 (ADR-0149).
- **Maquettes** : [`04_maquettes/maquettes_mobile.md`](../../../../../docs/XX977349-261102/analyse/04_maquettes/maquettes_mobile.md)
  et les documents par profil qu'il indexe.
- **Essais** :
  - unitaires (`npm test`) : `valeur-de-mesure.test.ts`, `accompagnement.test.ts` (ce répertoire),
    `tournee.test.ts` › TO-01 à TO-03 (`src/intervenant/essais`);
  - rendu web d'Expo (`npm --prefix ../telesoin-ui run e2e:mobile-natif`) :
    `telesoin-ui/e2e/mobile-natif/etats-des-ecrans-mobiles.spec.ts`, données
    `telesoin-ui/e2e/mobile-natif/donnees/etats-des-ecrans-mobiles.json`.
- **Non éprouvé** : aucun appareil réel (⛔ E-21); TalkBack et VoiceOver ne s'éprouvent pas sur le rendu web.

## Mes mesures — valeur inscrite (US-552)

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| ME-01 | Mesure « Pouls » attendue | Inscrire « 72 », « 36,8 » ou « 36.8 », « Envoyer » | La mesure part (ou entre en file hors réseau); remerciement annoncé |
| ME-02 | Idem | « Envoyer » champ vide | « Inscrivez une valeur avant d'envoyer. », annoncé; rien ne part |
| ME-03 | Idem | Inscrire « abc », « 1e3 » ou « -5 » | Message qui dit quoi inscrire (chiffres, virgule); la saisie reste dans le champ |
| ME-04 | Idem | Inscrire « 0 » | « La valeur doit être plus grande que zéro. » |
| ME-05 | Message affiché | « Annuler », puis « Saisir ma mesure » | Le message a disparu |

## Mes fiches, Questions, mot de passe — échecs dits, boutons nommés (US-552)

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| FI-01 | Deux fiches remises | Parcourir les boutons | « Lire la fiche « <titre> » » pour chacune |
| FI-02 | Serveur qui refuse l'accusé de lecture | « J'ai lu cette fiche » | « Votre accusé de lecture n'a pas pu partir … », annoncé; effacé en revenant |
| QU-01 | Deux questionnaires à remplir | Parcourir les boutons | « Répondre au questionnaire « <titre> » » pour chacun |
| QU-02 | Réponses envoyées (ou refusées) | — | Le message de retour à la liste est annoncé (`alert`) |
| FI-03 | Fiche longue, liste défilée (390 × 360), constat US-610 sur OVH | « Lire la fiche » | La fiche s'ouvre en haut : son titre à l'écran |
| QU-03 | Questionnaire long, liste défilée (390 × 360), constat US-610 sur OVH | « Répondre » | Le questionnaire s'ouvre en haut : son titre à l'écran |
| MP-01 | Mot de passe provisoire | Taper deux mots de passe différents | « Les deux ne sont pas identiques. » annoncé poliment, sans déplacer le focus |

## Ma tournée — réseau perdu en cours de tournée (US-552)

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| TO-01 | Tournée ouverte, en ligne | — | Aucun bandeau hors ligne; le bilan de synchronisation dit ce qui reste |
| TO-02 | Réseau perdu, aucune saisie en attente | — | « Hors ligne : la tournée reste lisible et vos saisies se gardent sur l'appareil. », annoncé poliment |
| TO-03 | Réseau perdu, 2 saisies en attente | — | « Hors ligne : 2 saisies attendent sur l'appareil; l'envoi partira de lui-même au retour du réseau. » |

## Messages — réseau absent (US-552)

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| MS-01 | Serveur injoignable | Ouvrir « Messages » | Avis annoncé (rôle `alert`) : les anciens messages restent lisibles, le message écrit reste dans le champ |
| MS-02 | Deux messages non lus | Parcourir les boutons | Chaque « Marquer comme lu » annonce l'auteur et la date du message, non le seul libellé |
| MS-03 | Deux messages de l'équipe non lus, plus le sien que l'équipe n'a pas ouvert (constat US-610 sur OVH) | Ouvrir « Messages » | Pastille à 2, non 3; aucun « Marquer comme lu » sur son propre message (unitaires ML-01 à ML-03, `messages-a-lire.test.ts`) |

## Proche aidant — changer de personne (US-553)

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| PA-01 | Compte usager ou intervenant | Ouvrir « Mon compte » | Aucun bouton « Changer de personne accompagnée » |
| PA-02 | Proche, deux consentements | Se connecter | « Qui accompagnez-vous ? »; chaque bouton annonce « Continuer avec <personne> » |
| PA-03 | Proche, Louise affichée | « Mon compte » › « Changer de personne accompagnée » | Louise en tête, « Affichée en ce moment »; puis les suivis ouverts, puis les terminés |
| PA-04 | Idem | « Continuer » sur Roger | Les onglets s'ouvrent sur « Mes mesures » de Roger, sans mot de passe; pastilles et annonces remises à zéro |
| PA-05 | Idem, serveur injoignable | « Changer de personne accompagnée » | « La liste des personnes … vient du serveur, qui ne répond pas … », annoncé; « Revenir » ramène au compte |
| PA-06 | Choix ouvert | « Revenir » | Retour aux onglets, sur la même personne |
| PA-08 | Proche, Louise affichée; le serveur refuse au proche le choix sur l'aide automatisée (403, constaté sur l'API OVH le 2026-12-07) | Ouvrir « Ma santé » | Allergies, problèmes et médicaments affichés; « Seule la personne suivie peut demander un rapport de santé… »; ni « Vous avez refusé cette aide » ni « Demander un rapport de santé » |
| PA-07 | Chaque état ci-dessus | — | axe-core sans violation; aucun débordement ni recouvrement à 390 × 844 et 844 × 390; cibles ≥ 44 px |

## Mes consentements — l'usager se prononce depuis son téléphone (Devis 16.18)

Même sémantique et mêmes adresses que « Mes consentements » de l'espace web (US-472) :
`GET`/`POST /api/registre-usagers/{usager}/mes-consentements`. Chaque choix est une déclaration de plus, datée; le moyen
(« Par l'usager, depuis son espace ») et le texte de référence sont fixés par le serveur. Essais unitaires :
`mes-consentements.test.ts` (ce répertoire), MC-01 à MC-07 et MC-09 à MC-12. MC-08 et MC-13 relèvent du rendu :
non éprouvés sur appareil (⛔ E-21), ni encore ajoutés à `etats-des-ecrans-mobiles.spec.ts`.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| MC-01 | Compte usager, son propre dossier | Ouvrir « Mon compte » | Bouton « Mes consentements »; aucun pour un proche, un milieu de vie, un intervenant, ni pour l'usager qui consulte un autre dossier |
| MC-02 | Finalité active, jamais déclarée | Ouvrir « Mes consentements » | « Vous ne vous êtes pas prononcé »; « J'accepte » et « Je refuse » |
| MC-03 | Finalité acceptée | — | « Vous avez accepté depuis le <date> »; seul « Je retire mon accord » |
| MC-04 | Finalité refusée ou accord retiré | — | La position et sa date; seul « J'accepte » |
| MC-05 | Finalité désactivée par l'établissement, avec historique | — | Affichée avec « n'est plus demandé », sans bouton; désactivée sans historique : absente |
| MC-06 | Trois déclarations sur une finalité | Lire l'historique | Une ligne par déclaration, la plus récente d'abord : date, geste écrit en toutes lettres, moyen, motif s'il y en a un |
| MC-07 | Lecteur d'écran | Parcourir les boutons | Chaque bouton annonce « <action> : <finalité> », non le seul verbe |
| MC-08 | Choix accepté par le serveur | Toucher un choix | « Votre choix est inscrit à votre dossier. » annoncé poliment; la liste est relue |
| MC-09 | Serveur qui refuse avec une explication (422, 403) | Toucher un choix | L'explication du serveur (« detail »), telle quelle, annoncée (`alert`) sous la finalité |
| MC-10 | Serveur qui refuse sans explication | Toucher un choix | « Votre choix n'a pas été inscrit … »; jamais un code seul |
| MC-11 | Réseau absent | Ouvrir l'écran, ou toucher un choix | L'écran dit que les choix s'inscrivent en ligne seulement et que rien n'est gardé pour partir plus tard; aucun choix n'est mis en file |
| MC-12 | Serveur qui refuse la lecture (403, 404) | Ouvrir l'écran | « Ces consentements ne s'affichent qu'à la personne suivie elle-même. »; « Revenir au compte » |
| MC-13 | Chaque état ci-dessus | — | Position écrite en toutes lettres (jamais par la seule couleur); cibles ≥ 44 px (boutons de 56 points); contraste des jetons du thème |

## Mode d'emploi — ce qui concerne le téléphone (FONC-S10)

Le serveur omet les champs vides : une section sans écran arrive **sans** `surface` ni `ecran`. Essais unitaires :
`mode-d-emploi.test.ts` (ce répertoire).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| ME-01 | Un onglet mobile et un écran web | Ouvrir « Mode d'emploi » | L'onglet mobile seulement |
| ME-02 | Question courante, champs omis par le serveur | — | Affichée |
| ME-03 | Question courante, champs vides | — | Affichée |
| ME-04 | Parcours de l'usager et parcours de l'archiviste | — | Celui de l'usager seulement |
