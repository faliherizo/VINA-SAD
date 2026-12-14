# ADR-0262 — Signature de l'usager sur place dans l'application mobile, et pavé de signature tactile

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Exigences** : Devis **7.6** (plusieurs mécanismes de confirmation du service selon les profils); Loi 25 / LPRPSP
  (minimisation : seuls l'empreinte du récapitulatif, le nom déclaré et, pour un représentant, celui de l'usager
  partent chez le fournisseur); WCAG 2.2 AA / SGQRI 008 3.0 (écran tendu à l'usager : cibles de 44 px et plus,
  alternative au geste de tracé — 2.5.1, 2.5.7)
- **S'appuie sur** : ADR-0103 (mécanismes à preuve, tracé vectoriel 300 × 150), ADR-0118 (confirmation avec preuve
  hors ligne, gardée au coffre), ADR-0126 (intégration de l'interface du signataire de VinaSign), ADR-0132
  (démonstration sur émulateur, doublure de l'API), ADR-0209 (signature sur place : signataire `sur-place`, enveloppe
  `empreinte`, relecture avant consignation); côté VinaSign : VS-051 (pavé de signature), VS-055 (avis à
  l'intégrateur)
- **Migration** : aucune; aucun point d'entrée ajouté (OpenAPI inchangée)
- **Story** : US-626 (US-652 : dernier critère fonctionnel 🟡)

## Contexte et problème

ADR-0209 a livré la signature de l'usager, ou de son représentant légal, sur place dans une session intégrée de
VinaSign, mais **sur l'écran web seulement** : l'application mobile de l'intervenante n'offrait que le tracé vectoriel
et le nom tapé. Le critère 7.6 restait 🟡 pour cette raison et parce que l'écran mobile de confirmation avec preuve
n'avait jamais tourné sur un appareil (la doublure de l'API ne servait même pas l'occurrence).

Deux difficultés propres au mobile :

1. **Pas de page parente.** L'interface du signataire de VinaSign n'avise l'intégrateur que par `postMessage` vers la
   page parente d'une iframe (VS-055), à l'origine lue dans `ancestorOrigins` ou le référent. Dans une vue web native
   (`react-native-webview`), la session est la page principale : aucun avis ne sortait.
2. **Le geste.** La demande du 2026-12-11 veut un pavé « comme VinaSign » sur tout appareil tactile : ouvert en
   « Tracer », au doigt ou au stylet, en grand, effaçable, « Taper son nom » restant l'alternative accessible.

## Options envisagées

1. **Ouvrir la session dans le navigateur du système** (`Linking.openURL`), puis « J'ai signé » au retour dans
   l'application : aucun module natif, mais l'usager quitte l'application sur l'appareil de l'intervenante, la
   session reste dans l'historique du navigateur, et le retour dépend de la personne. Rejetée.
2. **Vue web native, avis par un script injecté** qui remplace `window.parent` et le référent pour tromper la page de
   VinaSign : aucun changement chez VinaSign, mais une usurpation fragile de l'origine parente, cassée à la première
   évolution de la page. Rejetée.
3. **Vue web native restreinte à l'origine de VinaSign, avis par le pont de la vue, et relecture serveur qui fait
   foi** (retenue) : VinaSign avise aussi par `window.ReactNativeWebView.postMessage` quand la session intégrée est
   la page principale (changement de la branche `correctifs-telesoin`); l'application garde en outre un bouton
   « La personne a signé : confirmer » qui suffit sans l'avis, puisque le serveur relit l'enveloppe.
4. **Ouvrir un nouveau point d'entrée mobile** (session et confirmation en un appel) : dupliquerait ADR-0209 sans
   rien apporter; les points d'entrée existants suffisent. Rejetée.

## Décision

**Même contrat serveur que le web (ADR-0209), sans point d'entrée ajouté.** L'application envoie à
`POST /api/services-rendus/occurrences/{id}/signature-sur-place` la confirmation telle qu'elle sera envoyée (preuve
`signature` sans tracé ni enveloppe), reçoit `{ enveloppe, adresse, origine, expireLe }`, et confirme par
`POST /api/services-rendus/occurrences/{id}` avec l'enveloppe dans la preuve; l'abandon annule par
`…/signature-sur-place/{enveloppe}/annulation`. Le serveur relit l'enveloppe chez VinaSign et garde le sceau
horodaté : rien de nouveau côté API ni côté base.

**Règles dans un module sans React Native** (`telesoin-mobile/src/intervenant/signature-sur-place.ts`, essais Node) :

- l'adresse n'est affichée que si elle est une session intégrée (`/integre/{jeton}`) de l'origine offerte par
  l'établissement, en https — en http seulement sur le poste du développeur (`localhost`, `127.0.0.1`) et l'alias de
  l'hôte vu de l'émulateur Android (`10.0.2.2`); sinon refus typé `AdresseDeSessionRefusee`, rien n'est affiché;
- la vue ne navigue jamais hors de cette origine (`onShouldStartLoadWithRequest`), n'ouvre aucune fenêtre, ne lit
  aucun fichier et ne garde aucun témoin (navigation privée);
- seuls les messages `{ source: 'vinasign', avis }` sont lus (texte JSON du pont, ou objet de l'iframe);
- seul « signé » mène à la confirmation, et une seule fois (avis ou bouton); « refusé » et « erreur » s'annoncent;
  « fermé » ou « Fermer sans signer » annulent l'enveloppe (un échec d'annulation ne bloque pas : l'enveloppe expire);
- la façon de signer « sur place » n'est proposée qu'**en ligne** et si l'établissement l'a retenue
  (`signatureSurPlace` de l'occurrence); **hors ligne**, le tracé reprend et rien de cette façon n'entre en file : la
  confirmation hors ligne d'ADR-0118 est inchangée (tracé ou nom tapé, scellés au retour du réseau).

**Deux rendus de la session** : `SessionVinaSign.tsx` (vue web native, `react-native-webview` 13.16.1, la version
qu'Expo 57 fournit) et `SessionVinaSign.web.tsx` (iframe, pour le rendu web de l'application éprouvé par Playwright,
avec la même vérification de l'origine et de la source que l'écran web).

**Côté VinaSign** (branche `correctifs-telesoin`, `AvisParent`) : quand la page n'a pas de parent, qu'une session
intégrée a déclaré ses origines et que le pont `window.ReactNativeWebView` existe, l'avis part par ce pont, en texte
JSON; dans une iframe, rien ne change. L'avis ne porte ni donnée personnelle ni jeton.

**Pavé tactile, web et mobile.** Le pavé s'ouvre en « Tracer » (déjà le défaut d'ADR-0103) et :

- web : sur un pointeur grossier (`(pointer: coarse)` — téléphone, tablette, navigateur tactile), la zone prend toute
  la largeur (classe `zone--tactile`), le trait s'épaissit (6 px au lieu de 4), et sur un téléphone en portrait une
  ligne propose de tourner l'appareil à l'horizontale; Pointer Events et `touch-action: none` (déjà en place); à la
  souris, la zone garde sa taille et les deux façons restent offertes;
- mobile : la zone occupe déjà toute la largeur; en portrait, la même invitation à passer en paysage s'affiche;
- le tracé reste le chemin vectoriel d'ADR-0103, ramené au cadre de 300 × 150, scellé par VinaSign (empreinte).

## Conséquences

- **Positives** : la signature sur place est offerte sur les deux écrans de l'intervenante, au même contrat, sans
  migration ni point d'entrée; l'écran mobile de confirmation avec preuve (tracé, nom tapé, géolocalisation,
  session VinaSign) tourne sur l'émulateur Android contre la doublure, dont le simulateur de VinaSign relit
  l'enveloppe comme le vrai serveur; le pavé tactile se comporte comme celui de VinaSign.
- **Négatives** : une dépendance native de plus (`react-native-webview`), qui exige de reconstruire l'application;
  tant que la branche `correctifs-telesoin` de VinaSign n'est pas fusionnée et déployée, l'avis du pont n'existe pas
  chez le VinaSign déployé : l'intervenante touche « La personne a signé : confirmer », et la relecture serveur fait
  foi (aucune confirmation sans enveloppe signée).
- **Neutres** : l'iframe du rendu web de l'application n'est pas la cible de production (l'application tourne en
  natif); elle sert l'essai Playwright et l'accessibilité.
- **Reste** : fusion et déploiement de la branche VinaSign par son équipe ⛔ (accès, non fonction); passe sur
  l'appareil réel et contre l'API OVH (US-652 b), filmée.

## Vérification

- Unitaires mobile : `signature-sur-place.test.ts` (SP-01 à SP-10), `preuves.test.ts`; cas d'essai
  `telesoin-mobile/src/intervenant/essais/cas-d-essai-signature-sur-place.md`.
- Karma : `preuves-de-confirmation.spec.ts` (pointeur tactile, pavé en grand, trait, souris).
- Playwright (émulation tactile `hasTouch`) : `telesoin-ui/e2e/mobile-natif/signature-sur-place-mobile.spec.ts`
  (rendu web de l'application, session VinaSign simulée) et `telesoin-ui/e2e/scenarios/pave-de-signature-tactile.spec.ts`
  (écran web); axe-core dans chaque état, cibles de 44 px, aucun recouvrement à 360, 390, 768, 1280 et 1680 px.
- Maestro sur l'émulateur Android (`TelesoinDemo`, Android 14, x86_64), contre la doublure de l'API
  (`outils/api-de-demonstration.mjs`, simulateur de VinaSign compris) : `.maestro/15-preuve-signature-tracee.yaml` à
  `18-preuve-session-vinasign.yaml`, cas d'essai `.maestro/cas-d-essai/US-626-confirmation-avec-preuve-sur-appareil.md`;
  joués le 2026-12-14, chacun vérifié par ce que la doublure a reçu (tracé, nom tapé sans tracé, position, enveloppe
  refusée puis annulée, enveloppe signée jointe à la confirmation). Sur l'hôte très chargé, le pilote de Maestro a
  parfois manqué son démarrage : délai porté à 4 minutes (`MAESTRO_DRIVER_STARTUP_TIMEOUT`) dans
  `outils/demontrer-sur-appareils.sh`. Restent la passe sur appareil physique et contre l'API OVH (US-652 b).
- Contrat du port de signature personnelle (sur place compris) contre `SimulateurVinaSign` et le vrai VinaSign en
  conteneurs (`BacASableVinaSign`) : `SignaturePersonnelleVinaSignSimuleeTest`, `SignaturePersonnelleVinaSignContratTest`.
- VinaSign : `avis-parent.spec.ts` (pont de la vue native).
