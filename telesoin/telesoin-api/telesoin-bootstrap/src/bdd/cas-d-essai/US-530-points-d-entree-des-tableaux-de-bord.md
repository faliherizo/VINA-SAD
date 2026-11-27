# Cas d'essai — US-530 : points d'entrée des tableaux de bord graphiques (démarrage)

- **Exigence** : Devis 11.3 — exploitation autonome des données par l'ÉTABLISSEMENT pour la création de rapports et
  **tableaux de bord**.
- **Objet essayé** : `POST /api/rapports/analytique/graphique`, `GET|POST /api/rapports/analytique/tableaux-de-bord`,
  `PUT|DELETE /api/rapports/analytique/tableaux-de-bord/{identifiant}` (ADR-0139), application démarrée sur PostgreSQL
  réel.
- **Fonctionnalité** : `src/bdd/resources/bdd/points-d-entree/analytique/tableaux-de-bord.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Constructeur activé, deux demandes « RECUE » | Le pilote demande des barres des demandes par « etat » | 200, une barre « RECUE » de 2 | Agrégation des vues sous l'établissement |
| CE-02 | Constructeur activé | Le pilote demande un indicateur du nombre de demandes | 200, une valeur 2 | Indicateur |
| CE-03 | Constructeur activé | Le pilote demande un graphique sans mesure | 400 | Validation à la frontière |
| CE-04 | Constructeur activé | Le pilote demande un type « CAMEMBERT » | 422, « Choix inconnu » | Liste codée, jamais ignorée |
| CE-05 | Constructeur activé | Une intervenante demande un graphique | 403 | Permission `rapports.analytique.construire` |
| CE-06 | Constructeur non activé | Le pilote demande un graphique | 403 | Activation par l'établissement |
| CE-07 | Constructeur activé | Le pilote enregistre « Suivi » puis liste les tableaux | 201 puis 200, « Suivi » avec ses tuiles | Tableaux enregistrés |
| CE-08 | « Suivi » enregistré | Le pilote le renomme | 200, nouveau nom | Modification par l'auteur |
| CE-09 | « Suivi » enregistré | Un pilote d'un autre établissement le supprime | 404 | Cloisonnement |
| CE-10 | « Suivi » enregistré | Le pilote le supprime | 204, la liste est vide | Suppression par l'auteur |
| CE-11 | Constructeur activé | Le pilote compose un graphique | Acte `COMPOSER_UN_GRAPHIQUE_ANALYTIQUE` au journal de l'établissement | Même journalisation que le constructeur |
