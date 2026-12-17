# Cas d'essai — l'application native contre la vraie API de la démonstration OVH (US-610)

- **Objet** : rejouer les fonctions de l'application mobile — intervenante, usagère, proche aidant — contre le **vrai
  serveur** de démonstration (`https://telesoin.vinaitsolution.com`), et non plus seulement contre la doublure
  (`outils/api-de-demonstration.mjs`). La doublure ne prouve que le contrat supposé; seul le vrai serveur prouve la
  navigation par permissions, la portée du dossier, les consentements, le journal et les points d'entrée récents
  (`prochaines-visites`, US-594).
- **Différence avec la section M de la campagne web OVH** (`telesoin-ui/e2e/ovh/section-m.spec.ts`) : celle-ci joue
  l'export web d'Expo dans un navigateur, ses appels relayés par l'exécuteur. Ici, c'est la **construction native
  Android** sur émulateur, qui appelle l'API elle-même en HTTPS, avec la pile réseau et le bocal à témoins du système.
- **Parcours** : `.maestro/ovh/*.yaml`, joués par `outils/ovh/rejouer-sur-ovh.sh`; adresse saisie à l'écran de
  connexion, sous « Adresse du serveur » (sous-parcours `se-connecter.yaml`).
- **Préparation et preuves au serveur** : `outils/ovh/sur-ovh.mjs` — planifie deux visites de Louise Tremblay
  assignées à l'intervenante (l'une passée, à confirmer; l'autre à venir, pour l'accueil de l'usagère), vérifie par
  l'API ce que chaque parcours a écrit et les refus que le serveur oppose à chaque rôle, lit le journal d'utilisation,
  puis défait ce qui peut l'être.
- **Données** : `.maestro/donnees/ovh.json`. Comptes fictifs publiés de la démonstration; tout ce que la passe écrit
  porte le préfixe `OVH-MOBILE-<exécution>`.
- **Règles** : une session par compte et par exécution côté outil, une connexion par parcours côté téléphone (le
  serveur borne à 10 ouvertures par identifiant en 15 minutes); jamais d'accès à l'hôte, seulement l'API publique;
  rien d'effacé des données de démonstration; la visite à venir et la tâche d'essai sont annulées à la fin; un service
  confirmé et un message envoyé restent au dossier, comme tout acte clinique (préfixés).
- **Accessibilité** : après chaque parcours, la hiérarchie affichée est lue (`outils/verifier-hierarchie-maestro.mjs`) :
  nom accessible de chaque élément actionnable, cible ≥ 44 points (application destinée au grand public et à des
  personnes âgées).

## Légende

✅ réussi sur OVH · ❌ échoué · ⏳ en attente d'une autre story · 🔲 non joué (raison donnée)

## Intervenante — `inf.tremblay` (`.maestro/ovh/20` connexion et journée, `23` visite, `24` tâches, `25` messages et compte)

