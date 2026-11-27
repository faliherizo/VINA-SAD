# Cas d'essai e2e — US-543 : XSS stocké rendu dans chaque écran, sous la politique de contenu de production

- **Exigences** : Devis 16.2; OWASP WSTG-INPV-02, WSTG-CLNT-01; ASVS 4.0.3 V5.3.3, V14.4.3; plan
  `docs/XX977349-261102/analyse/05_gouvernance/25_tests_d_intrusion.md` § 4.3 (TI-XSS-02, TI-XSS-04, TI-XSS-05);
  ADR-0145.
- **Spec** : `intrusion-xss.spec.ts`. **Données** : `e2e/donnees/intrusion-xss.json` (charges, champs de texte libre
  empoisonnés, écrans repris de `mise-en-page.spec.ts`).
- **Politique de contenu** : lue dans `politique-contenu.conf` (celle que nginx sert en production) et posée sur chaque
  document de l'interface.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| CE-01 | Chaque réponse JSON de l'API (hors libellés et navigation) a ses champs de texte libre suffixés d'une charge XSS (`<script>`, `<img onerror>`, `<svg onload>`, `javascript:`, gabarit Angular, `<iframe srcdoc>`) | Ouvrir l'écran avec le compte qui y a droit, aux largeurs 390, 768, 1280 et 1680 | `window.__xss` jamais défini |
| CE-02 | CE-01 | Écouter les dialogues | Aucun `alert`/`confirm`/`prompt` |
| CE-03 | CE-01 | Inspecter le document | Aucun script contenant `__xss`, aucun attribut `on*`/`srcdoc` portant la charge, aucun `href`/`src` en `javascript:` |
| CE-04 | CE-01 | Écouter `securitypolicyviolation` | Aucune violation de la politique de contenu |
| CE-05 | CE-01 | Mesurer la page | Aucun débordement horizontal à chaque largeur |
| CE-06 | CE-01, 1680 px | axe-core | Aucune violation WCAG 2.2 A/AA avec les charges affichées |
| CE-07 | CE-01 | Lire le texte de la page | Annotation `charge-affichee-en-texte` : la charge est visible **comme texte** là où l'écran affiche le champ |
