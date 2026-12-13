# Cas e2e — Compte de l'usager et fusion de dossiers (US-647)

- **Exigence** : critère 19.7 (fusion de dossiers) et 3.1 (compte de l'usager); ADR-0244 — la fusion emporte les
  accès de la personne : le compte du dossier versé suit le dossier conservé, ou est suspendu si le conservé a déjà
  le sien; les consentements aux proches passent au dossier conservé (ADR-0028); l'annulation rend tout tel qu'avant.
- **Écrans** : `/doublons-d-usagers` (personnel du registre), `/mon-suivi` (usager).
- **Données** : `e2e/donnees/compte-et-fusion-de-dossiers.json` — les avis du compte de l'usager (dossier regroupé,
  autre compte suspendu, fusion annulée) et les textes attendus. Les doublons viennent de `doublons-simules.ts`.
  Côté serveur, la connexion au dossier conservé, la suspension, l'annulation qui coupe la session, le proche et le
  cloisonnement sont éprouvés par `CompteEtFusionSurPostgresTest` / `CompteEtFusionSurSqlServerTest`, les règles par
  `compte-et-fusion-de-dossiers.feature`.
- **Contrôles à chaque état** : axe-core sans violation; aux largeurs de référence (320 à 1680 px, dont 360, 390,
  768, 1280 et 1680), aucun débordement ni recouvrement; cibles d'au moins 24 px pour le personnel, 44 px pour
  l'usager (public âgé).

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CF-1 | Doublon proposé, personnel du registre | Motiver, « Fusionner » | Le message de réussite dit l'effet : « Le compte du dossier versé ouvre désormais le dossier conservé. » |
| CF-2 | Fusion décidée qui a suspendu un compte et reporté un consentement | Afficher les décidés | « Accès de la personne : Le compte du dossier versé est suspendu… Consentements aux proches reportés au dossier conservé : 1. » |
| CF-3 | Même fusion | Motiver, « Annuler la fusion » | « Comptes rétablis tels qu'avant la fusion. » |
| CF-4 | Usager dont le dossier a été versé, à sa connexion | Ouvrir « Mon suivi » | Encart « Avis sur votre compte » au-dessus du suivi : « regroupé deux dossiers à votre nom »; bouton « J'ai compris » d'au moins 44 px |
| CF-5 | Même avis | « J'ai compris » | `POST /api/mes-avis-de-compte/{avis}/lu`; l'encart disparaît; « Avis retiré. » annoncé par la région vivante |
| CF-6 | Usager du compte conservé, puis fusion annulée | Ouvrir « Mon suivi » avec deux avis | « Votre autre compte au portail est suspendu » et « a été annulé », chacun avec son bouton nommé par sa date |
