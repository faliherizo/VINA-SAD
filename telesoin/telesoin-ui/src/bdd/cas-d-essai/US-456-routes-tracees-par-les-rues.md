# Cas d'essai — US-456 : les routes tracées par les rues sur la carte (interface)

- **Exigences** : Devis 6.3 (routes sur une carte), 6.6 (route planifiée relue telle qu'elle a été proposée).
- **Décision** : ADR-0104 (tracé d'OSRM conservé avec la version du plan, polyligne encodée de précision 5).
- **Objets essayés** : `decoderLaPolyligne` (`cartographie/polyligne.ts`), `donneesDeLaCarte`, `CarteDesRoutes`.
- **Logique serveur** : éprouvée par `trace-des-routes.feature` (telesoin-application, US-456).
- **Preuves** : Karma `polyligne.spec.ts`, `donnees-de-la-carte.spec.ts`, `carte-des-routes.spec.ts`, `rendu-maplibre.spec.ts`;
  e2e `carte-des-routes.spec.ts`.

| Cas | Situation | Résultat attendu |
|---|---|---|
| CE-01 | La route porte un tracé (`trace`) | Le trait suit le tracé; l'emprise le contient; la légende dit « tracé par les rues » |
| CE-02 | Tracé absent, vide, illisible ou d'un seul point | Départ, visites dans l'ordre et retour en segments droits; la légende dit « visites reliées en ligne droite » |
| CE-03 | Polyligne de référence du format | Décodée à l'identique, longitude puis latitude |
| CE-04 | Polyligne tronquée ou hors de l'alphabet | Refusée (`null`) plutôt que dessinée fausse |
| CE-05 | Modification à la main (version 2) | La route retracée dans son nouvel ordre; légende « tracé par les rues » |
| CE-06 | Écran `/routes` sous la politique de production | Aucune requête hors de l'origine; axe sans violation; ni débordement ni recouvrement aux quatre largeurs |
