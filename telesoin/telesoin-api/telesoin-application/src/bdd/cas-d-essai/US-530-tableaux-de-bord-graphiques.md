# Cas d'essai — US-530 : tableaux de bord graphiques sur les vues analytiques (application)

- **Exigence** : Devis 11.3 — « La SOLUTION fournit un dictionnaire de données documenté et permet l'exploitation
  autonome des données par l'ÉTABLISSEMENT pour la création de rapports et **tableaux de bord**. »
- **Objet essayé** : `ComposerDesGraphiquesAnalytiques`, `GererLesTableauxDeBord` (ADR-0139), sur doubles en mémoire.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/analytique/tableaux-de-bord.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Constructeur activé, trois groupes lus | Le pilote compose un anneau des demandes par état | Trois parts, de la plus grande à la plus petite, lues pour son établissement | Lecture sous l'établissement du contexte; parts rangées |
| CE-02 | Constructeur activé, huit groupes lus | Le pilote compose un anneau | Six parts, la dernière « autres » réunit le reste | L'anneau garde cinq parts et réunit les autres |
| CE-03 | Constructeur activé | Le pilote compose des lignes regroupées par « etat » | Refus « axe ordonné », rien n'est lu | Une courbe suit un axe ordonné |
| CE-04 | Constructeur activé | Le pilote regroupe par « usager_id » | Refus « pas de colonne », rien n'est lu | Liste blanche du dictionnaire |
| CE-05 | Constructeur non activé | Le pilote compose un graphique | Accès refusé nommant « constructeurDeRapports » | Mêmes droits que le constructeur |
| CE-06 | Constructeur activé | Une intervenante compose un graphique | Accès refusé nommant « rapports.analytique.construire » | Permission du constructeur |
| CE-07 | Constructeur activé | Le pilote enregistre « Suivi » partagé, Marc le liste et le rafraîchit | Marc le voit et en lit chaque tuile sous son propre contexte | Partage et rafraîchissement sous les droits de qui ouvre |
| CE-08 | « Suivi » partagé par Louise | Marc tente de le supprimer | Accès refusé; le tableau reste | Seul l'auteur modifie ou supprime |
| CE-09 | Constructeur activé | Une évaluatrice sans droit de partage enregistre pour l'établissement | Accès refusé nommant « rapports.vues.partager » | Partage sous permission |
| CE-10 | Constructeur activé | Le pilote enregistre un tableau dont une tuile lit la vue « usagers » | Refus; rien n'est enregistré | Une tuile illisible ne s'enregistre pas |
