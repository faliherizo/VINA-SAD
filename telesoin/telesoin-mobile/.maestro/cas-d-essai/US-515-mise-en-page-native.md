# Cas d'essai — US-515 : orientations, clavier et zones sûres sur simulateur iOS et émulateur Android

- **Exigences** : Devis 23.1, 23.6; WCAG 2.2 1.3.4, 2.5.8 (ADR-0085, ADR-0132).
- **Parcours** : `.maestro/07-orientation-et-clavier.yaml`; captures gardées par le script; hiérarchie lue par
  `outils/verifier-hierarchie-maestro.mjs`.
- **Appareils** : iPhone 16 Pro (encoche « Dynamic Island », iOS 18.1) et émulateur Android 14 (API 34).
- **Non éprouvé** : tablette et téléphone physiques; versions minimales (Q-23.2).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| OR-01 | Écran de connexion, portrait | Toucher l'identifiant (clavier logiciel ouvert) | Le champ du mot de passe et « Me connecter » restent atteignables par défilement |
| OR-02 | Écran de connexion | Tourner en paysage | Titre, champs et bouton présents; aucun élément hors de l'écran ni sous l'encoche |
| OR-03 | Tournée, paysage | Lire la hiérarchie | Les deux onglets présents (barre latérale), contenus atteignables |
| OR-04 | Tournée, portrait | Revenir en portrait | Barre d'onglets en bas; rien de perdu |
| OR-05 | Chaque état | Lire la hiérarchie d'accessibilité | Éléments touchables libellés, ≥ 44 points; aucun dans la zone de l'encoche |
