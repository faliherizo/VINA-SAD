# Maquettes mobiles — profil usager suivi à domicile

> Révision 2026-11-27 (US-551, ADR-0149). Rôle `ROLE_TS_USAGER`. Index, conventions, légende et écrans communs
> (connexion, second facteur, mot de passe, « Mon compte », mode d'emploi) : [maquettes_mobile.md](maquettes_mobile.md).
> Traçabilité et écarts : [maquettes_mobile_validation.md](maquettes_mobile_validation.md).

**Public** : une personne souvent âgée, tenant le téléphone d'une main. D'où : une action à la fois, gros
caractères, vocabulaire non technique, aucune donnée anxiogène, cibles de 56 points, rien de clinique écrit depuis
le téléphone (sauf mesures, réponses et messages). **Six onglets** : Mesures · Questions · Messages · Santé · Fiches ·
Compte, chacun retiré si son module n'est pas offert à l'établissement (FONC-T06), « Compte » toujours présent.

**Ce qui marche sans réseau** : la saisie des mesures (file chiffrée, heure réelle de prise, ADR-0118); la lecture
des messages déjà chargés tant que l'application reste ouverte. Le reste vient du serveur et le dit
([`17_architecture_client.md`](../05_gouvernance/17_architecture_client.md) § 5).

Chemin des sources : `M/` = [`telesoin/telesoin-mobile/`](../../../../telesoin/telesoin-mobile/).

---

## MOB-U00 — Bandeaux transverses (appel entrant, nouveau message)

- **Statut** : existant — [`M/src/App.tsx`](../../../../telesoin/telesoin-mobile/src/App.tsx) (veille de 30 s).
- **But** : annoncer un appel de l'équipe (sans le décrocher : il se prend sur le web) et un message arrivé.
- **Données** : nature de l'appel; nombre de messages arrivés depuis le relevé précédent.
- **Actions** : toucher l'avis de message → onglet « Messages » (l'avis s'éteint dès qu'on y arrive).
- **États** : aucun avis au premier relevé (on n'annonce que ce qui vient d'arriver); hors ligne → l'état précédent
  est gardé (pas d'annonce « aucun appel » à tort); module « communication » éteint → aucun appel ni relevé.
- **Accessibilité** : appel en `alert` `assertive`; avis de message = bouton pleine largeur de 56 points, nom
  « Votre équipe vous a écrit. Toucher pour aller lire vos messages. »
- **Exigences** : 10.1 (fil du dossier), 23.12 (appels absents du mobile — limitation déclarée).

```
+--------------------------------------+
|▌Votre équipe vous appelle            |
|▌Visio — répondez depuis votre        |
|▌tablette ou votre ordinateur.        |
+--------------------------------------+
|▌Nouveau message                      |  ← bouton : ouvre « Messages »
|▌Votre équipe vous a écrit. Touchez   |
|▌ici pour le lire.                    |
+--------------------------------------+
| <onglet courant>                     |
```

## MOB-U01 — Mes mesures (onglet « Mesures »)

- **Statut** : existant — [`M/src/ecrans/MesTaches.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/MesTaches.tsx);
  **état « valeur illisible » créé** (US-552, `M/src/local/valeur-de-mesure.ts`).
- **But** : prendre les relevés attendus aujourd'hui, un à la fois.
- **Données** : rappels de l'équipe (en tête, formulés par le serveur), mesures attendues (libellé, unité, en
  retard ou non), mesures en attente d'envoi sur l'appareil, dernières mesures transmises.
- **Actions** : tirer pour rafraîchir; « Saisir ma mesure » → champ décimal → « Envoyer » / « Annuler ».
- **États** :
  - chargement : indicateur de rafraîchissement;
  - vide : « Vous n'avez rien à faire pour le moment. Merci, et à bientôt. »;
  - **hors ligne** : « Pas de réseau pour le moment. Vous pouvez tout de même inscrire vos mesures. » (`alert`) et
    « N mesures attendent d'être transmises. »; la mesure part seule au retour du réseau, à son heure de prise;
  - **erreur de saisie** (créé) : vide, lettres, notation savante, zéro → message qui dit quoi inscrire, annoncé,
    saisie gardée dans le champ (avant : le bouton ne faisait rien);
  - succès : « Merci, votre mesure est transmise. » ou « … enregistrée et partira dès que le réseau reviendra. »
- **Navigation** : premier onglet; aucune sous-page.
- **Accessibilité** : champ étiqueté « Valeur de <mesure> », consigne « Inscrivez votre pouls en bpm »; erreur sous le
  champ et dans `accessibilityHint`; mesure en retard écrite, non seulement colorée; rappel du 911 en pied.
- **Exigences** : 6.8 (hors ligne, volet usager), 16.11, 23.9, 23.12. Essais : `file-des-mesures.test.ts`,
  `valeur-de-mesure.test.ts` (ME-01 à ME-04), e2e `etats-des-ecrans-mobiles.spec.ts` (ME-01 à ME-05, PA-07),
  `orientation-mobile.spec.ts`.

```
Portrait                                  Paysage (téléphone couché)
+--------------------------------------+  +-----------------------------------------------------+-------+
| Bonjour                              |  |        Bonjour                                      |▸📋    |
|▌Pas de réseau pour le moment. Vous   |  |        ▌Pas de réseau pour le moment. …             | 📝    |
|▌pouvez tout de même inscrire vos     |  |        ▌1 mesure attend d'être transmise.           | 💬(2) |
|▌mesures.                             |  |        ┃C'est bientôt l'heure de votre pouls.       | 🩺    |
|▌1 mesure attend d'être transmise.    |  |        +-----------------------------------------+  | 📖    |
|┃C'est bientôt l'heure de votre pouls.|  |        | Pouls                                   |  | 👤    |
| +----------------------------------+ |  |        | Inscrivez votre pouls en bpm            |  |       |
| | Pouls                            | |  |        | [ abc                               ]   |  |       |
| | Inscrivez votre pouls en bpm     | |  |        | Inscrivez seulement des chiffres …      |  |       |
| | [ abc                          ] | |  |        | [ Envoyer ]  [ Annuler ]                |  |       |
| | Inscrivez seulement des chiffres,| |  |        +-----------------------------------------+  |       |
| | avec une virgule s'il le faut :  | |  +-----------------------------------------------------+-------+
| | par exemple 72 ou 36,8.          | |
| | [            Envoyer           ] | |
| | [            Annuler           ] | |
| +----------------------------------+ |
| Ce que vous avez déjà transmis       |
|  Poids : 71,2 kg                     |
| En cas d'urgence, composez le 911.   |
+--------------------------------------+
| ▸📋  📝  💬(2)  🩺  📖  👤           |
+--------------------------------------+
```

## MOB-U02 — Questionnaires (onglet « Questions »)

- **Statut** : existant — [`M/src/ecrans/MesQuestionnaires.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/MesQuestionnaires.tsx);
  parcours adaptatif `M/src/local/parcours.ts`; retour d'envoi annoncé et boutons nommés **créés** (US-552).
- **But** : remplir les questionnaires attendus; une question de relance n'apparaît que si la réponse l'appelle.
- **Données** : questionnaires (titre, nombre de questions); questions posées selon les réponses.
- **Actions** : « Répondre » (nom accessible « Répondre au questionnaire « <titre> » ») → questions → « Envoyer mes
  réponses » (inactif tant qu'il en manque) / « Revenir ».
- **États** : vide (« Aucun questionnaire à remplir aujourd'hui. »); **hors ligne** (« … pas disponibles hors
  connexion … », plutôt qu'une liste vide qui se lirait « rien à faire »); « Il reste N question(s) »; envoi refusé
  (« Vos réponses n'ont pas pu être envoyées. Réessayez quand le réseau sera revenu. », annoncé); succès annoncé.
- **Navigation** : liste → questionnaire (remplace le contenu) → « Revenir ».
- **Accessibilité** : chaque question est un groupe étiqueté; choix en boutons radio de 56 points, état écrit.
- **Exigences** : 4.3 (règles conditionnelles, volet usager), 23.12. Essais : `formulaires.test.ts` (parcours),
  e2e QU-01, `orientation-mobile.spec.ts`. **Écart** : aucun essai de bout en bout du remplissage lui-même sur le
  rendu mobile (à faire, voir validation).

```
Liste                                     Questionnaire ouvert
+--------------------------------------+  +--------------------------------------+
| Questionnaires                       |  | Votre humeur                         |
|▌Merci, vos réponses sont envoyées.   |  | Vous êtes-vous senti triste ?        |
| +----------------------------------+ |  | [ (◉) Oui (choisi)               ]   |
| | Votre humeur                     | |  | [ ( ) Non                        ]   |
| | 5 question(s)                    | |  | Depuis combien de jours ?   ← relance|
| | [           Répondre           ] | |  | [______]                             |
| +----------------------------------+ |  | Il reste 1 question(s) à répondre.   |
| | Votre sommeil                    | |  | [   Envoyer mes réponses (inactif) ] |
| | [           Répondre           ] | |  | [             Revenir              ] |
| +----------------------------------+ |  +--------------------------------------+
+--------------------------------------+
| 📋  ▸📝  💬  🩺  📖  👤              |
+--------------------------------------+
```

## MOB-U03 — Messages (onglet « Messages »)

- **Statut** : existant — [`M/src/ecrans/Messagerie.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/Messagerie.tsx);
  avis hors ligne annoncé et « Marquer comme lu » nommé **créés** (US-552).
- **But** : le fil **du dossier**, partagé avec l'équipe (jamais une conversation privée), et qui le lira.
- **Données** : « Qui vous lit » (nom, profession, en ligne); messages (rôle de l'auteur, contenu, date, lu ou non).
- **Actions** : « Une question ? Demander à l'aide automatisée » (si le module IA est offert) → MOB-U04;
  « Marquer comme lu » (nom : « … le message de <rôle> du <date> »); « Envoyer » (inactif si vide).
- **États** : vide (« Aucun message pour l'instant. »); **hors ligne / serveur injoignable** (annoncé : anciens
  messages lisibles, le message écrit reste dans le champ, à renvoyer au retour du réseau); envoi en cours.
- **Navigation** : onglet; pastille du nombre de non-lus; l'avis MOB-U00 y conduit.
- **Accessibilité** : « Un message envoyé ne peut être ni modifié ni supprimé » écrit **avant** l'envoi; 911 en pied.
- **Exigences** : 10.1, 16.18 (destinataires selon consentement), 21.6 (assistant désactivable). Essais : e2e MS-01,
  MS-02, `mise-en-page-mobile.spec.ts` (pastille), `orientation-mobile.spec.ts`.

```
+--------------------------------------+
| Messages                             |
| Vos messages … partagés avec votre   |
| équipe de soins.                     |
|▌Le réseau ne répond pas. Vos anciens |
|▌messages restent lisibles. Ce que    |
|▌vous écrivez reste dans le champ …   |
| [ Une question ? Demander à l'aide ] |
| [ automatisée                      ] |
| Qui vous lit                         |
|  Anne Roy — Infirmière · en ligne    |
| +----------------------------------+ |
| | Infirmière                       | |
| | Pensez à votre pesée.            | |
| | 27 nov., 08 h 00                 | |
| | [       Marquer comme lu       ] | |
| +----------------------------------+ |
| Écrire à mon équipe                  |
| [__________________________________] |
| [__________________________________] |
| Un message envoyé ne peut être ni    |
| modifié ni supprimé.                 |
| [             Envoyer              ] |
| En cas d'urgence, composez le 911.   |
+--------------------------------------+
| 📋  📝  ▸💬(2)  🩺  📖  👤           |
+--------------------------------------+
```

## MOB-U04 — Aide automatisée (dans « Messages »)

- **Statut** : existant — [`M/src/ecrans/Assistant.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/Assistant.tsx).
- **But** : répondre à ce qui n'est pas clinique (prochaine mesure, fiche remise); passer la main à l'équipe dès que la
  question touche l'état de la personne, avec un message déjà rédigé.
- **Actions** : exemples en boutons; « Poser ma question »; « Transmettre à mon équipe »; « Fermer ».
- **États** : réponse; question clinique → message proposé; refus (module non autorisé, 403) dit; panne dite avec le
  chemin vers « Messages ». Aucune conversation n'est conservée.
- **Exigences** : 21.1, 21.5, 21.6, 21.8 (volet usager). Essai : couvert par la mise en page seulement — **écart**.

```
+--------------------------------------+
| Une question ?                       |
| [ Quand est ma prochaine mesure ?  ] |
| [ Que disait ma fiche sur le sel ? ] |
| Votre question [__________________]  |
| [        Poser ma question         ] |
| Réponse : …                          |
| [   Transmettre à mon équipe       ] |
| [              Fermer              ] |
+--------------------------------------+
```

## MOB-U05 — Ma santé (onglet « Santé »)

- **Statut** : existant — [`M/src/ecrans/MaSante.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/MaSante.tsx).
- **But** : l'écran qu'on montre à l'urgence : **allergies d'abord**, puis problèmes suivis, médicaments,
  consultations; rapport de santé relu; choix sur l'aide automatisée. Lecture seule du dossier.
- **Actions** : « Demander un rapport de santé »; case « J'accepte que mes données soient relues hors de mon
  établissement » (consentement révocable).
- **États** : chargement; **hors ligne** (dit); vide par section (« Aucun médicament consigné par votre équipe de
  soins. »); rapport impossible avec sa raison (établissement non autorisé à l'IA en premier); demande en cours.
- **Navigation** : onglet. **Tablette couchée : deux colonnes**, allergies en haut à gauche.
- **Accessibilité** : criticité écrite (« Élevée »), jamais la seule couleur; sections titrées.
- **Exigences** : 3.2 (allergies, problèmes, médication, volet usager), 16.18, 21.6, 23.6. Essais : e2e
  `orientation-mobile.spec.ts` (deux colonnes, une colonne couché sur téléphone).

```
Portrait                                  Tablette couchée (1180 × 820) : deux colonnes
+--------------------------------------+  +---------------------------------------------------------------+
| Ma santé                             |  | Ma santé                                                      |
| Mes allergies                        |  | Mes allergies                  | Mes dernières consultations  |
|  Pénicilline — Élevée — Urticaire    |  |  Pénicilline — Élevée          |  Aucune consultation …       |
| Mes problèmes de santé suivis        |  | Mes problèmes de santé suivis  | Mon rapport de santé         |
|  Insuffisance cardiaque              |  |  Insuffisance cardiaque        |  [ Demander un rapport ]     |
| Mes médicaments                      |  | Mes médicaments                | Mon choix sur l'aide         |
|  Furosémide 40 mg — 1 fois par jour  |  |  Furosémide 40 mg              |  [x] J'accepte que …         |
| Mes dernières consultations          |  +---------------------------------------------------------------+
| Mon rapport de santé                 |  | 📋  📝  💬  ▸🩺  📖  👤                                       |
| [  Demander un rapport de santé    ] |  +---------------------------------------------------------------+
| Mon choix sur l'aide automatisée     |
| [x] J'accepte que mes données soient |
|     relues hors de mon établissement |
+--------------------------------------+
```

## MOB-U06 — Mes fiches (onglet « Fiches »)

- **Statut** : existant — [`M/src/ecrans/MesFiches.tsx`](../../../../telesoin/telesoin-mobile/src/ecrans/MesFiches.tsx);
  accusé en échec annoncé et « Lire » nommé **créés** (US-552).
- **But** : lire les fiches d'enseignement remises, telles que publiées, et en accuser la lecture.
- **Données** : titre, résumé, « Nouvelle » / « Déjà lue », date de remise; contenu.
- **Actions** : « Lire » (nom « Lire la fiche « <titre> » ») → « J'ai lu cette fiche » → « Revenir ».
- **États** : vide (« Votre équipe ne vous a pas encore remis de fiche d'information. »); **hors ligne** (dit);
  **accusé qui ne part pas** (créé : annoncé, à refaire au retour du réseau; avant : ignoré en silence).
- **Exigences** : 23.12 (contenu éducatif sur mobile). Essais : e2e FI-01, FI-02, `orientation-mobile.spec.ts`.

```
Liste                                     Fiche ouverte
+--------------------------------------+  +--------------------------------------+
| Mes fiches                           |  | Vivre avec l'insuffisance cardiaque  |
| +----------------------------------+ |  | Pesez-vous chaque matin. …           |
| | Vivre avec l'insuffisance …      | |  | Indiquer que vous l'avez lue évite   |
| | Les signes qui doivent vous …    | |  | qu'on vous la réexplique.            |
| | Nouvelle · remise le 2026-11-20  | |  | [      J'ai lu cette fiche         ] |
| | [             Lire             ] | |  |▌Votre accusé de lecture n'a pas pu   |
| +----------------------------------+ |  |▌partir. Touchez « J'ai lu … » de     |
+--------------------------------------+  |▌nouveau quand le réseau reviendra.   |
| 📋  📝  💬  🩺  ▸📖(2)  👤           |  | [             Revenir              ] |
+--------------------------------------+  +--------------------------------------+
```

## MOB-U07 — Mon compte (onglet « Compte »)

Voir [MOB-C06](maquettes_mobile.md#mob-c06--mon-compte) : identité, photo, droits, équipes, **qui a accès à mes
données et retrait de cet accès** (consentement, 16.18), questions de récupération, version, mode d'emploi, mot de
passe, déconnexion.

## À faire pour ce profil (écarts sans écran)

| Besoin | Exigence | Pourquoi pas d'écran aujourd'hui | Suite |
|---|---|---|---|
| Répondre à un appel vidéo sur le téléphone | 23.12, 10.x (communication) | Caméra et micro bloqués par choix (limitation déclarée n° 3) | Décision produit; non requis par la grille tant que le web l'offre |
| Appairer un objet connecté (Bluetooth) | 16.18 (consentement objets connectés : web) | Les objets transmettent par leur passerelle; permissions retirées du manifeste | Écran « Mes appareils » à concevoir le jour où l'appairage existera |
| Notification poussée (rappel, message) | 23.12 | Veille par sondage de 30 s | Étendre ADR-0095 (déjà en place pour l'intervenant) à l'usager |
| Lire questionnaires, fiches, santé hors ligne | 23.12 | Données servies par le serveur, non gardées (minimisation 23.9) | Limitation déclarée; à revoir avec Q-6.8 |
