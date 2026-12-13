# Cas d'essai — appel et messagerie avec l'infirmière, sur l'appareil (US-633)

- **Objet** : la part « appareil réel » des cas `telesoin-ui/e2e/scenarios/appel-et-messagerie-usager-infirmiere.cas.md`.
  Les cas web et rendu web d'Expo y sont joués par Playwright (deux contextes, média LiveKit réel); ici, la
  **construction native** sur émulateur, avec sa pile réseau et sa voie WebSocket (`/user/queue/signaux`, ADR-0238).
- **Parcours** : `13-messagerie-avec-l-infirmiere.yaml` (AM-M1, M4 à M6, M8) et `14-appel-de-l-infirmiere.yaml`
  (AM-A1, A3, A7). L'infirmière, de l'autre côté du fil, est jouée par l'API avec sa propre session
  (`scripts/infirmiere.js`) : Maestro ne pilote qu'un appareil.
- **Pile** : réelle (`RACINE`, pile locale ou démonstration), **pas la doublure** `outils/api-de-demonstration.mjs`, qui ne
  publie ni fil ni signal. Ces parcours ne sont donc pas dans la liste de `outils/demontrer-sur-appareils.sh`.
- **Limite connue** : l'application installée n'embarque pas le module média natif de LiveKit (client de développement
  Expo requis) : la sonnerie y offre « Refuser » et dit de répondre depuis la tablette ou l'ordinateur. Répondre se
  joue dans le rendu web (Playwright, AM-A2).
  **Levée par US-634** (ADR-0251) : l'application embarque LiveKit natif, et ces parcours ont été joués sur émulateur
  Android contre la pile locale — résultats dans `US-634-appel-natif-sur-appareil.md`.
- **Accessibilité** : après chaque parcours, `outils/verifier-hierarchie-maestro.mjs` (cibles ≥ 44 points, nom
  accessible); la sonnerie, « Refuser » et « Répondre » mesurent 56 points de haut.

## Légende

✅ réussi · ❌ échoué · 🔲 non joué (raison donnée)

| Cas | Parcours | Attendu | État |
|---|---|---|---|
| AM-M1 | 13 | message envoyé, champ vidé, « Envoyé — pas encore lu » | 🔲 aucun émulateur ni pile réelle joignable pendant US-633 (syntaxe vérifiée : `maestro check-syntax`) |
| AM-M5 | 13 | réponse de l'infirmière : « Messages, 1 en attente » et l'avis en moins de dix secondes | 🔲 idem |
| AM-M6 | 13 | l'avis ouvre le fil, le message est lu de lui-même | 🔲 idem |
| AM-M8 | 13 | fil affiché, un second message paraît sans quitter l'écran | 🔲 idem |
| AM-A1 | 14 | l'appel sonne en moins de dix secondes, « Refuser l'appel » offert | 🔲 idem |
| AM-A3 | 14 | refusé, il cesse de sonner et ne revient pas | 🔲 idem |
| AM-A7 | 14 | raccroché par l'infirmière pendant la sonnerie, il cesse aussitôt | 🔲 idem |
