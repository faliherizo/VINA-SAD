# Réglages Maven du réacteur

`maven.config` : Maven Central répond parfois 429 (trop de requêtes) aux exécuteurs partagés de GitHub Actions;
quatre constructions sur develop ont échoué ainsi le 2026-12-12, sans défaut du code. Le résolveur réessaie donc
jusqu'à 8 fois, en respectant l'en-tête `Retry-After`, à intervalle croissant (10 s, plafonné à 2 min), sur 429 et
5xx. Sans effet hors ligne (`-o`), donc sur les postes.