| Cas | Type | Geste | Résultat attendu | Preuve |
|---|---|---|---|---|
| OM-I-01 | consulter | Se connecter sur l'adresse OVH | « Ma journée » s'ouvre; la barre porte **exactement** les onglets que le serveur ouvre à la surface MOBILE (Journée, Tournée, Tâches, Messages de l'équipe, Compte); aucun onglet de l'usager | écran |
| OM-I-02 | consulter | Lire le compteur « Tâches » de la journée, puis le toucher | Le compteur dit le même nombre de tâches que l'écran « Mes tâches » qu'il ouvre | écran |
| OM-I-03 | consulter | « Ma tournée », ouvrir la visite passée de Tremblay, Louise | La fiche s'ouvre : en-tête « Visite — Tremblay, Louise », adresse, consignes (ou leur absence dite) | écran |
| OM-I-04 | ajouter | Confirmer le service « Réalisé », mettre en file | La saisie part (« Envoyée »); le serveur porte le service rendu `REALISE` de l'occurrence | écran + API |
| OM-I-05 | ajouter, modifier | « Mes tâches » → « Ajouter une tâche » pour Tremblay, Louise; puis « Changer l'état » → Annulée, motif | La tâche paraît dans « Mes tâches », puis en sort; le serveur la porte annulée, assignée à l'intervenante | écran + API |
| OM-I-06 | ajouter | « Messages de l'équipe » → discussion avec le pilote, écrire une réponse | La réponse paraît dans le fil; le serveur la porte une seule fois | écran + API |
| OM-I-07 | refuser | — (session de l'intervenante) | `GET /api/administration/comptes` → 403 (permission absente); consentements d'un autre dossier → 403 | API |
| OM-I-08 | consulter | Carte de la route du jour | Fond de carte servi par la démonstration | ⏳ US-612 (cartographie OVH) |
| OM-I-09 | consulter | « Mon compte » | Rôles et portée dits; « Me déconnecter » ramène à l'écran de connexion | écran |

## Usagère — `louise.tremblay` (`.maestro/ovh/21-usagere-sur-ovh.yaml`)

| Cas | Type | Geste | Résultat attendu | Preuve |
|---|---|---|---|---|
| OM-U-01 | consulter | Se connecter sur l'adresse OVH | « Accueil »; six onglets (Accueil, Mes mesures, Messages, Ma santé, Mes fiches et questionnaires, Mon compte); ni tournée ni tâches d'équipe | écran |
| OM-U-02 | consulter | Accueil, bloc « Prochaine visite » | La visite à venir planifiée par la préparation est dite (jour, heure « vers », service) — point d'entrée `prochaines-visites` (US-594) | écran + API |
| OM-U-03 | ajouter | « Mes mesures » → « Saisir ma mesure » (saturation 96 %) → « Envoyer » | Confirmation d'envoi; la mesure figure à « Ce que vous avez déjà transmis »; le serveur l'a reçue | écran + API |
| OM-U-04 | ajouter | « Messages » → écrire à l'équipe → « Envoyer » | Le message paraît au fil, à son nom; le serveur l'a une seule fois | écran + API |
| OM-U-05 | consulter | « Ma santé » | Le problème « Insuffisance cardiaque » consigné par l'équipe | écran |
| OM-U-06 | consulter | « Mes fiches et questionnaires » | La fiche « Bien mesurer sa saturation » est remise | écran |
| OM-U-07 | consulter | « Mon compte » | Qui voit mes données : le proche aidant y figure (consentement actif); « Mes consentements » s'ouvre | écran |
| OM-U-08 | refuser | — (session de l'usagère) | Un autre dossier (espace, prochaines visites) → 403 « Aucun titre ne permet cet accès »; la tournée → 403; « mes accès » des proches → 403 | API |
| OM-U-09 | appeler | `26-usagere-appel-video.yaml` : l'infirmière (jouée par l'API) appelle en vidéo; l'usagère répond, lit l'explication, accorde caméra et micro, entre dans la salle du serveur média OVH, raccroche | La sonnerie, l'explication puis la salle paraissent; le serveur consigne un appel vidéo ouvert pendant la passe, par l'infirmière, l'usagère parmi les participants | écran + API |

## Proche aidant — `proche.demonstration` (`.maestro/ovh/22-proche-sur-ovh.yaml`)

| Cas | Type | Geste | Résultat attendu | Preuve |
|---|---|---|---|---|
| OM-P-01 | consulter | Se connecter sur l'adresse OVH | L'application ouvre l'espace de la **seule** personne qui a consenti (Louise Tremblay) | écran |
| OM-P-02 | consulter | Accueil et « Ma santé » de la personne accompagnée | Ses mesures attendues et son problème de santé sont lus | écran |
| OM-P-03 | ajouter | « Messages » → écrire → « Envoyer » | Le message paraît; le serveur le porte au dossier de la personne, sous l'identité du proche | écran + API |
| OM-P-04 | refuser | « Mon compte » | « Mes consentements » n'est pas offert au proche (seule la personne se prononce) | écran |
| OM-P-05 | refuser | — (session du proche) | Dossier sans consentement → 403; messages de ce dossier → 403; consentements de la personne → 403; consentement à l'aide → 403 (permission absente); `mes-acces` ne compte qu'une personne | API |

## Second facteur — `proche.demonstration` (`.maestro/ovh/27-proche-second-facteur.yaml`, profil `second-facteur`)

Le second facteur est armé par l'API au début du profil (secret et codes de secours dans un fichier 0600 des sorties, jamais dans le dépôt), puis retiré par le compte d'administration à la fin, même en cas d'échec.

| Cas | Type | Geste | Résultat attendu | Preuve |
|---|---|---|---|---|
| OM-F-01 | refuser | Identifiant et mot de passe, puis code `000000` | « Votre code de sécurité » est demandé; le code faux est refusé, l'espace reste fermé | écran |
| OM-F-02 | se connecter | Code TOTP calculé du secret (`scripts/code-totp.js`, RFC 6238) | « Continuer avec » la personne accompagnée | écran |
| OM-F-03 | se connecter | « Je n'ai pas mon application » → un code de secours | La session s'ouvre | écran |
| OM-F-04 | refuser | Le même code de secours une seconde fois | Refusé; « Recommencer la connexion » ramène à l'identifiant | écran |
| OM-F-05 | vérifier | `sur-ovh.mjs verifier-le-second-facteur` | Le serveur compte un code de secours de moins; le second facteur reste actif | API |

## Transversal

| Cas | Geste | Résultat attendu | Preuve |
|---|---|---|---|
| OM-J | Lire le journal d'utilisation (compte d'administration) | Les actes de chacun des trois comptes depuis le début de la passe sont consignés | API |
| OM-A | Hiérarchie de chaque onglet de chaque rôle (`90-onglet.yaml` puis `verifier-hierarchie-maestro.mjs`) | Aucun élément actionnable sans nom; cibles ≥ 44 points; aucun touchable superposé; écart ≥ 8 points entre cibles d’un même défilant | hiérarchie Maestro |

## Résultats de la passe — 2026-12-10

**Outillage** : émulateur Android TelesoinDemo (Android 14, x86_64), APK de développement au JavaScript embarqué,
Maestro, contre `https://telesoin.vinaitsolution.com` (version servie construite le 2026-12-10, develop `8c2816dd`, puis
redéployée à 15 h 03 Z en cours de passe). iOS non joué : Expo 57 exige Xcode 26, le poste n'a que macOS 14 / Xcode 16.2.

**Passes retenues** : `20261210-092340` (complète, onglets compris : OM-A), `20261210-101330` (intervenante, après
correctifs), `20261210-104415` (usagère) et `20261210-105001` (proche), ces deux dernières avec l'APK portant tous les
correctifs. Chaque passe a été nettoyée (visites annulées, tâches d'essai annulées).

| Cas | Résultat | Remarque |
|---|---|---|
| OM-I-01 | ✅ | |
| OM-I-02 | ✅ | Échouait d'abord : défaut D2 (compteur d'équipe), corrigé |
| OM-I-03 | ✅ | Échouait d'abord : défaut D3 (fiche ouverte au défilement de la tournée), corrigé |
| OM-I-04 | ✅ écran + API | |
| OM-I-05 | ✅ écran + API | |
| OM-I-06 | ✅ écran + API | |
| OM-I-07 | ✅ API | |
| OM-I-08 | ⏳ | US-612 (cartographie OVH) |
| OM-I-09 | ✅ | |
| OM-U-01 à OM-U-03 | ✅ (écran + API pour 02 et 03) | |
| OM-U-04 | ✅ écran + API | Défaut D4 relevé ici (ses propres messages comptés « non lus »), corrigé |
| OM-U-05 à OM-U-07 | ✅ | |
| OM-U-08 | ✅ API | |
| OM-P-01 | ❌ sur l'API servie, ⏳ déploiement | Défaut D1 : `mes-acces` ne nommait pas la personne. Corrigé (API + application) sur la branche; l'API servie ne l'a pas encore : l'application montre « Personne suivie (nom non communiqué) » et le reste du parcours est joué avec `OVH_PERSONNE` |
| OM-P-02 à OM-P-04 | ✅ (écran + API pour 03) | |
| OM-P-05 | ✅ API | `mes-acces` ne compte qu'une personne |
| OM-J | ✅ | Actes des trois comptes consignés |
| OM-A | ✅ | Intervenante 5 onglets, usagère 6, proche 3 : aucun élément sans nom, cibles ≥ 44 pt, aucun touchable superposé |

**Défauts corrigés** (chacun avec ses essais) :

- **D1** — `GET /api/espace-usager/mes-acces` sans le nom de la personne : `ConsulterMesAcces` rend `nomUsager`
  (une lecture des fiches); l'écran du proche l'affiche, ou « Personne suivie (nom non communiqué) ».
- **D2** — compteur « Tâches » de la journée calculé sur toute l'équipe : il compte désormais les tâches ouvertes de
  l'intervenante, comme « Mes tâches » qu'il ouvre.
- **D3** — visite, fiche et questionnaire ouverts au défilement de la liste (titre et retour hors de l'écran) : une clé
  propre à chaque écran poussé (VI-06, FI-03, QU-03; ME-08 en garde).
- **D4** — l'usagère et le proche voyaient leurs propres messages « non lus » (pastille, « Votre équipe vous a écrit »,
  « Marquer comme lu ») : le serveur ne tient qu'un drapeau « lu » par message; un message de soi n'est plus à lire
  (ML-01 à ML-03, MS-03).

**Constats non corrigés** (hors périmètre, à arbitrer) : « Qui vous lit » affiche des identifiants et la profession
« Autre » (données de démonstration et noms d'auteurs); pour le proche, un message de la personne accompagnée est
annoncé « Votre équipe vous a écrit »; une tâche d'équipe sans assignation n'apparaît pas dans « Mes tâches »; les fils
de la démonstration s'allongent à chaque passe (messages préfixés `OVH-MOBILE-`, actes cliniques conservés).
