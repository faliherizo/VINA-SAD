# Cas e2e — règles et accès propres à chaque type de prestataire (Devis 8.3; US-535, ADR-0141)

Scénarios de `scenarios/regles-des-types-de-partenaires.spec.ts`; données dans
`donnees/regles-des-types-de-partenaires.json`. L'API est simulée selon la forme de
`GET /api/administration/regles-des-types-de-partenaires`, `GET …/{type}/versions` et `POST …/{type}/versions`
(`librairie/regles-des-types-simulees.ts`). Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 /
WCAG 2.2 AA), aucun débordement ni recouvrement, cibles ≥ 24 px (écran d'administration, non grand public), aux quatre
largeurs (390, 768, 1280, 1680).

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Administration connectée; l'EÉSAD a la version 1 (reprise), la RI n'est pas réglée | Menu Administration → « Règles par type de prestataire » | URL `/regles-des-types-de-partenaires`; titre de niveau 1; avis « Un type que vous n'avez pas réglé n'ouvre rien »; l'EÉSAD choisie, sa version 1 et ses fonctions cochées; « Publier la version 2 » |
| CE-E2 | Idem | Choisir la RI | « Ce type n'a jamais été réglé »; aucune fonction cochée; « Aucune plage : le portail n'est ouvert à aucune heure »; « Publier la version 1 » |
| CE-E3 | La RI choisie | Cocher orientations et messages, nom de l'usager, « Rapport de visite » visible; durée 180 jours, 2 comptes; le second facteur se lit « Application d'authentification », obligatoire, sans case pour l'écarter (US-624); ajouter une plage; motif; publier | La publication envoie exactement ces règles; « Règles publiées »; la liste dit « RI — version 1 »; « Publier la version 2 »; l'historique montre la version 1, son motif et « Ouvre : Recevoir des orientations…, Écrire à l'établissement… » |
| CE-E4 | La RI choisie | Publier sans motif | Le refus « motif du changement est obligatoire » est affiché dans la région « Messages »; la saisie reste |
| CE-E5 | L'EÉSAD choisie | Republier sans rien changer, motif « Encore » | Refus « aucune version n'est publiée » |
| CE-E6 | Portail d'un partenaire dont le type n'ouvre que les orientations | Julie ouvre son portail | Les orientations paraissent; ni disponibilités, ni documents partagés, ni « Écrire », ni « Signaler », ni visites à confirmer |
