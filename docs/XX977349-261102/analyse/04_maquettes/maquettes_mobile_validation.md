# Maquettes mobiles — validation : exigence → écran → essai, et écarts

> Révision 2026-11-27 (US-551, ADR-0149). Valide les maquettes [maquettes_mobile.md](maquettes_mobile.md),
> [usager](maquettes_mobile_usager.md), [proche](maquettes_mobile_proche.md) et
> [intervenant](maquettes_mobile_intervenant.md) contre la matrice
> [`10_exigences_du_devis.md`](../01_analyse/10_exigences_du_devis.md) et les essais **qui existent dans le dépôt**.
>
> **Ce que « prouve » veut dire ici** : un essai automatisé nommé, versionné, qui échoue si l'écran ou l'état
> disparaît. Trois familles : **U** = unitaire mobile (`npm test`, Node, ≥ 96 % de lignes par fichier);
> **M** = Maestro sur émulateur ou simulateur (`.maestro/`, ADR-0132; hiérarchie d'accessibilité vérifiée,
> ADR-0146, AP-08 et OR-05); **W** = Playwright sur le rendu web d'Expo (`telesoin-ui/e2e/mobile-natif/`, axe-core, débordement,
> recouvrement, cibles). **Aucun essai sur appareil physique** n'existe (⛔ E-21) : les états de la matrice
> restent 🟡 là où l'organisme demande une démonstration.

## 1. Traçabilité

