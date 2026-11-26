# Cas d'essai — US-522 : période de dépôt des témoins du journal, réglable

- **Exigence** : Devis 16.14 — journaux protégés contre l'altération (ADR-0115, ADR-0135).
- **Objets essayés** : `PeriodeDesTemoins` (domaine, journal); `ConfigurationDesAncrages.periodeDesTemoins`,
  `OrdonnanceurDesAncrages` (démarrage).
- **Réglage** : `telesoin.journal.ancrage.periode` (`TELESOIN_ANCRAGE_PERIODE`), de `PT5M` à `PT1H`; **15 minutes par
  défaut** (une heure auparavant). Hors bornes, l'API ne démarre pas.
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/journal/periode-des-temoins.feature`.
- **Autres preuves** : `PeriodeDesTemoinsTest`, `ConfigurationDesAncragesTest` › periodeDesTemoins,
  ordonnanceurSuitLaPeriode (l'ordonnanceur lit la période; son verrou de 4 minutes reste sous la plus courte période).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Aucun réglage | Démarrage | Dépôt tous les quarts d'heure | Fenêtre sans témoin divisée par quatre |
| CE-02 | Réglage à 5 min, puis à 60 min | Démarrage | Admis | Bornes comprises |
| CE-03 | Réglage à 2 min, ou à 2 h | Démarrage | Refusé : « se règle de 5 à 60 minutes » | Ni chevauchement du verrou, ni fenêtre plus large qu'avant |
