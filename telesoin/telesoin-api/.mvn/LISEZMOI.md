# Réglages Maven du réacteur

`maven.config` : Maven Central répond parfois 429 (trop de requêtes) aux exécuteurs partagés de GitHub Actions;
quatre constructions sur develop ont échoué ainsi le 2026-12-12, sans défaut du code. Le résolveur réessaie donc
jusqu'à 8 fois, en respectant l'en-tête `Retry-After`, à intervalle croissant (10 s, plafonné à 2 min), sur 429 et
5xx. Sans effet hors ligne (`-o`), donc sur les postes.

Le `Dockerfile` de l'API copie ce `maven.config` (seule exception à `.mvn/` dans `.dockerignore`) : les mêmes
réessais valent dans `docker build`. La porte de sécurité de la CI fournit en plus le dépôt Maven du poste à la
construction de l'image (contexte nommé `depot-maven-du-poste`, ADR-0257).
