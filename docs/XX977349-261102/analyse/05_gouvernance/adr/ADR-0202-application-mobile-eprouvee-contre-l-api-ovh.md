# ADR-0202 — L'application mobile éprouvée contre l'API de la démonstration OVH, par relais de l'exécuteur

- **Statut** : Accepté
- **Date** : 2026-12-09
- **Exigences** : Devis 6.8 (consultation de la tournée et de la fiche), 6.9 (confirmation du service rendu),
  section M (mobilité, hors ligne); WCAG 2.2 AA / SGQRI 008 3.0
- **S'appuie sur** : ADR-0012 (application intervenant hors ligne), ADR-0201 (campagne e2e sur OVH),
  ADR-0195 (gabarit téléphone 360 × 800)

## Contexte et problème

La passe Maestro éprouve l'application Expo contre une doublure. Il restait à montrer que la même application,
sans rien de simulé, parle à l'API publiée (https://telesoin.vinaitsolution.com) : ouverture de session, tournée,
fiche, confirmation du service rendu, saisie gardée hors ligne puis envoyée au retour du réseau. La campagne OVH
(ADR-0201) est pilotée par Playwright, dans un navigateur; or l'API de la démonstration n'ouvre pas ses réponses
aux autres origines (aucun CORS), et n'a pas à le faire pour un essai.

## Options envisagées

1. **Ouvrir le CORS de la démonstration à `localhost`** : élargit la surface d'attaque d'un environnement public
   pour le seul confort des essais; rejetée.
2. **Maestro sur émulateur contre OVH** : exige un émulateur Android ou iOS sur le poste et en CI, ne produit pas
   les vidéos de la campagne, et ne passe pas par axe-core; écartée pour cette campagne (la passe Maestro reste).
3. **Mandataire HTTP local (réécriture d'origine)** : un processus de plus à démarrer et à arrêter, et des témoins
   à réécrire de domaine; écartée.
4. **Relais par l'exécuteur Playwright** : l'export web d'Expo est servi en local, et chaque appel `**/api/**` est
   porté à la démonstration par `route.fetch`, avec le témoin de session du contexte (retenue).

## Décision

- `e2e/ovh/librairie/mobile-ovh.ts` sert l'export web (`npm run export:web`, `dist-web`) sur `localhost:4321`
  et relaie chaque appel : chemin, requête, corps et en-têtes sont ceux de l'application; la réponse est celle du
  serveur. Le témoin `Set-Cookie` reste au contexte, sous le domaine de la démonstration.
- **Hors ligne** : le relais refuse la requête (`internetdisconnected`), exactement comme un téléphone sans réseau;
  l'essai vérifie la file sur l'appareil, puis l'envoi au retour du réseau, et le contrôle côté serveur
  (`GET /api/services-rendus/occurrences/{id}`).
- `e2e/ovh/section-m.spec.ts` planifie ses deux visites par l'API du pilote, à une heure dérivée du suffixe de
  l'exécution (pas de collision entre deux exécutions du même jour), et les annule à la fin. Gabarit 360 × 800,
  tactile; axe-core à la fin de chaque cas, comme toute la campagne.
- La session est réutilisée d'un cas à l'autre : le frein des tentatives de la démonstration (10 par identifiant
  par 15 min) ne doit pas être consommé par les essais.

## Conséquences

- La campagne a relevé que l'application annonçait « identifiant ou mot de passe incorrect » sur un refus 429
  (trop de tentatives) : elle dit désormais d'attendre (`src/local/refus-de-connexion.ts`, éprouvé à 100 %).
- L'export web diffère du binaire natif (stockage, réseau); ce qui est propre au natif (SQLite, notifications)
  reste couvert par Maestro et par les essais unitaires de l'application.
- Le relais ne vaut que pour les essais : aucun code de l'application ni du serveur ne le connaît.