| Exigence | Écran(s) | Essais qui prouvent | Verdict |
|---|---|---|---|
| **1.1** français | Tous | W `mode-d-emploi-mobile.spec.ts` et toutes les specs W (textes français attendus); revue des libellés (`fr.json`, `libelles.ts`) | ✔ |
| **3.2** allergies, problèmes, médication (volet usager) | MOB-U05 | W `orientation-mobile.spec.ts` (allergies en premier, deux colonnes) | Écran ✔; contenu servi par le serveur |
| **3.5** consignes mises en évidence | MOB-I03 | U `tournee.test.ts`; M AP-05 (consigne lue hors ligne) | ✔ |
| **4.1 / 4.5** note, brouillon repris | MOB-I06 | U `brouillons-de-note.test.ts`; M AP-02, AP-03, AP-06, AP-07; W TO-03 | ✔ (appareil réel ⛔) |
| **4.2** plans en vigueur lus sur le terrain | MOB-I03 | U `formulaires.test.ts` (`lignesDeLElement`), `tournee.test.ts` | ✔ |
| **4.3 / 4.4 / 4.9** formulaires hors ligne, préremplis | MOB-I07, MOB-U02 | U `formulaires.test.ts`, `langage-d-expressions.test.ts`; W QU-01 | ✔ logique; **écart E-M3** (remplissage MOB-I07 sans essai W/M) |
| **6.3 / 6.4** horaire, renseignements, route | MOB-I01, MOB-I02, MOB-I03 | U `carte-de-tournee.test.ts` (CE-01 à CE-09), `tournee.test.ts`; M AP-01; W CP-00 | ✔ logique; carte jamais vue sur appareil (⛔) |
| **6.5** réaffectation annoncée | MOB-I01 (avis poussé) | U `notifications-poussees.test.ts` | ✔ logique; envoi réel par Expo ⛔ |
| **6.8** hors ligne sécurisé | MOB-I01 à MOB-I07, MOB-U01 | U `coffre.test.ts`, `appareil-sans-webcrypto.test.ts`, `file-des-mesures.test.ts`, `tournee.test.ts` TO-01 à TO-03, `valeur-de-mesure.test.ts`; M AP-01, AP-05, AP-06; W TO-01 à TO-03, ME-01 à ME-05 | ✔ (appareil réel ⛔) |
| **6.9** synchronisation, conflits | MOB-I01 (« Mes saisies », bilan, bandeau) | U `synchronisation.test.ts`, `tournee.test.ts`; M AP-07 | ✔ |
| **7.1 / 7.2 / 7.3** confirmation, statuts, motif | MOB-I04 | U `saisie.test.ts`; W CP-07, CP-08 | ✔ |
| **7.6** mécanismes de confirmation | MOB-I05 | U `preuves.test.ts`; W CP-00 à CP-28 | ✔ rendu web; appareil réel ⛔ (raison du 🟡) |
| **10.1** communications protégées | MOB-U03, MOB-U00 | W MS-01, MS-02, `mise-en-page-mobile.spec.ts` (pastille) | ✔ écran; protection prouvée côté serveur |
| **16.11** données locales minimisées, chiffrées, effacées | MOB-C01, MOB-C05, MOB-I01 | U `coffre.test.ts`, `etat-de-session.test.ts`, `file-des-mesures.test.ts`, `configuration-geree.test.ts`; M MG-03, MG-05 | ✔ (MDM réel ⛔) |
| **16.18** consentement : qui voit, retrait, accès du proche | MOB-C06, MOB-P01, MOB-P02, MOB-U05 | U `accompagnement.test.ts` PA-01 à PA-04; W PA-01 à PA-07, `mise-en-page-mobile.spec.ts` (« Mon compte ») | ✔ écran; **écart E-M4** (accès retiré en cours de session non distingué) |
| **18.4 / 18.5** second facteur | MOB-C03 | W `mise-en-page-mobile.spec.ts` (« second facteur ») | ✔ |
| **18.6** actions imputées au proche | MOB-P01, MOB-P02 | U `accompagnement.test.ts`; W PA-03, PA-04 | ✔ écran; imputation prouvée côté serveur |
| **18.11** mot de passe provisoire changé | MOB-C04 | W `mise-en-page-mobile.spec.ts` (connexion); cas MP-01 | Écran ✔; **écart E-M5** (MP-01 sans essai W) |
| **21.6** IA désactivable / consentement | MOB-U03, MOB-U04, MOB-U05 | W `mise-en-page-mobile.spec.ts` (module non offert retire l'onglet) | Écran ✔; **écart E-M2** (assistant sans essai de comportement) |
| **23.6** dimensions et orientation | Tous | U `disposition.test.ts`, `ecrans-en-paysage.test.ts`; W `orientation-mobile.spec.ts`, PA-07, CP-26, CP-27; M OR-01 à OR-05 (`07-orientation-*`) | ✔ rendu web et émulateur; appareils réels ⛔ |
| **23.7** accès mobile sécurisé | MOB-C02, MOB-C03 | W `mise-en-page-mobile.spec.ts`; M AP-01 | ✔ (distribution ⛔) |
| **23.8** MDM | MOB-C02 (serveur imposé), MOB-C05 | U `configuration-geree.test.ts`; M MG-01 à MG-05 | ✔ émulateur; MDM retenu ⛔ |
| **23.9** minimisation locale | MOB-C01, MOB-I01, MOB-U01 | U `coffre.test.ts` (aucun texte en clair), `file-des-mesures.test.ts`; M AP-04 et MG-04 (lecture du stockage de l'appareil) | ✔ |
| **23.12** fonctions par canal et mode | Tous (maquettes = la matrice par écran) | Ce document; [`17_architecture_client.md`](../05_gouvernance/17_architecture_client.md) § 5 | ✔ documentaire |
| FONC-T06 modules offerts | Barre d'onglets | W `mise-en-page-mobile.spec.ts` (US-105) | ✔ |

## 2. Écarts relevés et suite donnée

### Réalisés dans ce lot (US-552, US-553)

| Réf. | Écart constaté | Écran | Réalisation | Essai |
|---|---|---|---|---|
| R-1 | Valeur illisible ignorée en silence (« Envoyer » ne faisait rien) | MOB-U01 | Message qui dit quoi corriger, annoncé, saisie gardée | U ME-01 à ME-04; W ME-01 à ME-05, PA-07 |
| R-2 | Réseau perdu en cours de tournée : rien ne changeait à l'écran (seule la carte se retirait) | MOB-I01 | Bandeau permanent avec le nombre de saisies en attente, annoncé poliment | U TO-01 à TO-03; W TO-01 à TO-03 |
| R-3 | Avis « réseau » de la messagerie non annoncé, et promettant un envoi automatique qui n'existe pas | MOB-U03 | `alert`; texte juste (le message reste dans le champ, à renvoyer) | W MS-01 |
| R-4 | Boutons homonymes indiscernables à l'oreille (« Marquer comme lu », « Lire », « Répondre », « Continuer ») | MOB-U03, MOB-U06, MOB-U02, MOB-P01 | `nomAccessible` de `GrosBouton`, nom de l'objet ajouté | W MS-02, FI-01, QU-01, PA-02; U PA-03 |
| R-5 | Accusé de lecture d'une fiche perdu en silence | MOB-U06 | Échec annoncé, à refaire | W FI-02 |
| R-6 | Retour d'envoi d'un questionnaire non annoncé | MOB-U02 | `alert` | Cas QU-02 (sans essai W : écart E-M1) |
| R-7 | Messages de validation du mot de passe non annoncés pendant la frappe | MOB-C04 | `accessibilityLiveRegion="polite"` | Cas MP-01 (sans essai W : écart E-M5) |
| R-8 | Proche qui accompagne deux personnes : déconnexion obligatoire pour changer | MOB-P01, MOB-C06 | « Changer de personne accompagnée » dans « Mon compte », sans mot de passe; écran `ChoisirLaPersonne` partagé avec la connexion; état « liste indisponible » | U PA-01 à PA-04; W PA-01 à PA-07 |

### Restants

| Réf. | Écart | Nature | Pourquoi pas dans ce lot | Suite |
|---|---|---|---|---|
| E-M1 | Remplissage d'un questionnaire (MOB-U02) et retour annoncé sans essai W ni M | Écran sans essai de comportement | Taille du lot | Spec W « questionnaire adaptatif » (relance qui paraît, envoi refusé) |
| E-M2 | Aide automatisée (MOB-U04) sans essai de comportement | Écran sans essai | Taille du lot | Spec W (question clinique → message proposé, 403) |
| E-M3 | Formulaires de visite (MOB-I07) éprouvés par leur logique seulement | Écran sans essai W/M | Taille du lot | Parcours Maestro « formulaire hors ligne » sur l'émulateur |
| E-M4 | Accès retiré pendant la session (proche) lu comme « hors connexion » | État non distingué | Exige un code de refus distinct côté client et serveur | Lire le 403 « consentement » et rouvrir MOB-P01 avec un avis |
| E-M5 | MP-01 (mot de passe) sans essai W | Écran sans essai d'état | Taille du lot | Ajouter à `mise-en-page-mobile.spec.ts` |
| E-M6 | Aucun parcours Maestro pour l'usager et le proche (seulement intervenant et MDM) | Écrans sans essai M | La doublure `api-de-demonstration.mjs` ne sert que la tournée | Étendre la doublure aux routes de l'espace usager |
| E-M7 | Écrans React de l'usager sans essai unitaire (logique dans les composants) | Écran sans essai U | Choix existant (README); la logique nouvelle est extraite en `src/local/` | Extraire au fil des lots, sans refonte d'office |
| E-M8 | Carte hors ligne, appel vidéo mobile, appairage Bluetooth, notification poussée de l'usager | Exigence sans écran mobile | Limitations déclarées (§ 5 de `17_architecture_client.md`) ou décision produit | Voir les tableaux « À faire » des documents par profil |
| E-M9 | Démonstration sur appareils réels (iPhone, Android, tablettes), TalkBack et VoiceOver | Preuve manquante | ⛔ E-21 (appareils signés, distribution), Q-23.2, Q-23.8 | À l'arrivée des appareils et du MDM de l'organisme |

## 3. Bilan des écrans

| | Existants | Créés ou complétés dans ce lot | À faire |
|---|---:|---:|---:|
| Communs (MOB-C01 à MOB-C08) | 8 | 2 complétés (C04 annonces, C06 bouton du proche) | 0 |
| Usager (MOB-U00 à MOB-U06) | 7 | 5 complétés (U01, U02, U03, U06; U04 inchangé) | 0 écran; 4 fonctions sans écran (E-M8) |
| Proche (MOB-P01, MOB-P02) | 2 | 1 créé (P01 hors connexion, depuis le compte), 1 complété | 1 état (E-M4) |
| Intervenant (MOB-I01 à MOB-I08) | 8 | 1 complété (I01 bandeau hors ligne) | 0 écran; carte hors ligne (E-M8) |
| **Total** | **25** | **1 créé, 9 complétés** | **0 écran manquant pour une exigence obligatoire; 9 écarts d'essai ou d'état** |
