# Cas d'essai — Lot TI 16 : publier une note de version avant la mise à jour (application)

- **Exigence** : Devis 15.3 — documentation fournie *préalablement* au déploiement en production,
  présentant nouveautés, modifications, impacts connus et actions attendues; sécurité : refus par
  défaut, réservé à l'exploitation de la plateforme.
- **Objet essayé** : `RedigerLesNotesDeVersion.rediger`, `.publier`, `ConsulterLesNouveautes.executer`
  (ADR-0038), sur un dépôt en mémoire et une horloge fixe au fuseau de la plateforme.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/plateforme/publier-une-note-de-version.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Nous sommes le 25 novembre 2026 (calendrier de la plateforme) | L'exploitation rédige la note 2.4.0 (parution le 25, effet le 8 décembre) puis la publie | Les nouveautés montrent la note 2.4.0, à venir | Publiée avant la date d'effet, lisible de tous |
| CE-02 | Note 2.4.0 rédigée, non publiée | Toute personne consulte les nouveautés | Aucune note de version | Un brouillon ne paraît pas |
| CE-03 | Note 2.4.0 rédigée | L'administration d'un établissement la publie | Refusé (accès), la note reste un brouillon | Réservé à l'exploitation |
| CE-04 | Note 2.4.0 rédigée | L'exploitation rédige une seconde note 2.4.0 | Refusé | Une version, une note |
