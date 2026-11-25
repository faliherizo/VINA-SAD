# Cas d'essai — US-448 : la carte des routes sur un fond de carte auto-hébergé (interface)

- **Exigence** : Devis 6.3 — « La SOLUTION affiche les routes sur une carte avec la séquence, les distances et les
  temps de déplacement estimés. »
- **Décision** : ADR-0097 (archive PMTiles servie en plages HTTP, rendu MapLibre derrière un port).
- **Objets essayés** : `CarteDesRoutes`, `donneesDeLaCarte`, `styleDuFondDeCarte`, `imageDuRepere`, `RenduMapLibre`
  (`src/app/fonctionnalites/planification/cartographie/`).
- **Aucune logique serveur** : la carte se dessine à partir du plan déjà rendu par `GET …/routes` (ADR-0062); ces cas
  sont donc éprouvés par Karma et Playwright, sans scénario Cucumber.
- **Preuves** : Karma `donnees-de-la-carte.spec.ts`, `style-du-fond-de-carte.spec.ts`, `repere-de-visite.spec.ts`,
  `rendu-maplibre.spec.ts`, `carte-des-routes.spec.ts`; e2e `carte-des-routes.spec.ts`.

| Cas | Situation | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Fond de carte configuré (`fondDeCarte`), plan d'une route à deux visites | Le répartiteur optimise | Une carte remplace le schéma : tracé départ → visites → départ, carré au départ, visites numérotées 1 et 2 | Séquence visible sur la carte |
| CE-02 | Le même | Il lit la légende | « Route de inf.tremblay — 2 visite(s), 6,4 km, 18 min de trajet », échantillon du trait | Distances et temps sur la carte |
| CE-03 | Deux routes ou plus | — | Chaque route a sa couleur **et** son motif de trait; chaque couleur ≥ 3:1 sur le fond, les voies et leur bordure (calcul) | WCAG 1.4.1, 1.4.11 |
| CE-04 | La page sous la politique de contenu de production | La carte se charge | Archive lue par requêtes de plage (206), jamais entière; aucune requête hors de l'origine de l'application; aucune violation de la politique | Aucun service de tuiles tiers |
| CE-05 | Le même | — | « © les contributeurs d'OpenStreetMap », lien vers la page de droits d'auteur, « ODbL » sous la carte | Licence ODbL respectée |
| CE-06 | Focus sur la carte | Flèche droite, puis Tab | La carte se déplace; Tab en fait sortir le focus | WCAG 2.1.1, 2.1.2 |
| CE-07 | Le plan est modifié à la main | Descendre une visite | La carte se redessine sur la version 2, sans se rouvrir | Carte fidèle au plan courant |
| CE-08 | Archive illisible (404) ou WebGL absent | Le répartiteur optimise | Message d'état « Le fond de carte n'a pas pu être affiché… »; tableaux intacts | Repli sans perte d'information |
| CE-09 | `fondDeCarte` vide (défaut) | — | Schéma des routes de l'ADR-0062, sans requête de tuiles | Mode sans fond de carte conservé |
| CE-10 | Chaque état ci-dessus | — | axe-core sans violation; aucun débordement, recouvrement ni cible < 24 px à 390, 768, 1280 et 1680 px | SGQRI 008 3.0, WCAG 2.2 AA |
