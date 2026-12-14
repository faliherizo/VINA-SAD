# Cas d'essai — pavé de signature tactile, écran web (US-626)

- **Exigences** : Devis 7.6; demande du 2026-12-11 (« signature à la main sur écran tactile, comme dans VinaSign »);
  WCAG 2.2 AA (2.5.1 et 2.5.7 : alternative au geste; 2.5.8 : cibles, portées à 44 px sur cet écran tendu à
  l'usager).
- **Décision** : ADR-0262 (pavé tactile), ADR-0103 (tracé vectoriel 300 × 150).
- **Essai** : `pave-de-signature-tactile.spec.ts`, émulation tactile de Chrome (`hasTouch`, `isMobile` :
  `pointer: coarse`), traits envoyés en événements tactiles réels (`Input.dispatchTouchEvent`). API simulée.

| Cas | Situation | Geste | Résultat attendu |
|---|---|---|---|
| PT-01 | Appareil tactile, « Signature de l’usager » | — | « Tracer sa signature » cochée d'emblée, « Taper son nom » offert; pavé en grand (`zone--tactile`, toute la largeur), `touch-action: none`; en portrait, invitation à tourner l'appareil; axe-core sans violation, aucun débordement ni recouvrement, cibles ≥ 44 px à 360, 390, 768, 1280 et 1680 px |
| PT-02 | PT-01 | Un trait au doigt dans le pavé | « Signature tracée. » (le doigt trace, `touch-action: none`); mêmes contrôles d'accessibilité et de mise en page |
| PT-03 | PT-02 | « Effacer le tracé » | « Zone de signature vide ou tracé trop court » |
| PT-04 | PT-01 | Appareil tourné (844 × 390) | L'invitation disparaît, le pavé reste |
| PT-05 | PT-01 | « Taper son nom (sans tracer) » | Le pavé disparaît, l'avis du nom tapé paraît; axe-core et mise en page sans défaut |
| PT-06 | Souris | — | Pavé à sa taille ordinaire, sans invitation; les deux façons offertes, « Tracer » cochée |
