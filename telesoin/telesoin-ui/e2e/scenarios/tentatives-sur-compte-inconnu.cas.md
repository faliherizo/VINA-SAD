# Cas e2e — registre des tentatives sur compte inconnu (Devis 18.13, 16.13; US-508, ADR-0130)

Scénarios de `scenarios/tentatives-sur-compte-inconnu.spec.ts`; données dans
`donnees/tentatives-sur-compte-inconnu.json`. L'API est simulée selon la forme de
`GET /api/exploitation/tentatives-sur-compte-inconnu` (période `du`/`au`, `page`). Chaque état est éprouvé : axe-core
sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, cibles ≥ 24 px (écran
d'exploitation, non grand public), aux quatre largeurs (390, 768, 1280, 1680).

| Cas | Situation | Geste | Attendu |
|---|---|---|---|
| CE-E1 | Exploitation connectée; 26 tentatives sur 30 jours | Menu Administration → « Tentatives sur compte inconnu » | URL `/exploitation/tentatives-sur-compte-inconnu`; titre de niveau 1; résumé « 26 tentative(s) du 2026-10-21 au 2026-11-19 (America/Toronto) »; empreintes en entier, jamais d'identifiant; « Répétée » sur les empreintes à 10 tentatives; « Page 1 sur 2 »; la demande initiale ne porte ni `du` ni `au` |
| CE-E2 | Idem | « Page suivante » | Page 2 demandée (`page=1`) avec la période affichée; une tentative; « Page suivante » désactivée |
| CE-E3 | Idem | Choisir du 2026-01-01 au 2026-01-31, « Afficher » | La période choisie est demandée; « Aucune tentative sur compte inconnu pendant cette période. »; aucune pagination |
| CE-E4 | Le serveur refuse la période (422, période inversée) | Ouvrir l'écran | Le refus est affiché; « Aucun registre affiché. »; « Afficher » reste utilisable |
